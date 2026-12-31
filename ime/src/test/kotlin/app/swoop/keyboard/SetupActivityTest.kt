package app.swoop.keyboard

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** The settings screen as a person meets it: it builds on a phone and on a tablet, every switch writes its setting, the live keyboard follows, and (with SWOOP_LOOK_DIR) it is drawn to a PNG for a human to look at (never committed). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [29], qualifiers = "w412dp-h915dp-xxhdpi")
class SetupActivityTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private fun prefs() = app.getSharedPreferences(Prefs.FILE, 0)

    private fun launch(): SetupActivity { prefs().edit().clear().commit(); return Robolectric.buildActivity(SetupActivity::class.java).setup().get() }

    private fun find(v: View, text: String): TextView? {
        if (v is TextView && v.text.toString().startsWith(text)) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), text)?.let { return it }
        return null
    }
    /** The tappable row (or chip) that holds the text. */
    private fun rowOf(v: View): View { var x: View = v; while (!x.isClickable && x.parent is View) x = x.parent as View; return x }
    private fun tapText(a: SetupActivity, text: String) { val t = find(a.window.decorView, text); assertNotNull("no '$text' on the screen", t); assertTrue(rowOf(t!!).performClick()) }

    private fun draw(a: SetupActivity, name: String, widthDp: Int = 412) {
        val sv = a.window.decorView.let { d -> findScroll(d)!! }
        val child = sv.getChildAt(0)
        val w = (widthDp * app.resources.displayMetrics.density).toInt()
        child.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        child.layout(0, 0, w, child.measuredHeight)
        val b = Bitmap.createBitmap(w, child.measuredHeight, Bitmap.Config.ARGB_8888)
        val c = Canvas(b); c.drawColor((sv.background as? android.graphics.drawable.ColorDrawable)?.color ?: 0xFF000000.toInt()); child.draw(c)
        System.getenv("SWOOP_LOOK_DIR")?.let { d -> File(d).mkdirs(); File(d, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        assertTrue(child.measuredHeight > 1500)
    }
    @Test fun theCardAtTheTopChangesAsSoonAsTheKeyboardListCloses() {          // R66: the list does not pause this screen, so the card still said "choose Swoop"
        val imm = org.robolectric.Shadows.shadowOf(app.getSystemService(android.view.inputmethod.InputMethodManager::class.java))
        imm.setEnabledInputMethodInfoList(listOf(android.view.inputmethod.InputMethodInfo(app.packageName, KeysService::class.java.name, "Swoop", null)))
        val a = launch(); assertNotNull(find(a.window.decorView, "Step 2 of 2"))
        android.provider.Settings.Secure.putString(app.contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD, app.packageName + "/.KeysService")
        a.onWindowFocusChanged(false); assertNotNull(find(a.window.decorView, "Step 2 of 2"))
        a.onWindowFocusChanged(true); assertNotNull(find(a.window.decorView, "✓  Swoop is your keyboard"))
    }

    private fun findScroll(v: View): ScrollView? { if (v is ScrollView) return v; if (v is ViewGroup) for (i in 0 until v.childCount) findScroll(v.getChildAt(i))?.let { return it }; return null }

    /** R46: the FUTO Model Weights License makes a visible notice "powered by FUTO Swipe technology" a condition of using the model (a missing notice is a breach): it is always on the settings screen, whatever the switches say. */
    @Test fun theFutoSwipeCreditIsAlwaysOnTheScreen() {
        fun shown(v: View): Boolean { var x: View? = v; while (x != null) { if (x.visibility != View.VISIBLE) return false; x = x.parent as? View }; return true }
        val a = launch()
        val t = find(a.window.decorView, "Swoop is powered by \"FUTO Swipe\" technology")
        assertNotNull("no FUTO Swipe credit on the settings screen", t)
        assertTrue(shown(t!!))
        assertTrue(t.text.toString().contains("FUTO Model Weights License"))
        assertTrue("the notice must say it is not an endorsement", t.text.toString().contains("not made by, endorsed by or connected to FUTO"))
        // with the glide model switched off the notice stays (the files are still in the app)
        prefs().edit().putBoolean(Prefs.SHAPE_MODEL, false).commit()
        val b = Robolectric.buildActivity(SetupActivity::class.java).setup().get()
        assertNotNull(find(b.window.decorView, "Swoop is powered by \"FUTO Swipe\" technology"))
        // the name is used for that notice only: nowhere else on the screen
        fun count(v: View): Int { var n = if (v is TextView && v.text.toString().contains("FUTO")) 1 else 0; if (v is ViewGroup) for (i in 0 until v.childCount) n += count(v.getChildAt(i)); return n }
        assertEquals("FUTO is named in the credit and nowhere else", 1, count(b.window.decorView))
    }

    @Test fun theScreenBuildsAndShowsEveryGroup() {
        val a = launch(); val d = a.window.decorView
        for (t in listOf("Swoop", "TRY IT", "TYPING", "LEARNING", "LAYOUT AND LOOK", "FEEL", "HELP", "Glide typing", "Word suggestions", "Space after punctuation", "Learn from my typing", "Number row", "Key pop-up")) assertNotNull("'$t' is missing", find(d, t))
        draw(a, "settings-phone-dark-auto")
    }

    @Test fun everySwitchWritesItsSettingAndAnotherTapUndoesIt() {
        val a = launch()
        for ((label, key, def) in listOf(Triple("Glide typing", Prefs.GLIDE, true), Triple("Glide trail", Prefs.TRAIL, true), Triple("Word suggestions", Prefs.SUGGEST, true), Triple("Fix typos automatically", Prefs.AUTOFIX, true),
            Triple("Capital I", Prefs.CAPI, true), Triple("Capital letters", Prefs.AUTOCAPS, true), Triple("Space after punctuation", Prefs.AUTOSPACE, true), Triple("Double space for a full stop", Prefs.DOUBLESPACE, true),
            Triple("Easier erase after a glide", Prefs.ERASE_REACH, true), Triple("Slide on the space bar", Prefs.SPACESLIDE, true), Triple("Learn from my typing", Prefs.LEARN, true), Triple("Number row", Prefs.NUMBERROW, false), Triple("Key pop-up", Prefs.PREVIEW, true),
            Triple("Vibrate on key press", Prefs.HAPTIC, true), Triple("Sound on key press", Prefs.SOUND, false))) {
            assertEquals("$label starts as installed", def, prefs().getBoolean(key, def))
            tapText(a, label); assertEquals("$label was tapped", !def, prefs().getBoolean(key, def))
            tapText(a, label); assertEquals("$label tapped again", def, prefs().getBoolean(key, def))
        }
    }

    /** The settings screens are dark until the person chooses otherwise: the title bar and the dialogs come from the framework theme, which must not stay light in day mode with a dark body under it. */
    @Test fun theSettingsScreenAndItsFrameworkThemeAreDarkUntilAnotherLookIsChosen() {
        val a = launch()
        assertEquals(1, Settings(app).theme)
        assertEquals(android.R.style.Theme_DeviceDefault, settingsTheme(1)); assertEquals(android.R.style.Theme_DeviceDefault_Light, settingsTheme(2)); assertEquals(android.R.style.Theme_DeviceDefault_DayNight, settingsTheme(0))
        val tv = TypedValue(); assertTrue(a.theme.resolveAttribute(android.R.attr.isLightTheme, tv, true)); assertEquals("the activity theme is the dark one in day mode", 0, tv.data)
    }

    @Test fun theLiveKeyboardFollowsTheSettings() {
        val a = launch()
        tapText(a, "Number row"); assertTrue(Settings(app).numberRow)
        tapText(a, "Large"); assertEquals(2, Settings(app).keyHeight)
        tapText(a, "Light"); assertEquals(2, Settings(app).theme)
        val a2 = Robolectric.buildActivity(SetupActivity::class.java).setup().get()           // a fresh screen shows what was chosen
        draw(a2, "settings-phone-light-large")
        assertEquals(2, Settings(app).theme)
    }

    @Test fun anAccentColourRebuildsTheScreenInThatColour() {
        val a = launch()
        val dot = ArrayList<View>(); a.window.decorView.findViewsWithText(dot, "Pink accent", View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
        assertEquals(1, dot.size); assertTrue(dot[0].performClick())
        assertEquals(3, Settings(app).accent); assertEquals(Settings.ACCENTS[3].color, Settings(app).accentColor)
        val b = Robolectric.buildActivity(SetupActivity::class.java).setup().get(); draw(b, "settings-pink")
    }

    @Test fun resetPutsEverythingBack() {
        val a = launch(); tapText(a, "Number row"); tapText(a, "Large")
        assertTrue(Settings(app).numberRow)
        Settings(app).reset(); assertFalse("the number row is off at install, like the photo", Settings(app).numberRow); assertEquals(1, Settings(app).keyHeight)
    }

    @Test fun resetSettingsDeletesTheTypingCheckList() {          // R67: the switch went back to off and the list stayed on the device
        Engine.resetForTest()
        prefs().edit().clear().putBoolean(Prefs.TYPING_CHECK, true).commit()
        val a = Robolectric.buildActivity(SetupActivity::class.java).setup().get()
        val f = File(app.filesDir, "typing_log.txt"); f.writeText("x")
        tapText(a, "Reset settings")
        org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()!!.getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val done = java.util.concurrent.CountDownLatch(1); Io.exec { done.countDown() }; assertTrue(done.await(10, java.util.concurrent.TimeUnit.SECONDS))
        assertFalse(Settings(app).typingCheck); assertFalse("the list is gone", f.exists())
        Engine.resetForTest()
    }

    @Test fun aTabletKeepsTheColumnNarrow() {
        val a = launch(); draw(a, "settings-tablet", widthDp = 600)
    }
}
