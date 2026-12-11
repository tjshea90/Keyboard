package app.kestrel.core.input.glide

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.locks.LockSupport

/**
 * R56 (owner 2026-12-11: "Speed over battery. Unless it is very wasteful on battery with minimal gain"): a few helper threads that share ONE piece of work with the thread that asks for it, so a
 * glide's careful search and the shape model use all four cores of the tablet instead of one.
 *
 * The work is cut into numbered parts; whoever is free takes the next one. Every part writes only its own outputs, and the callers make each part work its numbers out with exactly the steps of the
 * one-thread loop it replaces, so the answers are the same to the bit with no helper or with three (DecodeDigestLab, NET_DUMP, GangExactnessTest).
 *
 * Battery: a helper waits a moment ([SPIN_NS]) for the next job, because the jobs of one glide come microseconds apart, then sleeps without using the processor (parked) until it is woken for the
 * next job. Between glides the helpers cost nothing. The asking thread never waits for a part nobody started: it does every part no helper took, so a helper that is slow to wake makes the job
 * slower, never stuck. One job at a time: a thread that asks while another thread's job runs does its whole job alone ([run] never waits for another caller). A part that throws: the job still
 * finishes, then [run] throws the first failure.
 *
 * Pure Java 8 API (java.util.concurrent): no coroutines, no Android.
 */
class Gang(helpers: Int) {
    /** One numbered piece of a job: [part] in 0 until parts. [worker] is 0 for the asking thread and 1..[helpers] for a helper: one worker is always one thread, so scratch kept per worker is safe. */
    fun interface Job { fun part(part: Int, worker: Int) }

    /** The helper threads (0 = every job runs on the asking thread alone). */
    val helpers: Int = helpers.coerceIn(0, MAX_HELPERS)

    /** How many threads can work on one job: the asking thread and the helpers. Scratch kept per worker needs this many sets. */
    val workers: Int get() = helpers + 1

    private class Round(val job: Job, val parts: Int, val caller: Thread) {
        val next = AtomicInteger(0)
        val done = AtomicInteger(0)
        @Volatile var failure: Throwable? = null
    }

    @Volatile private var current: Round? = null
    private val busy = AtomicBoolean(false)
    private val threads = arrayOfNulls<Thread>(this.helpers)

    /** Jobs that were shared with the helpers (Diagnostics / tests). */
    @Volatile var sharedJobs = 0L; private set

    /** Runs [job] for every part in 0 until [parts] and returns when all are done (in any order, on any of the workers). */
    fun run(parts: Int, job: Job) {
        if (parts <= 0) return
        if (helpers == 0 || parts == 1 || !busy.compareAndSet(false, true)) { for (i in 0 until parts) job.part(i, 0); return }
        try {
            startHelpers()
            val r = Round(job, parts, Thread.currentThread())
            current = r                                                   // (volatile: everything the job reads, written before this line, is seen by the helpers)
            for (t in threads) LockSupport.unpark(t)
            work(r, 0)
            val t0 = System.nanoTime()
            while (r.done.get() < parts) {                                // only parts a helper took and has not finished yet
                if (System.nanoTime() - t0 > SPIN_NS) LockSupport.parkNanos(this, PARK_NS)
            }
            current = null
            sharedJobs++
            r.failure?.let { throw it }
        } finally { busy.set(false) }
    }

    private fun startHelpers() {
        for (i in threads.indices) {
            if (threads[i] != null) continue
            val w = i + 1
            threads[i] = Thread({ loop(w) }, "glide-helper-$w").also { it.isDaemon = true; it.start() }
        }
    }

    private fun work(r: Round, worker: Int) {
        while (true) {
            val i = r.next.getAndIncrement()
            if (i >= r.parts) return
            try { r.job.part(i, worker) } catch (t: Throwable) { if (r.failure == null) r.failure = t } finally {
                if (r.done.incrementAndGet() == r.parts && worker != 0) LockSupport.unpark(r.caller)
            }
        }
    }

    private fun loop(worker: Int) {
        var last: Round? = null
        var idleSince = System.nanoTime()
        while (true) {
            val r = current
            if (r != null && r !== last) { last = r; work(r, worker); idleSince = System.nanoTime(); continue }
            if (System.nanoTime() - idleSince < SPIN_NS) continue           // the next job of the same glide is microseconds away: stay awake for a moment
            LockSupport.park(this)                                          // then sleep (no processor use) until [run] wakes this helper
            Thread.interrupted()                                            // R57 (audit R3-07): an interrupt would make every later park return at once (a helper spinning forever): drop it
            idleSince = System.nanoTime()
        }
    }

    companion object {
        /** At most this many helpers: the tablet has four cores (the asking thread is the fourth worker); more would mostly add waiting on a phone's slow cores. */
        const val MAX_HELPERS = 3
        /** How long a waiting worker stays awake for the next part or job before it sleeps: 0.2 ms, a few times the gap between the jobs of one glide on the tablet. */
        const val SPIN_NS = 200_000L
        private const val PARK_NS = 1_000_000L

        /**
         * The gang this device should use: one helper per spare core, at most [MAX_HELPERS] (none on a one-core device). The cores are counted as the chip has them (Linux `cpu/possible`) as well as
         * the runtime's count: a phone or tablet that switches idle cores off may report fewer at the moment it is asked, and the helpers are made once for the whole run. A small file read: not on
         * the UI thread.
         */
        fun forThisDevice(): Gang = Gang(Math.max(Runtime.getRuntime().availableProcessors(), possibleCores()) - 1)

        /** The CPUs listed in /sys/devices/system/cpu/possible ("0-3" = 4; ranges and single numbers separated by commas); 0 when it cannot be read (not Linux, or not allowed). */
        internal fun possibleCores(text: String? = try { java.io.File("/sys/devices/system/cpu/possible").readText() } catch (e: Exception) { null }): Int {
            if (text == null) return 0
            var n = 0
            for (part in text.trim().split(',')) {
                val r = part.trim(); if (r.isEmpty()) continue
                val dash = r.indexOf('-')
                n += try { if (dash < 0) { r.toInt(); 1 } else r.substring(dash + 1).toInt() - r.substring(0, dash).toInt() + 1 } catch (e: NumberFormatException) { return 0 }
            }
            return n
        }

        /** One gang for the whole process (the keyboard and the settings screens' practice share it; its threads start at its first shared job). */
        val shared: Gang by lazy { forThisDevice() }
    }
}
