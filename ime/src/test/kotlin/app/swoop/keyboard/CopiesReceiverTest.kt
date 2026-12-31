package app.swoop.keyboard

import android.app.Application
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** R68: the owner's app Optimized orders every copy erased. Who is heard, what goes, and that the answer is true. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class CopiesReceiverTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val saved get() = java.io.File(app.filesDir, "clipboard.txt")
    private val cm get() = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    @Before fun noKeyboardOfAnEarlierTest() { KeysService.running = null }

    private fun until(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!ok() && System.currentTimeMillis() < end) { Thread.sleep(5); shadowOf(android.os.Looper.getMainLooper()).idle() }
        assertTrue(what, ok())
    }

    /** Sends the order as Optimized does and gives the result code; [NOBODY] when nobody answered. */
    private fun send(action: String, from: String? = CopiesReceiver.OPTIMIZED, more: (Intent) -> Unit = {}): Int {
        val r = CopiesReceiver(); app.registerReceiver(r, IntentFilter(action))
        var code: Int? = null
        val i = Intent(action); more(i)
        if (from != null) { val p = PendingIntent.getBroadcast(app, 0, Intent().setPackage(from), 0); shadowOf(p).setCreatorPackage(from); i.putExtra(CopiesReceiver.FROM, p) }
        app.sendOrderedBroadcast(i, null, object : BroadcastReceiver() { override fun onReceive(c: Context, x: Intent) { code = resultCode } }, null, NOBODY, null, null)
        until("an answer to $action") { code != null }
        app.unregisterReceiver(r)
        return code!!
    }

    private fun save(vararg lines: String) { saved.writeText("SWOOP-CLIPBOARD 1\n" + lines.joinToString("") { "$it\n" }) }
    private val now get() = System.currentTimeMillis()

    @Test fun withNoKeyboardRunningTheSavedCopiesGo() {
        save("P 5 pinned long ago", "N $now a copy")
        assertEquals(CopiesReceiver.SOME, send(CopiesReceiver.LOOK)); assertTrue("a look changes nothing", saved.exists())
        assertEquals(CopiesReceiver.NONE, send(CopiesReceiver.ERASE)); assertFalse(saved.exists())
        assertEquals(CopiesReceiver.NONE, send(CopiesReceiver.LOOK)); assertEquals("erasing nothing is no failure", CopiesReceiver.NONE, send(CopiesReceiver.ERASE))
    }

    @Test fun copiesOlderThanAnHourAreNoCopies() { save("N ${now - 2 * 3_600_000L} old"); assertEquals(CopiesReceiver.NONE, send(CopiesReceiver.LOOK)) }

    @Test fun nobodyElseIsHeard() {
        save("P 5 pinned")
        for (a in listOf(CopiesReceiver.ERASE, CopiesReceiver.LOOK)) {
            assertEquals("no name", NOBODY, send(a, null)); assertEquals("another app", NOBODY, send(a, "com.example.other")); assertEquals("this app itself", NOBODY, send(a, app.packageName))
            assertEquals("a name is no proof", NOBODY, send(a, null) { it.putExtra(CopiesReceiver.FROM, CopiesReceiver.OPTIMIZED) })
            assertEquals("something else in its place", NOBODY, send(a, null) { it.putExtra(CopiesReceiver.FROM, Bundle()) })
        }
        assertEquals("another order", NOBODY, send("app.swoop.keyboard.SOMETHING"))
        assertTrue(saved.exists())
    }

    @Test fun theRunningKeyboardForgetsTheOpenListAndTheNewestCopy() {
        java.io.File(app.filesDir, "crash_guard.txt").delete()
        val c = Robolectric.buildService(KeysService::class.java).create(); val s = c.get(); val root = s.onCreateInputView() as KeyboardRoot
        until("the empty history was read") { var any: Boolean? = null; KeysService.holdsCopies(app) { any = it }; any == false }
        cm.setPrimaryClip(ClipData.newPlainText("t", "a copy")); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(CopiesReceiver.SOME, send(CopiesReceiver.LOOK))
        root.keys.listener!!.onToolbar(KeysView.TOOL_CLIPBOARD); assertTrue(root.clipboard.isOpen); assertFalse(root.clipboard.store!!.isEmpty)
        cm.clearPrimaryClip()
        assertEquals(CopiesReceiver.NONE, send(CopiesReceiver.ERASE))
        assertTrue(root.clipboard.store!!.isEmpty); assertFalse(saved.exists()); assertEquals(CopiesReceiver.NONE, send(CopiesReceiver.LOOK))
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofSeconds(1))                    // (the test clock stands still by itself, and a copy with the same time stamp is the same copy)
        cm.setPrimaryClip(ClipData.newPlainText("t", "a new copy")); shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals("the keyboard goes on as before", listOf("a new copy"), root.clipboard.store!!.items.map { it.text })
        c.destroy()
        java.io.File(app.filesDir, "crash_guard.txt").delete()
    }

    @Test fun anEndedKeyboardIsNotAsked() {
        java.io.File(app.filesDir, "crash_guard.txt").delete()
        val c = Robolectric.buildService(KeysService::class.java).create(); shadowOf(android.os.Looper.getMainLooper()).idle(); c.destroy()
        save("P 5 pinned"); assertEquals("the file decides", CopiesReceiver.SOME, send(CopiesReceiver.LOOK)); assertEquals(CopiesReceiver.NONE, send(CopiesReceiver.ERASE)); assertFalse(saved.exists())
        java.io.File(app.filesDir, "crash_guard.txt").delete()
    }

    private companion object { const val NOBODY = 0 }
}
