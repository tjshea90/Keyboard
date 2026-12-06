package app.kestrel.core.input.glide

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * R46: the OFFICIAL FUTO Swipe stack (encoder [FutoNet] + decoder [FutoDecoder]) as the second opinion on the shipped decoder, on REAL swipes (the FUTO swipe corpus: dev slices and the TEST split).
 * The open network it replaced (Parth Parekh's, MIT) was measured in the same lab until it was removed from the app; its numbers are in research/R46-futo-official-model.md sections 3c-3e and in the cached rows' `old` column.
 * Skipped unless REAL_SWIPES=1 and R46=1. Same set-up as R30: the shipped decoder gives its top 40 words, the network gives log P(word | path) (the CTC forward sum), hybrid = shipped score + w * (log P / L^gamma + beta * L).
 * Slices (fetched on first use into core/build, never committed): dev (first 12 MB of dev.jsonl), dev2 (12 MB from byte 100 000 000: other donors), test (12 MB of test.jsonl). R46_N caps swipes per slice.
 * The path is handed over on the box round the 26 letter keys (what the IME does). The official network was trained on the corpus' train split and its checkpoint picked on dev: the TEST split is the fair one.
 */
class R46NetLab {
    private val keys = GlideEval.keysFor()
    private val lex = GlideEval.loadLexicon()
    private val ev = RealSwipeEval()
    private val cand = System.getenv("R46_CAND")?.toIntOrNull() ?: 40
    private val on get() = System.getenv("REAL_SWIPES") == "1" && System.getenv("R46") == "1"

    class Row(val score: FloatArray, val hit: BooleanArray, val len: IntArray, val old: FloatArray, val neu: FloatArray, val meant: String, val texts: List<String>, val prev: String?, val nat: FloatArray = FloatArray(0),
              /** the official network's log-emissions (32 x 27, letter-box frame), kept for the word-search lab */ val emN: FloatArray = FloatArray(0), /** the key sequence of the word meant */ val key: String = "",
              /** the official network's input path (2 x 64, letter-box frame) */ val xy: FloatArray = FloatArray(0)) {
        /** log P of each candidate under the official ENCODER + DECODER (filled by the decoder lab; not cached) */ var dec: FloatArray = FloatArray(0)
        /** log P of each candidate under the official ENCODER as the REAL runtime computes it (decoder lab; not cached) */ var rt: FloatArray = FloatArray(0)
        /** log P of each candidate under OUR Kotlin encoder + decoder (the code that ships; decoder lab; not cached) */ var kdec: FloatArray = FloatArray(0)
    }

    private class Ctx(val neu: FutoNet, val dec: GlideDecoder, val kk: FloatArray)

    /** FUTO's own key centres for a..z on the unit square (the model card's table): the frame the official network was trained in. */
    private val OFFICIAL = floatArrayOf(0.10f, 0.500f, 0.60f, 0.833f, 0.40f, 0.833f, 0.30f, 0.500f, 0.25f, 0.167f, 0.40f, 0.500f, 0.50f, 0.500f, 0.60f, 0.500f, 0.75f, 0.167f, 0.70f, 0.500f, 0.80f, 0.500f, 0.90f, 0.500f, 0.80f, 0.833f,
        0.70f, 0.833f, 0.85f, 0.167f, 0.95f, 0.167f, 0.05f, 0.167f, 0.35f, 0.167f, 0.20f, 0.500f, 0.45f, 0.167f, 0.65f, 0.167f, 0.50f, 0.833f, 0.15f, 0.167f, 0.30f, 0.833f, 0.55f, 0.167f, 0.20f, 0.833f)

    private fun letters(t: String) = IntArray(t.count { it in 'a'..'z' }).also { var i = 0; for (c in t) if (c in 'a'..'z') it[i++] = c - 'a' }

    private fun file(name: String, url: String, mb: Long, offsetMb: Long): List<RealSwipe.Swipe> {
        val f = File("build/r46-$name.jsonl")
        if (!f.exists()) println("R46 fetched " + RealSwipe.fetch(url, mb * 1_000_000, f, offsetMb * 1_000_000) + " bytes for slice $name")
        return RealSwipe.read(f, System.getenv("R46_N")?.toIntOrNull() ?: Int.MAX_VALUE)
    }

    private fun weightsNew() = File("../ime/src/main/assets/glide/futo_encoder.bin").readBytes()

    private fun saveRows(f: File, rs: List<Row>) {
        java.io.DataOutputStream(java.io.BufferedOutputStream(java.io.FileOutputStream(f))).use { o ->
            o.writeInt(0x52343602); o.writeInt(rs.size)
            fun fl(a: FloatArray) { o.writeInt(a.size); for (x in a) o.writeFloat(x) }
            for (r in rs) {
                fl(r.score); o.writeInt(r.hit.size); for (b in r.hit) o.writeBoolean(b); o.writeInt(r.len.size); for (x in r.len) o.writeInt(x)
                fl(r.old); fl(r.neu); fl(r.nat); fl(r.emN); fl(r.xy); o.writeUTF(r.meant); o.writeUTF(r.key); o.writeBoolean(r.prev != null); if (r.prev != null) o.writeUTF(r.prev)
                o.writeInt(r.texts.size); for (t in r.texts) o.writeUTF(t)
            }
        }
    }

    private fun loadRows(f: File): List<Row> = java.io.DataInputStream(java.io.BufferedInputStream(java.io.FileInputStream(f))).use { i ->
        check(i.readInt() == 0x52343602); val n = i.readInt()
        fun fl() = FloatArray(i.readInt()) { i.readFloat() }
        List(n) {
            val sc = fl(); val hit = BooleanArray(i.readInt()) { i.readBoolean() }; val len = IntArray(i.readInt()) { i.readInt() }
            val o = fl(); val nw = fl(); val nat = fl(); val em = fl(); val xy = fl(); val meant = i.readUTF(); val key = i.readUTF(); val prev = if (i.readBoolean()) i.readUTF() else null
            Row(sc, hit, len, o, nw, meant, List(i.readInt()) { i.readUTF() }, prev, nat, em, key, xy)
        }
    }

    private fun rows(sw: List<RealSwipe.Swipe>, label: String): List<Row?> {
        val cache = File("build/r46-rows-$label-c$cand-n${System.getenv("R46_N") ?: "all"}.bin")
        if (cache.exists() && System.getenv("R46_FRESH") != "1") return loadRows(cache).also { println("R46 [$label] ${it.size} rows read back from ${cache.name}") }
        val out = rowsFresh(sw, label)
        saveRows(cache, out.filterNotNull())
        val aL = keys.cx.min() - keys.keyW / 2; val aR = keys.cx.max() + keys.keyW / 2; val aT = keys.cy.min() - keys.keyH / 2; val aB = keys.cy.max() + keys.keyH / 2
        File("build/r46-keys.txt").writeText((0 until 26).joinToString(" ") { "%.7f %.7f".format((keys.cx[it] - aL) / (aR - aL), (keys.cy[it] - aT) / (aB - aT)) })
        return out
    }

    private fun rowsFresh(sw: List<RealSwipe.Swipe>, label: String): List<Row?> {
        val fit = ev.calibrate(sw); val its = ev.items(sw, fit)
        val wn = weightsNew()
        val threads = (System.getenv("REAL_THREADS")?.toIntOrNull() ?: Runtime.getRuntime().availableProcessors()).coerceAtLeast(1)
        val pool = Executors.newFixedThreadPool(threads)
        val aL = keys.cx.min() - keys.keyW / 2; val aR = keys.cx.max() + keys.keyW / 2; val aT = keys.cy.min() - keys.keyH / 2; val aB = keys.cy.max() + keys.keyH / 2
        val kk = FloatArray(52); for (k in 0 until 26) { kk[2 * k] = (keys.cx[k] - aL) / (aR - aL); kk[2 * k + 1] = (keys.cy[k] - aT) / (aB - aT) }
        val local = ThreadLocal.withInitial { Ctx(FutoNet.load(wn), GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp)), kk) }
        val t0 = System.nanoTime()
        val jobs = its.map { item -> pool.submit(Callable<Row?> {
            val c = local.get()
            val cs = c.dec.decode(item.xs, item.ys, item.xs.size, listOf(lex), item.prev, cand, item.prev2)
            if (cs.isEmpty() || item.ts.size < 2) return@Callable null
            val n = item.xs.size
            val xs = FloatArray(n) { i -> (item.xs[i] - aL) / (aR - aL) }; val ys = FloatArray(n) { i -> (item.ys[i] - aT) / (aB - aT) }
            val lo = FloatArray(cs.size) { -1e9f }; val ln = FloatArray(cs.size) { -1e9f }
            var emKeep = FloatArray(0); var xyKeep = FloatArray(0)
            FutoNet.trajectoryOf(xs, ys, item.ts, n)?.let { tr -> val em = c.neu.emissions(tr, c.kk, 26); emKeep = em.copyOf(); xyKeep = tr.copyOf(); for ((i, x) in cs.withIndex()) { val w = letters(x.text); if (w.isNotEmpty()) ln[i] = Ctc.logP(em, 26, w, 32) } }
            val lnat = FloatArray(cs.size) { -1e9f }
            if (item.rawXs.size == n) FutoNet.trajectoryOf(item.rawXs, item.rawYs, item.ts, n)?.let { tr -> val em = c.neu.emissions(tr, OFFICIAL, 26); for ((i, x) in cs.withIndex()) { val w = letters(x.text); if (w.isNotEmpty()) lnat[i] = Ctc.logP(em, 26, w, 32) } }
            Row(FloatArray(cs.size) { cs[it].score }, BooleanArray(cs.size) { String(GlideLetters.keyOf(cs[it].text)) == item.key }, IntArray(cs.size) { cs[it].text.length }, lo, ln, item.word, cs.map { it.text }, item.prev, lnat, emKeep, item.key, xyKeep)
        }) }
        val out = jobs.map { it.get() }
        pool.shutdown()
        println("R46 [$label] ${out.count { it != null }} of ${its.size} swipes (${sw.size} read) through decoder + both networks in %.0f s (%d threads)".format((System.nanoTime() - t0) / 1e9, threads))
        return out
    }

    private fun slices(): LinkedHashMap<String, List<Row>> {
        val sets = LinkedHashMap<String, List<Row>>()
        sets["dev"] = rows(file("dev", RealSwipe.DEV_URL, 12, 0), "dev").filterNotNull()
        sets["dev2"] = rows(file("dev2", RealSwipe.DEV_URL, 12, 100), "dev2").filterNotNull()
        sets["test"] = rows(file("test", RealSwipe.DEV_URL.replace("dev.jsonl", "test.jsonl"), 12, 0), "test").filterNotNull()
        return sets
    }

    class Acc(val first: DoubleArray, val third: DoubleArray, val all1: Double, val all3: Double) {
        fun line() = first.indices.joinToString("  ") { "%.2f/%.2f".format(first[it], third[it]) } + "  | all %.2f/%.2f".format(all1, all3)
    }

    /** first choice / top 3 per slice and pooled for a scoring function f(row, candidate) (higher is better). */
    private fun evaluate(sets: Map<String, List<Row>>, f: (Row, Int) -> Float): Acc {
        val a1 = DoubleArray(sets.size); val a3 = DoubleArray(sets.size); var t1 = 0; var t3 = 0; var n = 0; var si = 0
        for ((_, rs) in sets) {
            var c1 = 0; var c3 = 0
            for (r in rs) {
                val m = r.score.size; var hs = -Float.MAX_VALUE; var any = false
                val sc = FloatArray(m) { f(r, it) }
                for (i in 0 until m) if (r.hit[i]) { any = true; if (sc[i] > hs) hs = sc[i] }
                if (any) { var above = 0; for (i in 0 until m) if (sc[i] > hs) above++; if (above == 0) c1++; if (above < 3) c3++ }
            }
            a1[si] = 100.0 * c1 / rs.size; a3[si] = 100.0 * c3 / rs.size; si++; t1 += c1; t3 += c3; n += rs.size
        }
        return Acc(a1, a3, 100.0 * t1 / n, 100.0 * t3 / n)
    }

    /**
     * FUTO's own word score (equation 3 of their paper): s = -CTC / L^gamma + lambda ln f + beta L, with CTC = -log P (the frequency term moves a score by ~0.1 and is left out). The network was trained with a ranking loss
     * through THIS score, so raw log P (what the first lab used) is not what it was made for. Grid of gamma and beta, the network alone and in the hybrid shipped + w * s, for both networks, on all three slices.
     */
    @Test fun formula() {
        assumeTrue("set REAL_SWIPES=1 R46=1", on)
        val sets = slices()
        println("R46 FORMULA slices: " + sets.entries.joinToString(", ") { "${it.key} n=${it.value.size}" } + "   (cells: first choice / top 3 per slice, then pooled)")
        val gammas = floatArrayOf(0f, 0.1f, 0.2f, 0.3f, 0.4056f, 0.5f, 0.7f); val betas = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 0.9866f, 1.25f, 1.5f, 2f, 3f); val ws = floatArrayOf(0.25f, 0.35f, 0.5f, 0.7f, 1f, 1.4f)
        fun pw(g: Float) = FloatArray(64) { if (it == 0) 1f else Math.pow(it.toDouble(), g.toDouble()).toFloat() }
        for (net in listOf(1, 2)) {
            val name = if (net == 1) "OPEN    " else "OFFICIAL"
            fun lp(r: Row, i: Int) = if (net == 1) r.old[i] else r.neu[i]
            val alone = ArrayList<Pair<String, Acc>>(); val hyb = ArrayList<Pair<String, Acc>>()
            for (g in gammas) { val p = pw(g); for (b in betas) {
                alone.add("gamma %.4f beta %.4f".format(g, b) to evaluate(sets) { r, i -> lp(r, i) / p[r.len[i].coerceAtMost(63)] + b * r.len[i] })
                for (w in ws) hyb.add("gamma %.4f beta %.4f w %.2f".format(g, b, w) to evaluate(sets) { r, i -> r.score[i] + w * (lp(r, i) / p[r.len[i].coerceAtMost(63)] + b * r.len[i]) })
            } }
            println("R46 FORMULA $name ALONE, best 8 of ${alone.size} (pooled first choice):")
            for ((k, a) in alone.sortedByDescending { it.second.all1 }.take(8)) println("   $k: ${a.line()}")
            println("R46 FORMULA $name ALONE, raw log P (gamma 0 beta 0): ${alone.first { it.first.startsWith("gamma 0.0000 beta 0.0000") }.second.line()}")
            println("R46 FORMULA $name ALONE, FUTO's published gamma 0.4056 beta 0.9866: ${alone.first { it.first == "gamma 0.4056 beta 0.9866" }.second.line()}")
            println("R46 FORMULA $name HYBRID, best 12 of ${hyb.size} (pooled first choice):")
            for ((k, a) in hyb.sortedByDescending { it.second.all1 }.take(12)) println("   $k: ${a.line()}")
            println("R46 FORMULA $name HYBRID, best with gamma 0 (the length bonus alone): " + hyb.filter { it.first.startsWith("gamma 0.0000") }.maxByOrNull { it.second.all1 }!!.let { "${it.first}: ${it.second.line()}" })
            println("R46 FORMULA $name HYBRID, shipped (b 0, w 0): ${evaluate(sets) { r, i -> r.score[i] }.line()}")
        }
    }

    private fun gridReport(sets: Map<String, List<Row>>, name: String, published: Pair<Float, Float>, lp: (Row, Int) -> Float) {
        val gammas = floatArrayOf(0f, 0.1f, 0.2f, 0.3f, 0.4056f, 0.5f, 0.5949f, 0.7f); val betas = floatArrayOf(0f, 0.25f, 0.5f, 0.7271f, 0.9866f, 1.25f, 1.5f, 2f, 3f); val ws = floatArrayOf(0.25f, 0.35f, 0.5f, 0.7f, 1f, 1.4f, 2f, 2.8f, 4f, 6f)
        fun pw(g: Float) = FloatArray(64) { if (it == 0) 1f else Math.pow(it.toDouble(), g.toDouble()).toFloat() }
        val alone = ArrayList<Pair<String, Acc>>(); val hyb = ArrayList<Pair<String, Acc>>()
        for (g in gammas) { val p = pw(g); for (b in betas) {
            alone.add("gamma %.4f beta %.4f".format(g, b) to evaluate(sets) { r, i -> lp(r, i) / p[r.len[i].coerceAtMost(63)] + b * r.len[i] })
            for (w in ws) hyb.add("gamma %.4f beta %.4f w %.2f".format(g, b, w) to evaluate(sets) { r, i -> r.score[i] + w * (lp(r, i) / p[r.len[i].coerceAtMost(63)] + b * r.len[i]) })
        } }
        println("R46 DEC $name ALONE best 5 of ${alone.size}:"); for ((k, a) in alone.sortedByDescending { it.second.all1 }.take(5)) println("   $k: ${a.line()}")
        println("R46 DEC $name ALONE raw log P: ${alone.first { it.first.startsWith("gamma 0.0000 beta 0.0000") }.second.line()}")
        val pk = "gamma %.4f beta %.4f".format(published.first, published.second)
        println("R46 DEC $name ALONE with its published gamma/beta ($pk): ${alone.firstOrNull { it.first == pk }?.second?.line() ?: "(not on the grid)"}")
        println("R46 DEC $name HYBRID best 8 of ${hyb.size}:"); for ((k, a) in hyb.sortedByDescending { it.second.all1 }.take(8)) println("   $k: ${a.line()}")
    }

    /** What the official DECODER adds: needs the emissions written by tools/futo/decoder_lab.py (core/build/r46-emd-<slice>.bin). */
    @Test fun decoderLab() {
        assumeTrue("set REAL_SWIPES=1 R46=1", on)
        val sets = slices()
        var worst = 0f
        for ((label, rs) in sets) {
            val f = File("build/r46-emd-$label.bin")
            if (!f.exists()) { println("R46 DEC missing ${f.name}: run tools/futo/decoder_lab.py first"); return }
            val bb = java.nio.ByteBuffer.wrap(f.readBytes()).order(java.nio.ByteOrder.BIG_ENDIAN).asFloatBuffer()
            val enc = java.nio.ByteBuffer.wrap(File("build/r46-emd-$label.bin.enc").readBytes()).order(java.nio.ByteOrder.BIG_ENDIAN).asFloatBuffer()
            check(bb.remaining() == rs.size * 32 * 27) { "emissions file does not match the rows of $label" }
            val em = FloatArray(864); val ee = FloatArray(864)
            for ((ri, r) in rs.withIndex()) {
                bb.position(ri * 864); bb.get(em); enc.position(ri * 864); enc.get(ee)
                r.dec = FloatArray(r.texts.size) { val w = letters(r.texts[it]); if (w.isEmpty()) -1e9f else Ctc.logP(em, 26, w, 32) }
                r.rt = FloatArray(r.texts.size) { val w = letters(r.texts[it]); if (w.isEmpty()) -1e9f else Ctc.logP(ee, 26, w, 32) }
                // the runtime's encoder against our Kotlin encoder on the log P of the candidates (the same swipes, thousands of them)
                for (i in r.texts.indices) { val w = letters(r.texts[i]); if (w.isNotEmpty() && r.neu[i] > -1e8f) worst = maxOf(worst, Math.abs(Ctc.logP(ee, 26, w, 32) - r.neu[i])) }
            }
        }
        // the Kotlin chain that ships (encoder then decoder), computed here from the swipe paths kept in the rows
        run {
            val aL = keys.cx.min() - keys.keyW / 2; val aR = keys.cx.max() + keys.keyW / 2; val aT = keys.cy.min() - keys.keyH / 2; val aB = keys.cy.max() + keys.keyH / 2
            val kk = FloatArray(52); for (k in 0 until 26) { kk[2 * k] = (keys.cx[k] - aL) / (aR - aL); kk[2 * k + 1] = (keys.cy[k] - aT) / (aB - aT) }
            val threads = Runtime.getRuntime().availableProcessors().coerceAtLeast(1); val pool = Executors.newFixedThreadPool(threads)
            val local = ThreadLocal.withInitial { Pair(FutoNet.load(weightsNew()), FutoDecoder.load(File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes())) }
            val t0 = System.nanoTime()
            val jobs = sets.values.flatten().map { r -> pool.submit { if (r.xy.size == 128) { val (e, d) = local.get(); val em = e.emissions(r.xy, kk, 26); val ref = d.refine(em, e.coeff, e.gate)
                r.kdec = FloatArray(r.texts.size) { val w = letters(r.texts[it]); if (w.isEmpty()) -1e9f else Ctc.logP(ref, 26, w, 32) } } } }
            jobs.forEach { it.get() }; pool.shutdown()
            println("R46 DEC Kotlin encoder + decoder over ${jobs.size} swipes in %.0f s (%d threads)".format((System.nanoTime() - t0) / 1e9, threads))
        }
        println("R46 DEC the runtime's encoder against our Kotlin encoder, largest difference in any candidate's log P over all swipes: %.3f".format(worst))
        gridReport(sets, "official ENCODER only (our Kotlin)", 0.4056f to 0.9866f) { r, i -> r.neu[i] }
        gridReport(sets, "official ENCODER only (the REAL runtime)", 0.4056f to 0.9866f) { r, i -> r.rt[i] }
        gridReport(sets, "official ENCODER + DECODER", 0.5949f to 0.7271f) { r, i -> r.dec[i] }
        gridReport(sets, "official ENCODER + DECODER (our Kotlin, what ships)", 0.5949f to 0.7271f) { r, i -> r.kdec[i] }
        gridReport(sets, "OPEN network", 0.2f to 1.5f) { r, i -> r.old[i] }
        // paired: best decoder setting against the best open setting
        val po = FloatArray(64) { if (it == 0) 1f else Math.pow(it.toDouble(), 0.2).toFloat() }
        val pd = FloatArray(64) { if (it == 0) 1f else Math.pow(it.toDouble(), 0.4056).toFloat() }
        var onlyOpen = 0; var onlyDec = 0; var both = 0; var neither = 0
        for ((_, rs) in sets) for (r in rs) {
            fun first(f: (Int) -> Float): Boolean { var best = 0; var bs = f(0); for (i in 1 until r.score.size) { val v = f(i); if (v > bs) { bs = v; best = i } }; return r.hit[best] }
            val a = first { r.score[it] + 1.0f * (r.old[it] / po[r.len[it].coerceAtMost(63)] + 1.5f * r.len[it]) }
            val c = first { r.score[it] + 2.0f * (r.dec[it] / pd[r.len[it].coerceAtMost(63)] + 1.25f * r.len[it]) }
            if (a && c) both++ else if (a) onlyOpen++ else if (c) onlyDec++ else neither++
        }
        println("R46 DEC McNEMAR open vs encoder+decoder: both right $both, only open $onlyOpen, only official $onlyDec, neither $neither;  z = %.2f".format((onlyDec - onlyOpen) / Math.sqrt((onlyOpen + onlyDec).toDouble())))
    }

    /** The chosen setting (gamma, beta, w) against how often the network is asked: only where the shipped first choice is not ahead of the second by at least the gate. Needs the decoderLab's Kotlin chain (run it first in the same test run). */
    @Test fun gateLab() {
        assumeTrue("set REAL_SWIPES=1 R46=1", on)
        val sets = slices()
        val aL = keys.cx.min() - keys.keyW / 2; val aR = keys.cx.max() + keys.keyW / 2; val aT = keys.cy.min() - keys.keyH / 2; val aB = keys.cy.max() + keys.keyH / 2
        val kk = FloatArray(52); for (k in 0 until 26) { kk[2 * k] = (keys.cx[k] - aL) / (aR - aL); kk[2 * k + 1] = (keys.cy[k] - aT) / (aB - aT) }
        val enc = FutoNet.load(weightsNew()); val dec = FutoDecoder.load(File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes())
        for (rs in sets.values) for (r in rs) if (r.xy.size == 128) { val em = enc.emissions(r.xy, kk, 26); val ref = dec.refine(em, enc.coeff, enc.gate)
            r.kdec = FloatArray(r.texts.size) { val w = letters(r.texts[it]); if (w.isEmpty()) -1e9f else Ctc.logP(ref, 26, w, 32) } }
        for ((g, b, w) in listOf(Triple(0.5f, 1.0f, 2.0f), Triple(0.5f, 1.0f, 1.4f), Triple(0.4056f, 1.25f, 2.0f), Triple(0.7f, 0.7271f, 2.8f))) {
            val p = FloatArray(64) { if (it == 0) 1f else Math.pow(it.toDouble(), g.toDouble()).toFloat() }
            println("R46 GATE gamma $g beta $b w $w:")
            for (gate in listOf(0.5f, 1f, 1.5f, 2f, 3f, 3.5f, 5f, 7f, 1e9f)) {
                var asked = 0; var n = 0
                val acc = evaluate(sets) { r, i ->
                    val ask = r.score.size >= 2 && run { var a = -1e30f; var c = -1e30f; for (x in r.score) { if (x > a) { c = a; a = x } else if (x > c) c = x }; a - c < gate }
                    if (i == 0) { n++; if (ask) asked++ }
                    if (ask) r.score[i] + w * (r.kdec[i] / p[r.len[i].coerceAtMost(63)] + b * r.len[i]) else r.score[i]
                }
                println("   gate %7.1f: asked on %.1f%% of glides: ${acc.line()}".format(gate, 100.0 * asked / n))
            }
        }
    }

    /** Where does the time go on one glide (this x86 JVM, one thread, warm): encoder, decoder, and the CTC of 40 candidates. */
    @Test fun costLab() {
        assumeTrue("set REAL_SWIPES=1 R46=1", on)
        val rs = slices()["dev"]!!.filter { it.xy.size == 128 }.take(150)
        val aL = keys.cx.min() - keys.keyW / 2; val aR = keys.cx.max() + keys.keyW / 2; val aT = keys.cy.min() - keys.keyH / 2; val aB = keys.cy.max() + keys.keyH / 2
        val kk = FloatArray(52); for (k in 0 until 26) { kk[2 * k] = (keys.cx[k] - aL) / (aR - aL); kk[2 * k + 1] = (keys.cy[k] - aT) / (aB - aT) }
        val enc = FutoNet.load(weightsNew()); val dec = FutoDecoder.load(File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes())
        for (round in 0 until 3) {
            var te = 0L; var td = 0L; var tc = 0L; var words = 0
            for (r in rs) {
                var t = System.nanoTime(); val em = enc.emissions(r.xy, kk, 26); te += System.nanoTime() - t
                t = System.nanoTime(); val ref = dec.refine(em, enc.coeff, enc.gate); td += System.nanoTime() - t
                t = System.nanoTime(); for (x in r.texts) { val w = letters(x); if (w.isNotEmpty()) { Ctc.logP(ref, 26, w, 32); words++ } }; tc += System.nanoTime() - t
            }
            println("R46 COST round $round: encoder %.2f ms, decoder %.2f ms, CTC of %.0f words %.2f ms per glide (this JVM, one thread)".format(te / 1e6 / rs.size, td / 1e6 / rs.size, words.toDouble() / rs.size, tc / 1e6 / rs.size))
        }
    }

}
