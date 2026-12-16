package app.kestrel.core.input.glide

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Random
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * R59 (owner 2026-12-16: "It still makes dumb mistakes like typing the word access or ave when I'm trying to type the word and, or typing very rare words over common ones").
 *
 * A repeatable ruler for exactly that complaint, run on simulated thumbs (the sandbox cannot reach the real FUTO swipes; the real-swipe lab runs on GitHub, `R42RealTest.commonWordSlips`):
 *  - running text from [EvalCorpus] (everyday sentences: the real word before and two before each word),
 *  - the owner's two devices (phone about 411 x 230 dp, tablet portrait 564 x 272, landscape 916 x 272),
 *  - thumbs from careful to sloppy, plus an "undershoot" thumb that draws the word's shape smaller than the keys (cuts every corner short: what a thumb does on a big tablet),
 *  - the shipped pipeline (decoder, then the shape network where it is asked, then [CommonGuard]) with the touch times made from a steady speed.
 * It counts: first choice right, first choice right on COMMON words (the 2 000 or so commonest, ln > -8.5), and "rare over common" (the meant word is common and the first choice is 4+ nats rarer than it:
 * the "ave for and" slip), with the slips listed. Set R59=1 to run (about a minute on four cores).
 */
class R59GlideLab {
    private val on = System.getenv("R59") == "1"
    private val lex = GlideEval.loadLexicon()

    class Result(val n: Int, val ok: Int, val commonN: Int, val commonOk: Int, val rareOverCommon: Int, val slips: Map<String, Int>, val andN: Int, val andOk: Int, val andWrong: Map<String, Int>) {
        fun line(label: String) = "R59LAB %-46s n=%5d first %.2f%%  common %.2f%% (n=%d)  rare-over-common %d (%.2f%%)  and %d/%d".format(label, n, 100.0 * ok / maxOf(n, 1), 100.0 * commonOk / maxOf(commonN, 1), commonN, rareOverCommon, 100.0 * rareOverCommon / maxOf(commonN, 1), andOk, andN)
    }

    private fun ln(w: String): Float { val id = lex.idOf(w.lowercase()); return if (id < 0) -25f else lex.logProb(id) }

    /** One glide case: the word meant, the words before, and the touch path. */
    class Case(val word: String, val prev: String?, val prev2: String?, val xs: FloatArray, val ys: FloatArray, val ts: FloatArray)

    /** Shrinks the path towards its own centre by [s] (an undershooting thumb), then times it at a steady speed of [dpPerMs]. */
    private fun timed(p: GestureSim.Path, s: Float, dpPerMs: Float): Triple<FloatArray, FloatArray, FloatArray> {
        val n = p.xs.size
        val mx = p.xs.average().toFloat(); val my = p.ys.average().toFloat()
        val xs = FloatArray(n) { mx + (p.xs[it] - mx) * s }; val ys = FloatArray(n) { my + (p.ys[it] - my) * s }
        val ts = FloatArray(n); for (i in 1 until n) ts[i] = ts[i - 1] + (Math.hypot((xs[i] - xs[i - 1]).toDouble(), (ys[i] - ys[i - 1]).toDouble()).toFloat() / dpPerMs).coerceAtLeast(4f)
        return Triple(xs, ys, ts)
    }

    fun cases(keys: GlideKeys, noise: SimNoise, shrink: Float, seed: Long, rounds: Int, extraAnd: Int = 0): List<Case> {
        val sim = GestureSim(keys, Random(seed)); val rnd = Random(seed * 31 + 7)
        val out = ArrayList<Case>()
        repeat(rounds) {
            for (s in EvalCorpus.sentences) for ((i, w0) in s.withIndex()) {
                val w = w0.lowercase(); if (GlideLetters.keyOf(w).toSet().size < 2) continue
                val p = sim.path(w, noise) ?: continue
                val (xs, ys, ts) = timed(p, shrink + (rnd.nextFloat() - 0.5f) * 0.1f, 0.35f + rnd.nextFloat() * 0.4f)
                out.add(Case(w, s.getOrNull(i - 1)?.lowercase(), s.getOrNull(i - 2)?.lowercase(), xs, ys, ts))
            }
        }
        // "and" after the words it follows most in everyday text, so the owner's own example is well sampled
        val before = listOf("you", "me", "him", "her", "them", "it", "this", "that", "here", "there", "now", "then", "home", "work", "food", "time", "up", "out", "in", "on", "good", "nice", "fast", "dad", "mom", "kids", "bread", "milk", null)
        repeat(extraAnd) { val prev = before[rnd.nextInt(before.size)]; val p = sim.path("and", noise) ?: return@repeat; val (xs, ys, ts) = timed(p, shrink + (rnd.nextFloat() - 0.5f) * 0.1f, 0.35f + rnd.nextFloat() * 0.4f); out.add(Case("and", prev, null, xs, ys, ts)) }
        return out
    }

