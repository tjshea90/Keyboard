package app.swoop.keyboard

import android.app.Application
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import app.kestrel.core.clipboard.ClipboardStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** M2: the clipboard panel replaces the keys: paste by tap, pin, long-press menu, clear all, back, off message. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w412dp-h915dp-xxhdpi")
class ClipboardPanelTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private var t = 1_000_000L
    private class Calls : ClipboardPanel.Host { val pasted = ArrayList<String>(); var closed = 0; var changed = 0; var turnedOn = 0; var cleared = 0
        override fun clipPaste(text: String) { pasted.add(text) }; override fun clipClose() { closed++ }; override fun clipChanged() { changed++ }; override fun clipTurnOn() { turnedOn++ }; override fun clipCleared() { cleared++ } }

    private fun panel(vararg items: String, on: Boolean = true): Triple<ClipboardPanel, ClipboardStore, Calls> {
        val keys = KeysView(app)
        val p = ClipboardPanel(app, keys); val c = Calls(); p.host = c
        val s = ClipboardStore({ t }); for (i in items) { s.add(i); t += 10 }
        p.store = s; p.historyOn = on
        keys.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); keys.layout(0, 0, keys.measuredWidth, keys.measuredHeight)
        p.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)); p.layout(0, 0, p.measuredWidth, p.measuredHeight)
        p.open()
        return Triple(p, s, c)
    }
    private fun touch(v: View, a: Int, x: Float, y: Float) { val tt = SystemClock.uptimeMillis(); v.dispatchTouchEvent(MotionEvent.obtain(tt, tt, a, x, y, 0)) }
    private fun tap(v: View, p: Pair<Float, Float>) { touch(v, MotionEvent.ACTION_DOWN, p.first, p.second); touch(v, MotionEvent.ACTION_UP, p.first, p.second) }
    private fun hold(v: View, p: Pair<Float, Float>) { touch(v, MotionEvent.ACTION_DOWN, p.first, p.second); org.robolectric.shadows.ShadowLooper.idleMainLooper(ClipboardPanel.LONG_MS + 50, java.util.concurrent.TimeUnit.MILLISECONDS); touch(v, MotionEvent.ACTION_UP, p.first, p.second) }

    @Test fun newestFirstAndATapPastesTheCard() {
        val (p, _, c) = panel("first", "second")
        assertEquals(2, p.cardCountForTest()); tap(p, p.cardCenterForTest(0)!!); assertEquals(listOf("second"), c.pasted)
    }
    @Test fun clearAllAsksTheHostToEmptyAndroidsClipboard() { val (p, _, c) = panel("a", "b"); tap(p, p.clearCenterForTest()); assertEquals(1, c.cleared); assertEquals(0, p.cardCountForTest()) }
    @Test fun erasedCopiesLeaveTheOpenPanelAtOnce() {          // R68: also the card whose menu is open or that a finger is on
        val (p, s, c) = panel("a", "b", "c"); s.pin("a", true); val at = p.cardCenterForTest(0)!!
        hold(p, at); touch(p, MotionEvent.ACTION_DOWN, at.first, at.second); s.clearAll(); p.forget(); touch(p, MotionEvent.ACTION_UP, at.first, at.second)
        assertEquals(0, p.cardCountForTest()); assertEquals(emptyList<String>(), c.pasted); tap(p, at); assertEquals(emptyList<String>(), c.pasted)
    }
    @Test fun aCopyMadeWhileAFingerIsDownNeverChangesWhatIsPasted() {          // R69: the pressed card was remembered by its place
        val (p, s, c) = panel("first", "second"); val at = p.cardCenterForTest(0)!!
        val b = android.graphics.Bitmap.createBitmap(p.width, p.height, android.graphics.Bitmap.Config.ARGB_8888)
        touch(p, MotionEvent.ACTION_DOWN, at.first, at.second); s.add("third"); p.refresh(); p.draw(android.graphics.Canvas(b)); touch(p, MotionEvent.ACTION_UP, at.first, at.second)
        assertEquals(emptyList<String>(), c.pasted)
        tap(p, at); assertEquals(listOf("third"), c.pasted)
    }
    @Test fun theBackButtonLeaves() { val (p, _, c) = panel("x"); tap(p, p.backCenterForTest()); assertEquals(1, c.closed) }
    @Test fun thePinKeepsAnItemAndSortsItFirstAndSurvivesClearAll() {
        val (p, s, c) = panel("a", "b", "c")
        tap(p, p.pinCenterForTest(2)!!); assertTrue(s.isPinned("a")); assertEquals("a", s.items.first().text); assertTrue(c.changed > 0)
        tap(p, p.clearCenterForTest()); assertEquals(listOf("a"), s.items.map { it.text }); assertEquals(1, p.cardCountForTest())
    }
    @Test fun aLongPressOpensPinDeleteAndDeleteRemovesTheItem() {
        val (p, s, _) = panel("keep", "drop")
        val (x, y) = p.cardCenterForTest(0)!!; hold(p, x to y)
        tap(p, (x + 40f) to y)                     // the right half of the open menu is Delete
        assertEquals(listOf("keep"), s.items.map { it.text })
    }
    @Test fun aTapOnTheTitleBarNeverReachesACardScrolledBehindIt() {          // R67: it pinned or deleted the card whose menu was open
        val items = Array(12) { "item $it\nb\nc\nd" }
        val (p, s, _) = panel(*items)
        val first = s.items.first().text
        val (x, y) = p.cardCenterForTest(0)!!; hold(p, x to y)
        val bar = p.backCenterForTest().second                       // the middle of the title bar
        val from = p.height - 10f
        touch(p, MotionEvent.ACTION_DOWN, x, from); touch(p, MotionEvent.ACTION_MOVE, x, from - (y - bar)); touch(p, MotionEvent.ACTION_UP, x, from - (y - bar))
        assertEquals("the card now lies under the bar", bar, p.cardCenterForTest(0)!!.second, 1f)
        tap(p, (x - 10f) to bar)
        assertEquals(12, s.items.size); assertFalse(s.isPinned(first))
    }
    @Test fun withHistoryOffThePanelOffersToTurnItOn() { val (p, _, c) = panel("x", on = false); assertEquals(0, p.cardCountForTest()); tap(p, p.turnOnCenterForTest()); assertEquals(1, c.turnedOn) }
    @Test @Config(qualifiers = "w412dp-h915dp-night-xxhdpi", sdk = [29]) fun thePanelIsDrawnInTheKeyboardsColoursAndShowsTheCards() {
        val (p, s, _) = panel("See you at 6 pm at the station", "https://example.com/a/very/long/address/that/does/not/fit/on/one/line/at/all", "123 Main Street", "ok", "Thanks, I will call you tomorrow morning about the thing we talked about yesterday")
        s.pin("ok", true)
        val b = android.graphics.Bitmap.createBitmap(p.width, p.height, android.graphics.Bitmap.Config.ARGB_8888)
        p.draw(android.graphics.Canvas(b))
        System.getenv("SWOOP_LOOK_DIR")?.let { d -> java.io.File(d).mkdirs(); java.io.File(d, "clipboard-dark.png").outputStream().use { o -> b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o) } }
        val (cx, cy) = p.cardCenterForTest(0)!!
        assertTrue("a card is painted where the touch code puts it", b.getPixel(cx.toInt(), cy.toInt()) != b.getPixel(2, 2))
    }
    @Test fun theTitleNeverRunsIntoTheButtons() {          // R66: on a narrow floating keyboard it was painted through "Clear all"
        val (p, _, _) = panel("x"); val dp = app.resources.displayMetrics.density
        fun at(wDp: Float) = p.layout(0, 0, (wDp * dp).toInt(), p.height)
        val w = 74 * dp
        at(564f); assertEquals("wide: in the middle as always", p.width / 2f, p.titleSpan(w, true)!!, 0.01f)
        at(320f); val m = p.titleSpan(w, true)!!; assertTrue(m - w / 2 >= 70 * dp && m + w / 2 <= p.width - 104 * dp)
        at(232f); org.junit.Assert.assertNull("no room beside the two buttons", p.titleSpan(w, true))
        assertTrue("room when there is nothing to clear", p.titleSpan(w, false)!! - w / 2 >= 70 * dp)
        val b = android.graphics.Bitmap.createBitmap(p.width, p.height, android.graphics.Bitmap.Config.ARGB_8888); p.draw(android.graphics.Canvas(b))
    }
    @Test fun aVeryLongCopyShowsAShortCardAndIsPastedWhole() {
        val long = "word ".repeat(3900) + "end"; val (p, _, c) = panel(long)
        val b = android.graphics.Bitmap.createBitmap(p.width, p.height, android.graphics.Bitmap.Config.ARGB_8888); p.draw(android.graphics.Canvas(b))
        assertEquals(1, p.cardCountForTest()); tap(p, p.cardCenterForTest(0)!!); assertEquals(listOf(long), c.pasted)
    }
    @Test fun aTapOnTheMenuOutsideAnyCardDoesNotPaste() { val (p, _, c) = panel("x"); tap(p, 5f to 5f); assertFalse(c.pasted.isNotEmpty()) }
}
