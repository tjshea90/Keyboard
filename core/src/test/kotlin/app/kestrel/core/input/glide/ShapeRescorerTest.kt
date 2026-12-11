package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Executor

/** R30 / R46: the trained network (the official FUTO stack) as a second opinion ([ShapeRescorer]) and its place in the engine ([GlideTyping.shapeModel]). Uses the weights that ship in the app. */
class ShapeRescorerTest {
    private val keys = GlideEval.keysFor()
    private fun asset(name: String): ByteArray = listOf("../ime/src/main/assets/glide/$name", "ime/src/main/assets/glide/$name").map { File(it) }.first { it.isFile }.readBytes()
    private val weights: ByteArray by lazy { asset("futo_encoder.bin") }
    private val decoderWeights: ByteArray by lazy { asset("futo_decoder.bin") }
    private fun net() = FutoStack.load(weights, decoderWeights)

    /** A path through the centres of [word]'s letters: [per] points on each stroke, [dt] ms apart. */
    private fun path(word: String, per: Int = 10, dt: Float = 9f): Triple<FloatArray, FloatArray, FloatArray> {
        val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
        for (i in 0 until word.length - 1) {
            val a = word[i] - 'a'; val b = word[i + 1] - 'a'
            for (s in 0 until per) { val t = s / per.toFloat(); xs.add(keys.cx[a] + (keys.cx[b] - keys.cx[a]) * t); ys.add(keys.cy[a] + (keys.cy[b] - keys.cy[a]) * t) }
        }
        val z = word.last() - 'a'; xs.add(keys.cx[z]); ys.add(keys.cy[z])
        return Triple(xs.toFloatArray(), ys.toFloatArray(), FloatArray(xs.size) { 1_000f + it * dt })
    }

    private fun c(text: String, score: Float) = GlideCandidate(text, score, 0f, 0f, text.length)

    @Test fun aClearlyAheadShippedAnswerIsLeftAlone() {
        val r = ShapeRescorer(net(), keys)
        val (xs, ys, ts) = path("the")
        val list = listOf(c("the", 10f), c("cat", 2f))                    // margin 8 > gate
        val o = r.rescore(xs, ys, ts, xs.size, list)
        assertFalse(o.ran); assertSame(list, o.candidates); assertFalse(o.changedFirst)
    }

    @Test fun theNetworkPutsTheWordThePathDrewFirstWhenTheShippedScoresAreClose() {
        val r = ShapeRescorer(net(), keys)
        val (xs, ys, ts) = path("the")
        val o = r.rescore(xs, ys, ts, xs.size, listOf(c("cat", 1.0f), c("the", 0.9f), c("why", 0.5f)))
        assertTrue(o.ran)
        assertEquals("the", o.candidates[0].text)
        assertTrue(o.changedFirst)
        assertEquals(3, o.candidates.size)
        for (x in o.candidates) assertTrue(x.score.isFinite())
    }

    @Test fun noTimingOrTooFewPointsMeansNoChange() {
        val r = ShapeRescorer(net(), keys)
        val (xs, ys, _) = path("the")
        val list = listOf(c("cat", 1.0f), c("the", 0.9f))
        assertFalse(r.rescore(xs, ys, FloatArray(0), xs.size, list).ran)
        assertFalse(r.rescore(xs, ys, FloatArray(xs.size) { 5f }, xs.size, list).ran)          // all touches at one instant: no duration
        assertFalse(r.rescore(xs, ys, FloatArray(xs.size) { it * 9f }, 3, list).ran)            // 3 points
        assertFalse(r.rescore(xs, ys, FloatArray(xs.size) { it * 9f }, xs.size, listOf(c("the", 1f))).ran)   // one word: nothing to rank
    }

    @Test fun theTimeOriginDoesNotMatter() {
        val r = ShapeRescorer(net(), keys)
        val (xs, ys, ts) = path("hello")
        val list = listOf(c("jello", 1.0f), c("hello", 0.95f))
        val a = r.rescore(xs, ys, ts, xs.size, list)
        val b = r.rescore(xs, ys, FloatArray(ts.size) { ts[it] + 123_456f }, xs.size, list)
        assertEquals(a.candidates.map { it.text }, b.candidates.map { it.text })
        assertEquals(a.candidates[0].score, b.candidates[0].score, 1e-3f)
    }

    private fun engine(shape: ByteArray?, decoder: ByteArray? = decoderWeights.takeIf { shape != null }): GlideTyping {
        val bytes = GlideEval.findAsset().readBytes()
        return GlideTyping({ bytes }, Executor { it.run() }, savePersonal = { }, loadShape = { shape }, loadShapeDecoder = { decoder }).also { it.prepare(keys, null, null) }
    }

    @Test fun theEngineAsksTheNetworkOnlyWhenTheSwitchIsOnAndSaysSoInDiagnostics() {
        val e = engine(weights)
        val (xs, ys, ts) = path("hello")
        var res: GlideResult? = null
        e.decode(xs, ys, xs.size, null, null, ts) { res = it }                // switch off (the default): the shipped decoder alone
        assertFalse(e.stats.line().contains("shape model"))
        e.shapeModel = true
        // a path that is two words at once (several close scores) gets asked about: draw a few and require that at least one was
        for (w in listOf("hello", "there", "which", "would", "those")) { val p = path(w); e.decode(p.first, p.second, p.first.size, null, null, p.third) { res = it } }
        assertTrue(res!!.candidates.isNotEmpty())
        val line = e.stats.line()
        assertTrue(line, line.contains("shape model loaded"))
        assertTrue("Diagnostics must say that the decoder half of the official stack is in use: $line", line.contains("FUTO Swipe: encoder + decoder"))
        assertFalse(line, line.contains("SWITCHED ITSELF OFF"))
    }

