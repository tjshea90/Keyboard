package app.kestrel.core.input.editor

/**
 * R65-3 (owner 2026-12-24: "sometimes I type a word correctly then accidentally delete it and it doesn't show up as a suggestion like Gboard Does. If I erase a word, put that same word as a suggestion in case I deleted
 * it on accident").
 *
 * What Backspace has taken away in front of the cursor since the person last wrote something, in reading order: a glided word that went whole, a word erased letter by letter, words erased with the held key. [offer] is the
 * word that stood nearest to the cursor, exactly as it was written; putting it back only ever INSERTS the missing text (what is left of a half erased word stays where it is), and the word erased before it is offered next.
 *
 * It is valid only while the text in front of the cursor is what the last Backspace left ([at], [tail]): the first letter, glide, tap or cursor move makes it say nothing. A lone stray letter typed and erased again does not
 * lose it. Kept in memory only, never stored, never logged; [InputController] does not feed it in password boxes. Pure text: no Android, no editor.
 */
class ErasedText {
    /**
     * [label]: the word as it stood (with a one-letter word before it: "I think"); [text]: what has to go in at the cursor to have it back, its space or mark included; [unfinished]: it was still being tapped when it went (no space had followed it); [half]: some of its letters still stand;
     * [offset]: where [word] begins, counted from the cursor (below 0 for a half erased word). */
    class Offer(val label: String, val word: String, val text: String, val unfinished: Boolean, val half: Boolean, val offset: Int, internal val used: Int) {
        /** The words of [label] one by one: "I" and "think", "t" and "shirt". */
        val words: List<String> get() { val out = ArrayList<String>(2); var i = 0; while (i < label.length) { val a = i; while (i < label.length && isWordChar(label[i])) i++; if (i > a) out.add(label.substring(a, i)); i++ }; return out }
    }

    private var run = ""
    private var at = -1
    private var tail = ""
    private var openEnd = false          // the last word of [run] was still being tapped when the erasing began

    private var typed = 0                // keys that wrote something since the last Backspace here
    private var stood = ""; private var stoodAt = -1; private var stoodTail = ""     // a Backspace took an automatic fix back: the word that stood until then and where it began

    fun clear() { run = ""; at = -1; tail = ""; openEnd = false; typed = 0; stood = ""; stoodAt = -1; stoodTail = "" }

    /** A key wrote something: one stray key may still be taken back, after a second one what was erased is history (the text may be sent and the same place come up again in the next message): true then. */
    fun wrote(): Boolean { if (run.isEmpty() && stood.isEmpty()) return true; if (++typed > 1) { clear(); return true }; return false }

    /** The Backspace that began this erasing took an automatic fix back: [word] (with its space or mark) had stood behind [beforeWord] at [start]. Once the typed letters are gone too, that is the word that was erased. */
    fun fixTakenBack(word: String, beforeWord: String, start: Int) { clear(); if (start >= 0) { stood = word; stoodAt = start; stoodTail = beforeWord.takeLast(TAIL) } }

    private fun here(before: String, sel: Int) = at >= 0 && sel == at && before.takeLast(TAIL) == tail
    private fun anchor(before: String, sel: Int) { at = sel; tail = before.takeLast(TAIL) }

    /** One Backspace changed the text before the cursor from [before0] (cursor at [sel0]) to [before1] (cursor at [sel1]); [tapping]: a word was being tapped until then. Anything but a plain deletion at the cursor forgets everything. */
    fun took(before0: String, sel0: Int, before1: String, sel1: Int, tapping: Boolean) {
        if (sel0 < 0 || sel1 < 0) { clear(); return }
        val n = sel0 - sel1
        if (n == 0) return                                                                   // (nothing in front of the cursor to delete)
        if (n < 0 || n > before0.length || !before1.endsWith(before0.dropLast(n))) { clear(); return }
        val gone = before0.takeLast(n)
        if (here(before0, sel0)) { val fresh = run.isEmpty(); run = gone + run; if (fresh) openEnd = tapping }
        else if (here(before1, sel1) && run.count { isWordChar(it) } >= MIN_LETTERS && gone.count { isWordChar(it) } < MIN_LETTERS) { typed = 0; return }      // a stray letter (or a space) typed since is gone again: the place is as it was
        else { run = gone; openEnd = tapping }
        if (run.length > MAX_RUN) { val cut = run.lastIndexOf(' ', MAX_RUN); run = if (cut > 0) run.substring(0, cut + 1) else ""; openEnd = false }
        anchor(before1, sel1); typed = 0
        if (stood.isNotEmpty() && sel1 == stoodAt && tail == stoodTail) { run = stood; openEnd = false; stood = "" }
    }

    /** The word to offer now, or null: nothing was erased here, the text moved on, or what went is no word. [after] is the text behind the cursor (a word cut in its middle is not offered). */
    fun offer(before: String, sel: Int, after: String): Offer? {
        if (run.isEmpty() || !here(before, sel)) return null
        val left = if (isWordChar(run[0])) before.takeLastWhile { isWordChar(it) } else ""
        if (left.length > MAX_WORD) return null
        var start = 0
        if (left.isEmpty()) while (start < run.length && !isWordChar(run[start])) start++
        // the first word of at least two letters; the one-letter words before it ("I", "a") come along
        var i = start; var wordFrom: Int; var end: Int
        while (true) {
            wordFrom = i; end = i
            while (end < run.length && isWordChar(run[end])) end++
            val whole = (if (i == start) left else "") + run.substring(i, end)
            if (whole.length >= MIN_LETTERS && whole.any { it.isLetter() }) break
            i = end; while (i < run.length && !isWordChar(run[i])) { if (run[i] == '\n') return null; i++ }
            if (i >= run.length) return null
        }
        val first = wordFrom == start
        val word = (if (first) left else "") + run.substring(wordFrom, end)
        val label = left + run.substring(start, end)
        if (word.length > MAX_WORD || label.length > MAX_WORD + 6) return null
        if (end == run.length && after.isNotEmpty() && isWordChar(after[0])) return null       // the rest of this word still stands behind the cursor
        var stop = end; while (stop < run.length && !isWordChar(run[stop]) && run[stop] != '\n') stop++
        if (stop < run.length && stop > end) { var s = stop; while (s > end && !run[s - 1].isWhitespace()) s--; if (s > end) stop = s }        // "hello (world": the bracket belongs to the next word
        if (stop < run.length && run.substring(stop).none { isWordChar(it) }) stop = run.length             // only line breaks are left: they come along
        val bare = stop == end && stop == run.length
        return Offer(label, word, run.substring(0, stop) + (if (bare && after.isEmpty()) " " else ""), bare && openEnd, first && left.isNotEmpty(), if (first) -left.length + start else wordFrom, stop)
    }

    /** [o] was put back: the text before the cursor is [before] now, the rest of what was erased can be offered next. */
    fun putBack(o: Offer, before: String, sel: Int) {
        run = run.drop(o.used)
        if (run.isEmpty() || sel < 0) clear() else anchor(before, sel)
    }

    /** What was erased begins with exactly [text] (a glide that went whole and has not been put back yet). */
    fun startsWith(text: String): Boolean = run.startsWith(text)

    companion object {
        private const val TAIL = 16
        private const val MAX_RUN = 400
        private const val MIN_LETTERS = 2
        private const val MAX_WORD = 24
        fun isWordChar(c: Char) = c.isLetterOrDigit() || c == '\'' || c == '\u2019'
    }
}
