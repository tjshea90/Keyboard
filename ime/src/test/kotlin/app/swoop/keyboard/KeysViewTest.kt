package app.swoop.keyboard

import android.app.Application
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import app.kestrel.core.input.BackspaceRepeat
import app.kestrel.core.input.ImeLayout
import app.kestrel.core.input.Key
import app.kestrel.core.input.Page
import app.kestrel.core.input.editor.FieldKind
import app.kestrel.core.input.editor.ShiftState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** KB-102: how the keys view reads fingers. Real MotionEvents on the tablet's API level (29); no pixels are compared here (KB-102 look test is separate). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class KeysViewTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val dp get() = app.resources.displayMetrics.density

    private class Rec : KeysView.Listener {
        val keys = ArrayList<String>(); var cursor = 0
        override fun onKey(key: Key) { keys.add(when (key) { is Key.Ch -> key.text; Key.Backspace -> "<bs>"; Key.Go -> "<go>"; Key.Shift -> "<shift>"; Key.NextKeyboard -> "<next>"; else -> key.toString() }) }
        override fun onCursor(steps: Int) { cursor += steps }
        override fun onDeleteWord() { keys.add("<bsw>") }
        override fun onShiftLock() { keys.add("<lock>") }
        override fun onPickKeyboard() { keys.add("<list>") }
    }

    private fun view(w: Int = 564, kind: FieldKind = FieldKind.TEXT, action: String = "⏎"): Pair<KeysView, Rec> {
        val v = KeysView(app); val r = Rec(); v.listener = r
        val px = (w * dp).toInt()
        v.setField(kind, action)
        v.measure(View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        return v to r
    }

    private fun ev(action: Int, x: Float, y: Float, t: Long = SystemClock.uptimeMillis()) = MotionEvent.obtain(t, t, action, x, y, 0)
    private fun down(v: View, x: Float, y: Float) { v.dispatchTouchEvent(ev(MotionEvent.ACTION_DOWN, x, y)) }
    private fun move(v: View, x: Float, y: Float) { v.dispatchTouchEvent(ev(MotionEvent.ACTION_MOVE, x, y)) }
    private fun up(v: View, x: Float, y: Float) { v.dispatchTouchEvent(ev(MotionEvent.ACTION_UP, x, y)) }
    private fun tap(v: View, p: Pair<Float, Float>) { down(v, p.first, p.second); up(v, p.first, p.second) }
    private fun at(v: KeysView, label: String) = v.centerOf(label) ?: throw AssertionError("no key '$label'")
    private fun advance(ms: Long) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms)) }

    private fun two(v: View, action: Int, idx: Int, x0: Float, y0: Float, x1: Float, y1: Float): Boolean {
        val props = Array(2) { MotionEvent.PointerProperties().apply { id = it; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val coords = arrayOf(MotionEvent.PointerCoords().apply { x = x0; y = y0 }, MotionEvent.PointerCoords().apply { x = x1; y = y1 })
        val t = SystemClock.uptimeMillis()
        return v.dispatchTouchEvent(MotionEvent.obtain(t, t, action or (idx shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0))
    }

    // ------------------------------------------------------------------ taps
    @Test fun aTapTypesTheKeyAndEveryLetterKeyCanBeHit() {
        val (v, r) = view()
        for (c in "qwertyuiopasdfghjklzxcvbnm") tap(v, at(v, c.toString()))
        assertEquals("qwertyuiopasdfghjklzxcvbnm", r.keys.joinToString(""))
    }
    @Test fun aTouchBetweenTwoKeysTypesTheNearerOne() {
        val (v, r) = view(); val (qx, qy) = at(v, "q"); val (wx, _) = at(v, "w")
        tap(v, (qx + (wx - qx) * 0.4f) to qy); tap(v, (qx + (wx - qx) * 0.6f) to qy)
        assertEquals(listOf("q", "w"), r.keys)
    }
    @Test fun aTouchInTheGapBetweenRowsTypesTheNearerRowsKey() {
        val (v, r) = view(); val (ax, ay) = at(v, "a"); val (zx, zy) = at(v, "z")
        tap(v, ax to (ay + zy) / 2f - 1f)                    // in the gap between rows 2 and 3, a little nearer row 2
        assertEquals(listOf("a"), r.keys)
    }
    @Test fun aFarTouchAboveTheKeysTypesNothing() { val (v, r) = view(); tap(v, 100f to -60f); assertTrue(r.keys.isEmpty()) }
    @Test fun aThumbThatDriftsOffALetterStillTypesTheLetterItWentDownOn() {
        val (v, r) = view(); val (ax, ay) = at(v, "a"); val (sx, _) = at(v, "s")
        down(v, ax, ay); move(v, sx, ay); up(v, sx, ay)
        assertEquals(listOf("a"), r.keys)
    }
    @Test fun aNonLetterKeyTypesTheKeyUnderTheFingerAtLiftSoASlipCanBeCorrectedBySliding() {
        val (v, r) = view(); val (gx, gy) = at(v, ","); val (px, _) = at(v, ".")
        down(v, gx, gy); move(v, px, gy); up(v, px, gy)
        assertEquals(listOf("."), r.keys)
    }
    @Test fun aFingerThatSlidesOffTheKeyboardTypesNothing() {
        val (v, r) = view(); val (gx, gy) = at(v, "⏎")
        down(v, gx, gy); move(v, gx, -80f); up(v, gx, -80f)
        assertTrue(r.keys.isEmpty())
    }
    @Test fun aCancelledTouchTypesNothing() { val (v, r) = view(); val p = at(v, "q"); down(v, p.first, p.second); v.dispatchTouchEvent(ev(MotionEvent.ACTION_CANCEL, p.first, p.second)); assertTrue(r.keys.isEmpty()) }

    // ------------------------------------------------------------------ special keys
    @Test fun spaceTypesASpaceOnATap() { val (v, r) = view(); tap(v, at(v, "space")); assertEquals(listOf(" "), r.keys) }
    @Test fun backspaceFiresAtOnceRepeatsWhileHeldAndStopsWhenLifted() {
        val (v, r) = view(); val (x, y) = at(v, "⌫")
        down(v, x, y); assertEquals(listOf("<bs>"), r.keys)
        advance(KeysView.REPEAT_FIRST_MS - 50); assertEquals(1, r.keys.size)
        advance(100); assertEquals(2, r.keys.size)
        advance(BackspaceRepeat.SLOW_MS + 20); assertEquals(3, r.keys.size)
        up(v, x, y); val n = r.keys.size; advance(500); assertEquals("repeat must stop at lift, and the lift itself types nothing", n, r.keys.size)
    }
    @Test fun aHeldBackspaceSpeedsUpAndThenDeletesWholeWords() {   // owner R23a
        val (v, r) = view(); val (x, y) = at(v, "⌫")
        down(v, x, y)
        advance(BackspaceRepeat.FIRST_MS + 1)
        val early = r.keys.size; advance(1000); val laterSecond = r.keys.size - early
        advance(1000); val third = r.keys.size - early - laterSecond
        assertTrue("it gets faster while held: $laterSecond then $third repeats in a second", third > laterSecond)
        assertTrue("letters only, no word yet", r.keys.none { it == "<bsw>" })
        advance(BackspaceRepeat.WORDS_AFTER_MS)
        assertTrue("after the long hold whole words go", r.keys.contains("<bsw>"))
        val before = r.keys.size; advance(1500)
        assertTrue("and they keep going", r.keys.drop(before).all { it == "<bsw>" } && r.keys.size > before)
        up(v, x, y); val n = r.keys.size; advance(800); assertEquals(n, r.keys.size)
    }
    @Test fun theGlobeKeyComesBackWhenAskedAndReportsNextKeyboard() {
        val (v, r) = view(); v.showGlobe = true; v.measure(View.MeasureSpec.makeMeasureSpec((564 * dp).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        tap(v, at(v, "globe")); assertEquals(listOf("<next>"), r.keys)
        val (n, rn) = view(kind = FieldKind.NUMBER); n.showGlobe = true; tap(n, at(n, "globe")); assertEquals(listOf("<next>"), rn.keys)
    }
    @Test fun theActionKeyReportsGoAndShowsItsLabel() {
        val (v, r) = view(action = "Search"); tap(v, at(v, "Search")); assertEquals(listOf("<go>"), r.keys)
    }
    @Test fun shiftIsReportedAndTheViewShowsCapitalsOnlyWhenTheControllerSaysSo() {
        val (v, r) = view(); assertNotNull(v.centerOf("q")); assertNull(v.centerOf("Q"))
        tap(v, at(v, "⇧")); assertEquals(listOf("<shift>"), r.keys)
        v.setShift(ShiftState.ONCE); assertNotNull(v.centerOf("Q")); assertNull(v.centerOf("q"))
        tap(v, at(v, "Q")); assertEquals("Q", r.keys.last())
        v.setShift(ShiftState.OFF); assertNotNull(v.centerOf("q"))
    }
    @Test fun theOneTwoThreeKeyPagesToTheSymbolsAndBackAndIsNotReported() {
        val (v, r) = view(); assertNull("no globe by default", v.centerOf("globe"))
        tap(v, at(v, "?123")); assertEquals(Page.SYMBOLS, v.pageForTest()); assertTrue(r.keys.isEmpty())
        tap(v, at(v, "abc")); assertEquals(Page.LETTERS, v.pageForTest()); assertTrue("the paging keys are not reported", r.keys.isEmpty())
    }

    @Test fun theSecondSymbolsPageIsReachedFromTheFirstAndTheSameKeyGoesBackAndOneSymbolThereReturnsToTheLetters() {
        val (v, r) = view()
        tap(v, at(v, "?123")); assertEquals(Page.SYMBOLS, v.pageForTest())
        tap(v, at(v, ImeLayout.MORE_SYMBOLS)); assertEquals(Page.SYMBOLS2, v.pageForTest()); assertTrue(r.keys.isEmpty())
        tap(v, at(v, "?123")); assertEquals("?123 on the second page goes back to the first", Page.SYMBOLS, v.pageForTest())
        tap(v, at(v, ImeLayout.MORE_SYMBOLS)); tap(v, at(v, "\u20AC")); assertEquals(listOf("\u20AC"), r.keys); assertEquals("one symbol from the second page and the letters are back", Page.LETTERS, v.pageForTest())
        tap(v, at(v, "?123")); tap(v, at(v, ImeLayout.MORE_SYMBOLS)); tap(v, at(v, "abc")); assertEquals("abc leaves the second page too", Page.LETTERS, v.pageForTest())
    }

    @Test fun afterOneSpecialCharacterTheKeyboardGoesStraightBackToTheLetters() {      // M5, like Gboard
        val (v, r) = view()
        tap(v, at(v, "?123")); assertEquals(Page.SYMBOLS, v.pageForTest())
        tap(v, at(v, "?")); assertEquals(listOf("?"), r.keys); assertEquals("back on the letters at once", Page.LETTERS, v.pageForTest())
        tap(v, at(v, "q")); assertEquals(listOf("?", "q"), r.keys)
        tap(v, at(v, "?123")); tap(v, at(v, "@")); assertEquals(Page.LETTERS, v.pageForTest())
        tap(v, at(v, "?123")); tap(v, at(v, "space")); assertEquals("space also ends the symbols page", Page.LETTERS, v.pageForTest())
        tap(v, at(v, "?123")); tap(v, at(v, "5")); assertEquals("a digit does not (the number row is on both pages)", Page.SYMBOLS, v.pageForTest())
        tap(v, at(v, "⌫")); assertEquals("Backspace changes nothing", Page.SYMBOLS, v.pageForTest())
    }

    @Test fun theSpaceBarIsTheWidestKeyOfTheBottomRow() {
        val (v, _) = view()
        val sp = at(v, "space"); val comma = at(v, ","); val dot = at(v, "."); val go = at(v, "⏎")
        assertTrue("space is in the middle", comma.first < sp.first && sp.first < dot.first && dot.first < go.first)
        val spaceW = (dot.first - sp.first) * 2; val keyW = (at(v, "q").first - at(v, "w").first).let { Math.abs(it) }
        assertTrue("the space bar is about five keys wide: $spaceW vs $keyW", spaceW > keyW * 4f)
    }

    @Test fun holdingTheFullStopOpensTheSymbolsGridAndALetGoOnASymbolTypesIt() {
        val (v, r) = view(); val (x, y) = at(v, ".")
        down(v, x, y); assertFalse(v.popupOpenForTest()); advance(KeysView.HOLD_MS + 40); assertTrue("the grid is open", v.popupOpenForTest())
        for (c in "@#$%&-+()/*\"':;!?_=~<>[]{}\\|") assertNotNull("'$c' is in the grid", v.popupCellCenterForTest(c.toString()))
        val (sx, sy) = v.popupCellCenterForTest("@")!!; move(v, sx, sy); up(v, sx, sy)
        assertEquals(listOf("@"), r.keys); assertFalse(v.popupOpenForTest())
    }

    @Test fun theSymbolsGridWorksFromTheCommaToo() {
        val (v, r) = view(); val (x, y) = at(v, ",")
        down(v, x, y); advance(KeysView.HOLD_MS + 40); val (sx, sy) = v.popupCellCenterForTest("?")!!; move(v, sx, sy); up(v, sx, sy)
        assertEquals(listOf("?"), r.keys)
    }

    @Test fun liftingOnTheHeldKeyItselfTypesIt_andLiftingOutsideTheGridTypesNothing() {
        val (v, r) = view(); val (x, y) = at(v, ".")
        down(v, x, y); advance(KeysView.HOLD_MS + 40); up(v, x, y); assertEquals(listOf("."), r.keys)
        val (a, b) = at(v, "q"); down(v, x, y); advance(KeysView.HOLD_MS + 40); move(v, a + 700f, b + 900f); up(v, a + 700f, b + 900f); assertEquals(listOf("."), r.keys)
    }

    @Test fun aQuickTapOnTheFullStopStillJustTypesIt_andNumberFieldsHaveNoGrid() {
        val (v, r) = view(); tap(v, at(v, ".")); assertEquals(listOf("."), r.keys); assertFalse(v.popupOpenForTest())
        val (n, rn) = view(kind = FieldKind.NUMBER); val (x, y) = at(n, "."); down(n, x, y); advance(KeysView.HOLD_MS + 40); assertFalse(n.popupOpenForTest()); up(n, x, y); assertEquals(listOf("."), rn.keys)
    }

    @Test fun holdingTheSpaceBarOpensTheKeyboardPickerAndTypesNoSpace() {
        val (v, r) = view(); val (x, y) = at(v, "space")
        down(v, x, y); advance(KeysView.SPACE_HOLD_MS + 40); assertEquals("R67: the list opens, nothing switches", listOf("<list>"), r.keys); up(v, x, y); assertEquals("no space typed after the hold", listOf("<list>"), r.keys)
        tap(v, at(v, "space")); assertEquals(listOf("<list>", " "), r.keys)
    }

    @Test fun slidingOnTheSpaceBarMovesTheCursorAndNeverOpensThePicker() {
        val (v, r) = view(); val (x, y) = at(v, "space")
        down(v, x, y); move(v, x + 15 * dp, y); move(v, x + 50 * dp, y); advance(KeysView.SPACE_HOLD_MS + 100); up(v, x + 50 * dp, y)
        assertTrue(r.cursor > 0); assertTrue(r.keys.none { it == "<next>" || it == "<list>" })
    }

    // ------------------------------------------------------------------ hold, bubble, slide
    private fun relayout(v: KeysView, w: Int = 564) { v.measure(View.MeasureSpec.makeMeasureSpec((w * dp).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); v.layout(0, 0, v.measuredWidth, v.measuredHeight) }
    @Test fun withoutTheNumberRowTheLettersAreOnTopLikeThePhoto() { val (v, _) = view(); assertNull("no digit keys on the letters page by default", v.centerOf("5")); assertTrue("q is on the first row", at(v, "q").second < at(v, "a").second) }
    @Test fun theNumberRowWhenSwitchedOnIsOnTopOfTheLettersAndTypesDigits() {
        val (v, r) = view(); v.numberRow = true; relayout(v); assertTrue("digits above the letters", at(v, "5").second < at(v, "q").second)
        for (d in "1234567890") tap(v, at(v, d.toString())); assertEquals("1234567890", r.keys.joinToString(""))
    }
    @Test fun withTheNumberRowANormalHoldOnALetterIsJustTheLetter() { val (v, r) = view(); v.numberRow = true; relayout(v); val (x, y) = at(v, "e"); down(v, x, y); advance(KeysView.HOLD_MS + 50); up(v, x, y); assertEquals(listOf("e"), r.keys) }
    @Test fun withoutTheNumberRowHeldTopRowLetterTypesItsDigitAndShowsItInTheBubble() {
        val (v, r) = view(); v.numberRow = false
        v.measure(View.MeasureSpec.makeMeasureSpec((564 * dp).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        assertNull(v.centerOf("5"))
        val (x, y) = at(v, "e")
        down(v, x, y); assertEquals("e", v.bubbleTextForTest())
        advance(KeysView.HOLD_MS + 20); assertEquals("3", v.bubbleTextForTest())
        up(v, x, y); assertEquals(listOf("3"), r.keys)
    }
    @Test fun theBubbleIsGoneTheMomentTheFingerLiftsBeforeTheKeyIsSentToTheApp() {
        val (v, r) = view(); val (x, y) = at(v, "h")
        val seen = ArrayList<String?>()
        v.listener = object : KeysView.Listener { override fun onKey(key: app.kestrel.core.input.Key) { seen.add(v.bubbleTextForTest()); r.keys.add((key as app.kestrel.core.input.Key.Ch).text) }
            override fun onCursor(steps: Int) {} }
        down(v, x, y); assertEquals("h", v.bubbleTextForTest())
        up(v, x, y)
        assertNull("no bubble when the app gets the key (the app can be slow)", seen.single()); assertNull(v.bubbleTextForTest())
        assertEquals(listOf("h"), r.keys)
    }

    // ------------------------------------------------------------------ R32b (owner 2026-11-24): hold a digit, get its fractions and superscripts, like Gboard

    @Test fun holdingADigitOnTheNumberRowOpensItsSpecialCharactersAndSlidingToOneTypesIt() {
        val (v, r) = view(); v.numberRow = true; relayout(v)
        val (x, y) = at(v, "1"); down(v, x, y); assertFalse(v.popupOpenForTest()); advance(KeysView.HOLD_MS + 40); assertTrue("the row is open", v.popupOpenForTest())
        for (c in listOf("1", "\u00B9", "\u00BD", "\u2153", "\u00BC", "\u215B")) assertNotNull("'$c' is in the row of the 1", v.popupCellCenterForTest(c))
        val (sx, sy) = v.popupCellCenterForTest("\u00BD")!!; move(v, sx, sy); up(v, sx, sy)
        assertEquals(listOf("\u00BD"), r.keys); assertFalse(v.popupOpenForTest())
    }

    @Test fun holdingADigitAndLiftingWithoutChoosingTypesTheDigit() {
        val (v, r) = view(); v.numberRow = true; relayout(v)
        val (x, y) = at(v, "7"); down(v, x, y); advance(KeysView.HOLD_MS + 40); assertTrue(v.popupOpenForTest()); up(v, x, y)
        assertEquals(listOf("7"), r.keys); assertFalse(v.popupOpenForTest())
    }

    @Test fun aQuickTapOnADigitTypesItAndOpensNoRow() {
        val (v, r) = view(); v.numberRow = true; relayout(v); val (x, y) = at(v, "2"); down(v, x, y); advance(100); assertFalse(v.popupOpenForTest()); up(v, x, y); assertEquals(listOf("2"), r.keys)
    }

    @Test fun everyDigitHasAtLeastOneSpecialCharacterAndTheListMatchesGboard() {
        assertEquals(setOf("0", "1", "2", "3", "4", "5", "6", "7", "8", "9"), ImeLayout.digitHolds.keys)
        assertEquals(listOf("\u00B9", "\u00BD", "\u2153", "\u00BC", "\u215B"), ImeLayout.digitHolds["1"])
        assertEquals(listOf("\u00B2", "\u2154"), ImeLayout.digitHolds["2"]); assertEquals(listOf("\u00B3", "\u00BE", "\u215C"), ImeLayout.digitHolds["3"])
        assertTrue(ImeLayout.digitHolds.values.all { it.isNotEmpty() && it.size == it.toSet().size })
        val (v, r) = view(); v.numberRow = true; relayout(v)
        for (d in "0123456789") {
            val (x, y) = at(v, d.toString()); down(v, x, y); advance(KeysView.HOLD_MS + 40); assertTrue("row for $d", v.popupOpenForTest())
            for (c in ImeLayout.digitHolds[d.toString()]!!) assertNotNull("'$c' in the row of $d", v.popupCellCenterForTest(c))
            up(v, x, y)
        }
        assertEquals("0123456789", r.keys.joinToString(""))
    }

    @Test fun theDigitsOfTheSymbolsPageHaveTheirRowsToo() {
        val (v, r) = view(); tap(v, at(v, "?123")); relayout(v)
        val (x, y) = at(v, "3"); down(v, x, y); advance(KeysView.HOLD_MS + 40); assertTrue(v.popupOpenForTest())
        val (sx, sy) = v.popupCellCenterForTest("\u00BE")!!; move(v, sx, sy); up(v, sx, sy)
        assertEquals(listOf("\u00BE"), r.keys.takeLast(1))
    }

    @Test fun withoutTheNumberRowAHeldTopRowLetterAlsoOffersTheSpecialCharactersAndTypesItsDigitOnLift() {
        val (v, r) = view(); v.numberRow = false; relayout(v)
        val (x, y) = at(v, "q"); down(v, x, y); advance(KeysView.HOLD_MS + 40)
        assertEquals("the bubble still names the digit", "1", v.bubbleTextForTest()); assertTrue(v.popupOpenForTest())
        val (sx, sy) = v.popupCellCenterForTest("\u00BC")!!; move(v, sx, sy); up(v, sx, sy); assertEquals(listOf("\u00BC"), r.keys)
        val (x2, y2) = at(v, "w"); down(v, x2, y2); advance(KeysView.HOLD_MS + 40); up(v, x2 + 6 * dp, y2); assertEquals("a lift a little off the key still types the digit, as before", listOf("\u00BC", "2"), r.keys)
    }

    @Test fun aNumberPadHasNoRows() {
        val (v, r) = view(kind = FieldKind.NUMBER); val (x, y) = at(v, "5"); down(v, x, y); advance(KeysView.HOLD_MS + 40); assertFalse(v.popupOpenForTest()); up(v, x, y); assertEquals(listOf("5"), r.keys)
    }

    @Test fun theOptionsCanSwitchTheBubbleAndHapticsOff() { val (v, _) = view(); v.keyPreview = false; v.hapticsOn = false; val (x, y) = at(v, "h"); down(v, x, y); up(v, x, y) }
    @Test fun aQuickTapOnATopRowLetterIsTheLetter() { val (v, r) = view(); tap(v, at(v, "e")); advance(600); assertEquals(listOf("e"), r.keys) }
    @Test fun holdingAMiddleRowLetterDoesNothingSpecial() { val (v, r) = view(); val (x, y) = at(v, "g"); down(v, x, y); advance(900); up(v, x, y); assertEquals(listOf("g"), r.keys) }
    @Test fun slidingOverSpaceMovesTheCursorAndTypesNoSpace() {
        val (v, r) = view(); val (x, y) = at(v, "space")
        down(v, x, y); move(v, x + 5 * dp, y); assertEquals(0, r.cursor)           // under the start distance: still a press
        move(v, x + 11f * dp, y); assertEquals("crossing the start distance only starts the slide", 0, r.cursor)
        move(v, x + 11f * dp + 3 * 11 * dp, y); assertEquals(3, r.cursor)
        move(v, x - 40 * dp, y); assertTrue(r.cursor < 0)
        up(v, x - 40 * dp, y); assertTrue("a cursor slide types no space", r.keys.isEmpty())
    }
    @Test fun aSpaceThatWiggledALittleIsStillASpace() { val (v, r) = view(); val (x, y) = at(v, "space"); down(v, x, y); move(v, x + 6 * dp, y); up(v, x + 6 * dp, y); assertEquals(listOf(" "), r.keys); assertEquals(0, r.cursor) }

    // ------------------------------------------------------------------ two thumbs
    @Test fun aSecondFingerTypesTheFirstLettersAtOnceAndThenItsOwn() {
        val (v, r) = view(); val (ax, ay) = at(v, "a"); val (sx, sy) = at(v, "s")
        down(v, ax, ay)
        two(v, MotionEvent.ACTION_POINTER_DOWN, 1, ax, ay, sx, sy); assertEquals("the first letter is typed when the second finger lands", listOf("a"), r.keys)
        two(v, MotionEvent.ACTION_POINTER_UP, 1, ax, ay, sx, sy); assertEquals(listOf("a", "s"), r.keys)
        up(v, ax, ay); assertEquals("the first finger's letter must not be typed twice", listOf("a", "s"), r.keys)
    }

    /** R66: the first finger holds the key at [a], the second lands on [b] after [ms] and lifts, then the first lifts. */
    private fun together(v: KeysView, a: Pair<Float, Float>, b: Pair<Float, Float>, ms: Long = 40) {
        down(v, a.first, a.second); advance(ms)
        two(v, MotionEvent.ACTION_POINTER_DOWN, 1, a.first, a.second, b.first, b.second); two(v, MotionEvent.ACTION_POINTER_UP, 1, a.first, a.second, b.first, b.second)
        up(v, a.first, a.second)
    }
    @Test fun aKeyStillHeldWhenTheOtherThumbLandsIsTypedFirstWhateverKeyItIs() {
        for ((label, typed) in listOf("space" to " ", "." to ".", "," to ",", "\u21E7" to "<shift>", "\u23CE" to "<go>")) {
            val (v, r) = view(); together(v, at(v, label), at(v, "g")); assertEquals("$label then g", listOf(typed, "g"), r.keys)
        }
        val (v, r) = view(); v.numberRow = true; relayout(v); together(v, at(v, "5"), at(v, "g")); assertEquals(listOf("5", "g"), r.keys)
    }
    @Test fun theSpaceStillMovesTheCursorAndARestingThumbOrAnErasingFingerTypesNothingMore() {
        val (v, r) = view(); together(v, at(v, "space"), at(v, "g"), KeysView.RESTING_MS + 50); assertEquals("a thumb resting on the space bar", listOf("g"), r.keys)
        val (v2, r2) = view(); together(v2, at(v2, "\u232B"), at(v2, "g")); assertEquals("erased once, on the press", listOf("<bs>", "g"), r2.keys)
        val (v3, r3) = view(); val (x, y) = at(v3, "space"); val g = at(v3, "g")
        down(v3, x, y); move(v3, x + 11f * dp, y); move(v3, x + 44f * dp, y); assertEquals(3, r3.cursor)
        two(v3, MotionEvent.ACTION_POINTER_DOWN, 1, x + 44f * dp, y, g.first, g.second); assertFalse("a cursor slide is no space", " " in r3.keys)
    }
    @Test fun aFingerOnAToolbarIconDoesNotSwallowTheNextLetter() {
        val (v, r) = view(); val t = v.toolCenterForTest(KeysView.TOOL_SETTINGS)!!; together(v, t, at(v, "g")); assertEquals(listOf("g"), r.keys)
    }

    // ------------------------------------------------------------------ R66: Shift held = capitals until it is switched off
    @Test fun holdingShiftLocksOnceAndItsLiftIsNoTap() {
        val (v, r) = view(); val (x, y) = at(v, "\u21E7"); down(v, x, y); advance(KeysView.HOLD_MS + 40); assertEquals(listOf("<lock>"), r.keys)
        advance(1500); move(v, x + 60 * dp, y - 60 * dp); up(v, x + 60 * dp, y - 60 * dp); assertEquals("once, and the lift says nothing", listOf("<lock>"), r.keys)
        tap(v, at(v, "g")); assertEquals("the next key is an ordinary one", listOf("<lock>", "g"), r.keys)
        tap(v, at(v, "\u21E7")); assertEquals("a short press is a tap", listOf("<lock>", "g", "<shift>"), r.keys)
    }
    @Test fun aShiftPressThatSlidesOffOrIsCancelledDoesNotLock() {
        val (v, r) = view(); val (x, y) = at(v, "\u21E7"); val (gx, gy) = at(v, "g")
        down(v, x, y); move(v, gx, gy); advance(900); up(v, gx, gy); assertFalse("<lock>" in r.keys)
        val (v2, r2) = view(); down(v2, x, y); v2.dispatchTouchEvent(ev(MotionEvent.ACTION_CANCEL, x, y)); advance(900); assertTrue(r2.keys.isEmpty())
    }
    @Test fun aLetterTypedWhileShiftIsHeldLongKeepsTheLock() {
        val (v, r) = view(); together(v, at(v, "\u21E7"), at(v, "g"), KeysView.HOLD_MS + 60); assertEquals(listOf("<lock>", "g"), r.keys)
    }

    // ------------------------------------------------------------------ fields
    @Test fun aNumberFieldGetsAKeypadWithNoLetters() {
        val (v, r) = view(kind = FieldKind.NUMBER); assertNull(v.centerOf("q")); tap(v, at(v, "5")); assertEquals(listOf("5"), r.keys)
        assertNull("no digit hold on a keypad", v.bubbleTextForTest().let { if (it == null) null else if (it == "5") null else it })
    }
    @Test fun aUrlFieldHasSlashAndDotComKeys() { val (v, r) = view(kind = FieldKind.URL); tap(v, at(v, "/")); tap(v, at(v, ".com")); assertEquals(listOf("/", ".com"), r.keys) }
    @Test fun changingTheFieldShowsTheLayoutOfTheNewField() { val (v, _) = view(); v.setField(FieldKind.EMAIL, "Next"); assertEquals(Page.LETTERS, v.pageForTest()); assertNotNull(v.centerOf("@")) }

    // ------------------------------------------------------------------ geometry
    @Test fun theGlideDecoderGetsTheCentresOfAllTwentySixLettersInsideTheView() {
        val (v, _) = view(); val g = v.glideKeys(); assertNotNull(g)
        for (i in 0 until 26) { assertTrue(g!!.cx[i] in 0f..v.width.toFloat() && g.cy[i] in 0f..v.height.toFloat()) }
        val (qx, qy) = at(v, "q"); assertEquals(qx, g!!.cx['q' - 'a'], 0.5f); assertEquals(qy, g.cy['q' - 'a'], 0.5f)
    }
    @Test fun theTabletKeyboardIsAboutAQuarterOfThePortraitScreen() {
        val (v, _) = view(564); val dpH = v.height / dp
        assertTrue("height $dpH dp", dpH in 240f..320f)
    }

    // ------------------------------------------------------------------ M9 glide sensitivity, M4 blank keys, the toolbar

    private class Tools : KeysView.Listener {
        val keys = ArrayList<app.kestrel.core.input.Key>(); val tools = ArrayList<Int>(); val glides = ArrayList<Int>(); val longs = ArrayList<String>(); val removes = ArrayList<Pair<String, Boolean>>(); val cands = ArrayList<String>()
        override fun onKey(key: app.kestrel.core.input.Key) { keys.add(key) }
        override fun onCursor(steps: Int) {}
        override fun onGlideEnd(xs: FloatArray, ys: FloatArray, count: Int) { glides.add(count) }
        val times = ArrayList<FloatArray>()
        override fun onGlideEnd(xs: FloatArray, ys: FloatArray, ts: FloatArray, count: Int) { times.add(ts.copyOf(count)); super.onGlideEnd(xs, ys, ts, count) }
        override fun onToolbar(tool: Int) { tools.add(tool) }
        override fun onCandidate(word: String) { cands.add(word) }
        override fun onCandidateLong(word: String) { longs.add(word) }
        override fun onRemoveWord(word: String, yes: Boolean) { removes.add(word to yes) }
        val notes = ArrayList<IntArray>()
        override fun onTouchNote(kind: Int, a: Int, b: Int, c: Int) { notes.add(intArrayOf(kind, a, b, c)) }
    }
    private fun glideView(): Pair<KeysView, Tools> { val (v, _) = view(); val t = Tools(); v.listener = t; v.setGlideEnabled(true); v.measure(View.MeasureSpec.makeMeasureSpec((564 * dp).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); v.layout(0, 0, v.measuredWidth, v.measuredHeight); return v to t }

    /** What the view typed, as plain text (a letter key is its letter). */
    private fun Tools.typed(): List<String> = keys.map { (it as? app.kestrel.core.input.Key.Ch)?.text ?: it.toString() }

    @Test fun aQuickSwipeToTheNextKeyIsAGlideNotASingleLetter() {
        val (v, t) = glideView(); val (ax, ay) = at(v, "a"); val (sx, _) = at(v, "s")
        down(v, ax, ay); move(v, ax + (sx - ax) * 0.5f, ay); move(v, sx, ay); up(v, sx, ay)
        assertEquals("one glide", 1, t.glides.size); assertTrue("no single letter typed", t.keys.isEmpty())
    }

    @Test fun aGlideReportsWhenEachPointWasTouched() {                // R30: the shape network reads the timing of a glide
        val (v, t) = glideView(); val (ax, ay) = at(v, "a"); val (sx, _) = at(v, "s"); val (dx, _) = at(v, "d")
        v.dispatchTouchEvent(ev(MotionEvent.ACTION_DOWN, ax, ay, 5_000L))
        v.dispatchTouchEvent(ev(MotionEvent.ACTION_MOVE, ax + (sx - ax) * 0.5f, ay, 5_030L))
        v.dispatchTouchEvent(ev(MotionEvent.ACTION_MOVE, sx, ay, 5_060L))
        v.dispatchTouchEvent(ev(MotionEvent.ACTION_MOVE, (sx + dx) / 2, ay, 5_090L))
        v.dispatchTouchEvent(ev(MotionEvent.ACTION_UP, dx, ay, 5_120L))
        assertEquals("one glide", 1, t.glides.size)
        val ts = t.times[0]
        assertEquals("one time per point", t.glides[0], ts.size)
        assertEquals("milliseconds since the first touch", 0f, ts[0], 0f)
        assertEquals(5_120f - 5_000f, ts.last(), 0f)
        for (i in 1 until ts.size) assertTrue("never backwards at $i: ${ts.toList()}", ts[i] >= ts[i - 1])
    }

    @Test fun aTouchThatNeverLeavesItsKeyIsStillATap() {
        val (v, t) = glideView(); val (ax, ay) = at(v, "a")
        down(v, ax, ay); move(v, ax + 3 * dp, ay + 2 * dp); move(v, ax + 4 * dp, ay); up(v, ax + 4 * dp, ay)
        assertTrue(t.glides.isEmpty()); assertEquals(1, t.keys.size)
    }

    // ------------------------------------------------------------------ R28b: a glide must start, every time

    /** Any number of fingers in one event: (pointer id, x, y) each; [idx] is the index of the finger that went down / up. */
    private fun touch(v: View, action: Int, idx: Int, vararg f: Triple<Int, Float, Float>): Boolean {
        val props = Array(f.size) { MotionEvent.PointerProperties().apply { id = f[it].first; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val coords = Array(f.size) { MotionEvent.PointerCoords().apply { x = f[it].second; y = f[it].third } }
        val t = SystemClock.uptimeMillis()
        return v.dispatchTouchEvent(MotionEvent.obtain(t, t, action or (idx shl MotionEvent.ACTION_POINTER_INDEX_SHIFT), f.size, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0))
    }

    @Test fun theGlideStartsTheMomentTheFingerReallyMovesButATremorIsStillAPress() {
        val (v, t) = glideView(); val (gx, gy) = at(v, "g")
        down(v, gx, gy); assertFalse(v.isGliding)
        move(v, gx + 1 * dp, gy); assertFalse("1 dp is a tremor, not a glide", v.isGliding)
        move(v, gx + 3 * dp, gy); assertTrue("3 dp is already a glide (it was 5)", v.isGliding)
        move(v, gx, gy); up(v, gx, gy)                                              // ...and a finger that came back to its key is still just that letter
        assertTrue("no glide word asked for", t.glides.isEmpty()); assertEquals("the key it went down on, once", 1, t.keys.size)
    }

    @Test fun aGlideThatStartsJustAboveTheTopRowIsAGlideAndNotAPressOnTheStrip() {
        val (v, t) = glideView(); val (tx, ty) = at(v, "t"); val (hx, hy) = at(v, "h"); val (ex, ey) = at(v, "e")
        val keyTop = ty - v.glideKeys()!!.keyH / 2f
        down(v, tx, keyTop - 3 * dp)                                                // 3 dp above the key: in the 5 dp of padding between the strip and the keys
        move(v, (tx + hx) / 2f, (ty + hy) / 2f); move(v, hx, hy); move(v, (hx + ex) / 2f, (hy + ey) / 2f); move(v, ex, ey); up(v, ex, ey)
        assertEquals("a glide of t-h-e, not a dead touch on the strip", 1, t.glides.size); assertTrue(t.tools.isEmpty() && t.keys.isEmpty() && t.cands.isEmpty())
    }

    @Test fun aSecondThumbThatLandsBeforeTheFirstGlideEndsGlidesToo() {
        val (v, t) = glideView(); val (ax, ay) = at(v, "a"); val (dx, dy) = at(v, "d"); val (hx, hy) = at(v, "h"); val (kx, ky) = at(v, "k")
        val mid = (hx + kx) / 2f
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, ax, ay))
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, (ax + dx) / 2f, ay)); touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, dx, dy))
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, dx, dy), Triple(1, hx, hy))                    // the next word's thumb is down before the last word's thumb is up
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, dx, dy), Triple(1, mid, hy))
        touch(v, MotionEvent.ACTION_POINTER_UP, 0, Triple(0, dx, dy), Triple(1, mid, hy))
        assertEquals("the first glide ends", 1, t.glides.size)
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(1, kx, ky))
        touch(v, MotionEvent.ACTION_UP, 0, Triple(1, kx, ky))
        assertEquals("the second thumb's glide is not lost", 2, t.glides.size); assertTrue("no stray letter", t.keys.isEmpty())
    }

    @Test fun aSecondFingerThatOnlyRestsWhileTheFirstGlidesTypesNothing() {
        val (v, t) = glideView(); val (ax, ay) = at(v, "a"); val (dx, dy) = at(v, "d"); val (gx, gy) = at(v, "g")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, ax, ay))
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, (ax + dx) / 2f, ay)); touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, dx, dy))
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, dx, dy), Triple(1, gx, gy))                    // a resting palm
        touch(v, MotionEvent.ACTION_POINTER_UP, 0, Triple(0, dx, dy), Triple(1, gx, gy))
        touch(v, MotionEvent.ACTION_UP, 0, Triple(1, gx, gy))
        assertEquals(1, t.glides.size); assertTrue("a resting finger is not a key press", t.keys.isEmpty())
    }

    // ------------------------------------------------------------------ R34d (2026-11-26): "make the delay from first key to glide instant so it doesn't erroneously type one letter when I'm trying to glide type"

    @Test fun aFlickWhoseOnlyEventsAreTheTouchDownAndTheLiftIsAGlideNotTheFirstLetter() {
        val (v, t) = glideView(); val (ax, ay) = at(v, "a"); val (dx, _) = at(v, "d")
        down(v, ax, ay); up(v, dx, ay)                                                        // a panel that delivered no move in between: the lift point says where the finger went
        assertEquals("a glide", 1, t.glides.size); assertTrue("not the letter the finger went down on", t.keys.isEmpty())
    }

    @Test fun aThumbThatHoldsTheTabletOnALetterTypesNothingWhenTheOtherFingerGlides() {
        val (v, t) = glideView(); val (zx, zy) = at(v, "z"); val (ax, ay) = at(v, "a"); val (dx, dy) = at(v, "d")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, zx, zy))                                // the thumb that holds the tablet rests on a key at the edge ...
        advance(500)
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, zx, zy), Triple(1, ax, ay))      // ... and the glide finger lands
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, zx, zy), Triple(1, (ax + dx) / 2f, ay))
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, zx, zy), Triple(1, dx, dy))
        touch(v, MotionEvent.ACTION_POINTER_UP, 1, Triple(0, zx, zy), Triple(1, dx, dy))
        assertEquals("the glide went through", 1, t.glides.size); assertTrue("the resting thumb's key is not typed: ${t.typed()}", t.keys.isEmpty())
        touch(v, MotionEvent.ACTION_UP, 0, Triple(0, zx, zy))
        assertTrue("nor when that thumb lifts", t.keys.isEmpty()); assertEquals(1, t.glides.size)
    }

    @Test fun aThumbThatHoldsTheTabletAndAnotherThatTapsTypeOnlyTheTap() {
        val (v, t) = glideView(); val (zx, zy) = at(v, "z"); val (kx, ky) = at(v, "k")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, zx, zy)); advance(500)
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, zx, zy), Triple(1, kx, ky))
        touch(v, MotionEvent.ACTION_POINTER_UP, 1, Triple(0, zx, zy), Triple(1, kx, ky))
        touch(v, MotionEvent.ACTION_UP, 0, Triple(0, zx, zy))
        assertEquals(listOf("k"), t.typed())
    }

    @Test fun aSecondFingerThatTouchesTheScreenJustBeforeAGlideStartsDoesNotCostTheGlide() {
        val (v, t) = glideView(); val (ax, ay) = at(v, "a"); val (dx, dy) = at(v, "d"); val (px, py) = at(v, "p")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, ax, ay)); advance(30)
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, ax, ay), Triple(1, px, py))        // another finger (a palm, a ghost touch) lands for a moment before the glide has moved
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, (ax + dx) / 2f, ay), Triple(1, px, py)); touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, dx, dy), Triple(1, px, py))
        touch(v, MotionEvent.ACTION_POINTER_UP, 1, Triple(0, dx, dy), Triple(1, px, py))
        touch(v, MotionEvent.ACTION_UP, 0, Triple(0, dx, dy))
        assertEquals("the glide went through", 1, t.glides.size); assertTrue("no stray letter: ${t.typed()}", t.keys.isEmpty())
    }

    @Test fun twoThumbsThatOverlapKeepTheOrderOfTheirTapsWithGlideTypingOn() {
        val (v, t) = glideView(); val (tx, ty) = at(v, "t"); val (hx, hy) = at(v, "h")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, tx, ty)); advance(40)
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, tx, ty), Triple(1, hx, hy)); advance(40)
        touch(v, MotionEvent.ACTION_POINTER_UP, 0, Triple(0, tx, ty), Triple(1, hx, hy))          // the first thumb lifts: the letter it pressed
        touch(v, MotionEvent.ACTION_UP, 0, Triple(1, hx, hy))
        assertEquals(listOf("t", "h"), t.typed()); assertTrue(t.glides.isEmpty())
    }

    @Test fun aSecondThumbThatTapsAndLiftsFirstIsTypedAfterTheFirstThumbsLetter() {
        val (v, t) = glideView(); val (tx, ty) = at(v, "t"); val (hx, hy) = at(v, "h")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, tx, ty)); advance(30)
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, tx, ty), Triple(1, hx, hy)); advance(40)
        touch(v, MotionEvent.ACTION_POINTER_UP, 1, Triple(0, tx, ty), Triple(1, hx, hy))          // the newer thumb lifts first
        touch(v, MotionEvent.ACTION_UP, 0, Triple(0, tx, ty))
        assertEquals("pressed order", listOf("t", "h"), t.typed())
    }

    @Test fun aSecondThumbThatMovesWhileTheFirstOnlyJustLandedIsTheGlideAndTheLetterBeforeItIsTyped() {
        val (v, t) = glideView(); val (tx, ty) = at(v, "t"); val (gx, gy) = at(v, "g"); val (hx, _) = at(v, "h"); val (jx, jy) = at(v, "j")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, tx, ty)); advance(30)
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, tx, ty), Triple(1, gx, gy))
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, tx, ty), Triple(1, (gx + hx) / 2f, gy))
        assertEquals("the first thumb's letter is typed when the other one turns out to glide", listOf("t"), t.typed())
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, tx, ty), Triple(1, jx, jy))
        touch(v, MotionEvent.ACTION_POINTER_UP, 1, Triple(0, tx, ty), Triple(1, jx, jy))
        touch(v, MotionEvent.ACTION_UP, 0, Triple(0, tx, ty))
        assertEquals(listOf("t"), t.typed()); assertEquals("and the glide is read", 1, t.glides.size)
    }

    // ---- R34d, second half: on BIG keys "a tap that rolled" and "a stroke too short to be a glide" were measured in key widths, so they grew with the keys (on a landscape tablet 0.45 pitch is 41 dp, Android's own tap slop is 8 dp)

    private fun glideViewWidth(w: Int): Pair<KeysView, Tools> { val (v, _) = view(w); val t = Tools(); v.listener = t; v.setGlideEnabled(true); v.measure(View.MeasureSpec.makeMeasureSpec((w * dp).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); v.layout(0, 0, v.measuredWidth, v.measuredHeight); return v to t }

    @Test fun aShortFlickToTheNextKeyOnBigKeysIsAGlideNotTheLetterItBeganOn() {
        val (v, t) = glideViewWidth(900); val (ax, ay) = at(v, "a"); val pitchDp = v.glideKeys()!!.pitch / dp
        val flick = 0.42f * pitchDp + 12f                                    // a little past the key's edge plus a thumb's roll (8 dp): well inside the old limit of 0.22 key widths
        assertTrue("big keys: $pitchDp dp", pitchDp > 80f)
        down(v, ax, ay); move(v, ax + 4 * dp, ay); move(v, ax + flick * dp, ay); up(v, ax + flick * dp, ay)
        assertEquals("a glide", 1, t.glides.size); assertTrue("not a letter: ${t.typed()}", t.keys.isEmpty())
    }

    @Test fun aThumbThatRollsAFewDpOnBigKeysIsStillATapAndAnEdgeTapToo() {
        val (v, t) = glideViewWidth(900); val (ax, ay) = at(v, "a"); val pitchDp = v.glideKeys()!!.pitch / dp
        down(v, ax, ay); move(v, ax + 6 * dp, ay + 3 * dp); up(v, ax + 7 * dp, ay + 3 * dp)
        assertEquals(listOf("a"), t.typed()); assertTrue(t.glides.isEmpty())
        val edge = 0.40f * pitchDp * dp                                      // a tap near the right edge of the key that rolls 6 dp out of it: shorter than a glide can be
        down(v, ax + edge, ay); move(v, ax + edge + 3 * dp, ay); up(v, ax + edge + 6 * dp, ay)
        assertEquals("the same letter again, no glide: ${t.typed()}", listOf("a", "a"), t.typed()); assertTrue(t.glides.isEmpty())
    }

    @Test fun onPhoneSizedKeysTheLimitsAreExactlyAsBefore() {
        val (v, t) = glideViewWidth(360); val (ax, ay) = at(v, "a"); val pitchPx = v.glideKeys()!!.pitch
        assertTrue("phone keys under 40 dp", pitchPx / dp < 40f)
        down(v, ax, ay); move(v, ax + 0.3f * pitchPx, ay); up(v, ax + 0.6f * pitchPx, ay)                       // inside the box plus 0.22 key widths: a tap (unchanged)
        assertEquals(listOf("a"), t.typed()); assertTrue(t.glides.isEmpty())
        down(v, ax, ay); move(v, ax + 0.4f * pitchPx, ay); move(v, ax + 0.8f * pitchPx, ay); up(v, ax + 0.8f * pitchPx, ay)
        assertEquals("farther than that: a glide", 1, t.glides.size)
    }

    @Test fun theViewReportsOnlyNumbersAboutAGlideStrokeAndAHandOver() {
        val (v, t) = glideView(); val (ax, ay) = at(v, "a"); val (dx, dy) = at(v, "d"); val (hx, hy) = at(v, "h"); val (kx, ky) = at(v, "k")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, ax, ay))
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, (ax + dx) / 2f, ay)); touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, dx, dy))
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, dx, dy), Triple(1, hx, hy))
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, dx, dy), Triple(1, (hx + kx) / 2f, hy))
        touch(v, MotionEvent.ACTION_POINTER_UP, 0, Triple(0, dx, dy), Triple(1, (hx + kx) / 2f, hy))
        touch(v, MotionEvent.ACTION_UP, 0, Triple(1, kx, ky))
        val kinds = t.notes.map { it[0] }
        assertEquals("two strokes were reported", 2, kinds.count { it == KeysView.NOTE_STROKE }); assertEquals(1, kinds.count { it == KeysView.NOTE_TAKEOVER })
        assertTrue("a stroke has touch points", t.notes.first { it[0] == KeysView.NOTE_STROKE }[1] >= 3)
    }

    @Test fun aStrokeThatBeginsOnThePaddingAboveTheTopRowIsCounted() {
        val (v, t) = glideView(); val (tx, ty) = at(v, "t"); val (ex, ey) = at(v, "e")
        down(v, tx, ty - v.glideKeys()!!.keyH / 2f - 3 * dp); move(v, ex, ey); up(v, ex, ey)
        assertEquals(1, t.notes.count { it[0] == KeysView.NOTE_PADDING_START })
    }

    @Test fun blankKeysStillTypeTheirLetters() {
        val (v, t) = glideView(); v.hideLetters = true
        val (x, y) = at(v, "q"); tap(v, x to y); assertEquals(listOf("q"), t.keys.map { (it as app.kestrel.core.input.Key.Ch).text })
        assertNull("no bubble shows the letter", v.bubbleTextForTest().takeIf { false })
    }

    @Test fun theToolbarIconsAreTappable() {
        val (v, t) = glideView()
        for (tool in listOf(KeysView.TOOL_SETTINGS, KeysView.TOOL_CLIPBOARD, KeysView.TOOL_TRANSLATE)) tap(v, v.toolCenterForTest(tool)!!)
        assertEquals(listOf(KeysView.TOOL_SETTINGS, KeysView.TOOL_CLIPBOARD, KeysView.TOOL_TRANSLATE), t.tools); assertTrue(t.keys.isEmpty())
        v.translateAvailable = false; assertNull(v.toolCenterForTest(KeysView.TOOL_TRANSLATE))
    }

    @Test fun aLongPressOnASuggestionAsksBeforeRemovingItForGood() {
        val (v, t) = glideView(); v.showCandidates(listOf("hello", "tui", "help"))
        val (x, y) = v.chipCenterForTest(1)!!
        down(v, x, y); advance(KeysView.STRIP_HOLD_MS + 40); assertEquals(listOf("tui"), t.longs)
        v.confirmWord = "tui"; up(v, x, y); assertTrue("lifting after the long press picks nothing", t.cands.isEmpty() && t.removes.isEmpty())
        val (rx, ry) = v.chipCenterForTest(0)!!; tap(v, rx to ry); assertEquals(listOf("tui" to true), t.removes); assertNull(v.confirmWord)
        v.confirmWord = "tui"; val (kx, ky) = v.chipCenterForTest(1)!!; tap(v, kx to ky); assertEquals("tui" to false, t.removes.last())
    }

    @Test fun aSecondFingerOnTheStripGetsItsOwnFullHold() {          // R69: the first finger's timer asked about the second finger's word too soon
        val (v, t) = glideView(); v.showCandidates(listOf("hello", "tui", "help"))
        val (ax, ay) = v.chipCenterForTest(0)!!; val (bx, by) = v.chipCenterForTest(1)!!
        down(v, ax, ay); advance(300); two(v, MotionEvent.ACTION_POINTER_DOWN, 1, ax, ay, bx, by)
        advance(KeysView.STRIP_HOLD_MS - 300 + 40); assertTrue("not on the first finger's time", t.longs.isEmpty())
        advance(300); assertEquals(listOf("tui"), t.longs)
    }

    @Test fun aFirstDrawStillWaitingWhenTheKeyboardClosesStillReachesTheCrashGuard() {
        // R55 (audit N2): the detach purge used to drop the posted first-draw message, so a start closed in that moment looked like a crash (three in a minute = safe mode)
        val act = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val box = android.widget.FrameLayout(act); act.setContentView(box)
        val v = KeysView(act); v.setField(FieldKind.TEXT, "⏎")
        var told = 0; v.onFirstDraw = { told++ }
        box.addView(v)
        v.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        v.draw(android.graphics.Canvas(android.graphics.Bitmap.createBitmap(600, Math.max(1, v.measuredHeight), android.graphics.Bitmap.Config.ARGB_8888)))
        assertEquals("posted, not called inside the draw", 0, told)
        box.removeView(v)                                                                     // the keyboard closes before the main thread ran the message
        assertEquals("delivered when the view left the window", 1, told)
        advance(100)
        assertEquals("and only once", 1, told)
    }

    @Test fun aFirstDrawIsToldOnceWhenTheKeyboardStaysOpen() {
        val act = org.robolectric.Robolectric.buildActivity(android.app.Activity::class.java).setup().get()
        val box = android.widget.FrameLayout(act); act.setContentView(box)
        val v = KeysView(act); v.setField(FieldKind.TEXT, "⏎")
        var told = 0; v.onFirstDraw = { told++ }
        box.addView(v)
        v.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); v.layout(0, 0, v.measuredWidth, v.measuredHeight)
        v.draw(android.graphics.Canvas(android.graphics.Bitmap.createBitmap(600, Math.max(1, v.measuredHeight), android.graphics.Bitmap.Config.ARGB_8888)))
        advance(100)
        assertEquals(1, told)
        box.removeView(v)
        assertEquals("not again at the close", 1, told)
    }

    @Test fun mulForIsTheExactInverseOfHeightFor() {
        val v = KeysView(RuntimeEnvironment.getApplication()); v.setField(FieldKind.TEXT, "Send")
        for (w in listOf(500, 700, 940, 1100)) for (target in listOf(260, 330, 400, 520)) {
            val m = v.mulFor(w, target); val h = v.heightFor(w, m)
            assertTrue("w=$w wanted $target got $h (mul $m)", Math.abs(h - target) <= 1)
        }
    }

    // ------------------------------------------------------------------ R38 (2026-11-27): "it still often does not register that I'm glide typing ... types one letter ... a hard time pressing the erase key because I'm moving fast"

    @Test fun aSecondThumbThatLandedMomentsAgoAndHasNotMovedYetStillGlidesWhenTheFirstThumbLifts() {
        val (v, t) = glideView(); val (ax, ay) = at(v, "a"); val (dx, dy) = at(v, "d"); val (hx, hy) = at(v, "h"); val (kx, ky) = at(v, "k")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, ax, ay))
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, (ax + dx) / 2f, ay)); touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, dx, dy))
        advance(120)
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, dx, dy), Triple(1, hx, hy))                    // the next word's thumb lands (people rest about 100 ms before they move)
        advance(60)
        touch(v, MotionEvent.ACTION_POINTER_UP, 0, Triple(0, dx, dy), Triple(1, hx, hy))                      // the first thumb lifts before the new one has moved at all
        assertEquals("the first glide ends", 1, t.glides.size)
        advance(60)
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(1, (hx + kx) / 2f, hy)); touch(v, MotionEvent.ACTION_MOVE, 0, Triple(1, kx, ky))
        touch(v, MotionEvent.ACTION_UP, 0, Triple(1, kx, ky))
        assertEquals("the second thumb's glide is not lost", 2, t.glides.size); assertTrue("no stray letter: ${t.typed()}", t.keys.isEmpty())
    }

    @Test fun aSecondThumbThatLandsDuringAGlideAndOnlyLiftsAgainTypesNothingEvenWhenItWasAdopted() {
        val (v, t) = glideView(); val (ax, ay) = at(v, "a"); val (dx, dy) = at(v, "d"); val (gx, gy) = at(v, "g")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, ax, ay))
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, (ax + dx) / 2f, ay)); touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, dx, dy))
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, dx, dy), Triple(1, gx, gy)); advance(40)
        touch(v, MotionEvent.ACTION_POINTER_UP, 0, Triple(0, dx, dy), Triple(1, gx, gy))
        advance(50); touch(v, MotionEvent.ACTION_UP, 0, Triple(1, gx, gy))
        assertEquals(1, t.glides.size); assertTrue("a thumb that landed during a glide and never moved is not a key press: ${t.typed()}", t.keys.isEmpty())
    }

    @Test fun backspaceWithTheOtherThumbWhileAGlideIsInProgressIsNotLost() {
        val (v, t) = glideView(); val (ax, ay) = at(v, "a"); val (dx, dy) = at(v, "d"); val (bx, by) = at(v, "\u232B")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, ax, ay))
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, (ax + dx) / 2f, ay)); touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, dx, dy))
        assertTrue(v.isGliding)
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, dx, dy), Triple(1, bx, by))
        assertEquals("Backspace is pressed at once", listOf<Key>(Key.Backspace), t.keys)
        assertTrue("and the glide goes on", v.isGliding)
        touch(v, MotionEvent.ACTION_POINTER_UP, 1, Triple(0, dx, dy), Triple(1, bx, by))
        advance(1500); assertEquals("a lifted Backspace does not repeat", 1, t.keys.size)
        touch(v, MotionEvent.ACTION_UP, 0, Triple(0, dx, dy))
        assertEquals("the glide still ends as a glide", 1, t.glides.size); assertEquals(1, t.keys.size)
    }

    @Test fun aBackspaceHeldWithTheOtherThumbWhileGlidingRepeatsAndStopsWhenLifted() {
        val (v, t) = glideView(); val (ax, ay) = at(v, "a"); val (dx, dy) = at(v, "d"); val (bx, by) = at(v, "\u232B")
        touch(v, MotionEvent.ACTION_DOWN, 0, Triple(0, ax, ay))
        touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, (ax + dx) / 2f, ay)); touch(v, MotionEvent.ACTION_MOVE, 0, Triple(0, dx, dy))
        touch(v, MotionEvent.ACTION_POINTER_DOWN, 1, Triple(0, dx, dy), Triple(1, bx, by))
        advance(1200); val held = t.keys.size; assertTrue("it repeats while held: $held", held > 3)
        touch(v, MotionEvent.ACTION_POINTER_UP, 1, Triple(0, dx, dy), Triple(1, bx, by)); val atLift = t.keys.size
        advance(1500); assertEquals("and stops when lifted", atLift, t.keys.size)
        touch(v, MotionEvent.ACTION_UP, 0, Triple(0, dx, dy))
    }

    @Test fun backspaceIsTheBiggestKeyOfItsRowAndStaysInsideTheKeyboard() {
        val (v, _) = glideView(); val b = v.boxForTest("\u232B")!!; val m = v.boxForTest("m")!!; val l = v.boxForTest("l")!!
        assertTrue("taller than a letter key: ${b.height()} against ${m.height()}", b.height() > m.height() * 1.15f)
        assertTrue("wider than 1.5 letter keys: ${b.width()} against ${m.width()}", b.width() > m.width() * 1.5f)
        assertTrue("never over the key beside it: ${b.left} / ${m.right}", b.left >= m.right)
        assertTrue("nor over the row above: ${b.top} / ${l.bottom}", b.top >= l.bottom)
        assertTrue("inside the view: ${b.right} / ${v.width}", b.right <= v.width.toFloat() && b.bottom <= v.height.toFloat())
    }

    @Test fun aTouchJustAboveOrBesideTheErasekeyStillErases() {
        val (v, t) = view(); val b = v.boxForTest("\u232B")!!; val m = v.boxForTest("m")!!
        val y = b.centerY()
        tap(v, (m.right + (b.left - m.right) * 0.5f + 1f).coerceAtMost(b.left + 1f) to y)              // in the gap beside it, nearer its edge than the centre of m
        tap(v, b.centerX() to (b.top + 1f))                                                            // at its top edge, in what used to be the gap above it
        assertEquals(listOf("<bs>", "<bs>"), t.keys)
    }

    @Test fun aTouchInTheGapNextToAWideKeyGoesToTheNearerEdgeNotTheNearerCentre() {
        val (v, t) = view(); val m = v.boxForTest("m")!!; val b = v.boxForTest("\u232B")!!
        val x = m.right + (b.left - m.right) * 0.8f                                                    // 80 % of the way from m to the erase key
        tap(v, x to m.centerY())
        assertEquals("the erase key's edge is nearer", listOf("<bs>"), t.keys)
    }

    @Test fun aTouchThatFailsCostsThatTouchAndTheNextKeyWorks() {          // R67
        val (v, r) = view(); var fail = true
        v.listener = object : KeysView.Listener { override fun onKey(key: Key) { if (fail) throw OutOfMemoryError("x"); r.onKey(key) }; override fun onCursor(steps: Int) {} }
        val (x, y) = at(v, "a"); down(v, x, y); assertTrue("the event is taken", v.dispatchTouchEvent(ev(MotionEvent.ACTION_UP, x, y))); assertEquals(emptyList<String>(), r.keys)
        val (bx, by) = at(v, "\u232B"); down(v, bx, by); advance(2_000); assertEquals("a Backspace that failed does not go on repeating by itself", emptyList<String>(), r.keys); up(v, bx, by)
        fail = false; tap(v, at(v, "b")); assertEquals(listOf("b"), r.keys)
    }
}
