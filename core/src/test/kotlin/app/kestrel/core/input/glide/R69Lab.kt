package app.kestrel.core.input.glide

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Random
import java.util.concurrent.Callable
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * R69 (owner 2026-12-31: "Investigate if the keyboard glide typing word prediction can be improved"): the number checks of the audit's prediction items, on the real FUTO swipes of [R65HandLab]. REAL_SWIPES=1 R60=1; the
 * swipes are fetched into build/ and never committed. The whole engine as it ships (language model, shape network, guard), nothing learned.
 */
class R69Lab {
    private val base = GlideEval.keysFor()
    private val lab = R65HandLab()
    private val lexBytes by lazy { File("../ime/src/main/assets/glide/en.klx").readBytes() }
    private val enc by lazy { File("../ime/src/main/assets/glide/futo_encoder.bin").readBytes() }
    private val decW by lazy { File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes() }
    private fun on() = assumeTrue("set REAL_SWIPES=1 R60=1", System.getenv("REAL_SWIPES") == "1" && System.getenv("R60") == "1")
    private fun engine(keys: GlideKeys) = GlideTyping({ lexBytes }, Executor { it.run() }, previewExecutor = Executor { it.run() }, loadShape = { enc }, loadShapeDecoder = { decW }, loadContext = { File("../ime/src/main/assets/glide/en.klm").inputStream().buffered(1 shl 16) }, contextMinFree = 0L, gangOf = { null }).also { it.shapeModel = true; it.prepare(keys, null, null); check(it.ready) }
    private val hands = listOf(R65HandLab.HANDS[0], R65HandLab.HANDS[2])
    private fun hit(c: GlideCandidate?, it: RealSwipeEval.Item) = c != null && String(GlideLetters.keyOf(c.text)) == it.key

