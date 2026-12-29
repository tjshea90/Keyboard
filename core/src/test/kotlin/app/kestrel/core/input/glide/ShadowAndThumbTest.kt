package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import java.util.concurrent.Executor

/** R27a: the shadow decode (what the plain decoder says, for Diagnostics) and "Forget where my thumb lands". */
class ShadowAndThumbTest {
    private val keys = GlideEval.keysFor(564f, 160f)
    private val bytes = LexiconFile.build(listOf("quiz" to 100_000L, "for" to 900L, "fir" to 300L, "fur" to 100L, "hello" to 500L, "world" to 800L, "there" to 700L).map { LexiconFile.Entry(it.first, it.second) }, emptyList())
    private fun engine() = GlideTyping({ bytes }, Executor { it.run() }, savePersonal = { }).also { it.prepare(keys, null, null) }
    private fun decode(e: GlideTyping, sim: GestureSim, noise: SimNoise, word: String): GlideResult { val p = sim.path(word, noise)!!; var r: GlideResult? = null; e.decode(p.xs, p.ys, p.xs.size, null) { r = it }; return r!! }

    @Test fun beforeAnythingIsLearnedThereIsNothingToCompare() {
        val e = engine(); val sim = GestureSim(keys, Random(5))
        val r = decode(e, sim, SimNoise.CALM, "hello")
        assertTrue(r.candidates.isNotEmpty()); assertTrue(r.serial > 0)
        assertNull("no habit, no plane, no own words: the plain decoder would say the same", e.shadowFor(r.serial))
    }

    @Test fun afterLearningTheShadowHoldsBothFirstWords() {
        val e = engine(); val sim = GestureSim(keys, Random(5)); val noise = SimNoise.NORMAL.withUserBias(10f)
        for (i in 0 until 12) { val r = decode(e, sim, noise, "hello"); e.accepted(r.candidates[0].text) { } }
        val r = decode(e, sim, noise, "world")
        val sh = e.shadowFor(r.serial)
        assertNotNull(sh); assertEquals(r.candidates[0].text, sh!!.learned); assertNotNull(sh.plain)
        assertTrue(e.stats.line(), e.stats.line().contains("touch plane up to"))
    }

    @Test fun aVeryCommonWordStartsNoComparisonBecauseItCouldChangeNothing() {
        // R66: only a plain word 3 nats commoner than the one put in ever holds a lesson back: for the commonest words of the list there is none, so the second decode is saved
        val e = engine(); val sim = GestureSim(keys, Random(5)); val noise = SimNoise.NORMAL.withUserBias(10f)
        for (i in 0 until 12) { val r = decode(e, sim, noise, "hello"); e.accepted(r.candidates[0].text) { } }
        val common = decode(e, sim, noise, "quiz"); assertEquals("quiz", common.candidates[0].text)
        assertNull(e.shadowFor(common.serial)); assertTrue(e.stats.line(), e.stats.line().contains("saved for 1 very common words"))
        assertNotNull("a rarer word is compared as before", e.shadowFor(decode(e, sim, noise, "world").serial))
    }

    @Test fun forgettingTheThumbClearsHabitAndPlaneButKeepsTheWords() {
        val e = engine(); val sim = GestureSim(keys, Random(7)); val noise = SimNoise.NORMAL.withUserBias(12f)
        e.stats.onDecoded(1, true)
        for (i in 0 until 15) { val r = decode(e, sim, noise, "hello"); e.accepted(r.candidates[0].text) { } }
        assertTrue("a habit was learned: ${e.stats.line()}", !e.stats.line().contains("thumb habit x 0.0 y 0.0"))
        var saved: FloatArray? = null; var done = false
        e.forgetThumb({ saved = it }) { done = true }
        assertTrue(done); assertEquals(2, saved!!.size); assertEquals(0f, saved!![0], 0f); assertEquals(0f, saved!![1], 0f)
        assertTrue(e.stats.line(), e.stats.line().contains("thumb habit x 0.0 y 0.0") && e.stats.line().contains("touch plane up to 0.0 dp"))
        // the words are still learned: a glide of the learned word still decodes
        assertEquals("hello", decode(e, sim, SimNoise.CALM, "hello").candidates[0].text)
    }

