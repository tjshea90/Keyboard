package app.kestrel.core.input.glide

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Random
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * R65 (owner 2026-12-24: "significantly less accurate at predicting glide typed words than Gboard"). The labs so far scored the real FUTO swipes on PHONE-shaped keys with the donors' own scatter (0.3 to 0.4 key widths);
 * the owner's tablet has another shape (research/R38: keys 37.5 dp apart but rows only about 39.5 dp apart when the keyboard is squeezed) and his thumb lands with more scatter (0.55 key widths across, 0.25 up and down).
 * This lab lays the same real swipes on HIS keys and adds the missing scatter, then asks which of the shipped numbers (the network's weight, its gate, its bonus per letter, the language weight, the decoder's prices)
 * still hold there. Nothing is learned here (that is [R65PersonLab]); every number is printed for the corpus as it is too, so nothing is tuned for one hand at the cost of the others.
 * REAL_SWIPES=1 R60=1 (runs on GitHub through the learning-lab job; the swipes are fetched there and never committed).
 */
class R65HandLab {
    private val base = GlideEval.keysFor()
    private val lex = GlideEval.loadLexicon()
    private val enc by lazy { File("../ime/src/main/assets/glide/futo_encoder.bin").readBytes() }
    private val decW by lazy { File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes() }

    /** The real swipes on a keyboard whose keys are [pitchDp] apart and whose rows are [rowDp] apart, with [sx] / [sy] key widths of extra scatter (start, end and middle of each glide drawn apart). */
    class Hand(val name: String, val pitchDp: Float, val rowDp: Float, val sx: Float, val sy: Float)

    companion object {
        fun rowStep(k: GlideKeys) = k.cy['a' - 'a'] - k.cy['q' - 'a']

        fun keysOf(b: GlideKeys, h: Hand): GlideKeys {
            if (h.pitchDp <= 0f) return b
            val ax = h.pitchDp / b.pitch; val ay = h.rowDp / rowStep(b)
            return GlideKeys(FloatArray(26) { b.cx[it] * ax }, FloatArray(26) { b.cy[it] * ay }, b.pitch * ax, b.keyW * ax, b.keyH * ay)
        }

        /** The path [xs] / [ys] (on the keys [b]) laid on the keys of [h], with that hand's extra scatter. */
        fun lay(xs: FloatArray, ys: FloatArray, b: GlideKeys, h: Hand, rnd: Random): Pair<FloatArray, FloatArray> {
            val n = xs.size; val ax = if (h.pitchDp <= 0f) 1f else h.pitchDp / b.pitch; val ay = if (h.pitchDp <= 0f) 1f else h.rowDp / rowStep(b)
            val p = b.pitch * ax
            fun g(s: Float) = (rnd.nextGaussian() * s * p).toFloat()
            val s0 = g(h.sx); val s1 = g(h.sy); val e0 = g(h.sx); val e1 = g(h.sy); val m0 = g(h.sx * 0.6f); val m1 = g(h.sy * 0.6f)
            val len = FloatArray(n); for (i in 1 until n) len[i] = len[i - 1] + Math.hypot((xs[i] - xs[i - 1]).toDouble(), (ys[i] - ys[i - 1]).toDouble()).toFloat()
            val tot = Math.max(len[n - 1], 1e-3f)
            val ox = FloatArray(n); val oy = FloatArray(n)
            for (i in 0 until n) { val t = len[i] / tot; val b2 = Math.sin(Math.PI * t).toFloat(); ox[i] = xs[i] * ax + (1 - t) * s0 + t * e0 + b2 * m0; oy[i] = ys[i] * ay + (1 - t) * s1 + t * e1 + b2 * m1 }
            return ox to oy
        }

        val HANDS = listOf(
            Hand("corpus", 0f, 0f, 0f, 0f),
            Hand("tablet squeezed, corpus scatter", 37.5f, 39.5f, 0f, 0f),
            Hand("tablet squeezed, his scatter", 37.5f, 39.5f, 0.42f, 0.18f),
            Hand("tablet wide, his scatter in dp", 55.5f, 45f, 0.28f, 0.12f))
    }

    class Row(val score: FloatArray, val prior: FloatArray, val lm: Float, val len: IntArray, val lp: FloatArray, val hit: BooleanArray, val everyday: Boolean)

    private fun letters(t: String) = IntArray(t.count { it.lowercaseChar() in 'a'..'z' }).also { var i = 0; for (c in t) { val l = c.lowercaseChar(); if (l in 'a'..'z') it[i++] = l - 'a' } }

