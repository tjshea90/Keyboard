package app.kestrel.core.input.glide

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Random
import java.util.concurrent.Executor

/**
 * R47: the trained shape network must read the thumb the way the decoder has learned it. Before alpha23 the decoder took the learned shift and touch plane off every path before it judged it, while the network
 * was handed the raw path (on a hand that lands a third of a key to one side it read every key one neighbour over). research/R47-learning-the-futo-engine.md has the measurement on real swipes.
 */
class HabitPathTest {
    private val keys = GlideEval.keysFor()
    private val lex by lazy { GlideEval.loadLexicon() }
    private fun dec() = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp))
    private fun asset(n: String) = File("../ime/src/main/assets/glide/$n").readBytes()

    @Test fun nothingLearnedMeansTheTouchPointsPassUnchanged() {
        val d = dec(); assertFalse(d.hasHabit)
        val xs = floatArrayOf(10f, 20f, 30f); val ys = floatArrayOf(5f, 6f, 7f); val ox = FloatArray(3); val oy = FloatArray(3)
        d.corrected(xs, ys, 3, ox, oy)
        assertArrayEquals(xs, ox, 1e-4f); assertArrayEquals(ys, oy, 1e-4f)
    }

    @Test fun theSingleShiftIsTakenOffEveryPoint() {
        val d = dec(); d.biasX = 0.30f; d.biasY = -0.10f
        assertTrue(d.hasHabit)
        val xs = floatArrayOf(100f, 150f, 200f); val ys = floatArrayOf(40f, 50f, 60f); val ox = FloatArray(3); val oy = FloatArray(3)
        d.corrected(xs, ys, 3, ox, oy)
        for (i in 0 until 3) { assertEquals(xs[i] - 0.30f * keys.pitch, ox[i], 1e-3f); assertEquals(ys[i] + 0.10f * keys.pitch, oy[i], 1e-3f) }
    }

    @Test fun theTouchPlaneIsTakenOffToo() {
        val d = dec()
        // a thumb that lands 0.2 pitch left of the keys on the left half and 0.2 right of them on the right half: the plane learns a slope across the keyboard
        repeat(80) { d.field.add(0f, 0.5f, -0.2f, 0f); d.field.add(1f, 0.5f, 0.2f, 0f) }
        assertTrue(d.hasHabit)
        val x0 = keys.cx.min(); val x1 = keys.cx.max(); val y = keys.cy.average().toFloat()
        val xs = floatArrayOf(x0, x1); val ys = floatArrayOf(y, y); val ox = FloatArray(2); val oy = FloatArray(2)
        d.corrected(xs, ys, 2, ox, oy)
        assertTrue("the left edge is moved right: ${ox[0] - xs[0]}", ox[0] - xs[0] > 0.05f * keys.pitch)
        assertTrue("the right edge is moved left: ${ox[1] - xs[1]}", ox[1] - xs[1] < -0.05f * keys.pitch)
    }

    @Test fun theCorrectedPathIsWhatTheDecoderJudges() {
        // a hand that lands 0.4 key to the left: a decoder that learned it reads the raw path exactly like a fresh decoder reads the path moved back by hand
        val p = GestureSim(keys, Random(3)).path("hello", SimNoise.CALM)!!
        val moved = FloatArray(p.xs.size) { p.xs[it] - 0.4f * keys.pitch }
        val learned = dec().also { it.biasX = -0.4f }
        val a = learned.decode(moved, p.ys, moved.size, listOf(lex), null, 3)
        val cx = FloatArray(moved.size); val cy = FloatArray(moved.size); learned.corrected(moved, p.ys, moved.size, cx, cy)
        for (i in cx.indices) { assertEquals(p.xs[i], cx[i], 0.01f); assertEquals(p.ys[i], cy[i], 0.01f) }       // the original path is back
        val b = dec().decode(cx, cy, cx.size, listOf(lex), null, 3)
        assertEquals(a.map { it.text }, b.map { it.text })
        for (i in a.indices) assertEquals(a[i].score, b[i].score, 0.05f)
    }

    /** A timed glide straight through the key centres of [word] (the same helper as the rescorer test). */
    private fun polyline(word: String, per: Int = 10, dt: Float = 9f): Triple<FloatArray, FloatArray, FloatArray> {
        val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
        for (i in 0 until word.length - 1) {
            val a = word[i] - 'a'; val b = word[i + 1] - 'a'
            for (s in 0 until per) { val t = s / per.toFloat(); xs.add(keys.cx[a] + (keys.cx[b] - keys.cx[a]) * t); ys.add(keys.cy[a] + (keys.cy[b] - keys.cy[a]) * t) }
        }
        val z = word.last() - 'a'; xs.add(keys.cx[z]); ys.add(keys.cy[z])
        return Triple(xs.toFloatArray(), ys.toFloatArray(), FloatArray(xs.size) { 1_000f + it * dt })
    }

    @Test fun theEngineHandsTheNetworkTheCorrectedPath() {
        val bytes = GlideEval.findAsset().readBytes()
        val e = GlideTyping({ bytes }, Executor { it.run() }, savePersonal = { }, loadShape = { asset("futo_encoder.bin") }, loadShapeDecoder = { asset("futo_decoder.bin") })
        e.prepare(keys, floatArrayOf(-0.35f, 0.10f), null)          // a saved habit: this thumb lands 0.35 key to the left and 0.10 below
        e.shapeModel = true
        var seen = false
        for (w in listOf("hello", "there", "which", "would", "those", "about", "people", "because")) {
            val (px, py, ts) = polyline(w)
            val xs = FloatArray(px.size) { px[it] - 0.35f * keys.pitch }; val ys = FloatArray(px.size) { py[it] + 0.10f * keys.pitch }
            e.decode(xs, ys, xs.size, null, null, ts) { }
            val s = e.lastShapeInput ?: continue
            seen = true
            assertEquals(xs.size, s.first.size)
            for (i in xs.indices) { assertEquals("x of point $i", xs[i] + 0.35f * keys.pitch, s.first[i], 0.05f * keys.pitch); assertEquals("y of point $i", ys[i] - 0.10f * keys.pitch, s.second[i], 0.05f * keys.pitch) }
        }
        assertTrue("the network was never handed a path", seen)
    }

    @Test fun withNothingLearnedTheNetworkGetsTheRawPath() {
        val bytes = GlideEval.findAsset().readBytes()
        val e = GlideTyping({ bytes }, Executor { it.run() }, savePersonal = { }, loadShape = { asset("futo_encoder.bin") }, loadShapeDecoder = { asset("futo_decoder.bin") })
        e.prepare(keys, null, null); e.shapeModel = true
        val (xs, ys, ts) = polyline("which")
        e.decode(xs, ys, xs.size, null, null, ts) { }
        val s = e.lastShapeInput
        assertNotNull(s)
        assertArrayEquals(xs, s!!.first, 1e-4f); assertArrayEquals(ys, s.second, 1e-4f)
    }
}