    private class Ctx(val dec: GlideDecoder, val resc: ShapeRescorer)

    /** The shipped pipeline ([GlideTyping.decode] without the threads): decoder (40 words), the shape network (gated), [CommonGuard]; [variant] hooks a change in for comparison. */
    fun run(keys: GlideKeys, cases: List<Case>, params: GlideParams = GlideParams.forPitchDp(keys.pitch), net: Boolean = true, guard: (List<GlideCandidate>) -> List<GlideCandidate> = { CommonGuard.apply(it) }, rescorer: ((EmissionNet, GlideKeys) -> ShapeRescorer)? = null): Result {
        val weights = File("../ime/src/main/assets/glide/futo_encoder.bin").readBytes(); val decW = File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes()
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        val local = ThreadLocal.withInitial { val st = FutoStack.load(weights, decW); Ctx(GlideDecoder(keys, params), rescorer?.invoke(st, keys) ?: ShapeRescorer(st, keys)) }
        val firsts = cases.map { c -> pool.submit(Callable<String?> {
            val x = local.get()
            val cs = x.dec.decode(c.xs, c.ys, c.xs.size, listOf<GlideLexicon>(lex), c.prev, 40, c.prev2)
            if (cs.isEmpty()) return@Callable null
            var o = if (net) x.resc.rescore(c.xs, c.ys, c.ts, c.xs.size, cs).candidates else cs
            o = guard(o)
            o[0].text
        }) }.map { it.get() }
        pool.shutdown()
        var ok = 0; var cn = 0; var cok = 0; var roc = 0; var an = 0; var aok = 0
        val slips = HashMap<String, Int>(); val andWrong = HashMap<String, Int>()
        for ((i, c) in cases.withIndex()) {
            val f = firsts[i]?.lowercase()
            val right = f != null && String(GlideLetters.keyOf(f)) == String(GlideLetters.keyOf(c.word)) && (f == c.word || ln(f) >= ln(c.word) - 1f)
            if (right) ok++
            val lw = ln(c.word)
            if (lw > -8.5f) { cn++; if (right) cok++ else if (f != null && ln(f) < lw - 4f) { roc++; slips.merge("${c.word}>$f", 1) { a, b -> a + b } } }
            if (c.word == "and") { an++; if (right) aok++ else andWrong.merge(f ?: "(none)", 1) { a, b -> a + b } }
        }
        return Result(cases.size, ok, cn, cok, roc, slips, an, aok, andWrong)
    }

    val geos = listOf("phone" to (411f to 230f), "tablet portrait" to (564f to 272f), "tablet landscape" to (916f to 272f))
    val thumbs = listOf(Triple("normal", SimNoise.NORMAL, 1.0f), Triple("sloppy", SimNoise.SLOPPY, 1.0f), Triple("sloppy undershoot 0.8", SimNoise.SLOPPY, 0.8f), Triple("bad undershoot 0.75", SimNoise.BAD, 0.75f))

    /** Baseline numbers of the shipped pipeline, and of its parts (decoder alone, decoder + network, + guard). */
    @Test fun baseline() {
        assumeTrue("set R59=1", on)
        val rounds = System.getenv("R59_ROUNDS")?.toIntOrNull() ?: 1
        for ((g, wh) in geos) {
            val keys = GlideEval.keysFor(wh.first, wh.second)
            for ((tn, noise, shrink) in thumbs) {
                val cs = cases(keys, noise.withUserBias(4f), shrink, 59L + wh.first.toLong() + shrink.hashCode(), rounds, extraAnd = 150)
                val a = run(keys, cs, net = false, guard = { it }); println(a.line("$g / $tn / decoder"))
                val b = run(keys, cs, guard = { it }); println(b.line("$g / $tn / +network"))
                val s = run(keys, cs); println(s.line("$g / $tn / SHIPPED"))
                println("R59LAB    slips: " + s.slips.entries.sortedByDescending { it.value }.take(14).joinToString { "${it.key}:${it.value}" })
                println("R59LAB    'and' became: " + s.andWrong.entries.sortedByDescending { it.value }.take(8).joinToString { "${it.key}:${it.value}" })
            }
        }
    }

