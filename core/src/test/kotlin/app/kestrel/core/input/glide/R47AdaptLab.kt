package app.kestrel.core.input.glide

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * R47: can the keyboard get better at ONE person's hand while that person types? Real swipes of the FUTO corpus (core/build/r46-{dev,dev2,test}.jsonl, fetched by R46NetLab, never committed), grouped by donor session
 * and replayed in the order they were made, the way a keyboard would meet them: for every swipe the keyboard decodes with what it has learned so far, answers, and THEN learns from the word that was meant
 * (the person fixed it or kept it: label noise is left out on purpose, this is the ceiling of what learning can give).
 *
 * The question this lab answers first: the geometric decoder learns where the thumb lands (a single shift plus a touch plane, [GlideDecoder.learnFrom]); did the trained shape network get that too? It did NOT
 * (alpha22 hands it the raw path). Arms, first choice right in percent over the swipes after the first [WARM] of a session:
 *   S0  plain decoder, nothing learned                         L0  decoder that has learned the thumb (the geometric part of what ships)
 *   S1  plain decoder + FUTO stack on the raw path             L1  learned decoder + FUTO stack on the RAW path  (what alpha22 does)
 *   L2  learned decoder + FUTO stack on the path CORRECTED by the learned thumb ([GlideDecoder.corrected], the change under test)
 * Hands: "natural" is the corpus as it is (the global calibration of RealSwipeEval leaves each donor's own offset in); the others add a fixed offset to every swipe so that the effect of a thumb that lands
 * away from the keys, like the owner's tablet thumb (Diagnostics: x -30 dp, y -9 dp, plane up to 17 dp), can be seen.
 * Skipped unless REAL_SWIPES=1 and R47=1.   R47_N caps the swipes read per slice; R47_MIN is the shortest session used (default 50 swipes).
 */
class R47AdaptLab {
    private val keys = GlideEval.keysFor()
    private val lex = GlideEval.loadLexicon()
    private val ev = RealSwipeEval()
    private val on get() = System.getenv("REAL_SWIPES") == "1" && System.getenv("R47") == "1"
    private val encBytes by lazy { File("../ime/src/main/assets/glide/futo_encoder.bin").readBytes() }
    private val decBytes by lazy { File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes() }

    /** A hand: every path moved by ([dx], [dy]) key pitches, plus a slope of ([sx], [sy]) pitches from the left to the right edge / the top to the bottom edge of the keys. */
    class Hand(val name: String, val dx: Float, val dy: Float, val sx: Float, val sy: Float)

    private class Session(val id: String, val items: List<RealSwipeEval.Item>)

    private class Result(val id: String, val n: Int, val hits: Array<BooleanArray>, val bx: Float, val by: Float, val plane: Float, val asked: Int)

    private val arms = arrayOf("S0 plain decoder alone", "L0 learned decoder alone", "S1 plain decoder + FUTO (raw path)", "L1 learned decoder + FUTO (raw path)  = alpha22", "L2 learned decoder + FUTO (corrected path)")

    private fun sessions(minN: Int): List<Session> {
        val out = ArrayList<Session>()
        val cap = System.getenv("R47_N")?.toIntOrNull() ?: Int.MAX_VALUE
        for (slice in listOf("dev", "dev2", "test")) {
            val f = File("build/r46-$slice.jsonl")
            check(f.exists()) { "run R46NetLab once so that ${f.path} is fetched" }
            val sw = RealSwipe.read(f, cap)
            val its = ev.items(sw, ev.calibrate(sw))
            for ((id, l) in its.groupBy { it.session }) {
                val ordered = l.sortedBy { it.time }
                if (ordered.size >= minN) out.add(Session("$slice/${id.takeLast(6)}", ordered))
            }
        }
        return out
    }

    private fun shifted(it: RealSwipeEval.Item, h: Hand): Pair<FloatArray, FloatArray> {
        if (h.dx == 0f && h.dy == 0f && h.sx == 0f && h.sy == 0f) return it.xs to it.ys
        val x0 = keys.cx.min(); val x1 = keys.cx.max(); val y0 = keys.cy.min(); val y1 = keys.cy.max()
        val xs = FloatArray(it.xs.size) { i -> val u = (it.xs[i] - x0) / (x1 - x0) - 0.5f; val v = (it.ys[i] - y0) / (y1 - y0) - 0.5f; it.xs[i] + (h.dx + h.sx * u) * keys.pitch }
        val ys = FloatArray(it.xs.size) { i -> val u = (it.xs[i] - x0) / (x1 - x0) - 0.5f; val v = (it.ys[i] - y0) / (y1 - y0) - 0.5f; it.ys[i] + (h.dy + h.sy * v) * keys.pitch }
        return xs to ys
    }

    private fun run(s: Session, h: Hand, warm: Int, rs: ShapeRescorer): Result {
        val prm = GlideParams.forPitchDp(keys.pitchDp)
        val d0 = GlideDecoder(keys, prm); val d1 = GlideDecoder(keys, prm)
        val hits = Array(arms.size) { ArrayList<Boolean>() }
        var asked = 0
        for ((idx, it) in s.items.withIndex()) {
            val (xs, ys) = shifted(it, h); val n = xs.size
            val c0 = d0.decode(xs, ys, n, listOf(lex), it.prev, 44, it.prev2)
            val c1 = d1.decode(xs, ys, n, listOf(lex), it.prev, 44, it.prev2)
            if (c0.isNotEmpty() && c1.isNotEmpty() && it.ts.size >= n && idx >= warm) {
                fun hit(c: GlideCandidate) = String(GlideLetters.keyOf(c.text)) == it.key
                val o1 = rs.rescore(xs, ys, it.ts, n, c0)
                val o2 = rs.rescore(xs, ys, it.ts, n, c1)
                val cx = FloatArray(n); val cy = FloatArray(n); d1.corrected(xs, ys, n, cx, cy)
                val o3 = rs.rescore(cx, cy, it.ts, n, c1)
                if (o2.ran) asked++
                hits[0].add(hit(c0[0])); hits[1].add(hit(c1[0])); hits[2].add(hit(o1.candidates[0])); hits[3].add(hit(o2.candidates[0])); hits[4].add(hit(o3.candidates[0]))
            }
            d1.learnFrom(lex, it.lexId)                                    // what the person meant is now known: the decoder that learns, learns
        }
        var m = 0f; val o = FloatArray(2)
        for (u in floatArrayOf(0f, 1f)) for (v in floatArrayOf(0f, 1f)) { d1.field.at(u, v, o); m = Math.max(m, Math.hypot(o[0].toDouble(), o[1].toDouble()).toFloat()) }
        return Result(s.id, hits[0].size, Array(arms.size) { a -> hits[a].toBooleanArray() }, d1.biasX, d1.biasY, m, asked)
    }

    private fun study(hands: List<Hand>) {
        val minN = System.getenv("R47_MIN")?.toIntOrNull() ?: 50
        val warm = System.getenv("R47_WARM")?.toIntOrNull() ?: 25
        val ss = sessions(minN)
        println("R47 sessions with at least $minN usable swipes: ${ss.size}, swipes ${ss.sumOf { it.items.size }}; scored after the first $warm of each")
        val threads = (System.getenv("REAL_THREADS")?.toIntOrNull() ?: Runtime.getRuntime().availableProcessors()).coerceAtLeast(1)
        val pool = Executors.newFixedThreadPool(threads)
        val local = ThreadLocal.withInitial { ShapeRescorer(FutoStack.load(encBytes, decBytes), keys) }
        for (h in hands) {
            val t0 = System.nanoTime()
            val res = ss.map { s -> pool.submit(Callable { run(s, h, warm, local.get()) }) }.map { it.get() }
            val n = res.sumOf { it.n }
            println("R47 hand '${h.name}' (shift ${h.dx}, ${h.dy} pitch, slope ${h.sx}, ${h.sy}): $n swipes scored in %.0f s".format((System.nanoTime() - t0) / 1e9))
            for (a in arms.indices) println("   %-52s %6.2f %%".format(arms[a], 100.0 * res.sumOf { r -> r.hits[a].count { it } } / n))
            var b = 0; var c = 0; var b0 = 0; var c0 = 0
            for (r in res) for (i in 0 until r.n) { val x = r.hits[4][i]; val y = r.hits[3][i]; if (x && !y) b++ else if (!x && y) c++; val p = r.hits[3][i]; val q = r.hits[1][i]; if (p && !q) b0++ else if (!p && q) c0++ }
            println("   L2 against L1: %d swipes only L2 gets right, %d only L1 (z = %.2f)   |   L1 against L0 (does the network help a learned decoder?): +%d -%d".format(b, c, if (b + c > 0) (b - c) / Math.sqrt((b + c).toDouble()) else 0.0, b0, c0))
            println("   mean |learned shift| at the end of a session: x %.3f  y %.3f pitch, plane up to %.3f pitch; the network was asked on %.0f %% of the swipes".format(res.map { Math.abs(it.bx) }.average(), res.map { Math.abs(it.by) }.average(), res.map { it.plane }.average(), 100.0 * res.sumOf { it.asked } / n))
            for (r in res.sortedByDescending { it.n }.take(8)) println("      %-14s n=%3d  L0 %5.1f  L1 %5.1f  L2 %5.1f   learned shift x %+.2f y %+.2f pitch".format(r.id, r.n, 100.0 * r.hits[1].count { it } / r.n, 100.0 * r.hits[3].count { it } / r.n, 100.0 * r.hits[4].count { it } / r.n, r.bx, r.by))
        }
        pool.shutdown()
    }

    /** The corpus as it is, and a hand that lands a third of a key to the left and a little above, like the owner's tablet thumb, and one that lands to the right and below. */
    @Test fun thumb() {
        assumeTrue("set REAL_SWIPES=1 R47=1", on)
        study(listOf(Hand("natural", 0f, 0f, 0f, 0f), Hand("tablet thumb", -0.40f, -0.12f, 0.20f, 0.10f), Hand("other thumb", 0.30f, 0.15f, -0.15f, 0.10f)))
    }
}
