package app.swoop.keyboard

import android.app.AlertDialog
import android.app.Application
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import app.kestrel.core.input.glide.TypingLog
import app.kestrel.core.input.glide.TypingLog.How
import app.kestrel.core.input.glide.TypingLog.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** R50: the typing check in Settings (a switch, a row that exists only while it is on) and its screen (ticks and crosses, press = what happened, press and hold = remove the word from the keyboard). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], qualifiers = "w412dp-h915dp-xxhdpi")
class TypingCheckScreenTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private fun prefs() = app.getSharedPreferences(Prefs.FILE, 0)
    private val file get() = File(app.filesDir, "typing_log.txt")
    private fun fresh() { Engine.resetForTest(); prefs().edit().clear().commit(); for (n in listOf("typing_log.txt", "typing_log.txt.bak", "typing_log.txt.tmp", "user_dictionary.txt", "user_dictionary.txt.bak")) File(app.filesDir, n).delete() }
    private fun settle(ms: Int = 400) { repeat(ms / 50) { Thread.sleep(50); ShadowLooper.idleMainLooper() } }
    private fun waitFor(what: String, cond: () -> Boolean) { repeat(80) { if (!cond()) { Thread.sleep(50); ShadowLooper.idleMainLooper() } }; assertTrue(what, cond()) }

    private fun find(v: View, text: String): TextView? {
        if (v is TextView && v.text.toString().startsWith(text)) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), text)?.let { return it }
        return null
    }
    private fun rowOf(v: View): View { var x: View = v; while (!x.isClickable && x.parent is View) x = x.parent as View; return x }

    @Test fun itIsOffAtInstallAndTheRowThatOpensTheListOnlyExistsWhileItIsOn() {
        fresh()
        val a = Robolectric.buildActivity(SetupActivity::class.java).setup().get()
        assertNotNull("the switch is in Settings", find(a.window.decorView, "Typing check"))
        assertFalse(Settings(app).typingCheck)
        assertNull("no row to open the list while it is off", find(a.window.decorView, "See my typed words"))
        assertNull("and no list exists", Engine.host(app).typingLog(false))

        assertTrue(rowOf(find(a.window.decorView, "Typing check")!!).performClick())
        assertTrue(Settings(app).typingCheck)
        assertNotNull("the row appears", find(a.window.decorView, "See my typed words"))
        val log = Engine.host(app).typingLog(true)!!
        log.record("hello", How.TAP, Kind.TAP_KNOWN); log.flush()
        waitFor("saved") { file.isFile }

        assertTrue(rowOf(find(a.window.decorView, "Typing check")!!).performClick())
        assertFalse(Settings(app).typingCheck)
        assertNull("the row is gone", find(a.window.decorView, "See my typed words"))
        assertTrue("the list in memory is closed", log.isClosed); assertEquals(0, log.size)
        waitFor("and the saved file is deleted") { !file.exists() }
        assertNull(Engine.host(app).typingLog(false))
    }

    @Test fun theScreenShowsEachWordWithATickOrACrossAndPressShowsWhatHappened() {
        fresh(); prefs().edit().putBoolean(Prefs.TYPING_CHECK, true).commit()
        val l = Engine.host(app).typingLog(true)!!
        l.record("and", How.GLIDE, Kind.GLIDE_PICKED, "ave"); l.record("the", How.TAP, Kind.TAP_KNOWN); l.record("hello", How.GLIDE, Kind.GLIDE_KEPT)
        settle()
        val a = Robolectric.buildActivity(TypingCheckActivity::class.java).setup().get(); settle()
        val root = a.window.decorView
        assertNotNull(find(root, "3 words saved: 2 guessed right, 1 wrong."))
        for (w in listOf("✗ and", "the", "hello")) assertNotNull("'$w' is listed", find(root, w))
        assertTrue(rowOf(find(root, "✗ and")!!).performClick())
        val d = ShadowAlertDialog.getLatestAlertDialog()
        val msg = d.findViewById<TextView>(android.R.id.message).text.toString()
        assertTrue("says what the keyboard guessed: $msg", msg.contains("“ave”") && msg.contains("wrong"))
    }

    @Test fun pressAndHoldRemovesAWordFromTheKeyboardsDictionaryAndItCanBePutBack() {
        fresh(); prefs().edit().putBoolean(Prefs.TYPING_CHECK, true).commit()
        val l = Engine.host(app).typingLog(true)!!
        l.record("and", How.GLIDE, Kind.GLIDE_PICKED, "ave")
        val a = Robolectric.buildActivity(TypingCheckActivity::class.java).setup().get(); settle()
        val row = rowOf(find(a.window.decorView, "✗ and")!!)
        assertTrue("press and hold works on the row", row.performLongClick())
        val d = ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
        val items = (0 until d.listView.adapter.count).map { d.listView.adapter.getItem(it).toString() }
        assertEquals("the word and the wrong guess are offered", listOf("Remove “and”", "Remove “ave”"), items)
        d.listView.performItemClick(null, 1, 1L)                                    // remove the wrong guess "ave"
        var blocked = emptyList<String>()
        waitFor("'ave' is on the dictionary's removed list") { Engine.host(app).engine.dictionarySnapshot { _, b -> blocked = b }; Thread.sleep(50); "ave" in blocked }
        assertFalse("'and' stays", "and" in blocked)
        // (R54: the list file is written on the disk thread, a moment after the change)
        waitFor("the same list My dictionary shows (so it can be put back there)") { Thread.sleep(20); File(app.filesDir, "user_dictionary.txt").let { it.isFile && it.readText().contains("ave") } }
    }

    @Test fun theWordsRunInTheOrderTypedWithATimeEveryTwentyWordsAndPressShowsTheWordsAround() {
        fresh(); prefs().edit().putBoolean(Prefs.TYPING_CHECK, true).commit()
        val l = Engine.host(app).typingLog(true)!!
        val words = (0 until 25).map { "w" + "abcdefghijklmnopqrstuvwxy"[it] }                 // wa wb wc ... : letters only
        for (w in words) l.record(w, How.TAP, Kind.TAP_KNOWN)
        val a = Robolectric.buildActivity(TypingCheckActivity::class.java).setup().get(); settle()
        val texts = ArrayList<String>()
        fun walk(v: View) { if (v is TextView) texts.add(v.text.toString()); if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i)) }
        walk(a.window.decorView)
        val markers = texts.filter { it.startsWith("About ") }
        assertEquals("a time before the first word and one after twenty: $markers", 2, markers.size)
        assertTrue(markers[0].endsWith("20 words")); assertTrue(markers[1].endsWith("5 words"))
        assertEquals("every word, in the order typed", words, texts.filter { it in words })
        assertTrue(rowOf(find(a.window.decorView, "wh")!!).performClick())
        val msg = ShadowAlertDialog.getLatestAlertDialog().findViewById<TextView>(android.R.id.message).text.toString()
        assertTrue("the words around it: $msg", msg.contains("In context: \u201Cwc wd we wf wg [wh] wi wj wk\u201D"))
    }

    @Test fun theScreenClosesAtOnceWhenTheSwitchIsOffAndHoldsNothing() {
        fresh()
        val a = Robolectric.buildActivity(TypingCheckActivity::class.java).setup().get()
        assertTrue(a.isFinishing)
        assertNull(Engine.host(app).typingLog(false)); assertFalse(file.exists())
    }

    @Test fun clearingTheListEmptiesItButKeepsTheCheckOn() {
        fresh(); prefs().edit().putBoolean(Prefs.TYPING_CHECK, true).commit()
        val l = Engine.host(app).typingLog(true)!!; l.record("hello", How.TAP, Kind.TAP_KNOWN)
        val a = Robolectric.buildActivity(TypingCheckActivity::class.java).setup().get(); settle()
        assertTrue(rowOf(find(a.window.decorView, "Clear this list")!!).performClick())
        assertEquals("it asks first", 1, l.size)
        fun dialog() = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()
        dialog().getButton(android.content.DialogInterface.BUTTON_NEGATIVE).performClick(); settle(); assertEquals("Cancel keeps the list", 1, l.size)
        assertTrue(rowOf(find(a.window.decorView, "Clear this list")!!).performClick())
        dialog().getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick(); settle()
        assertEquals(0, l.size); assertTrue(Settings(app).typingCheck); assertFalse(l.isClosed)
        assertNotNull(find(a.window.decorView, "Nothing here yet"))
    }

    @Test fun theFirstNumbersShownAreTheSavedOnesAndNothingBigIsLoadedForThem() {          // R67
        fresh(); prefs().edit().putBoolean(Prefs.TYPING_CHECK, true).commit()
        file.writeText(TypingLog().also { it.record("don't", How.TAP, Kind.TAP_KNOWN); it.record("the", How.TAP, Kind.TAP_KNOWN) }.serialize())
        File(app.filesDir, "user_dictionary.txt").writeText("SWOOP-DICTIONARY 1\n-don't\n")
        val host = Engine.host(app)
        val gate = java.util.concurrent.CountDownLatch(1); Io.exec { gate.await() }                      // the disk is slow: the screen is up before the saved list is in
        val a = Robolectric.buildActivity(TypingCheckActivity::class.java).setup().get(); ShadowLooper.idleMainLooper()
        assertNull("no wrong number meanwhile", find(a.window.decorView, "0 words")); gate.countDown()
        waitFor("the saved words") { find(a.window.decorView, "2 words saved") != null }
        waitFor("the removed word is crossed out") { find(a.window.decorView, "don't")!!.paintFlags and android.graphics.Paint.STRIKE_THRU_TEXT_FLAG != 0 }
        assertFalse("the word list was not loaded", host.engine.ready); assertNull(app.kestrel.core.input.glide.GlideTyping::class.java.getDeclaredField("main").apply { isAccessible = true }.get(host.engine))
    }
}
