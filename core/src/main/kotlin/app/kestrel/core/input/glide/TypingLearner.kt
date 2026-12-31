package app.kestrel.core.input.glide

import app.kestrel.core.input.Key
import app.kestrel.core.input.editor.FieldKind
import app.kestrel.core.input.editor.InputController
import app.kestrel.core.input.editor.Correction
import app.kestrel.core.input.editor.ShiftState

/**
 * What TAP typing teaches the keyboard (N6, owner: "the learning is the most important part. it must work well and learn at all times regardless of the app i'm in"). It listens to the keys the person
 * presses and to the text before the cursor, never to the app, so it works the same everywhere a keyboard works (the only fields it ignores are the ones that must not be learned from: passwords,
 * incognito requests, and fields where a word is not a word: addresses, e-mail, numbers). What it learns:
 *  - every word that was typed and finished (space, punctuation, Enter): the word, the pair with the word before it and the triple with the two before it (a short word counts once);
 *  - a word picked from the strip counts double, and when it replaced a typo the keyboard remembers the typo and what was meant (so the next time that typo is fixed first);
 *  - ERASE AND RETYPE: when a finished word is taken back (Backspace into it) it is unlearned, and the word typed in its place (a similar one, within half a minute) was what the person meant: it counts
 *    triple and the pair (erased word, new word) is remembered as a correction;
 *  - an automatic fix that Backspace takes back: the typed word is the person's now (it is never fixed again) and the fix is unlearned.
 * Words glided are learned by [GlideSession]; this class leaves those alone. Single-threaded: the UI thread; the engine does the work on its own thread.
 */