    /** Runs [f] over [its] on this machine's cores, each with an engine of its own. */
    private fun <R> over(keys: GlideKeys, its: List<RealSwipeEval.Item>, f: (GlideTyping, Int, RealSwipeEval.Item) -> R): List<R> {
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors()); val es = ThreadLocal.withInitial { engine(keys) }
        try { return its.indices.map { i -> pool.submit(Callable { f(es.get(), i, its[i]) }) }.map { it.get() } } finally { pool.shutdown() }
    }

    /** F22: the swipes whose word before, or the one before that, ends in a comma or semicolon: as the keyboard read them until R69 (that word and what is before it: not there) and as it reads them now. */
    @Test fun commas() {
        on(); val ev = RealSwipeEval(); val lex = GlideEval.loadLexicon(); val its = ArrayList<RealSwipeEval.Item>(); val old = ArrayList<Pair<String?, String?>>()
        for ((slice, url, off) in listOf(Triple("dev", RealSwipe.DEV_URL, 0L), Triple("dev2", RealSwipe.DEV_URL, 100L), Triple("test", RealSwipe.DEV_URL.replace("dev.jsonl", "test.jsonl"), 0L), Triple("dev3", RealSwipe.DEV_URL, 200L), Triple("dev4", RealSwipe.DEV_URL, 300L))) {
            val f = File("build/r46-$slice.jsonl"); if (!f.exists()) println("R60 fetched " + RealSwipe.fetch(url, 12_000_000L, f, off * 1_000_000L) + " bytes for slice $slice")
            val sw = RealSwipe.read(f); val fit = ev.calibrate(sw)
            for (s in sw) {
                val t = s.sentence.split(' '); val i = s.wordIdx; if (i < 1 || i > t.size) continue
                val c1 = t[i - 1].endsWith(",") || t[i - 1].endsWith(";"); val c2 = i >= 2 && (t[i - 2].endsWith(",") || t[i - 2].endsWith(";"))
                if (!c1 && !c2) continue
                val it = ev.items(listOf(s), fit).firstOrNull() ?: continue
                if (it.prev == null || it.ts.size < 4) continue
                its.add(it); old.add(if (c1) null to null else it.prev to null)
            }
        }
        println("R60 R69 commas: ${its.size} swipes, ${old.count { it.first == null }} right behind the comma; the rest one word later")
        val e0 = engine(base)                                                                  // the strip's three next words before a letter is typed
        fun next(p: String?, p2: String?, w: String): Boolean { var hit = false; e0.suggest("", p, p2, 3) { hit = it.words.any { x -> x.equals(w, ignoreCase = true) } }; return hit }
        println("R60 the word meant is among the strip's three next words: %.2f -> %.2f of 100".format(100.0 * its.indices.count { next(old[it].first, old[it].second, its[it].word) } / its.size, 100.0 * its.count { next(it.prev, it.prev2, it.word) } / its.size))
        for ((hi, h) in hands.withIndex()) {
            val keys = R65HandLab.keysOf(base, h)
            fun run(new: Boolean) = over(keys, its) { e, i, it -> val (xs, ys) = R65HandLab.lay(it.xs, it.ys, base, h, Random(7919L * hi + i)); var r: GlideResult? = null
                e.decode(xs, ys, xs.size, if (new) it.prev else old[i].first, if (new) it.prev2 else old[i].second, it.ts) { r = it }; val c = r!!.candidates; (if (hit(c.firstOrNull(), it)) 1 else 0) to (if (c.take(3).any { x -> hit(x, it) }) 1 else 0) }
            val a = run(false); val b = run(true)
            fun line(l: String, ix: List<Int>) = println("R60 ${h.name} | %-28s n %d  first %.2f -> %.2f  in three %.2f -> %.2f  (better %d, worse %d)".format(l, ix.size, 100.0 * ix.sumOf { a[it].first } / ix.size, 100.0 * ix.sumOf { b[it].first } / ix.size, 100.0 * ix.sumOf { a[it].second } / ix.size, 100.0 * ix.sumOf { b[it].second } / ix.size, ix.count { b[it].first > a[it].first }, ix.count { b[it].first < a[it].first }))
            line("all", its.indices.toList()); line("right behind the comma", its.indices.filter { old[it].first == null }); line("one word later", its.indices.filter { old[it].first != null })
        }
    }

    /** F24: how often the last live guess (the path up to 97 %, and the whole of it) is the word that is then written; the final words themselves are summed up in a digest that must not change. */
    @Test fun guess() {
        on(); val its = lab.items().filterIndexed { i, _ -> i % 2 == 0 }
        for ((hi, h) in hands.withIndex()) {
            val keys = R65HandLab.keysOf(base, h)
            val rs = over(keys, its) { e, i, it -> val (xs, ys) = R65HandLab.lay(it.xs, it.ys, base, h, Random(7919L * hi + i))
                fun live(n: Int): GlideResult? { var r: GlideResult? = null; e.preview(xs, ys, n, it.prev, it.prev2) { r = it }; return r }
                val p97 = live(Math.max(3, xs.size * 97 / 100)); val p100 = live(xs.size); var r: GlideResult? = null; e.decode(xs, ys, xs.size, it.prev, it.prev2, it.ts) { r = it }
                val f = r!!.candidates.firstOrNull()?.text
                arrayOf<Any>(p97?.candidates?.firstOrNull()?.text == f, p100?.candidates?.firstOrNull()?.text == f, hit(p100?.candidates?.firstOrNull(), it), hit(r!!.candidates.firstOrNull(), it), r!!.candidates.joinToString { it.text }.hashCode()) }
            fun pc(k: Int) = 100.0 * rs.count { it[k] == true } / rs.size
            println("R60 ${h.name} | n ${rs.size}  live guess at 97 %% = the final word %.2f  whole path %.2f | live guess right %.2f  final right %.2f | digest %d".format(pc(0), pc(1), pc(2), pc(3), rs.fold(17) { a, x -> 31 * a + (x[4] as Int) }))
        }
    }

    /**
     * F23: the first word of a sentence for a person whose sentence starts are known, the same strokes in every version of the app: (1) somebody who wrote one half of [EvalCorpus], tried on the starts of the other half (made-up
     * strokes); (2) the same person starting sentences like quite other people (the real swipes of first words): what the learned starts cost when they do not fit.
     */
    @Test fun starts() {
        on(); val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors()); val firsts = lab.items().filter { it.prev == null }
        for ((hi, h) in hands.withIndex()) {
            val keys = R65HandLab.keysOf(base, h)
            val rs = (0 until 8).map { u -> pool.submit(Callable {
                val e = engine(keys); val all = EvalCorpus.sentences.shuffled(Random(500L + u)); val known = all.take(all.size / 2)
                for (se in known) for ((i, w) in se.withIndex()) { e.learn(se.getOrNull(i - 1), w, 1f, se.getOrNull(i - 2)); if (i == 0) e.learnStart(w) }
                var n = 0; var ok = 0; var m = 0; var ok2 = 0
                val sim = GestureSim(base, Random(31L * u + 5)); val rnd = Random(900L + u)
                for (se in all.drop(all.size / 2)) { val w = se[0]; if (GlideLetters.keyOf(w).toSet().size < 2) continue
                    for (k in 0 until 3) { val p = sim.path(w, SimNoise.aim(6f)) ?: continue; val (xs, ys) = R65HandLab.lay(p.xs, p.ys, base, h, rnd); val ts = FloatArray(xs.size); for (j in 1 until ts.size) ts[j] = ts[j - 1] + (Math.hypot((xs[j] - xs[j - 1]).toDouble(), (ys[j] - ys[j - 1]).toDouble()).toFloat() / 0.5f).coerceAtLeast(4f)
                        e.decode(xs, ys, xs.size, null, null, ts, sentenceStart = true) { r -> n++; if (r.candidates.firstOrNull()?.let { String(GlideLetters.keyOf(it.text)) == String(GlideLetters.keyOf(w)) } == true) ok++ } } }
                for ((i, it) in firsts.withIndex()) { if (i % 8 != u) continue; val (xs, ys) = R65HandLab.lay(it.xs, it.ys, base, h, Random(7919L * hi + i)); e.decode(xs, ys, xs.size, null, null, it.ts, sentenceStart = true) { r -> m++; if (hit(r.candidates.firstOrNull(), it)) ok2++ } }
                intArrayOf(n, ok, m, ok2) }) }.map { it.get() }
            println("R60 ${h.name} | his own way to begin: %.2f of %d   begins like others (real swipes): %.2f of %d".format(100.0 * rs.sumOf { it[1] } / rs.sumOf { it[0] }, rs.sumOf { it[0] }, 100.0 * rs.sumOf { it[3] } / rs.sumOf { it[2] }, rs.sumOf { it[2] }))
        }
        pool.shutdown()
    }

    /** What the start of a sentence costs with learned starts, and what a letter key costs with the words before it read again: one thread, milliseconds and nanoseconds. Compare two versions on one quiet machine. */
    @Test fun time() {
        on(); val its = lab.items().take(1200); val keys = R65HandLab.keysOf(base, hands[1]); val e = engine(keys)
        for (se in EvalCorpus.sentences) for ((i, w) in se.withIndex()) { e.learn(se.getOrNull(i - 1), w, 1f, se.getOrNull(i - 2)); if (i == 0) e.learnStart(w) }
        val d = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp)); d.personal = e.personalForTest(); val real = GlideTyping::class.java.getDeclaredField("main").let { it.isAccessible = true; it.get(e) as GlideLexicon }
        val laid = its.mapIndexed { i, it -> R65HandLab.lay(it.xs, it.ys, base, hands[1], Random(i.toLong())) }
        fun pass(start: Boolean): Double { val t = System.nanoTime(); for ((xs, ys) in laid) d.decode(xs, ys, xs.size, listOf(real), null, 40, null, sentenceStart = start); return (System.nanoTime() - t) / 1e6 / laid.size }
        repeat(2) { pass(true); pass(false) }; val a = (0 until 5).map { pass(true) }.sorted()[2]; val b = (0 until 5).map { pass(false) }.sorted()[2]
        val c = app.kestrel.core.input.editor.Rig("I told you before, that we would be there soon ").c; var x = 0; fun keysPass(): Double { val t = System.nanoTime(); for (i in 0 until 200_000) x += c.previousTwo().second!!.length; return (System.nanoTime() - t) / 200_000.0 }
        repeat(5) { keysPass() }; val k = (0 until 5).map { keysPass() }.sorted()[2]
        println("R60 time | glide at a sentence start %.3f ms, elsewhere %.3f ms; the two words before %.0f ns (%d)".format(a, b, k, x % 10))
    }

    /** F25, arm C: "Fix the word before" as the app does it (the real session on a fake editor, nothing learned): swipes that follow one another in a sentence, the word before judged once the next one stands. */
    @Test fun wordBefore() {
        on(); val chains = ArrayList<ArrayList<RealSwipeEval.Item>>(); var last: RealSwipeEval.Item? = null
        for (it in lab.items().groupBy { it.session }.values.flatMap { l -> l.sortedBy { it.time } }) { val b = last; if (b != null && b.session == it.session && it.prev != null && b.word.lowercase() == it.prev && (it.prev2 == null || it.prev2 == b.prev)) chains.last().add(it) else chains.add(arrayListOf(it)); last = it }
        chains.removeAll { it.size < 2 }
        for ((hi, h) in hands.withIndex()) {
            val keys = R65HandLab.keysOf(base, h); val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors()); val es = ThreadLocal.withInitial { engine(keys) }
            val rs = chains.mapIndexed { ci, ch -> pool.submit(Callable { val e = es.get(); val rig = app.kestrel.core.input.editor.Rig("", noLearn = true); val s = GlideSession(rig.c, { e }, { 1L }); s.reviseBefore = true
                val first = ArrayList<Boolean>(); val n = IntArray(3)
                fun right(w: String?, it: RealSwipeEval.Item) = w != null && String(GlideLetters.keyOf(w)) == it.key
                for ((i, it) in ch.withIndex()) { val (xs, ys) = R65HandLab.lay(it.xs, it.ys, base, h, Random(7919L * hi + 1000L * ci + i)); val (p2, p1) = s.context(); s.glideLifted(); var r: GlideResult? = null; e.decode(xs, ys, xs.size, p1, p2, it.ts) { r = it }
                    s.onDecoded(r!!, p1, p2); rig.sync(); val ws = rig.text.trim().split(' '); first.add(right(r!!.candidates.firstOrNull()?.text, it)); if (r!!.candidates.isEmpty()) break
                    if (i > 0 && ws.size >= 2) { val now = right(ws[ws.size - 2], ch[i - 1]); n[0]++; if (now && !first[i - 1]) n[1]++; if (!now && first[i - 1]) n[2]++ } }
                n }) }.map { it.get() }
            pool.shutdown(); val n = rs.sumOf { it[0] }; val up = rs.sumOf { it[1] }; val down = rs.sumOf { it[2] }
            println("R60 ${h.name} | word before fixed by the next: judged $n, mended $up, spoiled $down (%+.2f points)".format(100.0 * (up - down) / n))
        }
    }

    /** F25: where the right word gets lost: how often it is among the first 5, 12, 40, 80, 120, 200 and 400 of the search, and what a wider pool for the network is worth (arm A) or another gate (arm D). */
    @Test fun lost() {
        on(); val its = lab.items(); val lex = GlideEval.loadLexicon()
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        for ((hi, h) in R65HandLab.HANDS.withIndex()) {
            val keys = R65HandLab.keysOf(base, h); val left = keys.cx.min() - keys.keyW / 2f; val topY = keys.cy.min() - keys.keyH / 2f; val ww = keys.cx.max() + keys.keyW / 2f - left; val hh = keys.cy.max() + keys.keyH / 2f - topY
            val kk = FloatArray(52); for (k in 0 until 26) { kk[2 * k] = (keys.cx[k] - left) / ww; kk[2 * k + 1] = (keys.cy[k] - topY) / hh }
            val stacks = ThreadLocal.withInitial { FutoStack.load(enc, decW) }; val decs = ThreadLocal.withInitial { GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp)) }
            val rows = its.indices.map { i -> pool.submit(Callable { val it = its[i]; val (xs, ys) = R65HandLab.lay(it.xs, it.ys, base, h, Random(7919L * hi + i)); val n = xs.size
                val em = FutoNet.trajectoryOf(FloatArray(n) { (xs[it] - left) / ww }, FloatArray(n) { (ys[it] - topY) / hh }, it.ts, n)?.let { tr -> stacks.get().emissions(tr, kk, 26).copyOf() }
                val cs = decs.get().decode(xs, ys, n, listOf<GlideLexicon>(lex), it.prev, 400, it.prev2)
                val w = cs.map { c -> c.text.lowercase().filter { l -> l in 'a'..'z' }.map { l -> l - 'a' }.toIntArray() }
                R65HandLab.Row(FloatArray(cs.size) { cs[it].score }, FloatArray(cs.size) { cs[it].prior }, decs.get().lastLm, IntArray(cs.size) { w[it].size }, FloatArray(cs.size) { k -> if (em == null || w[k].isEmpty()) -300f else Ctc.logP(em, 26, w[k], 32) }, BooleanArray(cs.size) { k -> hit(cs[k], it) }, lex.logProb(it.lexId) > -8.5f, lex.logProb(it.lexId), FloatArray(cs.size) { k -> val id = lex.idOf(cs[k].text.lowercase()); if (id < 0) -25f else lex.logProb(id) })
            }) }.map { it.get() }
            println("R60 ${h.name} | n ${rows.size}, meant word among the first " + intArrayOf(5, 12, 40, 80, 120, 200, 400).joinToString("  ") { k -> "%d: %.2f".format(k, 100.0 * rows.count { r -> (0 until minOf(k, r.hit.size)).any { r.hit[it] } } / rows.size) })
            val cm = lex.context; val fids = IntArray(24); val flns = FloatArray(24)
            if (cm != null) println("R60 ${h.name} |   arm B at the very best: the word is not among the 200 but among the 24 likeliest next words: %.2f".format(100.0 * rows.indices.count { i -> val r = rows[i]; !(0 until minOf(200, r.hit.size)).any { r.hit[it] } && its[i].prev != null &&
                its[i].prev?.let { p -> val c1 = lex.idOf(p); val c2 = its[i].prev2?.let { lex.idOf(it) } ?: cm.start; val k = cm.topFollowers(if (c2 >= 0 && (c2 == cm.start || cm.known(c2))) c2 else -1, if (c1 >= 0 && cm.known(c1)) c1 else -1, 24, fids, flns); (0 until k).any { String(GlideLetters.keyOf(lex.text(fids[it]))) == its[i].key } } == true } / rows.size))
            if (System.getenv("R69_B") == "1") continue
            for (k in intArrayOf(40, 80, 120)) println("R60 ${h.name} |   pool %3d gate 3.5  %s".format(k, lab.evalPool(rows, k, 2f, 3.5f)))
            for (g in floatArrayOf(2.5f, 3f, 4f, 4.5f, 5f)) println("R60 ${h.name} |   pool  40 gate %.1f  %s".format(g, lab.evalPool(rows, 40, 2f, g)))
        }
        pool.shutdown()
    }
}
