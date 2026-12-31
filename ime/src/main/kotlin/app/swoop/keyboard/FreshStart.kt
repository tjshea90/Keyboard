package app.swoop.keyboard

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import app.kestrel.core.input.CrashGuard
import java.io.File

/**
 * The tablet (Android 10) after an update: Android has installed the new version without turning it into machine code, so [SpeedUp] has that done now. The keyboard's process was started
 * right after the update and lives for days, so it changes over to the fast code by one fresh start ([FreshStart]). Android sends this broadcast only to the updated app itself (not exported).
 */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = context.applicationContext
        CrashLog.install(app)                                  // R67: this process may never have run the keyboard: without it the planned restart is not written down
        if (SpeedUp.needed(app)) SpeedUp.afterUpdate(app, goAsync()) { compiled -> if (compiled) FreshStart.want(app) }
    }
}

/**
 * One restart of the keyboard's process, asked for after [SpeedUp] compiled the app. It waits until nobody sees the keyboard or one of its screens, so nothing disappears under a finger; what was
 * learned is saved when the keyboard goes away (at most the very last glided word is not learned yet). Android starts the keyboard again by itself, as it does after every update: about a second later
 * when a text box has used it since the update, else with the next text box.
 */
object FreshStart {
    private const val QUIET_MS = 4_000L
    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    private var shown = false
    private var shows = 0                                       // R66: how often the keyboard came on the screen: a restart that was decided before the last time is off
    private var held = 0
    private var ours = false                                    // one of our screens was open at the last look
    private val attempt = Runnable { attempt() }
    /** What Android thinks of this process, and how it ends (tests put their own here). */
    internal var importance: () -> Int = { ActivityManager.RunningAppProcessInfo().also { ActivityManager.getMyMemoryState(it) }.importance }
    internal var end: () -> Unit = { Process.killProcess(Process.myPid()) }

    /** Any thread. */
    fun want(context: Context) { main.post { app = context.applicationContext; look() } }

    /** The keyboard came on the screen or went away (UI thread). */
    fun keyboardShown(on: Boolean) { shown = on; if (on) shows++; look() }

    /** A Glide training is open, on the screen or behind another app: its glides, up to twenty minutes of them, are only in memory (UI thread). */
    fun hold(on: Boolean) { held += if (on) 1 else -1; look() }

    private fun look() { main.removeCallbacks(attempt); if (app != null && !shown && held == 0) main.postDelayed(attempt, QUIET_MS) }

    private fun attempt() {
        val c = app ?: return
        if (shown || held != 0) return                          // the next time the keyboard goes away, or the training ends
        val open = importance() < ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE      // one of our screens is open (a hidden keyboard counts as VISIBLE at most)
        if (open || ours) { ours = open; main.postDelayed(attempt, QUIET_MS * 5); return }      // ... or closed only just now: an import it started may still be running
        val seq = shows
        Io.exec { main.post { restart(c, seq) } }               // after everything that still waits to be written, then once more past the UI thread
    }

    /** R66: the disk thread may have taken a while: a keyboard (or a screen of ours) that came up meanwhile is not taken away under the finger, the restart waits for the next quiet moment (UI thread). */
    private fun restart(c: Context, seq: Int) {
        if (app == null || shown || held != 0) return           // the next time the keyboard goes away, or the training ends
        if (seq != shows || importance() < ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE) { look(); return }
        app = null
        CrashGuard(FileStore(File(c.filesDir, "crash_guard.txt")), { SystemClock.elapsedRealtime() }).healthy()       // a start on purpose is not a crash
        CrashLog.plannedRestart()
        Log.i("SpeedUp", "fresh start with the compiled code")
        end()
    }

    internal fun resetForTest() { main.removeCallbacks(attempt); app = null; shown = false; shows = 0; held = 0; ours = false }
}