    /** R59: what the person's own corrections say after the shape network has spoken: the first guess was corrected to [c] before (n times) and [c] trails by at most min([cap], [gain] ln(1 + n)): [c] goes first. */
    fun personalAfter(pm: PersonalModel, gain: Float, cap: Float, out: List<GlideCandidate>): List<GlideCandidate> {
        if (out.size < 2 || pm.confusionCount == 0) return out
        val first = out[0]; var pick = -1; var best = 0f
        for (j in 1 until minOf(out.size, CommonGuard.DEPTH)) {
            val n = pm.confusionWeight(first.text, out[j].text); if (n <= 0f) continue
            val lift = Math.min(cap, gain * Math.log(1.0 + n).toFloat())
            if (first.score - out[j].score <= lift && lift - (first.score - out[j].score) > best) { best = lift - (first.score - out[j].score); pick = j }
        }
        return if (pick < 0) out else listOf(out[pick]) + out.filterIndexed { i, _ -> i != pick }
    }

    /** One simulated person typing the corpus [passes] times with one thumb, learning as the keyboard does: a right word is kept (learned), a wrong one is mended from the strip when it is among the three shown (or, [missed] of the time, not noticed and kept), else retyped. */
    fun loop(keys: GlideKeys, cases: List<Case>, passes: Int, params: GlideParams, guard: (List<GlideCandidate>) -> List<GlideCandidate>, after: Pair<Float, Float>?, missed: Float, seed: Long, rareKeep: Float = 1f): List<Result> {
        val weights = File("../ime/src/main/assets/glide/futo_encoder.bin").readBytes(); val decW = File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes()
        val dec = GlideDecoder(keys, params); val resc = ShapeRescorer(FutoStack.load(weights, decW), keys)
        val pm = PersonalModel(); dec.personal = pm
        val rnd = Random(seed)
        val out = ArrayList<Result>()
        repeat(passes) {
            var ok = 0; var cn = 0; var cok = 0; var roc = 0; var an = 0; var aok = 0
            val slips = HashMap<String, Int>(); val andWrong = HashMap<String, Int>()
            for (c in cases) {
                val cs = dec.decode(c.xs, c.ys, c.xs.size, listOf<GlideLexicon>(lex), c.prev, 40, c.prev2)
                val print = dec.lastPrint
                if (cs.isEmpty()) continue
                var o = resc.rescore(c.xs, c.ys, c.ts, c.xs.size, cs).candidates
                if (after != null) o = personalAfter(pm, after.first, after.second, o)
                o = guard(o)
                val f = o[0].text.lowercase()
                val right = String(GlideLetters.keyOf(f)) == String(GlideLetters.keyOf(c.word)) && (f == c.word || ln(f) >= ln(c.word) - 1f)
                if (right) ok++
                val lw = ln(c.word)
                if (lw > -8.5f) { cn++; if (right) cok++ else if (ln(f) < lw - 4f) { roc++; slips.merge("${c.word}>$f", 1) { a, b -> a + b } } }
                if (c.word == "and") { an++; if (right) aok++ else andWrong.merge(f, 1) { a, b -> a + b } }
                // what the keyboard learns from what the person does next (GlideTyping.learn / learnWord / retyped)
                val keepW = if (ln(f) < -11f && pm.weightOf(f) < 2f) rareKeep else 1f                                // (a rare word glided and kept without a correction)
                if (right) { pm.add(c.prev, f, keepW, c.prev2); if (print != null) pm.patterns.add(f, print, keepW) }
                else if (o.take(3).any { it.text.lowercase() == c.word }) {
                    if (rnd.nextFloat() < missed) { pm.add(c.prev, f, keepW, c.prev2); if (print != null) pm.patterns.add(f, print, keepW) }
                    else { pm.add(c.prev, c.word, 3f, c.prev2); pm.addConfusion(f, c.word, 3f); if (print != null) { pm.patterns.add(c.word, print, 3f); pm.patterns.contradict(c.word, print, 2f) } }
                } else if (rnd.nextFloat() < missed) { pm.add(c.prev, f, keepW, c.prev2); if (print != null) pm.patterns.add(f, print, keepW) }
                else { pm.add(c.prev, c.word, 1f, c.prev2); pm.addConfusion(f, c.word, 1f); if (print != null) { pm.patterns.add(c.word, print, 3f); pm.patterns.contradict(c.word, print, 2f) } }
            }
            out.add(Result(cases.size, ok, cn, cok, roc, slips, an, aok, andWrong))
        }
        return out
    }