    @Test fun aMissingWeightsFileJustMeansTheOldDecoder() {
        val e = engine(null)
        e.shapeModel = true
        val (xs, ys, ts) = path("hello")
        var res: GlideResult? = null
        e.decode(xs, ys, xs.size, null, null, ts) { res = it }
        assertTrue(res!!.candidates.isNotEmpty())
        assertFalse(e.stats.line().contains("shape model"))
    }

    @Test fun anUntimedGlideIsDecodedByTheShippedDecoderAlone() {
        val e = engine(weights); e.shapeModel = true
        val (xs, ys, _) = path("hello")
        var res: GlideResult? = null
        e.decode(xs, ys, xs.size, null, null) { res = it }
        assertEquals("hello", res!!.candidates[0].text)
        assertFalse(e.stats.line().contains("shape model loaded"))
    }

    /** The word score is FUTO's: shipped + weight * (log P / letters^gamma + bonus * letters), with the log P of the refined emissions: recomputed here from the public pieces. */
    /** A capital letter is a letter: "Im" and "im" drawn on the same path get the same network term (before, the capital was dropped and "Im" was scored as "m"). */
    @Test fun aCapitalisedWordIsScoredOnAllItsLetters() {
        val r = ShapeRescorer(net(), keys)
        val (xs, ys, ts) = path("im")
        val o = r.rescore(xs, ys, ts, xs.size, listOf(c("Im", 1.0f), c("im", 1.0f), c("on", 0.9f)), force = true)
        assertTrue(o.ran)
        val upper = o.candidates.first { it.text == "Im" }.score; val lower = o.candidates.first { it.text == "im" }.score
        assertEquals(lower, upper, 1e-5f)
    }

    @Test fun theScoreIsTheShippedOnePlusFutosWordScore() {
        val n = net(); val r = ShapeRescorer(n, keys)
        val (xs, ys, ts) = path("there")
        val list = listOf(c("these", 1.0f), c("there", 0.9f), c("three", 0.8f))
        val o = r.rescore(xs, ys, ts, xs.size, list)
        assertTrue(o.ran)
        val left = keys.cx.min() - keys.keyW / 2f; val top = keys.cy.min() - keys.keyH / 2f
        val w = keys.cx.max() + keys.keyW / 2f - left; val h = keys.cy.max() + keys.keyH / 2f - top
        val kxy = FloatArray(52); for (k in 0 until 26) { kxy[2 * k] = (keys.cx[k] - left) / w; kxy[2 * k + 1] = (keys.cy[k] - top) / h }
        val tr = n.trajectory(FloatArray(xs.size) { (xs[it] - left) / w }, FloatArray(xs.size) { (ys[it] - top) / h }, ts, xs.size)!!
        val em = n.emissions(tr, kxy, 26)
        for (x in o.candidates) {
            val word = IntArray(x.text.length) { x.text[it] - 'a' }
            val shipped = list.first { it.text == x.text }.score
            val want = shipped + n.suggestedWeight * (Ctc.logP(em, 26, word, n.frames) / Math.pow(word.size.toDouble(), ShapeRescorer.DEFAULT_GAMMA.toDouble()).toFloat() + ShapeRescorer.DEFAULT_BONUS * word.size)
            assertEquals(x.text, want, x.score, 1e-2f)
        }
    }

    @Test fun theDecoderOnlyRunsOnTheQwertyLetterKeys() {
        val qwerty = FloatArray(52).also { a -> val k = GlideEval.keysFor(); val l = k.cx.min() - k.keyW / 2f; val t = k.cy.min() - k.keyH / 2f; val ww = k.cx.max() + k.keyW / 2f - l; val hh = k.cy.max() + k.keyH / 2f - t
            for (i in 0 until 26) { a[2 * i] = (k.cx[i] - l) / ww; a[2 * i + 1] = (k.cy[i] - t) / hh } }
        assertTrue("this keyboard's letter keys are the model's QWERTY table", FutoStack.isQwerty(qwerty))
        val shifted = qwerty.copyOf(); shifted[2 * 3] += 0.04f                        // d moved by 0.4 of a key: still QWERTY
        assertTrue(FutoStack.isQwerty(shifted))
        val azerty = qwerty.copyOf(); val ax = azerty[0]; val ay = azerty[1]; azerty[0] = azerty[2 * 16]; azerty[1] = azerty[2 * 16 + 1]; azerty[2 * 16] = ax; azerty[2 * 16 + 1] = ay   // a and q swapped
        assertFalse(FutoStack.isQwerty(azerty))
        assertFalse(FutoStack.isQwerty(FloatArray(10)))
        // a layout the decoder does not know still gets an answer (the encoder's own)
        val n = net(); val (xs, ys, ts) = path("hello")
        val tr = n.trajectory(FloatArray(xs.size) { xs[it] / 300f }, FloatArray(xs.size) { ys[it] / 160f }, ts, xs.size)!!
        val em = n.emissions(tr, azerty, 26)
        assertEquals(32 * 27, em.size); assertTrue(em.all { it.isFinite() })
    }

    @Test fun theBareEncoderStillWorksWhenTheDecoderFileIsMissing() {
        val e = engine(weights, null); e.shapeModel = true
        val (xs, ys, ts) = path("hello")
        var res: GlideResult? = null
        for (w in listOf("hello", "there", "which")) { val p = path(w); e.decode(p.first, p.second, p.first.size, null, null, p.third) { res = it } }
        assertTrue(res!!.candidates.isNotEmpty())
        assertTrue(e.stats.line(), e.stats.line().contains("shape model loaded"))
        assertTrue("without the decoder file the line must say so: ${e.stats.line()}", e.stats.line().contains("encoder only"))
    }
}
