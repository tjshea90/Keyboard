package app.kestrel.core.input.glide

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Random
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * R60 (owner 2026-12-16: "the best way to make the keyboard learn from my glide typing in real time, so that the more i use it, the more accurate it becomes").
 *
 * A ruler for learning OVER TIME: one person glides, the keyboard answers with everything it has learned so far, the person keeps the word, picks the right one from the strip (when it is among the three
 * shown) or deletes and glides again, and only THEN does the keyboard learn, from what the person did (never from the truth it cannot see: a slip the person did not notice is learned as if it were meant).
 * The pipeline is the shipped one ([GlideTyping.decode]: decoder with the personal model, the shape network on the habit-corrected path, [CorrectionLift], [CommonGuard]) and the learning is the shipped one
 * ([GlideTyping.learn] / [GlideTyping.accepted]: words, pairs, confusions, shape fingerprints, the thumb shift and plane). Arms add one candidate idea each:
 *   TRUST  the weight of the shape network and of the word list's prior learned for this person, online (pairwise logistic on every keep, pick and retype, pulled back towards the shipped weights);
 *   REJECT a word the person keeps correcting AWAY is demoted against every rival, not only against the word it was corrected to (CorrectionLift already does that pair), until it is used on purpose.
 * Two drivers: [simulated] (simulated thumbs on the owner's phone and tablet, fresh glides every pass; runs here, R60=1) and [real] (the FUTO corpus's donor sessions in the order they were made; needs
 * the swipes, so it runs on GitHub: REAL_SWIPES=1 R60=1).
 */
class R60LearnLab {
    private val lex = GlideEval.loadLexicon()
    private val enc by lazy { File("../ime/src/main/assets/glide/futo_encoder.bin").readBytes() }
    private val decW by lazy { File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes() }

    class Arm(val name: String, val trust: Float = 0f, val reject: Float = 0f, val rejectCap: Float = 2f, val learnPrior: Boolean = true, val learnNet: Boolean = true, val prod: Boolean = false)

    private fun ln(w: String): Float { val id = lex.idOf(w.lowercase()); return if (id < 0) -25f else lex.logProb(id) }