    /** How the keyboard learns a person over time: the same thumb types the corpus three times; each pass's numbers, for the shipped learning and stronger variants. */
    @Test fun learning() {
        assumeTrue("set R59=1", on)
        val passes = System.getenv("R59_PASSES")?.toIntOrNull() ?: 3
        val missed = System.getenv("R59_MISSED")?.toFloatOrNull() ?: 0.25f
        val keys = GlideEval.keysFor(411f, 230f)
        val base = GlideParams.forPitchDp(keys.pitch)
        val scaledG = scaled(4f, 3f, 0.75f)                                                  // (the guard the real swipes chose)
        val strong = GlideParams.forPitchDp(keys.pitch, confGain = 1.5f, confCap = 3f)
        val shippedG = { c: List<GlideCandidate> -> CommonGuard.apply(c) }
        val vs = listOf<Triple<String, GlideParams, Pair<(List<GlideCandidate>) -> List<GlideCandidate>, Pair<Float, Float>?>>>(
            Triple("SHIPPED", base, Pair(shippedG, null)),
            Triple("guard 4/3/0.75", base, Pair(scaledG, null)),
            Triple("guard + corrections 1.5 / cap 3", strong, Pair(scaledG, null)),
            Triple("guard + corrections after the network", base, Pair(scaledG, 1.5f to 3f)),
            Triple("guard + both", strong, Pair(scaledG, 1.5f to 3f)))
        val thumbsL = listOf(Triple("sloppy undershoot 0.8", SimNoise.SLOPPY, 0.8f), Triple("bad undershoot 0.75", SimNoise.BAD, 0.75f))
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        val jobs = ArrayList<Pair<String, java.util.concurrent.Future<List<Result>>>>()
        for ((tn, noise, shrink) in thumbsL) {
            val cs = cases(keys, noise.withUserBias(4f), shrink, 591L + shrink.hashCode(), 1, extraAnd = 150)
            for ((vn, prm, gd) in vs) jobs.add("phone / $tn / $vn" to pool.submit(Callable { loop(keys, cs, passes, prm, gd.first, gd.second, missed, 7L) }))
        }
        for ((name, f) in jobs) for ((i, r) in f.get().withIndex()) println(r.line("$name / pass ${i + 1}") + if (i == passes - 1) "  slips: " + r.slips.entries.sortedByDescending { it.value }.take(8).joinToString { "${it.key}:${it.value}" } else "")
        pool.shutdown()
    }

    /** Unnoticed slips: a rare glided word that is kept without a correction learned at full weight (shipped) or at a fraction of it until it is used again. */
    @Test fun unnoticed() {
        assumeTrue("set R59=1", on)
        val passes = System.getenv("R59_PASSES")?.toIntOrNull() ?: 3
        val keys = GlideEval.keysFor(411f, 230f)
        val base = GlideParams.forPitchDp(keys.pitch)
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        val jobs = ArrayList<Pair<String, java.util.concurrent.Future<List<Result>>>>()
        val cs = cases(keys, SimNoise.BAD.withUserBias(4f), 0.75f, 591L + 0.75f.hashCode(), 1, extraAnd = 150)
        for (missed in listOf(0.25f, 0.5f)) for (rk in listOf(1f, 0.5f, 0.25f)) for ((gn, gd) in listOf("shipped guard" to { c: List<GlideCandidate> -> CommonGuard.apply(c) }, "scaled guard" to scaled(4f, 4f, 1f)))
            jobs.add("phone / bad / missed $missed / rare kept x$rk / $gn" to pool.submit(Callable { loop(keys, cs, passes, base, gd, null, missed, 7L, rk) }))
        for ((name, f) in jobs) { val r = f.get().last(); println(r.line("$name / pass $passes") + "  slips: " + r.slips.entries.sortedByDescending { it.value }.take(6).joinToString { "${it.key}:${it.value}" }) }
        pool.shutdown()
    }

    /** A commonness guard whose margin grows with how much rarer the first guess is ([minGap] the smallest gap looked at, [m0] the margin at gap 6, [slope] per nat). */
    fun scaled(minGap: Float, m0: Float, slope: Float): (List<GlideCandidate>) -> List<GlideCandidate> = { c ->
        if (c.size < 2) c else {
            val first = c[0]; var pick = -1
            for (j in 1 until minOf(c.size, CommonGuard.DEPTH)) {
                val x = c[j]; val gap = x.prior - first.prior
                if (gap >= minGap && first.score - x.score <= m0 + slope * (gap - 6f) && (pick < 0 || x.score > c[pick].score)) pick = j
            }
            if (pick < 0) c else listOf(c[pick]) + c.filterIndexed { i, _ -> i != pick }
        }
    }