    private fun tweak(p: GlideParams, vararg set: Pair<String, Float>): GlideParams { for ((n, v) in set) { val f = GlideParams::class.java.getDeclaredField(n); f.isAccessible = true; f.setFloat(p, v) }; return p }

    private fun items(): List<RealSwipeEval.Item> {
        val ev = RealSwipeEval(); val out = ArrayList<RealSwipeEval.Item>()
        val want = (System.getenv("R65_SLICES") ?: "dev,dev2,test,dev3").split(',')
        for ((slice, url, off) in listOf(Triple("dev", RealSwipe.DEV_URL, 0L), Triple("dev2", RealSwipe.DEV_URL, 100L), Triple("test", RealSwipe.DEV_URL.replace("dev.jsonl", "test.jsonl"), 0L), Triple("dev3", RealSwipe.DEV_URL, 200L), Triple("dev4", RealSwipe.DEV_URL, 300L))) {
            if (slice !in want) continue
            val f = File("build/r46-$slice.jsonl"); if (!f.exists()) println("R60 fetched " + RealSwipe.fetch(url, 12_000_000L, f, off * 1_000_000L) + " bytes for slice $slice")
            val sw = RealSwipe.read(f); out.addAll(ev.items(sw, ev.calibrate(sw)).filter { it.ts.size >= 4 })
        }
        return out
    }

    /** Scores the rows with network weight [w], bonus [b] a letter, asked when the shipped margin is under [gate], the language's share times [lm]; the common-word guard after it as in the app. Returns first / top 3 / asked / everyday first. */
    private fun eval(rs: List<Row>, w: Float, b: Float, gate: Float, lm: Float = 1f, guard: Boolean = true): String {
        var n = 0; var a1 = 0; var a3 = 0; var asked = 0; var en = 0; var e1 = 0
        for (r in rs) {
            n++; if (r.everyday) en++
            val m = r.score.size; if (m == 0) continue
            val s0 = if (lm == 1f) r.score else FloatArray(m) { r.score[it] + (lm - 1f) * r.lm * r.prior[it] }
            var x = -1e30f; var y = -1e30f; for (v in s0) { if (v > x) { y = x; x = v } else if (v > y) y = v }
            val ask = w > 0f && m >= 2 && x - y < gate; if (ask) asked++
            val s = if (!ask) s0 else FloatArray(m) { s0[it] + w * (r.lp[it].coerceAtLeast(-300f) / Math.sqrt(Math.max(r.len[it], 1).toDouble()).toFloat() + b * r.len[it]) }
            val ord = (0 until m).sortedByDescending { s[it] }.take(5)
            val five = ord.map { GlideCandidate(it.toString(), s[it], 0f, r.prior[it]) }
            val fin = (if (guard) CommonGuard.apply(five) else five).map { it.text.toInt() }
            if (r.hit[fin[0]]) { a1++; if (r.everyday) e1++ }
            if (fin.take(3).any { r.hit[it] }) a3++
        }
        return "first %.2f  in three %.2f  asked %.0f%%  everyday first %.2f".format(100.0 * a1 / n, 100.0 * a3 / n, 100.0 * asked / n, 100.0 * e1 / maxOf(en, 1))
    }

