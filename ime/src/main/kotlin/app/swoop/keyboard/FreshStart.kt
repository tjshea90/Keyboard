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
        if (SpeedUp.needed(app)) SpeedUp.afterUpdate(app, goAsync()) { compiled -> if (compiled) FreshStart.want(app) }
    }
}

/**
 * One restart of the keyboard's process, asked for after [SpeedUp] compiled the app. It waits until nobody sees the keyboard or one of its screens, so nothing disappears under a finger; everything
 * learned was saved when the keyboard went away. Android starts the keyboard again by itself, about a second later, as it does after every update.
 */
object FreshStart {
    private const val QUIET_MS = 4_000L
    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    private var shown = false
    private val attempt = Runnable { attempt() }
    /** What Android thinks of this process, and how it ends (tests put their own here). */
    internal var importance: () -> Int = { ActivityManager.RunningAppProcessInfo().also { ActivityManager.getMyMemoryState(it) }.importance }
    internal var end: () -> Unit = { Process.killProcess(Process.myPid()) }

    /** Any thread. */
    fun want(context: Context) { main.post { app = context.applicationContext; look() } }

    /** The keyboard came on the screen or went away (UI thread). */
    fun keyboardShown(on: Boolean) { shown = on; look() }

    private fun look() { main.removeCallbacks(attempt); if (app != null && !shown) main.postDelayed(attempt, QUIET_MS) }

    private fun attempt() {
        val c = app ?: return
        if (shown) return                                       // the next time the keyboard goes away
        if (importance() < ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE) { main.postDelayed(attempt, QUIET_MS * 5); return }      // one of our screens is open (a hidden keyboard counts as VISIBLE at most)
        app = null
        CrashGuard(FileStore(File(c.filesDir, "crash_guard.txt")), { SystemClock.elapsedRealtime() }).healthy()       // a start on purpose is not a crash
        Log.i("SpeedUp", "fresh start with the compiled code")
        Io.exec { end() }                                       // after everything that still waits to be written
    }

    internal fun resetForTest() { main.removeCallbacks(attempt); app = null; shown = false }
}