    /** One keyboard learning one person: the shipped pipeline plus the arm's idea. */
    inner class Kb(keys: GlideKeys, params: GlideParams, val arm: Arm) {
        val dec = GlideDecoder(keys, params); val pm = PersonalModel()
        private val stack = FutoStack.load(enc, decW)
        val base = stack.suggestedWeight
        private val resc = ShapeRescorer(stack, keys, weight = 1f)
        private val shipped = ShapeRescorer(stack, keys)
        var judged: JudgeTrust.Judged? = null
        var a = 1f; var w = base
        val rej = HashMap<String, Float>()
        init { dec.personal = pm }

        inner class C(val text: String, val shape: Float, val prior: Float, val term: Float, var s: Float)
        var cands: List<C> = emptyList(); var ran = false

        fun pen(t: String): Float { val n = rej[t] ?: return 0f; return if (arm.reject <= 0f || n <= 0f) 0f else Math.min(arm.rejectCap, arm.reject * Math.log(1.0 + n).toFloat()) }

        fun guess(xs: FloatArray, ys: FloatArray, ts: FloatArray, prev: String?, prev2: String?): List<GlideCandidate> {
            val n = xs.size
            val cs = dec.decode(xs, ys, n, listOf<GlideLexicon>(lex), prev, 40, prev2)
            if (cs.isEmpty()) { cands = emptyList(); return emptyList() }
            var nx = xs; var ny = ys
            if (dec.hasHabit) { nx = FloatArray(n); ny = FloatArray(n); dec.corrected(xs, ys, n, nx, ny) }
            if (arm.prod) {                                                                  // the code that ships (GlideTyping.decode with JudgeTrust)
                val tr = pm.trust
                val o = if (ts.size >= n) shipped.rescore(nx, ny, ts, n, cs, scale = tr.useNet) else ShapeRescorer.Outcome(cs, false, false, 0L)
                val (l, j) = tr.judge(o.candidates, if (o.ran) o.terms else null, shipped.shippedWeight); judged = j
                a = tr.usePrior; w = tr.useNet * base
                return CommonGuard.apply(CorrectionLift.apply(pm, l.take(5)))
            }
            val o = if (ts.size >= n) resc.rescore(nx, ny, ts, n, cs) else ShapeRescorer.Outcome(cs, false, false, 0L)
            ran = o.ran
            val term = HashMap<String, Float>(); if (ran) { val was = HashMap<String, Float>(); for (c in cs) was.putIfAbsent(c.text, c.score); for (c in o.candidates) term.putIfAbsent(c.text, c.score - (was[c.text] ?: c.score)) }
            cands = cs.map { c -> val t = term[c.text] ?: 0f; C(c.text, c.score - c.prior, c.prior, t, 0f) }
            for (c in cands) c.s = c.shape + a * c.prior + (if (ran) w * c.term else 0f) - pen(c.text)
            val sorted = cands.sortedByDescending { it.s }
            val byText = cs.associateBy { it.text }
            val five = sorted.take(5).map { c -> val g = byText[c.text]!!; GlideCandidate(c.text, c.s, g.cost, g.prior, g.letters) }
            return CommonGuard.apply(CorrectionLift.apply(pm, five))
        }

        /** The keyboard saw the person settle on [target] ([wt]: 1 picked or retyped, 0.2 only kept): the per-person weights take one small step. */
        fun teach(target: String, wt: Float) {
            if (arm.prod) { judged?.let { pm.trust.teach(it, target, wt); a = pm.trust.usePrior; w = pm.trust.useNet * base }; return }
            if (arm.trust <= 0f) return
            val t = cands.firstOrNull { it.text.equals(target, true) } ?: return
            val c = cands.filter { it !== t }.maxByOrNull { it.s } ?: return
            val d = t.s - c.s; if (d > 6f) return
            val p = (1.0 / (1.0 + Math.exp(d.toDouble()))).toFloat()
            val lr = arm.trust * wt
            if (arm.learnPrior) a = (a + lr * p * (t.prior - c.prior) * 0.1f - 0.002f * (a - 1f)).coerceIn(0.6f, 1.6f)
            if (ran && arm.learnNet) w = (w + lr * p * (t.term - c.term) * 0.1f - 0.002f * (w - base)).coerceIn(0f, 2f * base)
        }

        fun rejected(word: String) { if (arm.reject > 0f) rej.merge(word.lowercase(), 1f) { x, y -> Math.min(x + y, 20f) } }
        fun usedOnPurpose(word: String) { if (arm.reject > 0f) rej.remove(word.lowercase()) }
        fun keptAgain(word: String) { if (arm.reject > 0f) rej.computeIfPresent(word.lowercase()) { _, v -> if (v * 0.5f < 0.25f) null else v * 0.5f } }
    }

    class Tally { var n = 0; var ok = 0; var cn = 0; var roc = 0; var fixes = 0; var a = Float.NaN; var w = Float.NaN
        fun line(l: String) = "R60 %-58s n=%5d first %.2f%%  rare-over-common %d  fixes %d".format(l, n, 100.0 * ok / maxOf(n, 1), roc, fixes) + (if (a.isNaN()) "" else "  prior x%.2f net %.2f".format(a, w)) }

    /**
     * One glide through [kb] and what the person does next. [meantKey]: the letters of the word meant ([meant] itself for the frequency test). Returns whether the first choice was right.
     * [missed]: the share of wrong first choices the person does not notice (kept).
     */
    private fun step(kb: Kb, xs: FloatArray, ys: FloatArray, ts: FloatArray, prev: String?, prev2: String?, meant: String, rnd: Random, missed: Float, t: Tally?): Boolean {
        val o = kb.guess(xs, ys, ts, prev, prev2)
        val print = kb.dec.lastPrint
        if (o.isEmpty()) return false
        val f = o[0].text.lowercase()
        val key = String(GlideLetters.keyOf(meant))
        val right = String(GlideLetters.keyOf(f)) == key && (f == meant || ln(f) >= ln(meant) - 1f)
        if (t != null) { t.n++; if (right) t.ok++ else t.fixes++; val lw = ln(meant); if (lw > -8.5f) { t.cn++; if (!right && ln(f) < lw - 4f) t.roc++ } }
        fun thumb(w: String) { val id = lex.idOf(w); if (id >= 0) kb.dec.learnFrom(lex, id) }
        val keepW = if (ln(f) < -11f && kb.pm.weightOf(f) < 2f) 0.25f else 1f                     // (LearnGuard / keepTrust: a rare word only kept is learned lightly)
        fun keep() { kb.pm.add(prev, f, keepW, prev2); if (print != null) kb.pm.patterns.add(f, print, keepW); thumb(f); kb.teach(f, 0.2f); kb.keptAgain(f) }
        if (right) { keep(); return true }
        if (rnd.nextFloat() < missed) { keep(); return false }
        val shown = o.take(3).any { it.text.lowercase() == meant }
        val wgt = if (shown) 3f else 1f
        kb.teach(meant, 1f)
        kb.pm.unlearn(prev, f, 2f, prev2)
        kb.pm.add(prev, meant, wgt, prev2); kb.pm.addConfusion(f, meant, wgt)
        if (print != null) { kb.pm.patterns.add(meant, print, 3f); kb.pm.patterns.contradict(meant, print, 2f) }
        if (shown) thumb(meant)
        kb.rejected(f); kb.usedOnPurpose(meant)
        return false
    }

