package app.kestrel.core.input.glide

/**
 * R50 (owner 2026-12-10): the "typing check". A private, local list of the words the person typed (glided or tapped) and whether the keyboard's prediction for each was right, so the settings screen can show which words
 * are problematic and let him remove one from the dictionary. It exists only while the person switches the feature on: the host hands out NO instance while it is off, every writer holds a nullable reference and does nothing
 * when it is null, and [close] makes every later call of an instance that is still referenced a no-op.
 *
 * What an entry holds: the word (letters and apostrophes only: never a digit, an address or a sentence), when, how it was typed, what happened to the keyboard's guess ([Kind]) and, when the guess was wrong, the guess.
 * Bounded ([max] entries, the oldest go first). Thread-safe (the keyboard writes on the UI thread, the settings screen reads, the host saves from its IO thread). Pure Kotlin.
 */
class TypingLog(
    private val clock: () -> Long = { System.currentTimeMillis() },
    val max: Int = MAX_ENTRIES,
    /** Gets the whole text to save (called off no particular thread: the host moves the write to its IO thread). */
    private val saver: (String) -> Unit = {},
) {
    /** How a word got into the text. */
    object How { const val GLIDE = 0; const val TAP = 1 }

    /** What happened to the keyboard's prediction. [verdict] says whether it was right. */
    object Kind {
        /** Glide: the keyboard's first guess stayed in the text. */
        const val GLIDE_KEPT = 1
        /** Glide: another word was picked from the strip over the first guess ([TypingLog.Entry.guess]). */
        const val GLIDE_PICKED = 2
        /** Glide: the word was deleted (and, when known, [TypingLog.Entry.guess] is what the keyboard gave and word what was meant). */
        const val GLIDE_DELETED = 3
        /** Glide: the next glided word made the keyboard swap its own first guess ([TypingLog.Entry.guess]) for this one. */
        const val GLIDE_REVISED = 4
        /** Tap: typed letter by letter, a word the keyboard knows. */
        const val TAP_KNOWN = 5
        /** Tap: typed letter by letter, a word the keyboard did not know (it could have been "fixed" into another one). */
        const val TAP_UNKNOWN = 6
        /** Tap: a typo the keyboard fixed on its own, and the fix stayed ([TypingLog.Entry.guess] = what was typed). */
        const val TAP_FIX_KEPT = 7
        /** Tap: the keyboard fixed it and Backspace took the fix back (word = what was typed, guess = the fix). */
        const val TAP_FIX_UNDONE = 8
        /** Tap: a word offered above the keys was used (a completion, a typo fix or the next word). [TypingLog.Entry.guess] = what had been typed, when it was a fix. */
        const val TAP_PICKED = 9
        /** Tap: typed, and the keyboard had no answer ready or suggestions are off: nothing to judge. */
        const val TAP_UNJUDGED = 10

        const val LAST = 10
        fun valid(k: Int) = k in 1..LAST
        /** 1 = the prediction was right, 0 = it was wrong, 2 = nothing to judge. */
        fun verdict(k: Int): Int = when (k) {
            GLIDE_KEPT, TAP_KNOWN, TAP_FIX_KEPT, TAP_PICKED -> VERDICT_RIGHT
            GLIDE_PICKED, GLIDE_DELETED, GLIDE_REVISED, TAP_UNKNOWN, TAP_FIX_UNDONE -> VERDICT_WRONG
            else -> VERDICT_NONE
        }
    }

    class Entry(@JvmField val time: Long, @JvmField val word: String, @JvmField val how: Int, @JvmField val kind: Int, @JvmField val guess: String?) {
        val verdict: Int get() = Kind.verdict(kind)
        val right: Boolean get() = verdict == VERDICT_RIGHT
        val wrong: Boolean get() = verdict == VERDICT_WRONG
    }

    /** One word's record over all its entries (the "problem words" view). */
    class WordStat(val word: String, val total: Int, val right: Int, val wrong: Int, val glides: Int, val lastTime: Long, val lastGuess: String?)

    class Summary(val total: Int, val right: Int, val wrong: Int, val unjudged: Int, val glides: Int, val glidesRight: Int, val taps: Int, val tapsRight: Int)

    private val entries = ArrayDeque<Entry>()
    private var unsaved = 0
    private var closed = false
    /** False until the saved list was read back in (see [preload]): nothing is written before then, so an early save can never replace the old list with a short one. */
    private var loaded = true
    /** R67: the words were forgotten while the saved list was still on its way ([preload]): what it brings is thrown away (it used to come back, and was saved again). */
    private var dropOld = false
    /** A deleted glide waits here for the word that replaces it (a retry or the word typed letter by letter). */
    private var pendingDeleted: Entry? = null

    val isClosed: Boolean get() = synchronized(this) { closed }
    /** The saved list is in (or there was none to wait for): the numbers are complete. */
    val isLoaded: Boolean get() = synchronized(this) { loaded }
    val size: Int get() = synchronized(this) { entries.size }

    /** Marks the list as "being read back in": [flush] writes nothing until [preload] has run. Call before the first record when a saved list exists. */
    fun awaitPreload() { synchronized(this) { loaded = false } }

    /** The saved entries (older than everything recorded since) go in front; then the list is complete and may be saved. */
    fun preload(old: List<Entry>) {
        synchronized(this) {
            if (closed) return
            val keep = if (dropOld) emptyList() else old.takeLast(max)
            dropOld = false
            val merged = ArrayList<Entry>(keep.size + entries.size)
            merged.addAll(keep); merged.addAll(entries)
            entries.clear(); entries.addAll(merged.takeLast(max))
            loaded = true
            if (unsaved > 0) saveNow()
        }
    }

    /** Records one word. Ignored when the log is closed or the word is not a plain word. */
    fun record(word: String, how: Int, kind: Int, guess: String? = null) {
        val w = clean(word) ?: return
        val g = guess?.let { clean(it) }?.takeIf { it != w }
        if (!Kind.valid(kind)) return
        synchronized(this) {
            if (closed) return
            pendingDeleted = null
            add(Entry(clock(), w, how, kind, g))
        }
    }

    /** A glided word was deleted right after it went in: it counts as a miss now; the word that comes instead ([resolveDeleted]) says what was meant. */
    fun deletedGlide(word: String) {
        val w = clean(word) ?: return
        synchronized(this) {
            if (closed) return
            val e = Entry(clock(), w, How.GLIDE, Kind.GLIDE_DELETED, null)
            add(e); pendingDeleted = e
        }
    }

    /** The word that took the place of the glide deleted just before: that deleted entry now reads "meant [word], the keyboard gave [what was deleted]". False when no deleted glide waits (or it waited too long). */
    fun resolveDeleted(meant: String): Boolean {
        val w = clean(meant) ?: return false
        synchronized(this) {
            if (closed) return false
            val p = pendingDeleted ?: return false
            pendingDeleted = null
            if (clock() - p.time > RESOLVE_MS) return false
            val i = entries.lastIndexOf(p)
            if (i < 0) return false
            entries[i] = Entry(p.time, w, p.how, p.kind, p.word.takeIf { it != w })
            unsaved++
            return true
        }
    }

    /** R65-2: a glided word that had been written down as kept was erased a few words later: it was a miss after all, and waits for the word that comes instead. */
    fun erasedLater(word: String) {
        val w = clean(word) ?: return
        synchronized(this) {
            if (closed) return
            val i = entries.indexOfLast { it.how == How.GLIDE && it.word == w && it.kind != Kind.GLIDE_DELETED }
            if (i < 0 || i < entries.size - 12) return
            val e = Entry(clock(), w, How.GLIDE, Kind.GLIDE_DELETED, null)
            entries[i] = e; pendingDeleted = e; unsaved++
        }
    }

    /** R65-3: a glided word that was erased a moment ago was put back: it had been right. [again]: it will be written down once more when it stays, so the entry goes. */
    fun putBack(word: String, again: Boolean) {
        val w = clean(word) ?: return
        synchronized(this) {
            if (closed) return
            pendingDeleted = null
            val i = entries.indexOfLast { it.how == How.GLIDE && it.word == w && it.kind == Kind.GLIDE_DELETED && it.guess == null }
            if (i < 0 || i < entries.size - 12) return
            if (again) entries.removeAt(i) else entries[i] = Entry(entries[i].time, w, How.GLIDE, Kind.GLIDE_KEPT, null)
            unsaved++
        }
    }

    /** Backspace took an automatic fix back: the newest "fix kept" entry for [fix] becomes "fix undone" (word = what was typed). */
    fun fixUndone(fix: String, typed: String) {
        val f = clean(fix); val t = clean(typed)
        if (f == null || t == null) return
        synchronized(this) {
            if (closed) return
            val i = entries.indexOfLast { it.kind == Kind.TAP_FIX_KEPT && it.word == f }
            if (i < 0 || i < entries.size - 3) return                           // only the word just finished
            val e = entries[i]
            entries[i] = Entry(e.time, t, e.how, Kind.TAP_FIX_UNDONE, f.takeIf { it != t })
            unsaved++
        }
    }

    private fun add(e: Entry) {
        entries.addLast(e)
        while (entries.size > max) entries.removeFirst()
        unsaved++
        if (unsaved >= SAVE_EVERY) saveNow()
    }

    /** Saves now when something changed since the last save (the keyboard closing, a pause). */
    fun flush() { synchronized(this) { if (!closed && unsaved > 0) saveNow() } }

    private fun saveNow() {
        if (!loaded) return
        unsaved = 0
        try { saver(if (entries.isEmpty()) "" else serializeLocked()) } catch (_: Exception) { /* the list is a convenience: a full disk must never break typing */ }
    }

    /** Throws everything away and stops: later calls do nothing. */
    fun close() { synchronized(this) { closed = true; entries.clear(); pendingDeleted = null; unsaved = 0 } }

    /** Forget the words but keep running (Settings > Forget what it learned). */
    fun clear() { synchronized(this) { entries.clear(); pendingDeleted = null; if (!loaded) dropOld = true; if (!closed) unsaved = 1 } }

    /** A copy of the entries, oldest first. */
    fun snapshot(): List<Entry> = synchronized(this) { ArrayList(entries) }

    fun summary(): Summary {
        val s = snapshot()
        var right = 0; var wrong = 0; var none = 0; var g = 0; var gr = 0; var t = 0; var tr = 0
        for (e in s) {
            val v = e.verdict
            if (v == VERDICT_RIGHT) right++ else if (v == VERDICT_WRONG) wrong++ else none++
            if (e.how == How.GLIDE) { g++; if (v == VERDICT_RIGHT) gr++ } else { t++; if (v == VERDICT_RIGHT) tr++ }
        }
        return Summary(s.size, right, wrong, none, g, gr, t, tr)
    }

    /** Every word with its record, the most often wrong first (then the commonest, then alphabetical). */
    fun perWord(): List<WordStat> {
        class Acc { var total = 0; var right = 0; var wrong = 0; var glides = 0; var last = 0L; var guess: String? = null }
        val m = HashMap<String, Acc>()
        for (e in snapshot()) {
            val a = m.getOrPut(e.word) { Acc() }
            a.total++; if (e.right) a.right++ else if (e.wrong) a.wrong++
            if (e.how == How.GLIDE) a.glides++
            if (e.time >= a.last) { a.last = e.time }
            if (e.guess != null) a.guess = e.guess
        }
        return m.map { (w, a) -> WordStat(w, a.total, a.right, a.wrong, a.glides, a.last, a.guess) }
            .sortedWith(compareByDescending<WordStat> { it.wrong }.thenByDescending { it.total }.thenBy { it.word })
    }

    /** The entries of one word, newest first. */
    fun of(word: String): List<Entry> = snapshot().filter { it.word == word }.asReversed()

    fun serialize(): String = synchronized(this) { serializeLocked() }

    private fun serializeLocked(): String {
        val sb = StringBuilder(entries.size * 28 + 32)
        sb.append(MAGIC).append('\n')
        for (e in entries) sb.append(e.time).append('\t').append(e.how).append('\t').append(e.kind).append('\t').append(e.word).append('\t').append(e.guess ?: "").append('\n')
        return sb.toString()
    }

    companion object {
        const val VERDICT_WRONG = 0
        const val VERDICT_RIGHT = 1
        const val VERDICT_NONE = 2
        const val MAGIC = "SWOOP-TYPING-CHECK 1"
        /** The log is written after this many changes (and when the keyboard closes). */
        const val SAVE_EVERY = 20
        /** A deleted glide is matched with the word that replaces it only within this long. */
        const val RESOLVE_MS = 60_000L
        const val MAX_WORD = 40
        /** R51 (owner: "keep the words list up to 5000 words"): how many entries the list keeps, the oldest go first. */
        const val MAX_ENTRIES = 5000

        /** R50-6: a pause this long between two words starts a new stretch of typing (another chat, another time of day). */
        const val PAUSE_MS = 5 * 60_000L
        /** R50-6: a time marker stands before this many words at most. */
        const val BLOCK_WORDS = 20

        /**
         * The words in the order typed, cut into stretches for the "in order" view: a new stretch begins after [every] words or after a pause of [gapMs]; its first entry's time is the stretch's approximate time.
         * Entries that are not in time order (a clock change) never start a stretch by themselves.
         */
        fun blocks(list: List<Entry>, every: Int = BLOCK_WORDS, gapMs: Long = PAUSE_MS): List<List<Entry>> {
            val out = ArrayList<List<Entry>>(); var cur = ArrayList<Entry>()
            for (e in list) {
                if (cur.isNotEmpty() && (cur.size >= every || e.time - cur.last().time >= gapMs)) { out.add(cur); cur = ArrayList() }
                cur.add(e)
            }
            if (cur.isNotEmpty()) out.add(cur)
            return out
        }

        /** The words around entry [index] of [list] that were typed in the same stretch (no pause of [gapMs] between them): up to [before] before it and [after] after it, the word itself in the middle. Empty when [index] is out of range. */
        fun context(list: List<Entry>, index: Int, before: Int = 5, after: Int = 3, gapMs: Long = PAUSE_MS): Triple<List<String>, String, List<String>> {
            if (index !in list.indices) return Triple(emptyList(), "", emptyList())
            val b = ArrayList<String>(); var i = index - 1
            while (i >= 0 && b.size < before && list[i + 1].time - list[i].time < gapMs) { b.add(0, list[i].word); i-- }
            val a = ArrayList<String>(); var j = index + 1
            while (j < list.size && a.size < after && list[j].time - list[j - 1].time < gapMs) { a.add(list[j].word); j++ }
            return Triple(b, list[index].word, a)
        }

        /**
         * The lower-cased entry when it is a plain word or number (letters and digits, inner apostrophes or hyphens, and . , : / between two digits; 1..40 long), else null. R51: digits are allowed now (owner: "all typed words
         * and numbers"); a tab, a space or any other mark never is (the file is tab separated, one entry per line).
         */
        fun clean(word: String): String? {
            val w = word.trim().lowercase().replace('’', '\'')
            if (w.isEmpty() || w.length > MAX_WORD) return null
            var any = 0
            for ((i, c) in w.withIndex()) {
                if (Character.isLetterOrDigit(c)) any++
                else if ((c == '\'' || c == '-') && i > 0 && i < w.length - 1) continue
                else if ((c == '.' || c == ',' || c == ':' || c == '/') && i > 0 && i < w.length - 1 && w[i - 1].isDigit() && w[i + 1].isDigit()) continue
                else return null
            }
            return if (any > 0) w else null
        }

        /** Reads a saved list; anything that does not parse is skipped (a damaged line never loses the rest). */
        fun parse(text: String?): List<Entry> {
            if (text.isNullOrEmpty()) return emptyList()
            val out = ArrayList<Entry>()
            var first = true
            for (line in text.lineSequence()) {
                if (first) { first = false; if (line.trim() != MAGIC) return emptyList(); continue }
                val p = line.split('\t')
                if (p.size < 5) continue
                val t = p[0].toLongOrNull() ?: continue
                val how = p[1].toIntOrNull()?.takeIf { it == How.GLIDE || it == How.TAP } ?: continue
                val kind = p[2].toIntOrNull()?.takeIf { Kind.valid(it) } ?: continue
                val w = clean(p[3]) ?: continue
                out.add(Entry(t, w, how, kind, p[4].takeIf { it.isNotEmpty() }?.let { clean(it) }))
            }
            return out
        }
    }
}
