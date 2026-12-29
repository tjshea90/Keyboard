package app.swoop.keyboard

import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Disk and file-picker work runs here, never on the UI thread (plan 2.3). One thread that exits when idle. */
object Io {
    private val ui = Handler(Looper.getMainLooper())
    private val pool: Executor = ThreadPoolExecutor(0, 1, 20, TimeUnit.SECONDS, LinkedBlockingQueue()) { r -> Thread(r, "swoop-io").also { it.isDaemon = true } }
    /** R66: a task that fails (out of memory too) is written down and the next one runs: on a thread of its own an uncaught error would end the whole keyboard. */
    fun exec(r: () -> Unit) { pool.execute { try { r() } catch (e: Throwable) { CrashLog.caught("disk", e) } } }
    fun ui(r: () -> Unit) { ui.post(r) }
}

/** The one glide engine of this process, shared by the keyboard service and the Setup screen (export / import work on the same learned memory). */
object Engine {
    /** The keyboard's own counters, shared with the Diagnostics screen (numbers only). */
    val inputStats = app.kestrel.core.input.editor.InputStats()
    /** True while the keyboard runs in safe mode (the crash-loop guard); shown in Diagnostics. */
    @Volatile var safeMode = false
    @Volatile private var host: GlideHost? = null
    fun host(context: android.content.Context): GlideHost = host ?: synchronized(this) { host ?: GlideHost(context.applicationContext).also { host = it } }
    /** Tests: a new test has a new app and a new files folder, so the process-wide host of an earlier test must not be reused. */
    internal fun resetForTest() { synchronized(this) { host = null } }
}
