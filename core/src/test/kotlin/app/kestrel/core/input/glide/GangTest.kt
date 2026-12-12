package app.kestrel.core.input.glide

import java.io.File
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicIntegerArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** R56: the helper threads that share a glide's search and the shape model (owner: speed over battery). */
class GangTest {
    @Test fun everyPartRunsExactlyOnceWhoeverTakesIt() {
        val g = Gang(3)
        repeat(200) { round ->
            val n = 1 + round % 97
            val runs = AtomicIntegerArray(n)
            g.run(n) { part, _ -> runs.incrementAndGet(part) }
            for (i in 0 until n) assertEquals("part $i of $n", 1, runs.get(i))
        }
        assertTrue("the helpers were asked: ${g.sharedJobs}", g.sharedJobs > 0)
    }

    @Test fun oneWorkerIsAlwaysOneThreadSoScratchKeptPerWorkerIsSafe() {
        val g = Gang(3)
        val threadOf = ConcurrentHashMap<Int, Thread>()
        repeat(300) { g.run(16) { _, worker -> val t = threadOf.putIfAbsent(worker, Thread.currentThread()); if (t != null) assertTrue("worker $worker", t === Thread.currentThread()) } }
        assertEquals("the asking thread is worker 0", Thread.currentThread(), threadOf[0])
        assertTrue("workers ${threadOf.keys}", threadOf.keys.all { it in 0..3 })
    }

    @Test fun withoutHelpersEveryPartRunsOnTheAskingThreadInOrder() {
        val g = Gang(0)
        val seen = ArrayList<Int>()
        g.run(12) { part, worker -> assertEquals(0, worker); assertTrue(Thread.currentThread().name, !Thread.currentThread().name.startsWith("glide-helper")); seen.add(part) }
        assertEquals((0 until 12).toList(), seen)
        assertEquals(0L, g.sharedJobs)
        assertEquals(1, g.workers)
    }

    @Test fun aFailingPartFailsTheJobOnlyAfterEveryOtherPartRan() {
        val g = Gang(3)
        val runs = AtomicIntegerArray(40)
        try {
            g.run(40) { part, _ -> runs.incrementAndGet(part); if (part == 7) throw IllegalStateException("part 7") }
            fail("the failure must reach the asking thread")
        } catch (e: IllegalStateException) { assertEquals("part 7", e.message) }
        for (i in 0 until 40) assertEquals("part $i", 1, runs.get(i))
        val again = AtomicIntegerArray(10)
        g.run(10) { part, _ -> again.incrementAndGet(part) }                       // the gang still works after a failed job
        for (i in 0 until 10) assertEquals(1, again.get(i))
    }

    @Test fun aJobAskedForWhileAnotherRunsIsDoneByItsOwnThreadAloneNeverWaiting() {
        val g = Gang(3)
        val innerWorkers = ConcurrentHashMap.newKeySet<Int>()
        val innerParts = AtomicIntegerArray(6)
        g.run(4) { part, _ ->
            if (part == 0) {
                val me = Thread.currentThread()
                g.run(6) { p, w -> innerWorkers.add(w); assertTrue(Thread.currentThread() === me); innerParts.incrementAndGet(p) }
            }
        }
        assertEquals(setOf(0), innerWorkers)
        for (i in 0 until 6) assertEquals(1, innerParts.get(i))
    }

    @Test fun idleHelpersSleepWithoutUsingTheProcessor() {
        val g = Gang(3)
        repeat(20) { g.run(8) { _, _ -> var s = 0.0; for (i in 0 until 20_000) s += Math.sqrt(i.toDouble()); if (s < 0) error("never") } }
        // after the job the helpers stay awake for 0.2 ms at most (the next job of a glide is that close), then park: give them up to 2 s, they must all be parked
        val deadline = System.nanoTime() + 2_000_000_000L
        while (true) {
            val helpers = Thread.getAllStackTraces().keys.filter { it.name.startsWith("glide-helper-") && it.isAlive }
            assertTrue("helper threads exist", helpers.isNotEmpty())
            if (helpers.all { it.state == Thread.State.WAITING || it.state == Thread.State.TIMED_WAITING }) break
            if (System.nanoTime() > deadline) fail("helpers still running: " + helpers.map { "${it.name} ${it.state}" })
            Thread.sleep(5)
        }
    }

