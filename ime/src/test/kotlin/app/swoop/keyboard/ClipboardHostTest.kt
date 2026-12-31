package app.swoop.keyboard

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Owner R20a: the newest copy as the first box of the strip: how old it may be, what is secret, what the history keeps. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class ClipboardHostTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private var offset = 0L
    /** Every copy has its own time stamp, as on a device (Robolectric's clock stands still, so all of them would look like one copy). */
    private var stamp = 0L
    private fun host() = reopened().also { File(app.filesDir, "clipboard.txt").delete() }
    /** The keyboard's process started again: the files are still there. */
    private fun reopened() = ClipboardHost(app) { System.currentTimeMillis() + offset }.also { it.stampOf = { stamp } }
    private fun File(dir: java.io.File, n: String) = java.io.File(dir, n)
    private fun copy(text: String, sensitive: Boolean = false) {
        stamp++
        val clip = ClipData.newPlainText("t", text)
        if (sensitive) clip.description.extras = PersistableBundle().apply { putBoolean(ClipboardHost.SENSITIVE_EXTRA, true) }
        (app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
    }

    @Test fun aFreshCopyIsOfferedAndAnOldOneIsNot() {
        val h = host(); copy("hello there"); h.capture()
        val o = h.latestFresh(CLIP_CHIP_TTL_MS); assertNotNull(o); assertEquals("hello there", o!!.text); assertFalse(o.sensitive)
        offset = CLIP_CHIP_TTL_MS - 30_000L; assertNotNull("just under the limit", h.latestFresh(CLIP_CHIP_TTL_MS))
        offset = CLIP_CHIP_TTL_MS + 30_000L; assertNull("just over it", h.latestFresh(CLIP_CHIP_TTL_MS))
    }

    @Test fun theOfferWorksWithTheHistoryOffAndKeepsNothingOnDisk() {
        val h = host(); copy("only in memory"); assertFalse(h.capture(history = false))
        assertEquals("only in memory", h.latestFresh(CLIP_CHIP_TTL_MS)!!.text); assertTrue("the history stays empty", h.store.isEmpty)
        val on = host(); copy("kept"); assertTrue(on.capture(history = true)); assertEquals(1, on.store.size)
    }

    @Test fun aSensitiveCopyIsOfferedAsASecretAndNeverKeptInTheHistory() {
        val h = host(); copy("p4ssw0rd", sensitive = true); assertFalse(h.capture(history = true))
        val o = h.latestFresh(CLIP_CHIP_TTL_MS)!!; assertTrue(o.sensitive); assertEquals("p4ssw0rd", o.text); assertTrue("not in the history", h.store.isEmpty)
        copy("an ordinary copy"); h.capture(); assertFalse("the next copy is not secret", h.latestFresh(CLIP_CHIP_TTL_MS)!!.sensitive)
    }

    @Test fun clearingEmptiesAndroidsClipboardSoTheLastCopyCannotBePasted() {
        // owner 2026-12-18: after "Clear all" the last thing copied must not paste anywhere
        val h = host(); copy("last copy"); h.capture(); assertNotNull(h.latestFresh(CLIP_CHIP_TTL_MS))
        h.clearSystem()
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        assertFalse("Android's clipboard is empty", cm.hasPrimaryClip()); assertNull(cm.primaryClip)
        assertNull("the strip offers nothing", h.latestFresh(CLIP_CHIP_TTL_MS))
        assertFalse("a capture after the clear keeps nothing", h.capture()); assertNull(h.latest)
    }

    // ---- R68: Optimized erases every copy, and what is gone from Android's clipboard is not offered here
    private val saved get() = File(app.filesDir, "clipboard.txt")
    private fun until(what: String, ok: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!ok() && System.currentTimeMillis() < end) { Thread.sleep(5); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle() }
        assertTrue(what, ok())
    }
    private fun ClipboardHost.erased(): Boolean { var r: Boolean? = null; eraseAll { r = it }; until("an answer") { r != null }; return r!! }
    private fun ClipboardHost.any(): Boolean { var r: Boolean? = null; holdsAny { r = it }; until("an answer") { r != null }; return r!! }

    @Test fun erasingTakesEverythingThePinnedOnesAndTheFileToo() {
        val h = host(); copy("pinned"); h.capture(); h.store.pin("pinned", true); copy("p4ss", sensitive = true); h.capture(); copy("last"); h.capture(); h.save()
        until("saved") { saved.isFile && saved.readText().contains("last") }
        assertTrue(h.any())
        assertTrue("the answer says that all is gone", h.erased())
        assertTrue(h.store.isEmpty); assertNull(h.latest); assertFalse(h.latestSensitive); assertFalse(saved.exists()); assertFalse(File(app.filesDir, "clipboard.txt.tmp").exists()); assertFalse(h.any())
        val again = reopened(); again.ensureLoaded(); assertTrue("nor does a new start of the keyboard bring one back", again.store.isEmpty)
        (app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).clearPrimaryClip(); assertFalse(again.capture()); assertNull(again.latest)
        copy("afterwards"); assertTrue("the next copy is kept as ever", h.capture()); assertEquals(1, h.store.size); assertEquals("afterwards", h.latestFresh(CLIP_CHIP_TTL_MS)!!.text)
    }

    @Test fun aSaveStillInLineDoesNotBringTheFileBack() {
        val h = host(); copy("one"); h.capture(); repeat(20) { h.save() }
        assertTrue(h.erased()); val done = java.util.concurrent.CountDownLatch(1); Io.exec { done.countDown() }; done.await(5, java.util.concurrent.TimeUnit.SECONDS)
        assertFalse(saved.exists())
    }

    @Test fun erasingWhileTheSavedCopiesAreStillBeingRead() {
        val first = host(); copy("saved before"); first.capture(); until("saved") { saved.isFile }
        val h = reopened(); val posted = java.util.concurrent.LinkedBlockingQueue<Runnable>()
        h.preload { posted.add(it) }; copy("meanwhile"); assertFalse("it waits for the saved ones", h.capture())
        assertTrue(h.any())
        assertTrue(h.erased())
        posted.poll(5, java.util.concurrent.TimeUnit.SECONDS)!!.run()                     // the late read lands now
        assertTrue("neither the saved copy nor the one that waited", h.store.isEmpty); assertNull(h.latest); assertFalse(saved.exists())
    }

    @Test fun withoutARunningKeyboardTheFileGoes() {
        val h = host(); copy("saved"); h.capture(); h.store.pin("saved", true); h.save(); until("saved") { saved.isFile && saved.readText().contains("P ") }
        val fresh = reopened(); assertTrue("read, and nothing kept of it", fresh.any()); assertTrue(fresh.erased()); assertFalse(saved.exists()); assertFalse(reopened().any())
    }

    @Test fun aCopyThatIsGoneFromAndroidsClipboardIsNotOfferedButTheHistoryStays() {
        // a password manager empties the clipboard after half a minute: its copy must go from the strip, and the history must not suffer
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val h = host(); copy("a note"); h.capture(); copy("p4ss", sensitive = true); h.capture(); assertNotNull(h.latestFresh(CLIP_CHIP_TTL_MS))
        cm.clearPrimaryClip(); assertFalse(h.capture())
        assertNull(h.latestFresh(CLIP_CHIP_TTL_MS)); assertFalse(h.latestSensitive); assertEquals(1, h.store.size)
        // another app only puts something else there: the history stays as well
        copy("other"); h.capture(); assertEquals(2, h.store.size)
    }

    @Test fun aLookThatAndroidRefusesOnlyHidesTheOfferUntilTheNextOne() {
        // with the screen locked Android shows nobody the clipboard; the same copy is back afterwards, with its own age, and is no second card
        val h = host(); copy("a street"); assertTrue(h.capture()); val at = h.latest!!.at
        val clip = (app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip!!
        (app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).clearPrimaryClip(); h.capture(); assertNull(h.latest)
        (app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(clip)
        assertFalse(h.capture()); assertEquals("a street", h.latest!!.text); assertTrue(h.latest!!.at >= at); assertEquals(1, h.store.size)
    }

    @Test fun aNewCopyOfTheSameTextIsANewCopyWithANewTime() {
        val h = host(); copy("same"); h.capture(); val first = h.latest!!.at
        Thread.sleep(5); copy("same"); h.capture()
        assertTrue("a new time, so a chip that was used or dismissed comes back: ${h.latest!!.at} vs $first", h.latest!!.at >= first)
    }

    @Test fun theSavedHistoryIsReadInTheBackgroundAndACopyMadeMeanwhileJoinsIt() {
        // R57 (audit R3-06): the first app opened used to wait while the keyboard read the saved history on the UI thread
        val first = host(); copy("saved before"); assertTrue(first.capture()); first.save()
        val f = File(app.filesDir, "clipboard.txt")
        val until = System.currentTimeMillis() + 5_000
        while (!(f.isFile && f.readText().contains("saved before")) && System.currentTimeMillis() < until) Thread.sleep(10)
        assertTrue("the history was saved", f.isFile)
        val h = reopened()
        val posted = java.util.concurrent.LinkedBlockingQueue<Runnable>()
        var loads = 0; h.onLoaded = { loads++ }
        h.preload { posted.add(it) }
        copy("copied while reading"); assertFalse("the copy waits for the history", h.capture())
        assertTrue("nothing read on this thread yet", h.store.isEmpty)
        val done = posted.poll(5, java.util.concurrent.TimeUnit.SECONDS); assertNotNull("the read finished on the Io thread", done)
        done!!.run()
        assertEquals("the saved copy and the new one", 2, h.store.size)
        assertEquals(1, loads)
        // a history wanted before the background read lands is read at once, and the late read is then dropped
        val h2 = reopened(); val posted2 = java.util.concurrent.LinkedBlockingQueue<Runnable>()
        h2.preload { posted2.add(it) }
        h2.ensureLoaded(); val n = h2.store.size; assertTrue(n >= 1)
        posted2.poll(5, java.util.concurrent.TimeUnit.SECONDS)!!.run()
        assertEquals("not loaded twice", n, h2.store.size)
    }

    @Test fun aDeletedCardStaysDeletedAndTheNewestCopyGrowsOld() {
        // R66: the keyboard looks at the clipboard every time it opens, and each time the same copy was added again
        val h = host(); copy("a street"); assertTrue(h.capture()); h.store.remove("a street"); h.save()
        assertFalse("the keyboard opens again: the same copy is no news", h.capture()); assertTrue(h.store.isEmpty)
        val again = reopened(); assertFalse("nor after the keyboard's process ended", again.capture()); assertTrue(again.store.isEmpty)
        assertEquals("the strip still offers it while it is fresh", "a street", again.latest!!.text)
        copy("a street"); assertTrue("copied once more: a new copy", again.capture()); assertEquals(1, again.store.size)
        for (min in 10..70 step 10) { offset = min * 60_000L; again.capture() }
        assertTrue("an hour later it is gone although the keyboard was opened all the time", again.store.isEmpty)
    }

    @Test fun aCopyMadeWithTheHistoryOffIsKeptWhenItIsSwitchedOn() {
        val h = host(); copy("later"); assertFalse(h.capture(history = false)); assertTrue(h.capture(history = true)); assertEquals(1, h.store.size)
    }

    @Test fun aCopyWithoutATimeStampIsAddedAsBefore() {
        val h = host(); h.stampOf = { 0L }; copy("x"); assertTrue(h.capture()); h.store.remove("x"); assertTrue(h.capture()); assertEquals(1, h.store.size)
    }

    @Test fun blankCopiesAreIgnored() { val h = host(); copy("   "); h.capture(); assertNull(h.latestFresh(CLIP_CHIP_TTL_MS)) }
    @Test fun anAppThatEmptiesTheClipboardWithAnEmptyTextTakesTheLastCopyOffTheStripAndNothingElse() {
        for (empty in listOf("", " ")) { val h = host(); copy("p4ss then gone"); h.capture(); assertNotNull(h.latestFresh(CLIP_CHIP_TTL_MS)); copy(empty); assertFalse(h.capture()); assertNull(h.latestFresh(CLIP_CHIP_TTL_MS)); assertEquals("the list stays", 1, h.store.size) }
    }

    // ---- R67: the keyboard opens without fetching a copy it already has, and never opens a copied file
    /** Replaces the text behind the same time stamp: whoever still sees the old text did not fetch the clip again. */
    private fun swapBehindTheSameStamp(text: String) { stamp--; copy(text) }

    @Test fun aCopyAlreadyTakenIsNotFetchedAgainAndANewStampIs() {
        val h = host(); copy("first"); assertTrue(h.capture()); swapBehindTheSameStamp("other")
        assertFalse(h.capture()); assertEquals("first", h.latest!!.text)
        assertFalse("nor with the history off", h.capture(history = false)); assertEquals("first", h.latest!!.text)
        copy("other"); assertTrue(h.capture()); assertEquals("other", h.latest!!.text)
        h.clearSystem(); copy("again"); assertTrue(h.capture()); assertEquals("again", h.latest!!.text)
    }

    @Test fun aCopyWithoutAStampIsAlwaysFetched() {
        val h = host(); h.stampOf = { 0L }; copy("one"); h.capture(); copy("two"); h.capture(); assertEquals("two", h.latest!!.text)
    }

    @Test fun aCopiedFileIsNeverOpenedAndEndsTheOfferOfTheTextBeforeIt() {
        val opened = java.util.concurrent.atomic.AtomicInteger()
        val provider = object : android.content.ContentProvider() {
            override fun onCreate() = true
            override fun query(u: android.net.Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): android.database.Cursor? { opened.incrementAndGet(); return null }
            override fun getType(u: android.net.Uri): String { opened.incrementAndGet(); return "text/plain" }
            override fun getStreamTypes(u: android.net.Uri, f: String): Array<String> { opened.incrementAndGet(); return arrayOf("text/plain") }
            override fun insert(u: android.net.Uri, v: android.content.ContentValues?): android.net.Uri? = null
            override fun delete(u: android.net.Uri, s: String?, a: Array<String>?) = 0
            override fun update(u: android.net.Uri, v: android.content.ContentValues?, s: String?, a: Array<String>?) = 0
            override fun openFile(u: android.net.Uri, m: String): android.os.ParcelFileDescriptor? { opened.incrementAndGet(); throw java.io.FileNotFoundException() }
        }
        org.robolectric.shadows.ShadowContentResolver.registerProviderInternal("some.app", provider)
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val h = host(); copy("a password", sensitive = true); h.capture(); assertNotNull(h.latest)
        stamp++; cm.setPrimaryClip(ClipData("file", arrayOf("text/plain"), ClipData.Item(android.net.Uri.parse("content://some.app/big.txt"))))
        assertFalse(h.capture()); assertEquals("the other app was not asked", 0, opened.get())
        assertNull("the older copy is not the newest one any more", h.latest); assertFalse(h.latestSensitive); assertTrue(h.store.isEmpty)
        stamp++; cm.setPrimaryClip(ClipData("link", arrayOf("text/plain"), ClipData.Item("the words", null, android.net.Uri.parse("content://some.app/x"))))
        assertTrue("text that comes with a file is still text", h.capture()); assertEquals("the words", h.latest!!.text); assertEquals(0, opened.get())
    }

    // ---- R69: the stamp of the newest copy is written behind the list it belongs to; what has aged out leaves the file
    private fun marks() = app.getSharedPreferences("clip_marks_probe", 0)
    @Test fun aCopyWhoseSaveFailedIsTakenAgainAfterARestart() {
        val h = host(); saved.delete(); val wall = File(app.filesDir, "clipboard.txt.tmp"); wall.delete(); wall.mkdirs(); File(wall, "x").writeText("x")          // nothing can be written there
        copy("not saved"); assertTrue(h.capture()); idleDisk(); assertFalse(saved.exists())
        wall.deleteRecursively()
        val again = reopened(); assertTrue("the copy is still new to it", again.capture()); assertEquals("not saved", again.store.items().first().text)
        until("saved now") { saved.isFile && saved.readText().contains("not saved") }; idleDisk()
        assertFalse("and known after the next start", reopened().capture())
    }
    private fun idleDisk() { val done = java.util.concurrent.CountDownLatch(1); Io.exec { done.countDown() }; done.await(5, java.util.concurrent.TimeUnit.SECONDS) }

    @Test fun aCopyPastItsHourLeavesTheFileWhenTheKeyboardHides() {
        val h = host(); copy("one hour only"); h.capture(); until("saved") { saved.isFile && saved.readText().contains("one hour only") }; idleDisk()
        val at = saved.lastModified(); h.tidy(); idleDisk(); assertEquals("nothing to do: nothing written", at, saved.lastModified())
        offset = 30L * 24 * 60 * 60 * 1000; h.latestFresh(CLIP_CHIP_TTL_MS); h.ensureLoaded(); h.store.expire(System.currentTimeMillis() + offset); h.tidy()
        until("gone from the file") { !saved.exists() || !saved.readText().contains("one hour only") }
    }
}
