package app.swoop.keyboard

import android.app.Application
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import app.kestrel.core.input.Key
import app.kestrel.core.input.editor.FieldKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * R45-3 (owner 2026-12-06: "it still frequently types one letter when I'm trying to glide type ... basically I am always glide typing, so it shouldn't stop on one letter except if I single tap a letter").
 * Found by reading the touch code: a touch that goes down on a key that is NOT a letter (a digit of the number row, the comma, the full stop, the space bar) was never a glide: it followed the finger from key to key and typed
 * the key under the finger at the lift, which for a word's glide is the word's LAST letter ("one letter"). A thumb that lands a few mm high on a top-row letter lands on the number row (his thumb lands about 9 dp high
 * on average). These tests state what must be true now: such a stroke is a glide as soon as the finger reaches the letters, and every tap still types what it always typed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class StrokeStartTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val dp get() = app.resources.displayMetrics.density

    private class Rec : KeysView.Listener {
        val keys = ArrayList<String>(); val glides = ArrayList<Int>(); val paths = ArrayList<Pair<FloatArray, FloatArray>>(); val notes = ArrayList<IntArray>(); var cursor = 0
        override fun onKey(key: Key) { keys.add(when (key) { is Key.Ch -> key.text; Key.Backspace -> "<bs>"; Key.Shift -> "<shift>"; else -> key.toString() }) }
        override fun onCursor(steps: Int) { cursor += steps }
        override fun onGlideEnd(xs: FloatArray, ys: FloatArray, count: Int) { glides.add(count); paths.add(xs.copyOf(count) to ys.copyOf(count)) }
        override fun onTouchNote(kind: Int, a: Int, b: Int, c: Int) { notes.add(intArrayOf(kind, a, b, c)) }
    }

    private fun view(numberRow: Boolean = true, w: Int = 564): Pair<KeysView, Rec> {
        val v = KeysView(app); val r = Rec(); v.listener = r
        v.setField(FieldKind.TEXT, "⏎"); v.numberRow = numberRow; v.setGlideEnabled(true)
        v.measure(View.MeasureSpec.makeMeasureSpec((w * dp).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        return v to r
    }

    private var clock = 10_000L
    private fun ev(action: Int, x: Float, y: Float) = MotionEvent.obtain(clock, clock, action, x, y, 0).also { clock += 16 }
    private fun down(v: View, p: Pair<Float, Float>) { v.dispatchTouchEvent(ev(MotionEvent.ACTION_DOWN, p.first, p.second)) }
    private fun move(v: View, x: Float, y: Float) { v.dispatchTouchEvent(ev(MotionEvent.ACTION_MOVE, x, y)) }
    private fun up(v: View, x: Float, y: Float) { v.dispatchTouchEvent(ev(MotionEvent.ACTION_UP, x, y)) }
    private fun at(v: KeysView, label: String) = v.centerOf(label) ?: throw AssertionError("no key '$label'")

    /** Draw from [from] through every point of [via] to the last one (each leg in five moves, like a finger), then lift. */
    private fun stroke(v: KeysView, from: Pair<Float, Float>, vararg via: Pair<Float, Float>) {
        down(v, from)
        var cx = from.first; var cy = from.second
        for (p in via) { for (s in 1..5) move(v, cx + (p.first - cx) * s / 5f, cy + (p.second - cy) * s / 5f); cx = p.first; cy = p.second }
        up(v, cx, cy)
    }

    @Test fun aGlideThatStartsOnTheNumberRowIsStillAGlide() {
        val (v, r) = view(numberRow = true)
        stroke(v, at(v, "5"), at(v, "t"), at(v, "h"), at(v, "e"))
        assertEquals("one glide", 1, r.glides.size)
        assertTrue("no letter or digit typed: ${r.keys}", r.keys.isEmpty())
    }

    @Test fun aGlideThatStartsOnTheNumberRowReportsOnlyThePartOnTheLetters() {
        val (v, r) = view(numberRow = true)
        val digit = v.boxForTest("5")!!; val letters = v.boxForTest("t")!!
        stroke(v, at(v, "5"), at(v, "t"), at(v, "h"), at(v, "e"))
        assertEquals(1, r.paths.size)
        val (xs, ys) = r.paths[0]
        assertTrue("the first reported point is on the letters, not on the number row (y=${ys[0]}, digit row bottom ${digit.bottom}, letter row top ${letters.top})", ys[0] >= (digit.bottom + letters.top) / 2f)
    }

    @Test fun aTapOnADigitStillTypesTheDigit() {
        val (v, r) = view(numberRow = true)
        val (x, y) = at(v, "5"); down(v, x to y); up(v, x, y)
        assertEquals(listOf("5"), r.keys); assertTrue(r.glides.isEmpty())
    }

    @Test fun aDigitTapThatRollsAFewDpStillTypesTheDigit() {
        val (v, r) = view(numberRow = true)
        val (x, y) = at(v, "5"); down(v, x to y); move(v, x + 3 * dp, y + 2 * dp); move(v, x + 4 * dp, y + 3 * dp); up(v, x + 4 * dp, y + 3 * dp)
        assertEquals(listOf("5"), r.keys); assertTrue(r.glides.isEmpty())
    }

    @Test fun aDigitPressSlidOffOntoTheNextDigitStillTypesNothingExtra() {
        val (v, r) = view(numberRow = true)
        stroke(v, at(v, "5"), at(v, "6"))                      // along the number row (never reaches a letter): the key under the finger at the lift, as before
        assertTrue("no glide along the number row", r.glides.isEmpty())
        assertEquals(1, r.keys.size)
    }

    @Test fun aGlideThatStartsOnTheFullStopIsStillAGlide() {
        val (v, r) = view(numberRow = false)
        stroke(v, at(v, "."), at(v, "l"), at(v, "o"), at(v, "p"))
        assertEquals("one glide", 1, r.glides.size)
        assertTrue("no key typed: ${r.keys}", r.keys.isEmpty())
    }

    @Test fun aGlideThatStartsOnTheSpaceBarAndGoesUpOntoTheLettersIsAGlide() {
        val (v, r) = view(numberRow = false)
        val (sx, sy) = at(v, "space")
        stroke(v, sx - 60 * dp to sy, at(v, "b"), at(v, "u"), at(v, "t"))
        assertEquals("one glide", 1, r.glides.size)
        assertTrue("no space typed: ${r.keys}", r.keys.isEmpty())
    }

    @Test fun aGlideThatLandsOnTheSpaceBarRightBelowItsFirstLetterIsAGlide() {
        val (v, r) = view(numberRow = false)
        val b = at(v, "b"); val (_, sy) = at(v, "space")
        stroke(v, b.first to sy, at(v, "b"), at(v, "a"), at(v, "d"))                        // "bad" drawn from just under the b
        assertEquals("one glide", 1, r.glides.size)
        assertTrue("no space typed and the cursor stayed: ${r.keys} ${r.cursor}", r.keys.isEmpty() && r.cursor == 0)
        val (xs, ys) = r.paths[0]
        val box = v.boxForTest("b")!!
        assertTrue("it starts on the b (y=${ys[0]}, b box ${box.top}..${box.bottom})", ys[0] <= box.bottom + 1f)
    }

    @Test fun aSlideAlongTheSpaceBarStillMovesTheCursor() {
        val (v, r) = view(numberRow = false)
        val (sx, sy) = at(v, "space")
        stroke(v, sx to sy, sx + 40 * dp to sy, sx + 90 * dp to sy)
        assertTrue("the cursor moved: ${r.cursor}", r.cursor > 0); assertTrue(r.glides.isEmpty()); assertFalse(r.keys.contains(" "))
    }

    @Test fun aTapOnTheSpaceBarStillTypesASpace() {
        val (v, r) = view(numberRow = false)
        val (x, y) = at(v, "space"); down(v, x to y); up(v, x, y)
        assertEquals(listOf(" "), r.keys)
    }

    @Test fun aStrokeFromTheEraseKeyOntoTheLettersIsNotAGlide() {
        val (v, r) = view(numberRow = false)
        val bs = v.centerOfKeyForTest(Key.Backspace)
        assertNotNull(bs)
        stroke(v, bs!!, at(v, "l"), at(v, "k"))
        assertTrue("erase never starts a glide", r.glides.isEmpty())
    }

    @Test fun aGlideThatStartsOnALetterIsUnchanged() {
        val (v, r) = view(numberRow = true)
        stroke(v, at(v, "t"), at(v, "h"), at(v, "e"))
        assertEquals(1, r.glides.size); assertTrue(r.keys.isEmpty())
    }

    @Test fun aGlideThatStartsHighOnATopRowLetterAndSlipsIntoTheNumberRowIsStillAGlide() {
        val (v, r) = view(numberRow = true)
        val box = v.boxForTest("t")!!; val top = box.top - 3 * dp                    // 3 dp above the top row's key: in the gap under the number row
        stroke(v, ((box.left + box.right) / 2) to top, at(v, "h"), at(v, "e"))
        assertEquals(1, r.glides.size); assertTrue("typed ${r.keys}", r.keys.isEmpty())
    }
}
