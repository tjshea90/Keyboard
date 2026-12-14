package app.swoop.keyboard

import android.app.Application
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import app.kestrel.core.input.Key
import app.kestrel.core.input.editor.FieldKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** R58 (owner 2026-12-14): right after a glided word, a thumb that reaches for erase and lands low on L or K types erase; everything else stays as it was. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class EraseReachTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val dp get() = app.resources.displayMetrics.density

    private class Rec : KeysView.Listener {
        val keys = ArrayList<String>(); var glides = 0
        override fun onKey(key: Key) { keys.add(when (key) { is Key.Ch -> key.text; Key.Backspace -> "<bs>"; else -> key.toString() }) }
        override fun onCursor(steps: Int) {}
        override fun onGlideEnd(xs: FloatArray, ys: FloatArray, count: Int) { glides++ }
    }

    private fun view(w: Int = 564): Pair<KeysView, Rec> {
        val v = KeysView(app); val r = Rec(); v.listener = r
        v.setField(FieldKind.TEXT, "⏎")
        v.setGlideEnabled(true)                                         // (glide typing on, as on the tablet: a tap is still a tap)
        v.measure(View.MeasureSpec.makeMeasureSpec((w * dp).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        return v to r
    }
    private fun ev(action: Int, x: Float, y: Float) = SystemClock.uptimeMillis().let { MotionEvent.obtain(it, it, action, x, y, 0) }
    private fun tap(v: View, x: Float, y: Float) { v.dispatchTouchEvent(ev(MotionEvent.ACTION_DOWN, x, y)); v.dispatchTouchEvent(ev(MotionEvent.ACTION_UP, x, y)) }
    private fun advance(ms: Long) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)) }
    private fun lowOn(v: KeysView, label: String) = v.boxForTest(label)!!.let { it.centerX() to it.bottom - 2f }

    @Test fun aTapLowOnLRightAfterAGlideIsErase() {
        for (w in intArrayOf(320, 564, 916)) {
            val (v, r) = view(w); v.armEraseReach()
            val (x, y) = lowOn(v, "l"); tap(v, x, y)
            assertEquals("at $w dp", listOf("<bs>"), r.keys)
        }
    }

    @Test fun theSameTapWithoutAGlideBeforeItIsL() {
        val (v, r) = view(); val (x, y) = lowOn(v, "l"); tap(v, x, y)
        assertEquals(listOf("l"), r.keys)
    }

    @Test fun theUpperHalfOfLIsAlwaysL() {
        val (v, r) = view(); v.armEraseReach()
        val b = v.boxForTest("l")!!; tap(v, b.centerX(), b.centerY() - 2f)
        assertEquals(listOf("l"), r.keys)
    }

    @Test fun aGlideThatStartsLowOnLIsStillAGlide() {
        val (v, r) = view(); v.armEraseReach()
        val (x, y) = lowOn(v, "l"); val o = v.boxForTest("o")!!; val i = v.boxForTest("i")!!
        v.dispatchTouchEvent(ev(MotionEvent.ACTION_DOWN, x, y))
        for (s in 1..8) { v.dispatchTouchEvent(ev(MotionEvent.ACTION_MOVE, x + (o.centerX() - x) * s / 8f, y + (o.centerY() - y) * s / 8f)); advance(8) }
        for (s in 1..8) { v.dispatchTouchEvent(ev(MotionEvent.ACTION_MOVE, o.centerX() + (i.centerX() - o.centerX()) * s / 8f, o.centerY())); advance(8) }
        v.dispatchTouchEvent(ev(MotionEvent.ACTION_UP, i.centerX(), i.centerY()))
        assertEquals(1, r.glides); assertFalse("a glide is never turned into erase", r.keys.contains("<bs>"))
    }

    @Test fun onlyTheFirstTouchAfterTheGlideCanReach() {
        val (v, r) = view(); v.armEraseReach()
        val a = v.boxForTest("a")!!; tap(v, a.centerX(), a.centerY())
        val (x, y) = lowOn(v, "l"); tap(v, x, y)
        assertEquals(listOf("a", "l"), r.keys)
    }

    @Test fun theReachEndsAfterAFewSeconds() {
        val (v, r) = view(); v.armEraseReach(); advance(KeysView.ERASE_REACH_MS + 100)
        val (x, y) = lowOn(v, "l"); tap(v, x, y)
        assertEquals(listOf("l"), r.keys)
    }

    @Test fun theSettingTurnsItOff() {
        val (v, r) = view(); v.eraseReachOn = false; v.armEraseReach()
        val (x, y) = lowOn(v, "l"); tap(v, x, y)
        assertEquals(listOf("l"), r.keys)
    }

    @Test fun keysFartherAwayAndMBesideEraseAreNeverChanged() {
        for (label in listOf("m", "j", "h")) {
            val (v, r) = view(); v.armEraseReach()
            val b = v.boxForTest(label)!!; tap(v, b.right - 2f, b.bottom - 2f)
            assertEquals(listOf(label), r.keys)
        }
        val (v, r) = view(); v.armEraseReach()
        val k = v.boxForTest("k")!!; tap(v, k.left + 2f, k.bottom - 2f)
        assertEquals("the far side of K stays K", listOf("k"), r.keys)
    }

    @Test fun theRightSideOfKLowDownIsErase() {
        val (v, r) = view(); v.armEraseReach()
        val k = v.boxForTest("k")!!; tap(v, k.right - 2f, k.bottom - 2f)
        assertEquals(listOf("<bs>"), r.keys)
    }
}