    /** Candidate guards against the shipped one on the same glides. */
    @Test fun variants() {
        assumeTrue("set R59=1", on)
        val rounds = System.getenv("R59_ROUNDS")?.toIntOrNull() ?: 1
        val vs = listOf(
            "SHIPPED" to { c: List<GlideCandidate> -> CommonGuard.apply(c) },
            "scaled 4 / 3 / 0.75" to scaled(4f, 3f, 0.75f),
            "scaled 4 / 3 / 1.0" to scaled(4f, 3f, 1.0f),
            "scaled 4.5 / 3.5 / 1.0" to scaled(4.5f, 3.5f, 1.0f),
            "scaled 5 / 4 / 1.25" to scaled(5f, 4f, 1.25f),
            "scaled 4 / 4 / 1.0" to scaled(4f, 4f, 1.0f))
        val tot = HashMap<String, IntArray>()
        for ((g, wh) in geos) {
            val keys = GlideEval.keysFor(wh.first, wh.second)
            for ((tn, noise, shrink) in thumbs) {
                val cs = cases(keys, noise.withUserBias(4f), shrink, 59L + wh.first.toLong() + shrink.hashCode(), rounds, extraAnd = 150)
                for ((vn, gd) in vs) {
                    val r = run(keys, cs, guard = gd); println(r.line("$g / $tn / $vn"))
                    val t = tot.getOrPut(vn) { IntArray(3) }; t[0] += r.n; t[1] += r.ok; t[2] += r.rareOverCommon
                }
            }
        }
        for ((vn, _) in vs) { val t = tot[vn]!!; println("R59VAR %-26s first %.2f%%  rare-over-common %d".format(vn, 100.0 * t[1] / t[0], t[2])) }
    }
}

/** R59: the owner's own example, drawn on purpose the ways a thumb gets "and" wrong (turn short of n, lift high towards e or left towards s), on each device: what each stage answers. */
class R59AndProbe {
    private val lex = GlideEval.loadLexicon()
    @Test fun probe() {
        assumeTrue("set R59=1", System.getenv("R59") == "1")
        val weights = File("../ime/src/main/assets/glide/futo_encoder.bin").readBytes(); val decW = File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes()
        for ((g, wh) in listOf("phone" to (411f to 230f), "tablet" to (564f to 272f))) {
            val keys = GlideEval.keysFor(wh.first, wh.second)
            val dec = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitch)); val resc = ShapeRescorer(FutoStack.load(weights, decW), keys)
            val p = keys.pitch
            fun k(c: Char) = c - 'a'
            for (short in listOf(0f, 0.5f, 1f, 1.5f)) for ((ex, ey) in listOf(0f to 0f, 0f to -0.45f, -0.45f to 0f, -0.3f to -0.4f)) for (prev in listOf<String?>(null, "you", "to", "the", "food")) {
                val pts = listOf(keys.cx[k('a')] to keys.cy[k('a')], keys.cx[k('n')] - short * p to keys.cy[k('n')], keys.cx[k('d')] + ex * p to keys.cy[k('d')] + ey * p)
                val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
                for (s in 0 until pts.size - 1) for (t in 0 until 20) { val f = t / 20f; xs.add(pts[s].first + (pts[s + 1].first - pts[s].first) * f); ys.add(pts[s].second + (pts[s + 1].second - pts[s].second) * f) }
                xs.add(pts.last().first); ys.add(pts.last().second)
                val ts = FloatArray(xs.size) { it * 12f }
                val cs = dec.decode(xs.toFloatArray(), ys.toFloatArray(), xs.size, listOf<GlideLexicon>(lex), prev, 40)
                val o = resc.rescore(xs.toFloatArray(), ys.toFloatArray(), ts, xs.size, cs)
                val s = CommonGuard.apply(o.candidates)
                fun fmt(l: List<GlideCandidate>) = l.take(3).joinToString(" ") { "%s(%.1f|p%.1f)".format(it.text, it.score, it.prior) }
                println("R59AND $g short=$short end=($ex,$ey) prev=$prev  dec: ${fmt(cs)}  net${if (o.ran) "" else "(skip)"}: ${fmt(o.candidates)}  shipped: ${s[0].text}")
            }
        }
    }
}