    @Test fun theComparisonOfAGlideSurvivesTheNextGlide() {
        // R53: glide B can be decoded before glide A is kept; A's comparison used to be overwritten by B's (one slot), so the guard judged A without it
        val e = engine(); val sim = GestureSim(keys, Random(5)); val noise = SimNoise.NORMAL.withUserBias(10f)
        for (i in 0 until 12) { val r = decode(e, sim, noise, "hello"); e.accepted(r.candidates[0].text) { } }
        val a = decode(e, sim, noise, "world")
        val b = decode(e, sim, noise, "there")
        assertNotNull(e.shadowFor(a.serial)); assertNotNull(e.shadowFor(b.serial))
        assertEquals(a.candidates[0].text, e.shadowFor(a.serial)!!.learned)
        assertEquals(0, e.shadowRunning)
    }

    @Test fun aWordKeptWhileItsComparisonRunsIsJudgedAfterIt() {
        // R53: the engine marks the comparison as running before it hands the answer out; a word kept in that moment is judged on the engine's thread, after the comparison
        val queue = ArrayList<Runnable>()
        val e = GlideTyping({ bytes }, Executor { queue.add(it) }, savePersonal = { })
        e.prepare(keys, null, null); while (queue.isNotEmpty()) queue.removeAt(0).run()
        val sim = GestureSim(keys, Random(5)); val noise = SimNoise.NORMAL.withUserBias(10f)
        fun run() { while (queue.isNotEmpty()) queue.removeAt(0).run() }
        for (i in 0 until 12) { val p = sim.path("hello", noise)!!; var r: GlideResult? = null; e.decode(p.xs, p.ys, p.xs.size, null) { r = it }; run(); e.accepted(r!!.candidates[0].text) { }; run() }
        val p = sim.path("world", noise)!!
        var seenRunning = -1; var serial = 0; var queuedByConfirm = 0
        e.decode(p.xs, p.ys, p.xs.size, null) { res ->
            serial = res.serial; seenRunning = e.shadowRunning
            val before = queue.size
            GlideLearning.confirm(e, KeptGlide(res.candidates[0].text, null, null, serial = res.serial), true) { }
            queuedByConfirm = queue.size - before
        }
        run()
        assertEquals("the comparison is marked as running when the answer goes out", serial, seenRunning)
        assertEquals("the word is judged on the engine's thread, after the comparison", 1, queuedByConfirm)
        assertNotNull(e.shadowFor(serial)); assertEquals(0, e.shadowRunning)
    }

    @Test fun aShapeNetworkThatRunsOutOfMemoryCostsOnlyItsOpinion() {
        // R53: the network's file is read on the first glide; running out of memory there used to escape the engine's thread (only ordinary exceptions were caught) and take the keyboard down
        val e = GlideTyping({ bytes }, Executor { it.run() }, savePersonal = { }, loadShape = { throw OutOfMemoryError("test") }).also { it.prepare(keys, null, null) }
        e.shapeModel = true
        val p = GestureSim(keys, Random(5)).path("hello", SimNoise.CALM)!!
        val ts = FloatArray(p.xs.size) { it * 10f }
        var r: GlideResult? = null
        e.decode(p.xs, p.ys, p.xs.size, null, null, ts) { r = it }
        assertEquals("hello", r!!.candidates[0].text)
    }

    @Test fun aSetUpThatFailedSaysSoAndASecondOneCanSucceed() {
        // R53: the keyboard set the engine up once per keyboard size and never again, even when that set-up failed
        var fail = true; var habitReads = 0
        val e = GlideTyping({ if (fail) null else bytes }, Executor { it.run() }, savePersonal = { })
        e.prepareFrom(keys, { habitReads++; null }, { null })
        assertTrue(e.setupFailed); assertTrue(!e.ready); assertEquals("the habit is read by the engine, as it sets up", 1, habitReads)
        fail = false
        e.prepareFrom(keys, { habitReads++; null }, { null })
        assertTrue(e.ready); assertTrue(!e.setupFailed)
    }
}