    private val arms = listOf(
        Arm("SHIPPED"),
        Arm("TRUST 0.05", trust = 0.05f), Arm("TRUST 0.2", trust = 0.2f), Arm("SHIPPING (JudgeTrust)", prod = true),
        Arm("TRUST 0.05 net only", trust = 0.05f, learnPrior = false), Arm("TRUST 0.05 prior only", trust = 0.05f, learnNet = false),
        Arm("REJECT 0.8 cap 1.5", reject = 0.8f, rejectCap = 1.5f), Arm("REJECT 1.2 cap 2.5", reject = 1.2f, rejectCap = 2.5f),
        Arm("TRUST 0.05 + REJECT 0.8", trust = 0.05f, reject = 0.8f, rejectCap = 1.5f))

    @Test fun simulated() {
        assumeTrue("set R60=1", System.getenv("R60") == "1")
        val passes = System.getenv("R60_PASSES")?.toIntOrNull() ?: 3
        val missed = System.getenv("R60_MISSED")?.toFloatOrNull() ?: 0.25f
        val gen = R59GlideLab()
        val geos = listOf("phone" to (411f to 230f), "tablet portrait" to (564f to 272f))
        val thumbs = listOf(Triple("sloppy", SimNoise.SLOPPY, 1.0f), Triple("bad undershoot 0.75", SimNoise.BAD, 0.75f))
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        val jobs = ArrayList<Pair<String, java.util.concurrent.Future<List<Tally>>>>()
        for ((g, wh) in geos) {
            val keys = GlideEval.keysFor(wh.first, wh.second)
            for ((tn, noise, shrink) in thumbs) {
                val sets = (0 until passes).map { p -> gen.cases(keys, noise.withUserBias(4f), shrink, 601L + 97L * p + wh.first.toLong(), 1, extraAnd = 60) }
                for (arm in arms) jobs.add("$g / $tn / ${arm.name}" to pool.submit(Callable {
                    val kb = Kb(keys, GlideParams.forPitchDp(keys.pitch), arm); val rnd = Random(11L)
                    sets.map { cs -> val t = Tally(); for (c in cs) step(kb, c.xs, c.ys, c.ts, c.prev, c.prev2, c.word, rnd, missed, t); t.a = kb.a; t.w = kb.w; t }
                }))
            }
        }
        val sum = HashMap<String, Tally>()
        for ((name, f) in jobs) { val ts = f.get(); for ((i, t) in ts.withIndex()) println(t.line("$name / pass ${i + 1}"))
            val s = sum.getOrPut(name.substringAfterLast(" / ")) { Tally() }; val last = ts.last(); s.n += last.n; s.ok += last.ok; s.roc += last.roc; s.fixes += last.fixes }
        for (arm in arms) println(sum[arm.name]!!.line("ALL / last pass / ${arm.name}"))
        pool.shutdown()
    }

    /** A hand laid over the real swipes: every path shrunk towards its own centre by [shrink] (a thumb that cuts corners short), then moved by ([dx], [dy]) key pitches plus a slope ([sx], [sy]) across the keys (R47's hands). */
    class Hand(val name: String, val shrink: Float, val dx: Float, val dy: Float, val sx: Float, val sy: Float)

