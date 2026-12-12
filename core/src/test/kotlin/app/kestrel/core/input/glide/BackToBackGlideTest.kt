package app.kestrel.core.input.glide

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import java.util.concurrent.Executor

/**
 * R48 (a second opinion, checked against the code): two glides in a row with no key between them. The engine decodes glide B BEFORE the keyboard's UI thread confirms glide A, so what A teaches
 * (the thumb habit, the touch plane, the shape remembered for the word) used to be measured on B's path. A's lesson must come out the same whether B was decoded first or not.
 */
class BackToBackGlideTest {
    private val keys = GlideEval.keysFor(564f, 160f)
    private val bytes = LexiconFile.build(listOf("hello" to 500L, "world" to 800L, "for" to 900L, "there" to 700L).map { LexiconFile.Entry(it.first, it.second) }, emptyList())
    private fun engine() = GlideTyping({ bytes }, Executor { it.run() }, savePersonal = { }).also { it.prepare(keys, null, null) }
    private fun decode(e: GlideTyping, p: GestureSim.Path): GlideResult { var r: GlideResult? = null; e.decode(p.xs, p.ys, p.xs.size, null) { r = it }; return r!! }

    private fun habitAfter(late: Boolean): FloatArray {
        val e = engine(); val noise = SimNoise.NORMAL.withUserBias(12f)
        val sim = GestureSim(keys, Random(11))
        val a = sim.path("hello", noise)!!; val b = sim.path("world", noise)!!
        var saved = FloatArray(0)
        val ra = decode(e, a)
        if (late) {
            val rb = decode(e, b)                                              // the next glide is decoded before the first one is confirmed
            assertTrue(rb.serial > ra.serial)
            e.accepted(ra.candidates[0].text, ra.serial) { saved = it }
        } else e.accepted(ra.candidates[0].text, ra.serial) { saved = it }
        return saved
    }

    @Test fun aGlideConfirmedAfterTheNextOneWasDecodedTeachesTheSameThumbHabit() {
        val inOrder = habitAfter(late = false); val late = habitAfter(late = true)
        assertTrue("a habit was learned", inOrder.size > 2 && (inOrder[0] != 0f || inOrder[1] != 0f))
        assertArrayEquals("the habit learned from glide A does not depend on glide B having been decoded first", inOrder, late, 1e-6f)
    }

    @Test fun theShapeRememberedForTheWordIsThatGlidesOwnShape() {
        fun patternsAfter(late: Boolean): String {
            val e = engine(); val noise = SimNoise.NORMAL.withUserBias(8f); val sim = GestureSim(keys, Random(3))
            val a = sim.path("hello", noise)!!; val b = sim.path("world", noise)!!
            val ra = decode(e, a)
            if (late) decode(e, b)
            e.learn(null, "hello", 1f, null, null, 1f, true, false, ra.serial)
            return e.personalForTest().patterns.let { p -> "${p.patternCount}:${"%.4f".format(p.evidence("hello", Fingerprint.of(a.xs, a.ys, a.xs.size, keys)!!))}" }
        }
        assertEquals(patternsAfter(late = false), patternsAfter(late = true))
    }
}
