package app.swoop.keyboard

import android.app.ActivityManager.RunningAppProcessInfo
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Looper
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
import java.io.File
import java.time.Duration

/** KB-700: after an update the keyboard changes over to the compiled code by one restart that nobody sees. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29])
class FreshStartTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val guardFile get() = File(app.filesDir, "crash_guard.txt")
    @Volatile private var ends = 0
    private var importance = RunningAppProcessInfo.IMPORTANCE_VISIBLE
    private val realImportance = FreshStart.importance
    private val realEnd = FreshStart.end

    @Before fun setUp() { FreshStart.resetForTest(); FreshStart.importance = { importance }; FreshStart.end = { ends++ } }
    @After fun tearDown() { FreshStart.resetForTest(); FreshStart.importance = realImportance; FreshStart.end = realEnd; guardFile.delete() }

    private fun pass(seconds: Long) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(seconds)); settle(); shadowOf(Looper.getMainLooper()).idle() }
    /** Lets the disk thread, after which the restart is looked at once more on the UI thread, come to its turn. */
    private fun settle() { val done = java.util.concurrent.CountDownLatch(1); Io.exec { done.countDown() }; assertTrue(done.await(5, java.util.concurrent.TimeUnit.SECONDS)) }

    @Test fun aHiddenKeyboardStartsAfreshOnceAndTheCrashGuardForgetsIt() {
        guardFile.writeText("1 2")
        FreshStart.want(app); pass(1); assertEquals("not at once", 0, ends)
        pass(5); assertEquals(1, ends)
        assertFalse("a start on purpose is not a crash", guardFile.exists())
        pass(60); assertEquals("only once", 1, ends)
    }

    @Test fun nothingHappensWhileTheKeyboardIsOnTheScreen() {
        FreshStart.keyboardShown(true); FreshStart.want(app); pass(300); assertEquals(0, ends)
        FreshStart.keyboardShown(false); pass(2); FreshStart.keyboardShown(true); pass(60); assertEquals("opened again in time", 0, ends)
        FreshStart.keyboardShown(false); pass(6); assertEquals(1, ends)
    }

    /** R66: the disk thread was still writing when the restart was decided, and a text box was tapped meanwhile. */
    @Test fun aKeyboardThatComesUpWhileTheDiskIsStillBusyIsNotTakenAway() {
        val gate = java.util.concurrent.CountDownLatch(1); val main = shadowOf(Looper.getMainLooper())
        Io.exec { gate.await() }
        FreshStart.want(app); main.idleFor(Duration.ofSeconds(6))
        FreshStart.keyboardShown(true); gate.countDown(); settle(); main.idle(); assertEquals("shown while the disk was busy", 0, ends)
        FreshStart.keyboardShown(false); pass(6); assertEquals("hidden again: now", 1, ends); pass(60); assertEquals("once", 1, ends)
    }

    @Test fun aKeyboardThatCameAndWentMeanwhileGetsItsQuietSecondsAgain() {
        val gate = java.util.concurrent.CountDownLatch(1); val main = shadowOf(Looper.getMainLooper())
        Io.exec { gate.await() }
        FreshStart.want(app); main.idleFor(Duration.ofSeconds(6))
        FreshStart.keyboardShown(true); FreshStart.keyboardShown(false); gate.countDown(); settle(); main.idle(); assertEquals("only just hidden", 0, ends)
        pass(6); assertEquals(1, ends)
    }

    @Test fun anOpenScreenOfOursIsNotTakenAway() {
        importance = RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        FreshStart.want(app); pass(120); assertEquals(0, ends)
        importance = RunningAppProcessInfo.IMPORTANCE_CACHED; pass(15); assertEquals("it closed only just now: an import may still be running", 0, ends)
        pass(30); assertEquals(1, ends)
    }

    @Test fun aGlideTrainingIsNotTakenAwayAlsoBehindAnotherApp() {
        val training = Robolectric.buildActivity(TrainingActivity::class.java).setup()
        FreshStart.want(app); training.pause().stop(); pass(300); assertEquals("its glides are only in memory", 0, ends)
        training.destroy(); pass(6); assertEquals(1, ends)
    }

    @Test fun theServiceSaysWhenTheKeyboardIsOnTheScreen() {
        val s = Robolectric.setupService(KeysService::class.java)
        s.onWindowShown(); FreshStart.want(app); pass(60); assertEquals("in use", 0, ends)
        s.onWindowHidden(); pass(6); assertEquals(1, ends)
    }

    @Test fun withoutACompileTheKeyboardNeverRestarts() {
        val s = Robolectric.setupService(KeysService::class.java)
        s.onWindowShown(); s.onWindowHidden(); pass(120); assertEquals(0, ends)
    }

    @Test fun androidTellsOnlyTheAppItselfThatItWasUpdated() {
        val found = app.packageManager.queryBroadcastReceivers(Intent(Intent.ACTION_MY_PACKAGE_REPLACED).setPackage(app.packageName), PackageManager.MATCH_DISABLED_COMPONENTS)
        assertEquals(listOf("app.swoop.keyboard.UpdatedReceiver"), found.map { it.activityInfo.name })
        assertFalse(found[0].activityInfo.exported)
        UpdatedReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED)); pass(60); assertEquals("another broadcast does nothing", 0, ends)
    }

    @Test fun theRestartIsWrittenDownAlsoWhenTheKeyboardNeverRanInThisProcess() {          // R67
        CrashLog.resetForTest(); File(app.filesDir, "start_log.txt").delete()
        UpdatedReceiver().onReceive(app, Intent("something.else")); CrashLog.plannedRestart(); assertFalse("another broadcast does nothing", File(app.filesDir, "start_log.txt").exists())
        UpdatedReceiver().onReceive(app, Intent(Intent.ACTION_MY_PACKAGE_REPLACED)); CrashLog.plannedRestart()
        assertTrue(File(app.filesDir, "start_log.txt").readText().contains("restarted on purpose after an update")); CrashLog.clear(app); CrashLog.resetForTest()
    }
}
