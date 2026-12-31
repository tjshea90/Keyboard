package app.swoop.keyboard

import android.content.Context
import app.kestrel.core.input.glide.GlideKeys
import app.kestrel.core.input.glide.GlideTyping
import app.kestrel.core.input.glide.TypingLog
import app.kestrel.core.input.glide.UserWords
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Owns the glide engine for the keyboard's process: where the word list and the learned memory live on disk, and the two worker threads (the engine's
 * own, which owns all learned state; and one for the live previews, so a preview never holds up the decode when the finger lifts). The threads exist only
 * while there is work: nothing runs while the keyboard is idle (plan 6.5). The learned memory file is private to the app and never leaves it except by
 * the owner's Export. Nothing here ever logs a word.
 */
class GlideHost(
    private val context: Context,
    private val engineExecutor: Executor = idleThread("swoop-glide"),
    previewExecutor: Executor = idleThread("swoop-preview"),
    /** R53: where the thumb habit file is written (the disk thread; tests pass a direct one): the engine thread used to write it itself after every kept glide. */
    private val io: Executor = Executor { r -> Io.exec { r.run() } },
    loadMain: (() -> ByteArray?)? = null,
) {
    private val personalFile = File(context.filesDir, "glide_personal.txt")
    private val habitFile = File(context.filesDir, "glide_habit.txt")
    private val ownFile = File(context.filesDir, "own_words.txt")
    private val dictFile = File(context.filesDir, "user_dictionary.txt")
    private val emailFile = File(context.filesDir, "email_addresses.txt")
    private val typingFile = File(context.filesDir, "typing_log.txt")

    val engine: GlideTyping = GlideTyping(
        loadMain = loadMain ?: { try { context.assets.open("glide/en.klx").use { it.readBytes() } } catch (e: Exception) { null } },
        executor = engineExecutor,
        loadPersonal = { readWithBackup(personalFile) },
        savePersonal = { text -> io.execute { if (!writeAtomically(personalFile, text)) personalFailed() } },      // R54: the file is written on the disk thread (in order), not on the engine thread between glides
        previewExecutor = previewExecutor,
        saveOwn = { text -> saveOwn(text) },
        loadDictionary = { readWithBackup(dictFile) },
        saveDictionary = { text -> io.execute { writeAtomically(dictFile, text) } },
        loadShape = { try { context.assets.open("glide/futo_encoder.bin").use { it.readBytes() } } catch (e: Exception) { null } },          // R46: the official FUTO Swipe encoder
        loadShapeDecoder = { try { context.assets.open("glide/futo_decoder.bin").use { it.readBytes() } } catch (e: Exception) { null } },   // and its English decoder
        loadContext = { try { context.assets.open("glide/en.klm") } catch (e: Exception) { null } },        // R42-5: the language model (a big file, streamed: the heap never holds it twice)
        note = { Diag.d(it) },
    )

    private fun personalFailed() = engine.personalSaveFailed()          // (R69; a function of its own: the engine is still being made where it is named above)

    private var preparedFor = ""
    private var prepareRetries = 0

    /** What the keyboard knows about this person, in words, read from the saved memory (numbers only; any thread). */
    fun learnedSummary(): String = synchronized(summaryLock) {          // R67: its own lock, never this object's: the UI thread takes that one at every show (typingLog), and a long parse must not hold it up
        val bak = File(personalFile.parentFile, personalFile.name + ".bak")
        // R67: the same files give the same text (the Settings screen asks twice as it opens: no second parse). The key is taken BEFORE reading, so a write during the read shows next time
        val now = System.currentTimeMillis(); val changed = personalFile.lastModified(); val bakChanged = bak.lastModified()
        val key = listOf(changed, personalFile.length(), bakChanged, bak.length())
        if (key == summaryKey) return@synchronized summaryText
        summaryReads++
        var failed = false
        val m = try {
            val text = readWithBackup(personalFile)          // R54: the backup too, as the engine reads it
            if (text == null && (personalFile.length() > 0 || bak.length() > 0)) failed = true
            text?.let { app.kestrel.core.input.glide.PersonalModel.parse(it) }
        } catch (e: Exception) { failed = true; null }
        val said = if (m == null || m.isEmpty) "Nothing yet. It starts learning with the first words you type." else {
            val n = java.text.NumberFormat.getIntegerInstance(java.util.Locale.US)
            val c = m.confusionCount
            "${n.format(m.wordCount)} of your words and ${n.format(m.pairCount)} word pairs" + (if (c > 0) ", and ${n.format(c)} corrections you made" else "") + "."
        }
        // R67: Android 10 gives file times in whole seconds: a file written just now could be written again with the same time and length, so its text is not kept
        val keep = !failed && now - changed >= 2000 && now - bakChanged >= 2000
        summaryKey = if (keep) key else null; summaryText = if (keep) said else ""
        said
    }

    private val summaryLock = Any()
    private var summaryKey: List<Long>? = null
    private var summaryText = ""
    /** Tests: how many times [learnedSummary] has read the file. */
    internal var summaryReads = 0; private set

    /**
     * R32c: the e-mail addresses this person typed (kept on this device only, never exported or logged), loaded on first use. The keyboard reads and changes it on the UI thread; every method of the book is synchronized.
     */
    val emails: app.kestrel.core.input.glide.EmailBook by lazy { try { app.kestrel.core.input.glide.EmailBook.parse(readWithBackup(emailFile)) } catch (e: Exception) { app.kestrel.core.input.glide.EmailBook() } }
    // R53: the saved e-mail addresses are read on the disk thread as the keyboard starts, not on the UI thread at the first e-mail field (the book is loaded once either way)
    init { io.execute { try { emails } catch (_: Exception) { } } }

    /** Writes the e-mail addresses when they changed (cheap when nothing did; the write runs off the UI thread). */
    fun saveEmails() { val b = emails; if (!b.dirty) return; val text = b.serialize(); io.execute { writeAtomically(emailFile, text) } }

    /** Settings > Forget my e-mail addresses (any thread). */
    fun forgetEmails() { emails.clear(); emails.serialize(); io.execute { writeAtomically(emailFile, "") } }

    @Volatile private var typingLog: TypingLog? = null
    private var typingCleaned = false

    /**
     * R50: the typing check. [on] is the setting. While it is OFF this returns null and no log object exists; the first call with it off in a process, and the call that turns it off, delete the saved file
     * (and its .bak and .tmp), so a switch that is off never leaves a trace. While it is ON the one log of the process is returned (its saved list is read back in off the UI thread; nothing is written before that).
     */
    fun typingLog(on: Boolean): TypingLog? {
        if (!on) { closeTypingLog(); return null }
        typingLog?.let { if (!it.isClosed) return it }
        synchronized(this) {
            typingLog?.let { if (!it.isClosed) return it }
            val l = TypingLog(saver = { text -> Io.exec { writeAtomically(typingFile, text) } })
            l.awaitPreload()
            typingLog = l
            Io.exec { l.preload(TypingLog.parse(readWithBackup(typingFile))) }
            return l
        }
    }

    /** The typing check is over: the list in memory is thrown away, later writes to it do nothing, and the saved file is deleted (any thread). */
    fun closeTypingLog() {
        val l = synchronized(this) { typingLog.also { typingLog = null } }
        l?.close()
        if (l != null || !typingCleaned) {
            typingCleaned = true
            Io.exec { for (n in listOf("typing_log.txt", "typing_log.txt.bak", "typing_log.txt.tmp")) try { File(typingFile.parentFile, n).delete() } catch (_: Exception) { } }
        }
    }

    /**
     * Settings > Forget: the learned words, pairs, corrections, own words, e-mail addresses and thumb habit are gone (any thread). [done] is called on the disk thread once the files really are deleted
     * (R55: it used to be called while the deletions were still waiting there, so "Forgotten" and the "It knows ..." line could run ahead of them).
     */
    fun forgetEverything(done: () -> Unit = {}) {
        typingLog?.let { it.clear(); it.flush() }
        // (R53: the habit file is deleted on the thread that writes it, after any write still waiting; R54: the own words too, and with them their backup and any half-written copy. One thread, first in
        // first out: the learned words' deletion and the e-mail addresses' were queued before this task, so they have landed when it runs)
        engine.forgetAll { own.clear(); forgetEmails(); io.execute { deleteAll(ownFile); deleteAll(habitFile); deleteAll(typingFile); done() } }
    }

    /** Settings > Forget where my thumb lands (R27a): the thumb habit and the touch plane are gone, every learned word stays (any thread). */
    fun forgetThumb(done: () -> Unit = {}) { engine.forgetThumb({ h -> saveHabit(h) }) { done() } }

    /** Words the person uses that the shipped list lacks (KB-204 fills it from typing; an import brings the ones in the file). Loaded once, on first use. */
    val own: UserWords by lazy { try { readWithBackup(ownFile)?.let { UserWords.parse(it, OWN_MAX) } ?: UserWords(OWN_MAX) } catch (e: Exception) { UserWords(OWN_MAX) } }   // R54: the backup when the file was cut off
    fun saveOwn(text: String) { io.execute { writeAtomically(ownFile, text) } }

    /** The decoder needs the real key positions: known once the keys view has a size (and again when it changes). Cheap when nothing changed. */
    fun prepare(keys: GlideKeys?, tag: String) = prepare(tag) { keys }

    /**
     * R53: [keys] is only worked out when [tag] (the keyboard's size) changed, or when the last set-up failed (a few tries per size: it used to be asked for once and never again). The saved habit and the
     * own words are read on the engine's thread, not on the UI thread as the keyboard opens.
     */
    fun prepare(tag: String, keys: () -> GlideKeys?) {
        if (tag == preparedFor && !(engine.setupFailed && prepareRetries < PREPARE_RETRIES)) { engine.retryContext(); return }    // (R55: same size: a skipped language model still gets its tries)
        val k = keys() ?: return
        if (tag == preparedFor) prepareRetries++ else prepareRetries = 0
        preparedFor = tag
        engine.prepareFrom(k, { loadHabit() }, { own })
    }

    /** The thumb habit (where this person's finger lands, in key pitches), kept between sessions. */
    private fun loadHabit(): FloatArray? = try {
        readWithBackup(habitFile)?.trim()?.split(' ')?.map { it.toFloat() }?.takeIf { it.size == 2 || it.size == 2 + app.kestrel.core.input.glide.TouchField.SIZE }?.toFloatArray()
    } catch (e: Exception) { null }

    /** The saved thumb habit, for an export (null when none was learned yet). */
    fun habitOrNull(): FloatArray? = loadHabit()

    /** [h] is the thumb habit (x, y in pitches), optionally followed by the touch map ([app.kestrel.core.input.glide.TouchField.toArray]); one line of numbers. */
    fun saveHabit(h: FloatArray) { if (h.size >= 2 && h.all { it.isFinite() }) { val line = h.joinToString(" "); io.execute { writeAtomically(habitFile, line) } } }   // (R53: on the disk thread, in order)

    /**
     * Owner (M14): "ensure that any keyboard learning or data is saved and doesn't get removed or deleted by an app update". An update keeps the app's private files (same signing key, same package); on top of that
     * every write is atomic (temp file, then rename) and the file it replaces is kept as a ".bak" next to it, so a write cut off by a dying process or a bad future format change can never take the only copy.
     */
    private fun writeAtomically(f: File, text: String): Boolean {          // R69: false = not written
        val tmp = File(f.parentFile, f.name + ".tmp")
        try {
            if (text.isEmpty()) { deleteAll(f); return true }
            tmp.writeText(text)
            if (f.isFile && f.length() > 0) { val bak = File(f.parentFile, f.name + ".bak"); bak.delete(); f.renameTo(bak) }
            if (tmp.renameTo(f)) return true
            f.delete(); return tmp.renameTo(f)
        } catch (e: Exception) { try { tmp.delete() } catch (_: Exception) { }; return false }          // the memory is only a convenience: a full disk must never break typing (and a half-written copy must not fill it further)
    }

    /** [f] and its ".bak" and ".tmp" next to it (forgetting must leave no copy). */
    private fun deleteAll(f: File) { for (n in listOf(f.name, f.name + ".bak", f.name + ".tmp")) try { File(f.parentFile, n).delete() } catch (_: Exception) { } }

    /** The text of [f], or of its ".bak" when the file is missing or empty (a write that was cut off). */
    private fun readWithBackup(f: File): String? {
        try { if (f.isFile && f.length() > 0) return f.readText() } catch (_: Exception) { }
        val bak = File(f.parentFile, f.name + ".bak")
        return try { if (bak.isFile && bak.length() > 0) bak.readText() else null } catch (_: Exception) { null }
    }

    companion object {
        /** R53: how many more times one keyboard size is set up after a set-up that failed. */
        private const val PREPARE_RETRIES = 3
        private const val OWN_MAX = app.kestrel.core.input.glide.LearnedExport.MAX_OWN
        /** One worker thread that exits after 20 s without work (core size 0: the queue starts it on demand). R66: a task that fails (out of memory too) costs its own answer, never the whole keyboard. */
        fun idleThread(name: String): Executor {
            val pool = ThreadPoolExecutor(0, 1, 20, TimeUnit.SECONDS, LinkedBlockingQueue()) { r -> Thread(r, name).also { it.isDaemon = true } }
            return Executor { r -> pool.execute { try { r.run() } catch (e: Throwable) { CrashLog.caught(name, e) } } }
        }
    }
}
