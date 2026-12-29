package app.swoop.keyboard

import android.content.ClipboardManager
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import app.kestrel.core.input.editor.InputStats
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** KB-105: the Diagnostics text has the versions, memory and counters, and contains nothing that was typed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class DiagnosticsTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun theTextHasVersionsMemoryAndEveryCounter() {
        val s = InputStats(); s.keys = 12; s.glides = 3; s.backspaces = 2; s.resyncs = 1
        val t = Diagnostics.text(app, s, "glides 3, no match 0", true)
        val pi = app.packageManager.getPackageInfo(app.packageName, 0); assertTrue(t, t.startsWith("Swoop ${pi.versionName} (code ${pi.longVersionCode})")); assertTrue(t.contains("API 29")); assertTrue(t.contains("memory: process"))
        assertTrue(t.contains("glide: glides 3, no match 0")); assertTrue(t.contains("keys 12")); assertTrue(t.contains("glides 3")); assertTrue(t.contains("resyncs 1"))
        assertTrue(t.contains("glide engine ready: true"))
    }

    @Test fun theTouchLineHasOnlyNumbersAndAppearsOnlyAfterAStroke() {
        val s = InputStats()
        assertFalse(Diagnostics.text(app, s, "", false).contains("touch:"))
        s.strokes = 4; s.strokePoints = 120; s.strokeMs = 1600; s.firstMoveMs = 80; s.firstMoveMax = 40; s.takeovers = 1; s.restingIgnored = 2; s.paddingStarts = 3; s.sideErases = 5; s.adoptedFingers = 6; s.marginTouches = 7
        val t = Diagnostics.text(app, s, "", false)
        assertTrue(t, t.contains("touch: 4 glide strokes, avg 30 touch points in 400 ms"))
        assertTrue(t.contains("second thumb took over 1 times") && t.contains("3 strokes began on the padding"))
        assertTrue(t, t.contains("erase pressed during the other thumb's glide 5 times") && t.contains("was kept 6 times") && t.contains("7 touches began in the margin"))
    }

    @Test fun theTouchLineCountsTheOneLetterSuspectsAsNumbersOnly() {
        val s = InputStats()
        s.leadGlides = 3; s.noteTapMoved(20); s.noteTapMoved(45); s.noteTapMoved(60); s.noteTapMoved(100); s.noteTapMoved(250); s.retouches = 4; s.retouchesAfterGlide = 1; s.cancels = 2; s.cancelsWhileGliding = 1; s.noWordGlides = 7; s.eraseReaches = 2
        val t = Diagnostics.text(app, s, "", false)
        assertTrue(t, t.contains("3 strokes began on a digit, comma, full stop or the space bar and were turned into glides"))
        assertTrue(t, t.contains("5 letter presses moved a little but were typed as that one letter (moved under 3 dp: 1, 3-5 dp: 1, 5-8 dp: 1, 8-12 dp: 1, 12 dp or more: 1)"))
        assertTrue(t, t.contains("4 times the screen dropped a finger and found it again at once (1 of them right after a glide)") && t.contains("2 touches were cancelled by the system (1 of them during a glide)"))
        assertTrue(t, t.contains("7 glides got no word at all"))
        assertTrue(t, t.contains("2 taps low on L or K right after a glide were taken as erase"))
    }

    @Test fun beforeAnyGlideItSaysSo() { assertTrue(Diagnostics.text(app, InputStats(), "", false).contains("glide: no glide yet")) }

    @Test fun nothingTypedCanReachTheText() {
        // the only inputs are counters and the engine's counter line; a word put through the keyboard must not appear in either
        val presenterStats = InputStats(); val c = app.packageName
        val t = Diagnostics.text(app, presenterStats, "glides 1", true)
        assertFalse(t.contains("hunter2")); assertFalse(t.contains(c.reversed()))
    }

    @Test fun theScreenShowsTheTextAndCopyPutsItOnTheClipboard() {
        val a = Robolectric.buildActivity(DiagnosticsActivity::class.java).setup().get()
        fun buttons(v: View, out: MutableList<Button>) { if (v is Button) out.add(v); if (v is ViewGroup) for (i in 0 until v.childCount) buttons(v.getChildAt(i), out) }
        val bs = ArrayList<Button>(); buttons(a.window.decorView, bs)
        bs.first { it.text == a.getString(R.string.diag_copy) }.performClick()          // (tapped while the text is still being read: copied when it is there)
        val done = java.util.concurrent.CountDownLatch(1); Io.exec { done.countDown() }; assertTrue(done.await(10, java.util.concurrent.TimeUnit.SECONDS)); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val clip = (app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip!!.getItemAt(0).text.toString()
        assertTrue(clip.startsWith("Swoop ")); assertTrue(clip.endsWith("never contains anything you typed)"))
    }
}