    private fun laid(it: RealSwipeEval.Item, h: Hand, keys: GlideKeys): Pair<FloatArray, FloatArray> {
        val n = it.xs.size; val mx = it.xs.average().toFloat(); val my = it.ys.average().toFloat()
        val x0 = keys.cx.min(); val x1 = keys.cx.max(); val y0 = keys.cy.min(); val y1 = keys.cy.max()
        val xs = FloatArray(n); val ys = FloatArray(n)
        for (i in 0 until n) {
            val x = mx + (it.xs[i] - mx) * h.shrink; val y = my + (it.ys[i] - my) * h.shrink
            val u = (x - x0) / (x1 - x0) - 0.5f; val v = (y - y0) / (y1 - y0) - 0.5f
            xs[i] = x + (h.dx + h.sx * u) * keys.pitch; ys[i] = y + (h.dy + h.sy * v) * keys.pitch
        }
        return xs to ys
    }

    /**
     * The FUTO corpus on GitHub (REAL_SWIPES=1 R60=1; slices fetched like R46NetLab's). Two ways: every donor session on its own, in order (scored after its first [R60_WARM], default 25), and ONE LONG
     * STREAM of all of them in order under one hand (the closest the corpus comes to one person typing for weeks: the hand's habit is the same throughout, the words are many people's). Hands: the corpus as it
     * is, the owner's tablet thumb (R47: a third of a key left and a little up, with a slope), and that thumb also cutting corners short (shrink 0.8).
     */
    @Test fun real() {
        assumeTrue("set REAL_SWIPES=1 R60=1", System.getenv("REAL_SWIPES") == "1" && System.getenv("R60") == "1")
        val keys = GlideEval.keysFor(); val ev = RealSwipeEval()
        val minN = System.getenv("R60_MIN")?.toIntOrNull() ?: 50; val warm = System.getenv("R60_WARM")?.toIntOrNull() ?: 25
        val missed = System.getenv("R60_MISSED")?.toFloatOrNull() ?: 0.25f
        val sessions = ArrayList<List<RealSwipeEval.Item>>()
        val slices = listOf(Triple("dev", RealSwipe.DEV_URL, 0L), Triple("dev2", RealSwipe.DEV_URL, 100L), Triple("test", RealSwipe.DEV_URL.replace("dev.jsonl", "test.jsonl"), 0L),
            Triple("dev3", RealSwipe.DEV_URL, 200L), Triple("dev4", RealSwipe.DEV_URL, 300L))
        for ((slice, url, off) in slices) {
            val f = File("build/r46-$slice.jsonl")
            if (!f.exists()) println("R60 fetched " + RealSwipe.fetch(url, 12_000_000L, f, off * 1_000_000L) + " bytes for slice $slice")
            val sw = RealSwipe.read(f, Int.MAX_VALUE)
            for ((_, l) in ev.items(sw, ev.calibrate(sw)).groupBy { it.session }) if (l.size >= minN) sessions.add(l.sortedBy { it.time })
        }
        val stream = sessions.flatten()
        println("R60 real: ${sessions.size} sessions of $minN+ swipes, ${stream.size} swipes; sessions scored after their first $warm, the long stream after its first 500; the person misses ${(missed * 100).toInt()}% of wrong words")
        val hands = listOf(Hand("as recorded", 1f, 0f, 0f, 0f, 0f), Hand("tablet thumb", 1f, -0.40f, -0.12f, 0.20f, 0.10f), Hand("tablet thumb, short corners 0.8", 0.8f, -0.40f, -0.12f, 0.20f, 0.10f))
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        val prm = GlideParams.forPitchDp(keys.pitchDp)
        fun play(arm: Arm, h: Hand, items: List<RealSwipeEval.Item>, seed: Long, skip: Int): Tally {
            val kb = Kb(keys, prm, arm); val rnd = Random(seed); val t = Tally()
            for ((i, it) in items.withIndex()) { val (xs, ys) = laid(it, h, keys); step(kb, xs, ys, it.ts, it.prev, it.prev2, it.word.lowercase(), rnd, missed, if (i < skip) null else t) }
            t.a = kb.a; t.w = kb.w; return t
        }
        for (h in hands) {
            val per = arms.map { arm -> arm to sessions.mapIndexed { si, s -> pool.submit(Callable { play(arm, h, s, 1000L + si, warm) }) } }
            val long = arms.map { arm -> arm to pool.submit(Callable { play(arm, h, stream, 7L, 500) }) }
            for ((arm, fs) in per) { val l = Tally(); for (f in fs) { val b = f.get(); l.n += b.n; l.ok += b.ok; l.roc += b.roc; l.fixes += b.fixes }; println(l.line("${h.name} / sessions / ${arm.name}")) }
            for ((arm, f) in long) println(f.get().line("${h.name} / long stream / ${arm.name}"))
        }
        pool.shutdown()
    }
}
