package app.swoop.keyboard

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import app.kestrel.core.clipboard.ClipItem
import app.kestrel.core.clipboard.ClipboardStore
import java.io.File

/**
 * Where the clipboard history lives: the [ClipboardStore], its private file, and reading what Android's clipboard holds. All on the UI thread except the file write (the Io thread).
 * The history never leaves the phone and is never logged. Android lets the active keyboard read the clipboard; a copy marked sensitive (a password manager sets that) is skipped.
 */
class ClipboardHost(private val context: Context, private val now: () -> Long = { System.currentTimeMillis() }) {
    val store = ClipboardStore(now)
    private val file = File(context.filesDir, "clipboard.txt")
    private var loaded = false
    /** R57 (audit R3-06): the saved history is being read on the Io thread ([preload]); copies taken meanwhile wait in [pending] and join it when it lands. */
    private var preloading = false
    private val pending = ArrayList<String>()
    /** The clip's own time stamp (0 when Android gives none); a variable only so a test can set it. */
    internal var stampOf: (ClipDescription) -> Long = { try { it.timestamp } catch (_: Exception) { 0L } }
    /**
     * R66: the stamp of the last copy that went into the history. The keyboard looks at Android's clipboard every time it opens; without this the same copy was added again each time, so a card the person deleted
     * came back and the newest one never grew old. Kept in its own small file, because the keyboard's process may end in between.
     */
    private fun marks() = context.getSharedPreferences("swoop_clip", Context.MODE_PRIVATE)
    /** Called on the UI thread when a [preload] brought the history in (the open panel shows it). */
    var onLoaded: (() -> Unit)? = null

    /** Reads the saved history once (a few kilobytes at most). On the UI thread only when a [preload] has not brought it in yet (or none was started). */
    fun ensureLoaded() { if (loaded) return; applyLoad(try { if (file.isFile) file.readText() else null } catch (_: Exception) { null }) }

    /**
     * R57 (audit R3-06): reads the saved history on the Io thread, so the first app opened after the keyboard starts never waits for the file. [post] runs its block on the UI thread
     * (the main looper); whatever needs the history before it lands still reads it there at once ([ensureLoaded]), and the late read is then dropped.
     */
    fun preload(post: (Runnable) -> Unit = { r -> android.os.Handler(android.os.Looper.getMainLooper()).post(r) }) {
        if (loaded || preloading) return
        preloading = true
        Io.exec {
            try { marks().getLong(RECORDED, 0L) } catch (_: Exception) { }                         // (read here once, so the UI thread finds it in memory)
            val text = try { if (file.isFile) file.readText() else null } catch (_: Exception) { null } catch (e: OutOfMemoryError) { post(Runnable { preloading = false }); throw e }
            post(Runnable { preloading = false; if (!loaded) { applyLoad(text); onLoaded?.invoke() } })
        }
    }

    private fun applyLoad(text: String?) {
        loaded = true
        try { store.load(text) } catch (_: Exception) { } catch (e: OutOfMemoryError) { loaded = false; throw e }       // (R66: not read is not empty: the next save would write over the history)
        var changed = false
        for (t in pending) if (store.add(t)) changed = true                                    // the copies made while the file was being read, oldest first
        pending.clear()
        if (changed) save()
    }

    /** Writes the history in the background. */
    fun save() {
        val text = store.serialize()
        Io.exec {
            try {
                val tmp = File(file.parentFile, file.name + ".tmp"); tmp.writeText(text)
                if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
            } catch (_: Exception) { }
        }
    }

    /**
     * The newest thing copied (owner R20a: the first box of the strip offers it), kept in memory only, whether or not the history is on; null before anything was copied or when the copy was marked sensitive. [ClipItem.at] is when
     * the keyboard noticed the copy (a copy of the same text again is a new copy only when [fromCopy] says it was a real copy event).
     */
    var latest: ClipItem? = null; private set
    /** R67: the stamp of the copy in [latest] (0: none, or Android does not say). */
    private var latestStamp = 0L
    /** The newest copy was marked sensitive (a password manager sets that): it may be offered masked and pasted, but it is never put in the history. */
    var latestSensitive = false; private set

    /**
     * Owner 2026-12-18: "Clear all" also empties Android's own clipboard and forgets the newest copy, so the last thing copied can no longer be pasted anywhere (the keyboard's strip, a long-press Paste in any app).
     * Any app may clear the clipboard (API 28+, minSdk is 29); the clipboard listener then sees no clip and keeps nothing.
     */
    fun clearSystem() {
        forgetNewest()
        try { (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).clearPrimaryClip() } catch (_: Exception) { }
    }

    private fun forgetNewest() { latest = null; latestSensitive = false; latestStamp = 0L }

    /**
     * R68 (owner 2026-12-31: "I want the clipboard completely erased"): every copy this keyboard holds goes for good, the pinned ones too: the list, the copies that wait for the saved list, the newest copy and the file.
     * [done] runs on the UI thread when the file is gone, with false when it is not. A save still in line writes before the file goes (one Io thread, in order); a read still on its way is dropped ([preload]).
     */
    fun eraseAll(done: (Boolean) -> Unit) {
        forgetNewest(); pending.clear(); loaded = true; store.clearAll()
        Io.exec {
            val gone = try { listOf(File(file.parentFile, file.name + ".tmp"), file).map { it.delete() || !it.exists() }.all { it } } catch (_: Throwable) { false }
            Io.ui { done(gone) }
        }
    }