    @Test fun hands() {
        assumeTrue("set REAL_SWIPES=1 R60=1", System.getenv("REAL_SWIPES") == "1" && System.getenv("R60") == "1")
        val its = items(); val top = (0 until lex.size).sortedByDescending { lex.logProb(it) }.take(3000).toHashSet()
        println("R60 R65 hands: ${its.size} real swipes, base keys ${"%.1f".format(base.pitch)} dp apart, rows ${"%.1f".format(rowStep(base))} dp apart")
        val pool = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors())
        for ((hi, h) in HANDS.withIndex()) {
            val keys = keysOf(base, h)
            val left = keys.cx.min() - keys.keyW / 2f; val topY = keys.cy.min() - keys.keyH / 2f; val ww = keys.cx.max() + keys.keyW / 2f - left; val hh = keys.cy.max() + keys.keyH / 2f - topY
            val kk = FloatArray(52); for (k in 0 until 26) { kk[2 * k] = (keys.cx[k] - left) / ww; kk[2 * k + 1] = (keys.cy[k] - topY) / hh }
            val paths = its.mapIndexed { i, it -> lay(it.xs, it.ys, base, h, Random(7919L * hi + i)) }
            val stacks = ThreadLocal.withInitial { FutoStack.load(enc, decW) }
            val ems = its.indices.map { i -> pool.submit(Callable { val (xs, ys) = paths[i]; val n = xs.size
                FutoNet.trajectoryOf(FloatArray(n) { (xs[it] - left) / ww }, FloatArray(n) { (ys[it] - topY) / hh }, its[i].ts, n)?.let { tr -> stacks.get().emissions(tr, kk, 26).copyOf() } }) }.map { it.get() }
            fun rows(p: () -> GlideParams, ctx: Boolean = true): List<Row> {
                val decs = ThreadLocal.withInitial { GlideDecoder(keys, p()) }
                return its.indices.map { i -> pool.submit(Callable {
                    val it = its[i]; val (xs, ys) = paths[i]; val d = decs.get()
                    val cs = d.decode(xs, ys, xs.size, listOf<GlideLexicon>(lex), if (ctx) it.prev else null, 40, if (ctx) it.prev2 else null)
                    val em = ems[i]
                    Row(FloatArray(cs.size) { k -> cs[k].score }, FloatArray(cs.size) { k -> cs[k].prior }, d.lastLm, IntArray(cs.size) { k -> letters(cs[k].text).size }, FloatArray(cs.size) { k -> val w = letters(cs[k].text); if (em == null || w.isEmpty()) -300f else Ctc.logP(em, 26, w, 32) },
                        BooleanArray(cs.size) { k -> String(GlideLetters.keyOf(cs[k].text)) == it.key }, it.lexId in top)
                }) }.map { it.get() }
            }
            fun prm() = GlideParams.forPitchDp(keys.pitchDp)
            val rs = rows(::prm)
            fun say(l: String, s: String) = println("R60 ${h.name} | %-46s %s".format(l, s))
            say("right word in the 40", "%.2f%%  in 5 without the network %.2f%%  mean language weight %.2f".format(100.0 * rs.count { r -> r.hit.any { it } } / rs.size, 100.0 * rs.count { r -> r.hit.take(5).any { it } } / rs.size, rs.map { it.lm }.average()))
            say("SHIPPED (w 2, bonus 1, gate 3.5)", eval(rs, 2f, 1f, 3.5f))
            say("no network", eval(rs, 0f, 1f, 3.5f))
            say("his learned weights (net x0.47, list x0.94)", eval(rs, 0.94f, 1f, 3.5f, 0.94f))
            say("no guard", eval(rs, 2f, 1f, 3.5f, guard = false))
            for (g in listOf(2f, 5f, 7f, 1e9f)) say("gate $g", eval(rs, 2f, 1f, g))
            for (w in listOf(1.4f, 2.8f, 4f)) for (g in listOf(3.5f, 1e9f)) say("w $w gate $g", eval(rs, w, 1f, g))
            for (b in listOf(0.6f, 0.8f, 1.25f, 1.6f)) say("bonus $b", eval(rs, 2f, b, 3.5f))
            for (l in listOf(0.7f, 0.85f, 1.2f, 1.5f)) say("language x$l", eval(rs, 2f, 1f, 3.5f, l))
            say("w 2.8 language x1.2, gate off", eval(rs, 2.8f, 1f, 1e9f, 1.2f)); say("w 2.8 language x1.4, gate off", eval(rs, 2.8f, 1f, 1e9f, 1.4f)); say("w 4 language x1.5, gate off", eval(rs, 4f, 1f, 1e9f, 1.5f))
            say("no words before", eval(rows(::prm, false), 2f, 1f, 3.5f))
            val tw = listOf<Pair<String, () -> GlideParams>>(
                "endW 2" to { tweak(prm(), "endW" to 2f) }, "endW 1.5" to { tweak(prm(), "endW" to 1.5f) }, "endW 4" to { tweak(prm(), "endW" to 4f) },
                "lmMin .6" to { GlideParams.forPitchDp(keys.pitchDp, lmMin = 0.6f) }, "lmMax 1.6" to { GlideParams.forPitchDp(keys.pitchDp, lmMax = 1.6f) }, "lmA 2" to { tweak(prm(), "lmA" to 2f) },
                "shapeW x.7" to { val p = prm(); tweak(p, "shapeW" to p.shapeW * 0.7f) }, "shapeW x1.4" to { val p = prm(); tweak(p, "shapeW" to p.shapeW * 1.4f) },
                "endReach 4.5" to { tweak(prm(), "endReach2" to 4.5f) }, "lengthW .6" to { tweak(prm(), "lengthW" to 0.6f) }, "biasW 1.5" to { tweak(prm(), "biasW" to 1.5f) }, "biasW 5" to { tweak(prm(), "biasW" to 5f) }, "maxPerLetter 5" to { tweak(prm(), "maxPerLetter" to 5f) })
            for ((name, p) in tw) say(name, eval(rows(p), 2f, 1f, 3.5f))
        }
        pool.shutdown()
    }
}