class TypingLearner(
    private val controller: InputController,
    private val engine: () -> GlideTyping?,
    private val now: () -> Long,
) {
    /** R50: the typing check (null = switched off, and then nothing here does any work for it). Read each time, so switching it off closes it at once. */
    var log: () -> TypingLog? = { null }
    /** R50: whether the keyboard knows the word that was just typed (the answer of the suggestion the strip last asked for); null when that answer is not there (suggestions off, or the engine still busy). */
    var wordKnown: (String) -> Boolean? = { null }

    private class Done(val word: String, val prev: String?, val prev2: String?, val weight: Float, /** Where it begins in the text (-1: unknown). */ val at: Int = -1)

    private val done = ArrayList<Done>(KEPT)          // the words finished most recently (already learned), the newest last (R65-2: a few, so erasing back over several takes each of them back)
    private var last: Done?
        get() = done.lastOrNull()
        set(v) { if (v == null) done.clear() else { done.add(v); while (done.size > KEPT) done.removeAt(0) } }
    private val gone = ArrayList<Done>(KEPT)          // the finished words the person is taking back right now (already unlearned), the one nearest to the cursor last
    private var erased: Done?
        get() = gone.lastOrNull()
        set(v) { if (v == null) gone.clear() else gone.add(v) }
    private var erasedAt = 0L
    private var retypeLetters = 0

    private fun active(): Boolean { val f = controller.field; return f.learningAllowed && (f.kind == FieldKind.TEXT || f.kind == FieldKind.SEARCH || f.kind == FieldKind.OMNIBOX) }          // (R69: a search typed into the browser's box too, as glided ones were; its addresses are kept out by [inAddress])

    /** R51: the typing check records here (it is on, and the field is not a password): a private tab included, learning or not. */
    private fun diary(): Boolean = log() != null && controller.field.diaryAllowed

    private fun isWordChar(text: String): Boolean {
        if (text.isEmpty() || text.codePointCount(0, text.length) != 1) return false
        val c = text.codePointAt(0)
        if (Character.isLetter(c)) return true
        // R67: a box that asks for no suggestions never shows a word as composing text, so there an apostrophe or digit is part of the word when one was typed right before it (it used to end the word: "don't" taught "don")
        return (text == "'" || Character.isDigit(c)) && (controller.composing != null || (!controller.field.composingAllowed && controller.typedWord() != null))
    }

    /** Call BEFORE a key reaches the controller. [fix] is the word an automatic correction is about to put in the place of the one typed (null = none). */
    fun beforeKey(key: Key, fix: String? = null) {
        val g = engine()
        val diary = diary()
        if (diary) trackNumber(key)
        if (g == null || !active()) {                            // nothing is learned (no engine, a private tab, a field that is no text): the typing check (R50/R51) still looks at the finished word
            if (diary && ((key is Key.Ch && !isWordChar(key.text)) || key == Key.Go)) logTypedWord(fix)
            return
        }
        when (key) {
            is Key.Ch -> if (isWordChar(key.text)) { if (erased != null) retypeLetters++ } else finishWord(g, fix, key.text)
            Key.Go -> finishWord(g, fix, "")
            Key.Backspace -> takeBackCheck(g)
            else -> {}
        }
    }

    private var handledFix: Correction? = null
    /** R65-3: the automatic fix a Backspace has just taken back, and what it had earned: when the fixed word is put back from the strip, taking it back was no wish of the person's. */
    private var fixGone: Correction? = null
    private var fixDone: Done? = null

    /** Call AFTER the controller handled the key: a Backspace may just have taken an automatic fix back. */
    fun afterKey() {
        val fix = controller.revertedCorrection ?: return
        if (fix === handledFix) return                                                                           // the same take-back stays set until the next typed letter: Shift, Enter or a pick must not teach it again
        handledFix = fix
        if (diary()) log()?.fixUndone(fix.word, fix.typed)
        val g = engine() ?: return
        if (!active()) return
        if (fix.typed.equals(fix.word, ignoreCase = true)) {                                                    // only a capital was put in (a name, a day): the person writes it small
            g.learnCase(fix.typed.lowercase(), 2f); g.stats.onAutoCorrectUndone(); fixGone = fix; fixDone = last; last = null; erased = null; return
        }
        g.learnFix(true)                                                                                        // (R18d: this person takes fixes back: the keyboard gets stricter)
        val l = last
        if (l != null && l.word == fix.word.lowercase()) g.unlearnWord(l.prev, l.word, l.weight + 1f, l.prev2, typed = true)   // the fix and what it earned go
        g.learnWord(l?.prev, fix.typed, 2f, l?.prev2)                                                           // what was typed is the person's word: twice, so it is never "fixed" again
        g.stats.onAutoCorrectUndone()
        fixGone = fix; fixDone = l; last = null; erased = null
    }

    /** R59-5: the strip's "put back what I typed" was tapped: the automatic fix is undone and learned exactly like a Backspace that takes it back. False when the text moved on. */
    fun undoFix(): Boolean {
        if (!controller.undoCorrection()) return false
        afterKey()
        return true
    }

    /** A word from the strip was tapped (or the typed word itself, to keep it): the controller puts it in and it is learned (double). False when the controller could not. */
    fun pick(word: String): Boolean {
        val g = engine()
        val typed = controller.wordBeforeCursor()
        val (p2, p1) = if (typed != null) controller.contextBefore(typed) else controller.previousTwo()
        val atStart = typed == null && InputController.startsSentence(controller.before, controller.selStart)
        val mine = typed != null && controller.typedWord() == typed                                                // (R23b: asked before the pick, which ends the typed text)
        if (!controller.pickWord(word)) return false
        fixGone = null; fixDone = null
        if (diary()) log()?.let { l ->                                                                              // R50: a word of the strip was used: right, unless it is the typed word itself kept (a word the keyboard did not know)
            val lw = word.lowercase()
            if (typed != null && mine && lw == typed.lowercase()) l.record(lw, TypingLog.How.TAP, TypingLog.Kind.TAP_UNKNOWN)
            else l.record(lw, TypingLog.How.TAP, TypingLog.Kind.TAP_PICKED, if (typed != null && mine && !lw.startsWith(typed.lowercase())) typed else null)
        }
        if (g == null || !active()) return true
        if (atStart && startsCount()) g.learnStart(word)
        g.stats.onSuggestionPicked()
        val w = word.lowercase()
        val fixed = typed != null && mine && !w.startsWith(typed.lowercase())          // it replaced a typo the person typed (R23b: not letters that were pasted), it did not finish the word
        g.learnWord(p1, w, 2f, p2, if (fixed) typed!!.lowercase() else null, 2f)
        last = Done(w, p1, p2, 2f, controller.selStart - w.length - 1); erased = null
        return true
    }

    /**
     * R18a: a word that was already in the text ([old]) was replaced by [new] from the strip, after the person tapped it. [old] was learned when it was typed: if it is a slip of [new] (a few letters differ) it is taken
     * back and remembered as a correction (the next time it is typed, [new] comes first); a different word the person simply preferred leaves [old] alone. [new] counts double: the person chose it. [prev2] / [prev] are the
     * words before the replaced word.
     */
    fun replaced(old: String, new: String, prev2: String?, prev: String?) {
        val o = old.lowercase(); val n = new.lowercase()
        if (o == n) return
        if (diary()) log()?.record(n, TypingLog.How.TAP, TypingLog.Kind.TAP_PICKED, o)
        val g = engine() ?: return
        if (!active()) return
        g.stats.onSuggestionPicked()
        val slip = similar(o, n)
        if (slip) g.unlearnWord(prev, o, 1f, prev2, typed = true)
        g.learnWord(prev, n, 2f, prev2, if (slip) o else null, 2f)
        last = null; erased = null
    }

    /** The cursor moved, the field changed or the keyboard closed: nothing here may still refer to the old text. */
    fun settle() { fixGone = null; fixDone = null; last = null; erased = null; numberRun.setLength(0); numberSkip = false }

    /** What people begin SENTENCES with is learned; an address box holds none. */
    private fun startsCount() = controller.field.kind != FieldKind.OMNIBOX

    /**
     * R69: the word [typed] before the cursor (null: none) that the key [ender] ends is a piece of an address, not a word of the person's: an @ or / (or the .com key) comes right behind it, or one of . / @ \ : _ stands
     * right before it. What the earlier pieces of the same run (back to the last space) had taught is taken back then; a word before the run is never touched. Unsure cases ("and/or") teach nothing, which costs nothing.
     */
    private fun inAddress(g: GlideTyping, typed: String?, ender: String): Boolean {
        val b = controller.before
        val lead = if (typed != null && b.endsWith(typed)) b.getOrNull(b.length - typed.length - 1) else null
        if (!(ender == "@" || ender == "/" || (ender.length > 1 && ender[0] == '.') || (lead != null && lead in ADDRESS_LEADS))) return false
        val at = controller.selStart
        if (at >= 0) {
            var run = b.length; while (run > 0 && !b[run - 1].isWhitespace()) run--
            val from = at - (b.length - run)
            while (true) { val l = last ?: break; if (l.at < from || l.at >= at) break; g.unlearnWord(l.prev, l.word, l.weight, l.prev2, typed = true); done.removeAt(done.size - 1) }
        }
        return true
    }

    private fun finishWord(g: GlideTyping, fix: String?, ender: String) {
        fixGone = null; fixDone = null
        val typed = controller.wordBeforeCursor() ?: run { if (ender == "/" || ender == "@") inAddress(g, null, ender); return }
        // R23b (owner: "never at any time allow the keyboard to learn and save anything from the clipboard"): only a word typed here, key by key, is ever learned - not one that was pasted, put in by an app, or only stands before the cursor
        if (controller.typedWord() != typed) return
        val (p2, p1) = controller.contextBefore(typed)
        val realFix = fix?.takeIf { !it.equals(typed, ignoreCase = true) }      // ("i" -> "I" only changes the capital: not a correction)
        logTyped(typed, realFix)
        if (inAddress(g, typed, ender)) { erased = null; return }
        var word = (realFix ?: typed).lowercase()
        var weight = 1f
        var guessed: String? = null
        val e = erased
        if (e != null && now() - erasedAt <= RETYPE_MS && retypeLetters >= 1 && word.length >= 2 && word != e.word) {
            if (similar(e.word, word)) { weight = 3f; guessed = e.word; g.stats.onRetyped() }   // erased, retyped: the new word is what was meant
        }
        if (realFix != null) { guessed = typed.lowercase(); g.stats.onAutoCorrected(); g.learnFix(false) }   // the keyboard fixed a typo and it was not taken back (yet)
        erased = null
        g.learnWord(p1, word, weight, p2, guessed, if (weight > 1f) 2f else 1f)
        last = Done(word, p1, p2, weight, controller.selStart - typed.length)
        val head = controller.before.takeIf { it.endsWith(typed) }?.dropLast(typed.length)
        if (head != null && startsCount() && InputController.startsSentence(head, controller.selStart - typed.length)) g.learnStart(word)      // (R18d: what this person begins sentences with)
        learnCaseOf(g, typed, fix)
    }

    /** R69: a tapped word that a glide is about to end (a glide brings its own space, so no key ever told [finishWord] about it), as it stands before the glide's word goes in. */
    class Tapped internal constructor(internal val word: String, internal val prev: String?, internal val prev2: String?, internal val at: Int, internal val starts: Boolean, internal val cased: String?)

    /**
     * R69 (owner 2026-12-31: "Investigate if the keyboard glide typing word prediction learning from actual typed words by the user can be improved"): call before the glide's word goes in; [glideEnded] with the answer once it
     * is in. Null when there is nothing to learn: learning is off, no word typed key by key stands there, it is one letter (a thumb that slipped on its way to the glide looks the same), [fixWaiting] (the strip held a fix for
     * it: probably a slip), or it is a piece of an address.
     */
    fun beforeGlide(fixWaiting: Boolean = false): Tapped? {
        val g = engine() ?: return null
        if (!active()) return null
        val typed = controller.wordBeforeCursor() ?: return null
        if (typed.length < 2 || fixWaiting || controller.typedWord() != typed || inAddress(g, typed, " ")) return null
        val (p2, p1) = controller.contextBefore(typed)
        val at = controller.selStart - typed.length
        val head = controller.before.dropLast(typed.length)
        return Tapped(typed.lowercase(), p1, p2, if (controller.selStart >= 0) at else -1, startsCount() && InputController.startsSentence(head, at), typed.takeIf { caseCounts(it) })
    }

    /** The glide after [t] is in the text: [t] is learned like a word a space ended. */
    fun glideEnded(t: Tapped) {
        val g = engine() ?: return
        fixGone = null; fixDone = null; erased = null
        g.learnWord(t.prev, t.word, 1f, t.prev2)
        last = Done(t.word, t.prev, t.prev2, 1f, t.at)
        if (t.starts) g.learnStart(t.word)
        t.cased?.let { g.learnCase(it) }
    }

    /** R69: the box was emptied by the app while [l] was still being typed (its own Send button): every chat message has a last word. Only a word the keyboard knows, and only in a text box: the box may also have been cleared by a Cancel. */
    fun boxEmptied(l: InputController.LostWord) {
        val g = engine() ?: return
        if (!active() || controller.field.kind != FieldKind.TEXT || l.word.length < 2 || !g.knows(l.word)) return
        g.learnWord(l.prev, l.word.lowercase(), 1f, l.prev2)
    }

    /**
     * R51 (owner: "all typed words and numbers"): a number typed key by key (digits, and . , : / between digits) is one entry of the typing check, written when a space, another mark, Enter or a letter ends it. Numbers
     * are only ever for the diary: the keyboard learns nothing from them. A digit that continues a word ("abc123") or follows a letter starts no number. Single-threaded (UI thread); allocation-free until a digit is typed.
     */
    private val numberRun = StringBuilder()
    private var numberSkip = false          // the digits being typed continue a word (abc123): they are no number


    private fun trackNumber(key: Key) {
        when {
            key is Key.Ch && key.text.length == 1 && (key.text[0].isDigit() || (numberRun.isNotEmpty() && key.text[0] in NUMBER_JOINERS)) -> {
                if (numberSkip) return
                if (numberRun.isEmpty()) { val b = controller.before; if (b.isNotEmpty() && (b.last().isLetter() || b.last() == '\'' || b.last() == '-')) { numberSkip = true; return } }   // a digit after a letter belongs to a code, not a number
                numberRun.append(key.text[0])
            }
            key == Key.Backspace -> if (numberRun.isNotEmpty()) numberRun.setLength(numberRun.length - 1)
            key == Key.Shift || key == Key.ToLetters -> {}
            else -> flushNumber()
        }
    }

    private fun flushNumber() {
        numberSkip = false
        if (numberRun.isEmpty()) return
        val n = numberRun.toString().trimEnd('.', ',', ':', '/'); numberRun.setLength(0)
        if (n.any { it.isDigit() }) log()?.record(n, TypingLog.How.TAP, TypingLog.Kind.TAP_UNJUDGED)
    }

    /** R50, learning off: the same word checks as [finishWord] (a word typed here, not pasted), but only for the typing check. */
    private fun logTypedWord(fix: String?) {
        if (log() == null) return
        val typed = controller.wordBeforeCursor() ?: return
        if (controller.typedWord() != typed) return
        logTyped(typed, fix?.takeIf { !it.equals(typed, ignoreCase = true) })
    }

    /** R50: one finished word for the typing check: fixed by the keyboard, or typed by hand (and then known to it, unknown, or not judged). */
    private fun logTyped(typed: String, realFix: String?) {
        val l = log() ?: return
        if (realFix != null) { l.record(realFix, TypingLog.How.TAP, TypingLog.Kind.TAP_FIX_KEPT, typed); return }
        val kind = when (wordKnown(typed)) { true -> TypingLog.Kind.TAP_KNOWN; false -> TypingLog.Kind.TAP_UNKNOWN; null -> TypingLog.Kind.TAP_UNJUDGED }
        l.record(typed, TypingLog.How.TAP, kind)
    }

    /**
     * R18b: how the person writes this word INSIDE a sentence: with a capital (a name, a place, iPhone) or small. A capital at the start of a sentence says nothing, the keyboard's own capital ([fix] set) says nothing,
     * and a word shouted in capitals is not a habit.
     */
    private fun learnCaseOf(g: GlideTyping, typed: String, fix: String?) { if (fix == null && caseCounts(typed)) g.learnCase(typed) }

    private fun caseCounts(typed: String): Boolean {
        if (controller.shift == ShiftState.LOCK) return false
        if (controller.capitalWasAutomatic(typed)) return false               // R62: the keyboard's own Shift gave it the capital (a wrong one, in the middle of a sentence): not the person's habit
        if (typed.length > 4 && typed == typed.uppercase()) return false
        val b = controller.before
        if (!b.endsWith(typed)) return false
        val head = b.dropLast(typed.length)
        return !InputController.startsSentence(head, controller.selStart - typed.length)
    }

    /** A Backspace that reaches into the word just finished: the person is taking it back. */
    private fun takeBackCheck(g: GlideTyping) {
        if (controller.lastGlide != null || controller.lastCorrection != null || controller.composing != null) return   // a glided word (the glide session's), an automatic fix (afterKey's) or a word still being tapped
        val l = last ?: return
        val b = controller.before
        val core = b.trimEnd { !it.isLetter() && it != '\'' }
        if (b.length - core.length > 2 || !core.lowercase().endsWith(l.word)) return
        val start = core.length - l.word.length
        if (start > 0 && (core[start - 1].isLetter() || core[start - 1] == '\'')) return
        if (l.at >= 0 && controller.selStart >= 0 && controller.selStart - (b.length - start) != l.at) return           // the same letters, but not that word (it stands further back)
        g.unlearnWord(l.prev, l.word, l.weight, l.prev2, typed = true)
        erased = l; erasedAt = now(); retypeLetters = 0; done.removeAt(done.size - 1)
    }

    /** R65-3: the erased word [word] was put back from the strip (the controller has done it): when it was one of the words just taken back, it is learned again as it was, and nothing waits for a word in its place. */
    fun putBack(word: String) {
        val f = fixGone
        if (f != null) {
            val l = fixDone; fixGone = null; fixDone = null
            if (f.word.equals(word, ignoreCase = true)) {          // the word as the keyboard had fixed it: what [afterKey] taught (what was typed is right) goes again
                val g = engine() ?: return
                if (!active()) return
                if (f.typed.equals(f.word, ignoreCase = true)) { g.learnCase(f.word, 2f); return }
                g.unlearnWord(l?.prev, f.typed, 2f, l?.prev2, typed = true); g.learnFix(false)
                if (l != null) { g.learnWord(l.prev, l.word, l.weight, l.prev2); last = l }
                return
            }
        }
        val e = erased ?: return
        if (!e.word.equals(word, ignoreCase = true)) return
        gone.removeAt(gone.size - 1); retypeLetters = 0
        val g = engine() ?: return
        if (!active()) return
        g.learnWord(e.prev, e.word, e.weight, e.prev2)
        last = e
    }

    companion object {
        /** A word typed this soon after another was erased is taken as what the erased one was meant to be. */
        const val RETYPE_MS = 30_000L
        private const val KEPT = 6
        /** A word right behind one of these is a piece of an address or a file name. */
        private const val ADDRESS_LEADS = "./@\\:_"
        private const val NUMBER_JOINERS = ".,:/"

        /** Two words are "the same word slipped" when a few letters differ: within a third of the longer word (at least two). */
        fun similar(a: String, b: String): Boolean {
            val max = maxOf(a.length, b.length)
            if (max == 0 || Math.abs(a.length - b.length) > 3) return false
            return distance(a, b) <= maxOf(2, max / 3)
        }

        fun distance(a: String, b: String): Int {
            var prev = IntArray(b.length + 1) { it }
            var cur = IntArray(b.length + 1)
            for (i in 1..a.length) {
                cur[0] = i
                for (j in 1..b.length) cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                val t = prev; prev = cur; cur = t
            }
            return prev[b.length]
        }
    }
}
