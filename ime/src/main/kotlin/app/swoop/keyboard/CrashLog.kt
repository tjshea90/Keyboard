package app.swoop.keyboard

import android.content.Context
import android.os.Process
import android.os.SystemClock
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * R66 (owner 2026-12-29: "sometimes, but rarely, the keyboard app crashes and does not appear"): what went wrong and when the keyboard started, for the Diagnostics screen. It keeps the last [KEEP] crashes, the last [KEEP]
 * failures that were caught (the keyboard went on without that one thing) and the last [STARTS] starts, and between them who switched or ended the keyboard ([note]). Many starts with no crash between them mean that Android
 * ended the keyboard to free memory; a start of a new process with no "service ended" line before it means that the process was killed or force-stopped (after a force-stop Android chooses another keyboard by itself).
 * It holds the kind of error and places in the code only, NEVER an error's message: a message can contain typed text. Three small private files; nothing runs while typing. Nothing in here may ever throw.
 */
object CrashLog {
    private const val KEEP = 3
    private const val STARTS = 20
    private const val FRAMES = 10
    private const val MAX_CHARS = 2_000
    private const val CRASHES = "crash_log.txt"
    private const val CAUGHT = "caught_log.txt"
    private const val STARTED = "start_log.txt"
    private const val BETWEEN = "\n\n"

    @Volatile private var dir: File? = null
    private var version = "?"
    private var installed = false
    /** The failures already written in this process: one that comes back with every key is written once. */
    private val seen = HashSet<String>()

    /** Once per process (the keyboard, or the settings screen when that comes first): crashes are written down, then Android handles them exactly as before. */
    fun install(context: Context) {
        try {
            synchronized(this) {
                dir = context.filesDir
                if (installed) return
                installed = true
            }
            version = try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?" } catch (_: Exception) { "?" }
            val before = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { t, e ->
                crashed(t, e)
                before?.uncaughtException(t, e)
            }
        } catch (_: Throwable) { }
    }

    /** The process is about to end: written here and now. */
    internal fun crashed(thread: Thread, e: Throwable) { try { put(CRASHES, describe("on ${thread.name}", e), KEEP) } catch (_: Throwable) { } }

    /** Something failed at [where] (a name in the code) and was contained; any thread, written on the disk thread. */
    fun caught(where: String, e: Throwable) {
        try {
            if (dir == null) return
            val top = e.stackTrace.firstOrNull()
            synchronized(seen) { if (seen.size >= 20 || !seen.add("$where ${e.javaClass.name} ${top?.className}.${top?.methodName}")) return }
            val text = describe("in $where", e)
            Io.exec { put(CAUGHT, text, KEEP) }
        } catch (_: Throwable) { }
    }

    /** The keyboard's service starts (UI thread; written on the disk thread). [age]: how long this process has run, so a new process can be told from a service Android only made again. */
    fun started(safeMode: Boolean) {
        try {
            val age = (SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()) / 1000
            val line = stamp() + (if (age < 30) " new process" else " same process") + (if (safeMode) ", safe layout" else "")
            Io.exec { put(STARTED, line, STARTS) }
        } catch (_: Throwable) { }
    }

    /** R67 (owner 2026-12-31: "It automatically switches to a "linkmeter" input keyboard"): Swoop itself is about to leave the screen or was told to, in fixed words ([what] never holds anything typed). Any thread; written on the disk thread. */
    fun note(what: String) {
        try {
            if (dir == null) return
            val line = stamp() + " " + what
            Io.exec { put(STARTED, line, STARTS) }
        } catch (_: Throwable) { }
    }

    /** The one restart on purpose after an update ([FreshStart]): so that the next start is not read as Android ending the keyboard. Written at once: the process ends next. */
    fun plannedRestart() { try { put(STARTED, stamp() + " restarted on purpose after an update", STARTS) } catch (_: Throwable) { } }

    /** For the Diagnostics screen (reads files: not on the UI thread). */
    fun text(context: Context): String = try {
        val d = context.filesDir
        buildString {
            val crashes = read(d, CRASHES)
            if (crashes.isEmpty()) appendLine("last crash: none") else { appendLine("last crashes (newest first):"); for (c in crashes) appendLine(c) }
            val caught = read(d, CAUGHT)
            if (caught.isEmpty()) appendLine("caught failures: none") else { appendLine("caught failures (newest first):"); for (c in caught) appendLine(c) }
            val starts = read(d, STARTED)
            append("keyboard starts (newest first): ").append(if (starts.isEmpty()) "none written down yet" else starts.joinToString("; "))
        }
    } catch (_: Throwable) { "crash record: could not be read" }

    /** The person cleared the record (disk thread). */
    fun clear(context: Context) {
        synchronized(seen) { seen.clear() }
        synchronized(this) { for (n in listOf(CRASHES, CAUGHT, STARTED)) try { File(context.filesDir, n).delete() } catch (_: Exception) { } }
    }

    /** Kind of error, causes and places in the code; no message, ever. */
    internal fun describe(where: String, e: Throwable): String {
        val rt = Runtime.getRuntime()
        val used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024)
        val b = StringBuilder(600)
        b.append(stamp()).append(" version ").append(version).append(' ').append(where).append(", heap ").append(used).append(" of ").append(rt.maxMemory() / (1024 * 1024)).append(" MB")
        var x: Throwable? = e
        var depth = 0
        while (x != null && depth < 3) {
            b.append('\n').append(if (depth == 0) "  " else "  caused by ").append(x.javaClass.name)
            for (f in x.stackTrace.take(if (depth == 0) FRAMES else FRAMES / 2)) b.append("\n    ").append(f.className).append('.').append(f.methodName).append(':').append(f.lineNumber)
            x = x.cause?.takeIf { it !== x }
            depth++
        }
        return if (b.length > MAX_CHARS) b.substring(0, MAX_CHARS) else b.toString()
    }

    private fun stamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    private fun read(d: File, name: String): List<String> { val f = File(d, name); return if (f.isFile) f.readText().split(BETWEEN).filter { it.isNotBlank() } else emptyList() }

    /** [entry] goes in front, the oldest beyond [keep] go. A temp file first, so a process that dies here leaves the old record whole. */
    private fun put(name: String, entry: String, keep: Int) {
        synchronized(this) {
            val d = dir ?: return
            val text = (listOf(entry) + (try { read(d, name) } catch (_: Exception) { emptyList<String>() })).take(keep).joinToString(BETWEEN)
            val tmp = File(d, "$name.tmp"); val f = File(d, name)
            tmp.writeText(text)
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    internal fun resetForTest() { synchronized(seen) { seen.clear() }; dir = null }
}