    /** R68: does this keyboard hold any copy now? [answer] runs on the UI thread; a history that was not read yet is read on the Io thread, and nothing is kept of it. */
    fun holdsAny(answer: (Boolean) -> Unit) {
        if (latest != null || pending.isNotEmpty() || (loaded && !store.isEmpty)) { answer(true); return }
        if (loaded) { answer(false); return }
        Io.exec {
            val any = try { ClipboardStore(now).run { load(if (file.isFile) file.readText() else null); !isEmpty } } catch (_: Throwable) { true }              // (an answer always comes: Android ends an app whose receiver never does)
            Io.ui { answer(any) }
        }
    }

    /** The newest copy if it is no older than [ttlMs], with whether it is sensitive; null when there is none or it is too old. */
    fun latestFresh(ttlMs: Long): ClipOffer? { val c = latest ?: return null; return if (now() - c.at <= ttlMs) ClipOffer(c.text, c.at, latestSensitive) else null }

    /**
     * Takes what the Android clipboard holds now: the newest copy ([latest]) always, the history only when [history] is on and the copy is not sensitive. The copy's time is the clip's own timestamp (API 26), so a copy made
     * while the keyboard was not running keeps its real age and the same text copied again is a new copy. True when the history list changed.
     *
     * R67: this runs on the UI thread every time the keyboard opens. A copy already taken is known by its stamp, and its text is then not fetched again; and a copied file or picture is never opened (Android's coerceToText asks
     * the other app for the whole file and waits for it: the keyboard could not show meanwhile). Such a copy is no text, so nothing is offered for it, and what was copied before it is no longer the newest copy.
     */
    fun capture(history: Boolean = true): Boolean {
        return try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val about = cm.primaryClipDescription
            if (about == null) { forgetNewest(); return false }                                // R68: Android's clipboard was emptied (or cannot be read now, then the next look brings the same copy back): what is gone there is not offered here
            val seen = stampOf(about)
            if (seen > 0L && latest != null && latestStamp == seen && (!history || latestSensitive || marks().getLong(RECORDED, 0L) == seen)) return false
            val clip = cm.primaryClip ?: return false
            if (clip.itemCount == 0) return false
            val sensitive = try { clip.description.extras?.getBoolean(SENSITIVE_EXTRA, false) == true } catch (_: Exception) { false }
            val item = clip.getItemAt(0)
            if (item.text == null && item.uri?.scheme?.lowercase() in FILE_SCHEMES) { forgetNewest(); return false }
            val text = (item.text ?: item.coerceToText(context))?.toString() ?: return false
            if (text.isBlank()) { forgetNewest(); return false }                               // (some apps empty the clipboard that way)
            val stamp = stampOf(clip.description)                                              // (the clip's own: it may have changed since the look above)
            latestStamp = stamp
            latest = ClipItem(text, copyTime(stamp), false); latestSensitive = sensitive
            if (sensitive || !history) return false                                          // a password manager's copy is never kept in the history
            if (stamp > 0L) {                                                                   // this very copy was recorded before (0: Android does not say, so it is added as always)
                val m = marks()
                if (m.getLong(RECORDED, 0L) == stamp) return false
                m.edit().putLong(RECORDED, stamp).apply()
            }
            if (!loaded && preloading) { pending.add(text); return false }                      // R57: the history is on its way from the Io thread: this copy joins it when it lands
            ensureLoaded()                                                                      // R54: the saved history is read only when it is needed (never with the history off)
            val changed = store.add(text)
            if (changed) save()
            changed
        } catch (_: Exception) { false } catch (e: Throwable) { CrashLog.caught("copied text", e); false }          // (R66: out of memory costs the offer, not the keyboard.) Some Android versions refuse the read when no window has the focus: the history simply does not grow
    }

    /**
     * When the copy was made, on this host's clock ([now]). The clip's own timestamp is used when it is on a clock we recognise: milliseconds since the epoch, or since boot (Android versions differ; the documentation of
     * ClipDescription.getTimestamp is not clear). Anything else counts as "seen just now". A copy made while the keyboard was not running keeps its real age that way.
     */
    private fun copyTime(stamp: Long): Long {
        val n = now()
        if (stamp <= 0L) return n
        if (stamp in (n - DAY_MS)..(n + SKEW_MS)) return minOf(stamp, n)
        val up = android.os.SystemClock.elapsedRealtime()
        if (stamp in 1L..(up + SKEW_MS) && up - stamp <= DAY_MS) return n - maxOf(0L, up - stamp)
        return n
    }

    companion object { const val DAY_MS = 24L * 60L * 60L * 1000L; const val SKEW_MS = 60_000L; private const val RECORDED = "recorded"; const val SENSITIVE_EXTRA = "android.content.extra.IS_SENSITIVE"; private val FILE_SCHEMES = setOf("content", "file", "android.resource") }
}

/** What the strip may offer as its first box (owner R20a): the copy, when it was made (the clip's own timestamp), and whether it is sensitive (shown as dots, still pasteable). */
class ClipOffer(val text: String, val at: Long, val sensitive: Boolean)