    @Test fun theCoresAreCountedAsTheChipHasThemEvenWhenSomeAreSwitchedOff() {
        assertEquals(4, Gang.possibleCores("0-3\n"))
        assertEquals(8, Gang.possibleCores("0-7"))
        assertEquals(1, Gang.possibleCores("0"))
        assertEquals(6, Gang.possibleCores("0-3,6-7"))
        assertEquals(0, Gang.possibleCores(null))
        assertEquals(0, Gang.possibleCores("garbage"))
        assertTrue(Gang.forThisDevice().helpers in 0..Gang.MAX_HELPERS)
    }

    @Test fun theSearchGivesTheSameAnswersToTheBitWithHelpersAsAlone() {
        val lex = GlideEval.loadLexicon()
        val keys = GlideEval.keysFor()
        val pm = PersonalModel()
        var p1: String? = null
        for ((i, pk) in GlideEval.contextPick(lex, 400, Random(3L)).withIndex()) { val w = lex.text(pk.id); pm.add(p1, w, 1f + (i % 3)); p1 = w }
        val alone = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp)).also { it.personal = pm }
        val shared = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp)).also { it.personal = pm; it.gang = Gang(3) }
        val sim = GestureSim(keys, Random(21L))
        val lexicons = listOf<GlideLexicon>(lex)
        var n = 0
        for ((k, pk) in GlideEval.contextPick(lex, 60, Random(8L)).withIndex()) {
            val word = lex.text(pk.id)
            val path = sim.path(word, if (k % 2 == 0) SimNoise.NORMAL else SimNoise.SLOPPY) ?: continue
            val prev = if (pk.prev >= 0) lex.text(pk.prev) else null
            val a = alone.decode(path.xs, path.ys, path.xs.size, lexicons, prev, 8)
            val b = shared.decode(path.xs, path.ys, path.xs.size, lexicons, prev, 8)
            assertEquals(word, digest(a), digest(b))
            assertEquals(word, java.lang.Float.floatToRawIntBits(alone.debugCost(lex, pk.id)), java.lang.Float.floatToRawIntBits(shared.debugCost(lex, pk.id)))
            if (k % 4 == 0) { alone.learnFrom(lex, pk.id); shared.learnFrom(lex, pk.id) }        // the habit path (moved paths) as well
            n++
        }
        assertTrue("glides compared: $n", n >= 40)
    }

    @Test fun theShapeModelGivesTheSameAnswerToTheBitWithHelpersAsAlone() {
        fun file(name: String): ByteArray = listOf("../ime/src/main/assets/glide/$name", "ime/src/main/assets/glide/$name").map { File(it) }.first { it.isFile }.readBytes()
        val enc = file("futo_encoder.bin"); val dec = file("futo_decoder.bin")
        val alone = FutoStack.load(enc, dec)
        val shared = FutoStack.load(enc, dec).also { it.gang = Gang(3) }
        val qwerty = floatArrayOf(
            0.10f, 0.500f, 0.60f, 0.833f, 0.40f, 0.833f, 0.30f, 0.500f, 0.25f, 0.167f, 0.40f, 0.500f, 0.50f, 0.500f, 0.60f, 0.500f, 0.75f, 0.167f, 0.70f, 0.500f, 0.80f, 0.500f, 0.90f, 0.500f, 0.80f, 0.833f,
            0.70f, 0.833f, 0.85f, 0.167f, 0.95f, 0.167f, 0.05f, 0.167f, 0.35f, 0.167f, 0.20f, 0.500f, 0.45f, 0.167f, 0.65f, 0.167f, 0.50f, 0.833f, 0.15f, 0.167f, 0.30f, 0.833f, 0.55f, 0.167f, 0.20f, 0.833f)
        assertTrue(FutoStack.isQwerty(qwerty))
        val rnd = Random(17)
        val other = FloatArray(52) { rnd.nextFloat() }
        for (i in 0 until 12) {
            val xy = FloatArray(2 * FutoNet.T_IN) { rnd.nextFloat() }
            val keys = if (i % 3 == 2) other else qwerty
            val a = alone.emissions(xy, keys, 26); val b = shared.emissions(xy, keys, 26)
            assertEquals(a.size, b.size)
            for (j in a.indices) assertEquals("path $i value $j", java.lang.Float.floatToRawIntBits(a[j]), java.lang.Float.floatToRawIntBits(b[j]))
        }
    }

    private fun digest(c: List<GlideCandidate>): String = c.joinToString(" ") { "${it.text}:${java.lang.Float.floatToRawIntBits(it.score)}/${java.lang.Float.floatToRawIntBits(it.cost)}/${java.lang.Float.floatToRawIntBits(it.prior)}" }
}
