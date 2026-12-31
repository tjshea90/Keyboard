package app.swoop.keyboard

import android.app.Application
import android.os.Looper
import app.kestrel.core.input.Key
import org.junit.After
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** R66: the crash record says what failed and where, never what was typed; and what fails while the keyboard is shown costs only that one thing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class CrashLogTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private fun disk() { val done = CountDownLatch(1); Io.exec { done.countDown() }; assertTrue(done.await(10, TimeUnit.SECONDS)) }

    @Before fun setUp() { CrashLog.resetForTest(); CrashLog.install(app); CrashLog.clear(app) }
    @After fun tearDown() { CrashLog.clear(app); CrashLog.resetForTest() }

    @Test fun aCrashIsWrittenDownWithoutItsMessageAndOnlyThreeAreKept() {
        for (i in 1..5) CrashLog.crashed(Thread.currentThread(), IllegalStateException("hunter2 $i", RuntimeException("my secret")))
        val t = CrashLog.text(app)
        assertTrue(t, t.contains("java.lang.IllegalStateException") && t.contains("caused by java.lang.RuntimeException") && t.contains("CrashLogTest"))
        assertFalse(t, t.contains("hunter2") || t.contains("secret"))
        assertEquals("three are kept", 3, t.split("java.lang.IllegalStateException").size - 1)
        CrashLog.clear(app); assertTrue(CrashLog.text(app).contains("last crash: none"))
    }

    @Test fun androidStillHandlesTheCrash() {
        val real = Thread.getDefaultUncaughtExceptionHandler()
        try {
            var told: Throwable? = null
            Thread.setDefaultUncaughtExceptionHandler { _, e -> told = e }
            CrashLog::class.java.getDeclaredField("installed").apply { isAccessible = true }.setBoolean(CrashLog, false)
            CrashLog.install(app)
            val boom = IllegalStateException("x")
            Thread.getDefaultUncaughtExceptionHandler()!!.uncaughtException(Thread.currentThread(), boom)
            assertTrue("the handler that was there is called", told === boom)
            assertTrue(CrashLog.text(app).contains("IllegalStateException"))
        } finally { Thread.setDefaultUncaughtExceptionHandler(real) }
    }

    @Test fun aTaskThatRunsOutOfMemoryDoesNotStopTheNextOne() {
        Io.exec { throw OutOfMemoryError("typed words") }
        val worker = GlideHost.idleThread("test-worker"); val next = CountDownLatch(1)
        worker.execute { throw OutOfMemoryError("typed words") }; worker.execute { next.countDown() }
        assertTrue("the next task runs", next.await(10, TimeUnit.SECONDS)); disk(); disk()
        val t = CrashLog.text(app)
        assertTrue(t, t.contains("in disk") && t.contains("in test-worker") && t.contains("java.lang.OutOfMemoryError")); assertFalse(t.contains("typed words"))
    }

    @Test fun theSameFailureIsWrittenOncePerRun() {
        fun fail() = IllegalArgumentException("x")
        for (i in 1..4) CrashLog.caught("glide", fail())
        disk(); assertEquals(1, CrashLog.text(app).split("in glide").size - 1)
    }

    @Test fun theStartsAreListedNewestFirstAndOnlyTheLastTwenty() {
        for (i in 1..23) CrashLog.started(i == 23)
        disk(); val line = CrashLog.text(app).lines().last { it.startsWith("keyboard starts") }
        assertEquals(20, line.split(" process").size - 1); assertTrue(line, line.substringBefore(";").contains("safe layout"))
    }

    @Test fun aStepThatFailsWhileTheKeyboardIsShownLeavesTheKeyboardWorking() {
        java.io.File(app.filesDir, "crash_guard.txt").delete()
        val s = Robolectric.setupService(KeysService::class.java)
        var reached = false
        assertFalse(s.stage("show: settings") { throw OutOfMemoryError("x") })
        assertTrue(s.stage("show: next") { reached = true }); assertTrue(reached)
        val keys = (s.onCreateInputView() as KeyboardRoot).keys
        // a text box that breaks the set-up: the keys still come up, with nothing learned from it
        s.onStartInputView(object : android.view.inputmethod.EditorInfo() { }.apply { packageName = "x"; inputType = android.text.InputType.TYPE_CLASS_TEXT }, false)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(keys.listener != null)
        java.io.File(app.filesDir, "crash_guard.txt").delete()
    }

    @Test fun afterAFailedStartNothingOfTheLastBoxStaysSwitchedOn() {          // R67: no copy chip, no spacing or capitalising left over
        Engine.resetForTest()
        val et = android.widget.EditText(app); val ei = android.view.inputmethod.EditorInfo(); et.inputType = android.text.InputType.TYPE_CLASS_TEXT
        val ic = et.onCreateInputConnection(ei)!!
        val p = KeyboardPresenter(app, { ic }, { Engine.host(app) }, { it.run() }); val v = KeysView(app); p.view = v
        p.clipChipSource = { ClipOffer("secret", 1_000L, false) }
        p.startInput(ei); p.startFailed()
        for (c in "i  hello.x") p.onKey(Key.Ch(c.toString()))
        assertEquals("i  hello.x", et.text.toString().replaceFirstChar { it.lowercaseChar() })          // (the first letter may have the automatic capital)
        assertTrue(v.currentCandidates().toString(), v.currentCandidates().isEmpty())
        Engine.resetForTest()
    }

    @Test fun afterAFailedStartNothingIsLearnedAndTheKeysStillType() {
        val et = android.widget.EditText(app); val ei = android.view.inputmethod.EditorInfo(); et.inputType = android.text.InputType.TYPE_CLASS_TEXT
        val ic = et.onCreateInputConnection(ei)!!
        val p = KeyboardPresenter(app, { ic }, { Engine.host(app) }, { it.run() }); val v = KeysView(app); p.view = v
        p.startInput(ei); p.startFailed()
        for (c in "ab") p.onKey(Key.Ch(c.toString()))
        p.onKey(Key.Ch(" "))
        assertEquals("ab ", et.text.toString().lowercase())
        val done = CountDownLatch(1); var saved = "?"; Engine.host(app).engine.exportText(null, null) { saved = it; done.countDown() }; assertTrue(done.await(10, TimeUnit.SECONDS))
        assertFalse(saved, Regex("\\bab\\b").containsMatchIn(saved))
        Engine.resetForTest()
    }

    // ---- R67: who switched or ended the keyboard, and callbacks that fail
    private fun starts(): String { disk(); return CrashLog.text(app).lines().last { it.startsWith("keyboard starts") } }

    @Test fun aNoteStandsBetweenTheStartsNewestFirst() {
        CrashLog.started(false); CrashLog.note("keyboard list opened"); CrashLog.started(false)
        val l = starts().substringAfter(": ").split("; "); assertEquals(3, l.size); assertTrue(l.toString(), l[0].contains("process") && l[1].endsWith("keyboard list opened") && l[2].contains("process"))
    }

    @Test fun theServiceWritesDownWhichKeyboardWasChosenWhenItEnds() {
        fun end(): String { Robolectric.buildService(KeysService::class.java).create().destroy(); return starts().substringAfter(": ").substringBefore("; ") }
        assertTrue(end().endsWith("service ended, chosen keyboard: unknown"))
        android.provider.Settings.Secure.putString(app.contentResolver, android.provider.Settings.Secure.DEFAULT_INPUT_METHOD, "com.example.other/.Keys")
        assertTrue(end().endsWith("service ended, chosen keyboard: com.example.other"))
        java.io.File(app.filesDir, "crash_guard.txt").delete()
    }

    @Test fun theGlobeKeyAndTheHeldSpaceBarAreWrittenDown() {
        val s = Robolectric.setupService(KeysService::class.java); val keys = (s.onCreateInputView() as KeyboardRoot).keys
        keys.listener!!.onPickKeyboard(); assertTrue(starts(), starts().contains("keyboard list opened") && !starts().contains("next keyboard"))
        keys.listener!!.onKey(Key.NextKeyboard); assertTrue(starts(), starts().contains("asked for the next keyboard"))
        java.io.File(app.filesDir, "crash_guard.txt").delete()
    }

    /** Everything of ours behind the service fails; Android's callbacks still come back, and each failure is written down under its own name. */
    @Test fun aCallbackThatFailsDoesNotEndTheKeyboard() {
        val c = Robolectric.buildService(KeysService::class.java).create(); val s = c.get(); s.onCreateInputView()
        val post = KeysService::class.java.getDeclaredField("presenter\$delegate").apply { isAccessible = true }
        val real = (post.get(s) as Lazy<*>).value as KeyboardPresenter
        @Suppress("UNCHECKED_CAST") val poster = KeyboardPresenter::class.java.getDeclaredField("post").apply { isAccessible = true }.get(real) as (Runnable) -> Unit
        @Suppress("UNCHECKED_CAST") val later = KeyboardPresenter::class.java.getDeclaredField("postLater").apply { isAccessible = true }.get(real) as (Runnable, Long) -> Unit
        poster(Runnable { throw OutOfMemoryError("x") }); later(Runnable { throw OutOfMemoryError("x") }, 10); shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50))
        post.set(s, object : Lazy<KeyboardPresenter> { override val value: KeyboardPresenter get() = throw IllegalStateException("hunter2"); override fun isInitialized() = true })
        s.onUpdateSelection(0, 0, 1, 1, -1, -1); s.onFinishInputView(false); s.onFinishInput(); s.onWindowShown(); s.onWindowHidden()
        s.onStartInputView(android.view.inputmethod.EditorInfo(), false)
        KeysService::class.java.getDeclaredField("root").apply { isAccessible = true }.let { f -> val r = f.get(s) as KeyboardRoot; r.host!!.geometryChanged(); r.keys.layout(0, 0, 300, 200) }
        val insets = android.inputmethodservice.InputMethodService.Insets(); s.onComputeInsets(insets)
        c.destroy(); disk(); disk()
        val all = java.io.File(app.filesDir, "caught_log.txt").readText()
        assertTrue(all, all.contains("in end: save") && all.contains("in keys m")); assertFalse(all, all.contains("hunter2"))
        FreshStart.resetForTest(); java.io.File(app.filesDir, "crash_guard.txt").delete()
    }
}
