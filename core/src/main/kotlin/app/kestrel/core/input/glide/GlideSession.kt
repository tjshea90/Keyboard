package app.kestrel.core.input.glide

import app.kestrel.core.input.Key
import app.kestrel.core.input.editor.FieldKind
import app.kestrel.core.input.editor.InputController
import app.kestrel.core.input.editor.ShiftState

/**
 * What a glide MEANS to the keyboard's memory, on top of the text it put in (ported from the browser's MiniNav glue, with the editor now behind [InputController]).
 * Rules (research/kestrel-ref/GLIDE_TYPING.md): a glide that is KEPT (the next thing typed is not Backspace) teaches the engine the word, the pair, the shape and where this thumb lands;
 * a word picked from the strip counts three times and remembers what it was picked over; a Backspace right after a glide takes the word back, and the word typed (or glided) in its place
 * is what that glide meant; a retry that gives the deleted word first again is demoted. NOTHING is learned when the field says so ([app.kestrel.core.input.editor.FieldInfo.learningAllowed]).
 * Single-threaded: the UI thread. The engine does its own work on its worker thread.
 */
class GlideSession(
    private val controller: InputController,
    private val engine: () -> GlideTyping?,
    private val now: () -> Long,
    /** R65-2: how many later glided words a word that stayed waits for before the keyboard learns from it ([HOLD]); 0 = at once, as before R65 (the older tests, which ask WHAT is learned and not when). */
    private val hold: Int = HOLD,
    private val habitChanged: (FloatArray) -> Unit = {},
) {
    interface Ui {
        fun showCandidates(words: List<String>)
        fun clearCandidates()
        fun showNoWord()
        /** The engine had no word list yet, so the glide could not be read at all. */
        fun showNotReady() { showNoWord() }
    }
    var ui: Ui? = null
    /** R50: the typing check (null while the person has it switched off: nothing below does any work then). */
    var log: TypingLog? = null
    private var pendingFirst: String? = null     // the keyboard's own first guess for the glide that is pending, whatever a pick or a revision made of it afterwards (R50)

    private var pendingWord: String? = null
    private var pendingWeight = 1f
    private var pendingGuessed: String? = null
    private var pendingPrev: String? = null
    private var pendingPrev2: String? = null
    private var pendingHabitDone = false         // a strip pick already moved the thumb habit for the pending word (R48)
    private var pendingStart = false              // the glided word began a sentence (R18d)
    private var pendingShown: String? = null      // how the glided word stands in the text (R18b), when the person chose its capitals themselves (Shift) inside a sentence
    private var afterUndo = false
    /** R58: a lone letter was typed right after the glide: whether the glide is kept is decided at the next key ([beforeKey]); [strayUndo] is [afterUndo] as it was at that letter. */
    private var strayHeld = false
    private var strayUndo = false
    private var strayShown: List<String> = emptyList()      // the guesses that were on the strip when the stray letter came
    private var lastDeleted: String? = null
    private var lastDeletedSerial = 0                       // ... and which decode gave it (R65-2)
    private var deletedAt = 0L
    private var retryAt = NEVER                             // ... when it was the glide just made, taken back whole (R65: a word further back often goes along with a wrong one behind it, and is glided again as it was)
    private var topGuess: String? = null
    private var retypeWatch = false
    private var retypeLetters = 0
    private var retypeAt = 0L
    private var liftAt = 0L

    /** R26a: the glided word before may be fixed when the next glide shows it was a look-alike (Settings: "Fix the word before"). */
    var reviseBefore = true
    /** R40: the weight rule ([CorrectionGuard]) applies to that fix. Always on in the keyboard; the labs switch it off to measure what it prevents. */
    var guardRevisions = true
    private var prevAll: List<GlideCandidate> = emptyList()      // the 3 + 2 candidates of the glide that is on screen, best first
    private var prevLm = 0f
    private var prevCtx: String? = null                          // the word before that glided word
    private var pendingSerial = 0                                // which decode gave the pending word (R27a shadow comparison)
    private var pendingRevised = false
    /** R32d: the word the last glide left in the text (changed by a pick or a revision) and when the glide ended: what a strip tap may still replace after the bookkeeping was lost. */
    private var glidedNow: String? = null
    private var glidedAt = 0L

    /**
     * R65-2 (owner 2026-12-24: "It also doesn't seem to learn very well from my daily typing"). A glided word that stayed when the next one came, waiting to be learned. People see a wrong word one or two words later and
     * erase back to it; until R65 the wrong word had been learned as right by then (the word, its pair, the glide's shape, where the thumb lands, which judge to believe) and nothing ever took that back. Now the lesson is
     * given once [hold] more glided words stand behind it, or the box is left; a word the person erases before then teaches nothing as kept, and what is written in its place is learned as what was meant.
     */
    private class Stayed(val k: KeptGlide, val learn: Boolean)
    private val waiting = ArrayList<Stayed>()
    /** ... the ones the person erased just now, the last erased last: one put back from the strip goes back to [waiting]. */
    private val taken = ArrayList<Stayed>()
    /** Where the word that is being erased now begins (-1: none), so each word is dealt with once. */
    private var erasingAt = -1
    /** What is erased now is one of [waiting] and some of its letters still stand: the next word replaces it only when it is gone altogether. */
    private var erasingHalf: Stayed? = null
    /** The glide that Backspace took back whole, for when it is put back. */
    private class Undone(val word: String, val guessed: String?, val weight: Float, val shown: List<String>, val afterUndo: Boolean, val lastDeleted: String?, val lastDeletedSerial: Int, val deletedAt: Long, /** Where the cursor stood once it was gone (-1: not known yet). */ var at: Int = -1)
    private var undone: Undone? = null

    private var shown: List<String> = emptyList()
    private fun show(words: List<String>) { shown = words; ui?.showCandidates(words) }

    /** R66: Settings > "Learn from my typing". Off: glides, picks and retyped words teach nothing (what was learned before is still used). */
    var learnEnabled = true
    private fun learnAllowed() = learnEnabled && controller.field.learningAllowed
    /** R51: the typing check is on and the field may be recorded (every field but a password, a private tab included: learning is off there, the diary is the owner's own). */
    private fun diaryOn() = log != null && controller.field.diaryAllowed

    /** The context for the next glide (and its live previews): the two words before the cursor. */
    fun context(): Pair<String?, String?> = controller.previousTwo()
    /** R66: the next glide is the first word of a sentence in an ordinary text box ([prev] = what [context] says stands before it): searches, addresses and names do not begin like sentences. */
    fun atSentenceStart(prev: String?): Boolean = prev == null && controller.field.kind == FieldKind.TEXT && controller.nextWordStartsSentence()

    /** The finger lifted after a glide: remember when, so Diagnostics can say how long the word took to show. */
    fun glideLifted() { liftAt = now() }

    /** A live guess for the glide still in progress (UI thread). */
    fun onPreview(res: GlideResult) {
        if (res.candidates.isEmpty()) { shown = emptyList(); ui?.clearCandidates() } else show(res.candidates.map { it.text })
    }

    /** The decoder's answer for the glide that ended (UI thread): the best guess goes in, the strip shows the others. */
    fun onDecoded(res: GlideResult, prev: String?, prev2: String?) {
        val g = engine()
        if (g != null && liftAt != 0L) { g.stats.onShown(now() - liftAt); liftAt = 0L }
        var cands = res.candidates
        if (cands.isEmpty()) {
            // (R19d: the decoder now always answers with the closest word, so an empty answer is only an engine that was not ready yet, or a decoder error)
            if (res.ready) ui?.showNoWord() else ui?.showNotReady()
            // R18d: nothing fits this glide. If the person now types the word they meant, letter by letter, the shape of the glide is remembered for it (the same path as after a deleted glide)
            if (learnAllowed()) { engine()?.glideDeleted(null); retypeWatch = true; retypeLetters = 0; retypeAt = now() }
            return
        }
        // a retry: the word they just deleted comes up first again, so it is wrong again for them: the next one goes first and the deleted one stays in the strip, second
        val rejected = lastDeleted
        if (afterUndo && rejected != null && cands.size >= 2 && cands[0].text == rejected && now() - retryAt <= RETRY_MS && cands[1].perLetter - cands[0].perLetter <= RETRY_GAP) {
            cands = listOf(cands[1], cands[0]) + cands.drop(2)
            g?.stats?.onRetryDemoted()
        }
        retryAt = NEVER                           // (only the very next glide is a retry: a word deleted to put a forgotten one in front of it is glided again after that one)
        val best = cands[0]
        if (erasingHalf != null) endErasing()     // R65-2: some of the erased word's letters still stand: this glide is a word of its own, not what that one was meant to be
        erasingAt = -1; taken.clear(); undone = null
        retypeWatch = false                       // a new glide: its own confirmation handles the deleted one
        val revised = revisePrevious(best.text)   // R26a: the word this glide gives may show that the glided word before it was a look-alike
        confirmPrevious()                         // the glide before this one stays: learn from it first (one thread, in order)
        val startsHere = controller.nextWordStartsSentence()
        val inSentence = !startsHere
        val keyboardsForm = controller.caseForm(best.text.lowercase(), controller.previousWord()) != null
        if (!controller.commitGlide(best.text)) {
            // R53: the editor refused the word: nothing was typed, so nothing is learned from it at the next key and the strip offers no swaps for a word that is not there
            shown = emptyList(); ui?.clearCandidates()
            return
        }
        pendingStart = startsHere
        pendingShown = if (inSentence && !keyboardsForm && !controller.lastGlideAutoCapital && controller.shift != ShiftState.LOCK) controller.lastGlide?.word else null      // (R62: a capital from the keyboard's own Shift is not the person's habit)
        pendingWord = best.text; pendingWeight = 1f; pendingGuessed = null; pendingHabitDone = false
        pendingFirst = best.text
        topGuess = best.text
        val before = revised ?: prev              // (the word before is the one that is NOW on screen: the revised one, not the first guess it replaced)
        pendingPrev = before; pendingPrev2 = prev2
        prevAll = cands + res.more; prevLm = res.lm; prevCtx = before; pendingSerial = res.serial; pendingRevised = false
        glidedNow = best.text; glidedAt = now()
        show(cands.map { it.text })
    }

    /**
     * R26a (2026-11-19, measured on real swipes, research/R24-glide-next.md): the glided word before is re-judged by the word that now follows it. Its five candidates are re-scored with how likely
     * the NEW word is after each of them (the decoder's own language weight and pair model); when another candidate beats the first choice by more than [REVISE_MARGIN] it replaces the word
     * (the same swap as picking it in the strip). On 6 000+ real swipes: of every 100 words, about one was fixed for each 0.1 that was spoiled. Only when the glided word is still the last thing typed, the
     * person did not choose or retype it, and the engine knows the new word. What is learned for the word before is then the fixed word, not the first guess.
     */
    private fun revisePrevious(nextWord: String): String? {
        if (!reviseBefore) return null
        val old = pendingWord ?: return null
        if (pendingWeight != 1f || afterUndo || old != topGuess || controller.lastGlide == null) return null
        val g = engine() ?: return null
        val all = prevAll
        if (all.size < 2 || all[0].text != old) return null
        val lnP = g.nextWordLnProbs(all.map { it.text }, nextWord, prevCtx) ?: return null
        val oldLn = g.contextLn(old, null, null) ?: return null                                  // R40: the weight of the word on screen (unknown: nothing is changed)
        var best = 0; var bestTotal = all[0].score + prevLm * lnP[0]; val first = bestTotal
        var refused = false
        for (i in 1 until all.size) {
            val t = all[i].score + prevLm * lnP[i]
            if (t <= bestTotal) continue
            // R40 (owner: "weights so that words like and make the are not replaced with words like ave age access Maggie"): a reading far rarer than the word on screen never replaces it, whatever the next word says
            val newLn = g.contextLn(all[i].text, null, null)
            if (newLn == null || (guardRevisions && !CorrectionGuard.allows(oldLn, newLn, g.pairLn(old, nextWord), g.pairLn(all[i].text, nextWord)))) { if (t - first > REVISE_MARGIN) refused = true; continue }
            bestTotal = t; best = i
        }
        if (best == 0 || bestTotal - first <= REVISE_MARGIN) { if (refused) g.stats.onReviseRefused(); return null }
        val w = all[best].text
        if (!controller.swapGlide(w)) return null
        pendingWord = w; pendingGuessed = null; topGuess = w; pendingRevised = true; glidedNow = w
        pendingShown = if (pendingShown != null) controller.lastGlide?.word else null
        g.stats.onRevised()
        return w
    }

    /** True while the strip shows the guesses of a glide (a tap on one replaces the glided word). */
    fun hasCandidates(): Boolean = shown.isNotEmpty()

    /** R32d: the decoder's 4th and 5th guesses of the glide that is on screen (the strip has room for three; a word the language also expects next is shown among the replacements, never as "the next word"). */
    fun moreGuesses(): List<String> = prevAll.drop(3).map { it.text }

    /** R32d: [word] is one of the five guesses the decoder gave for the glide on screen (so a tap on it means "this is what I meant", whichever box it stands in). */
    fun isGlideGuess(word: String): Boolean = prevAll.any { it.text.equals(word, ignoreCase = true) }

    /**
     * R33 (owner 2026-11-24, still after alpha11: "when i press the word and in the suggestions to fix it, it just adds the word and after the word ave"): a word tapped on the strip is meant as a CORRECTION of the word the
     * last glide put in when (1) the decoder itself offered it as a reading of that glide, or (2) it is spelled like the glided word ([SpellingNear]: ave / and, fur / for) and the glided word is far less likely in this context
     * ([FIX_GAP] nats, about 55 times). Then a tap replaces, in whatever box it stands, even when the decoder did not list it (the sloppy glide that gives "ave" may not list "and" at all, and "and" is the commonest next
     * word, so it stands in the next-word box). Only within [RESCUE_MS] of the glide and while the glided word is still the last thing in the text (the callers verify that against the editor).
     */
    fun looksLikeFix(word: String): Boolean {
        val old = glidedNow ?: return false
        if (now() - glidedAt > RESCUE_MS || word.equals(old, ignoreCase = true)) return false
        if (isGlideGuess(word)) return true
        if (!SpellingNear.near(old, word)) return false
        val g = engine() ?: return false
        val a = g.contextLn(old, pendingPrev, pendingPrev2) ?: return false
        val b = g.contextLn(word, pendingPrev, pendingPrev2) ?: return false
        return b - a >= FIX_GAP
    }

    /**
     * R32d: the safety net for when the keyboard lost track of its own glide (an app or a late selection report made it forget) but the text still ends with the glided word, the glide was a moment ago and the person
     * taps one of that glide's own guesses: the word is replaced, never added behind ("ave" stays no more when "and" is tapped). Verified against the editor like every replacement. False (nothing changed) otherwise.
     */
    fun replaceLookalike(word: String): Boolean {
        val old = glidedNow ?: return false
        if (!looksLikeFix(word)) return false
        val viaGuess = isGlideGuess(word)
        if (!controller.replaceRecent(old, word)) return false
        val g = engine()
        val early = waiting.lastOrNull()?.takeIf { it.k.word.equals(old, ignoreCase = true) }          // R65-2: not learned yet: there is nothing to take back
        if (early != null) waiting.remove(early)
        if (g != null && learnAllowed()) {
            if (early == null) g.unlearnWord(pendingPrev, old, UNLEARN_WRONG, pendingPrev2)
            g.learn(pendingPrev, word, 3f, pendingPrev2, old, 1f)
        }
        g?.stats?.onPicked(wasKept = early == null); g?.stats?.onStripReplaced(fix = !viaGuess, rescued = true)
        if (learnAllowed()) { g?.accepted(word, pendingSerial) { h -> habitChanged(h) }; }
        if (diaryOn()) log?.record(word, TypingLog.How.GLIDE, TypingLog.Kind.GLIDE_PICKED, old)
        glidedNow = word; glidedAt = now()
        return true
    }

    /** A candidate in the strip was tapped: it replaces the word the glide put in. */
    fun pick(word: String): Boolean {
        val was = pendingWord ?: topGuess
        val isGuess = isGlideGuess(word)
        // the glide's own bookkeeping first; when the app rewrote the field and it was lost, the word that was put in is replaced by what the text before the cursor still shows (verified)
        if (!controller.swapGlide(word) && !(was != null && controller.replaceRecent(was, word))) return false
        glidedNow = word
        if (pendingWord == null) unwait()
        pendingWord = word; pendingWeight = 3f                           // the person CHOSE this word over the first guess: it counts three times, once it is kept
        pendingShown = if (pendingShown != null) controller.lastGlide?.word else null
        pendingGuessed = topGuess?.takeIf { it != word }                 // ... and the keyboard remembers it guessed the other one
        afterUndo = false
        val g = engine()
        g?.stats?.onStripReplaced(fix = !isGuess, rescued = false)          // (R65-1: how the glide ended is counted once, when it is settled: [teach])
        g?.shadowFor(pendingSerial)?.let { if (!pendingRevised && it.plain == word && it.learned != word) g.stats.onShadowPlainPicked() }
        pendingHabitDone = learnAllowed()                                // R48: staying in the text later must not move the thumb habit a second time
        if (learnAllowed()) g?.accepted(word, pendingSerial) { h -> habitChanged(h) }          // (R36: a box that learns nothing, a password or a practice box, does not move the thumb habit either)
        show(listOf(word) + shown.filter { it != word }.take(2))
        return true
    }

    /** Call BEFORE a key reaches the controller: it decides what the key means for the glide that is on screen. */
    fun beforeKey(key: Key) {
        when (key) {
            Key.Backspace -> if (controller.lastGlide != null) {        // right after a glide: the word was wrong
                strayHeld = false                                         // (R58: the glide a stray letter covered, given back by the Backspace before this one)
                (pendingWord ?: topGuess)?.let { undone = Undone(it, pendingGuessed, pendingWeight, shown, afterUndo, lastDeleted, lastDeletedSerial, deletedAt) }          // R65-3: for when it is put back
                erasingHalf = null; erasingAt = -1; taken.clear()
                if (pendingWord == null) unwait()?.let { w -> undone = Undone(w.k.word, w.k.pickedOver, w.k.weight, shown, afterUndo, lastDeleted, lastDeletedSerial, deletedAt); topGuess = w.k.word }          // (it had been counted as staying already)
                lastDeleted = pendingWord ?: topGuess; lastDeletedSerial = pendingSerial; deletedAt = now(); retryAt = deletedAt; pendingWord = null; pendingGuessed = null; afterUndo = true
                engine()?.stats?.onUndone()
                if (learnAllowed()) engine()?.glideDeleted(lastDeleted)
                if (learnAllowed() || diaryOn()) { retypeWatch = true; retypeLetters = 0; retypeAt = deletedAt }
                if (diaryOn()) lastDeleted?.let { log?.deletedGlide(it) }
            }
            else if (strayHeld && controller.composing?.let { it.codePointCount(0, it.length) == 1 } != true) confirmPrevious()   // R58: erasing past the stray letter: the glided word stayed
            Key.Shift, Key.ToLetters -> {}                                // the text does not change
            else -> {
                if (key is Key.Ch && key.text.length == 1 && key.text[0].isLetter() && controller.lastGlide != null && controller.composing == null && pendingWord != null) {
                    // R58: one letter right after a glide may be a thumb that reached for erase and landed on L or K: the glide is counted as kept only at the NEXT key, unless that key is the Backspace that takes the letter away
                    if (!strayHeld) strayUndo = afterUndo
                    if (shown.isNotEmpty()) strayShown = shown          // (also for a second stray letter: its Backspace brings them back too)
                    strayHeld = true; afterUndo = false
                } else { confirmPrevious(); if (key is Key.Ch) afterUndo = false }   // typing on, the symbols page or Go: the glided word stays
            }
        }
        if (retypeWatch && key is Key.Ch && key.text.length == 1 && key.text[0].isLetter()) retypeLetters++
    }

    /** Call AFTER the controller handled the key. */
    fun afterKey(key: Key) {
        // R58: the letter turned out not to be a stray one (it did not become a lone word being tapped), or the Backspace did not give the glide back: the glide stays, as before
        if (strayHeld && ((key is Key.Ch && !controller.strayPending) || (key == Key.Backspace && !controller.strayUndone && controller.composing == null))) confirmPrevious()
        if (retypeWatch && key is Key.Ch && key.text == " ") finishRetype()
        if (key == Key.Backspace && controller.strayUndone && strayShown.isNotEmpty()) { show(strayShown); strayShown = emptyList() }      // the glide is the last thing again: so are its other guesses
        if (key == Key.Backspace) { undone?.let { if (it.at < 0) it.at = controller.selStart }; erasedInto() }
        else if (erasingHalf != null && key is Key.Ch) endErasing()          // R65-2: letters go behind what is left of the erased word: it becomes another word, not a replacement
        if (controller.lastGlide == null) { shown = emptyList(); ui?.clearCandidates() }
    }

    /** The cursor was moved on purpose or something else was done to the text: the glide that is on screen stays. */
    fun settle() { confirmPrevious(); pendingWord = null; afterUndo = false; retypeWatch = false; erasingAt = -1; erasingHalf = null; shown = emptyList(); ui?.clearCandidates() }

    /** R65-2: the box is left, the keyboard closes or what was learned is saved: the words that stayed are learned now. */
    fun finish() { settle(); learnWaiting() }
    fun learnWaiting() { taken.clear(); while (waiting.isNotEmpty()) teach(waiting.removeAt(0)) }

    /**
     * R65-2: Backspace went into a word further back (letter by letter or a word at a time). When it is a glided word that still waited to be learned, it was wrong (or not wanted): the lesson is dropped. Once it is gone
     * altogether, what is written next in its place is what was meant, as after a glide deleted at once.
     */
    private fun erasedInto() {
        val o = controller.erasedOffer() ?: return
        val at = controller.selStart + o.offset
        val u = undone
        if (u != null && afterUndo && erasingAt < 0 && u.word.equals(o.word, ignoreCase = true)) { erasingAt = at; return }      // the glide this Backspace took back whole: dealt with in [beforeKey]
        if (at != erasingAt) {                                                              // a word further back
            erasingAt = at; erasingHalf = null
            afterUndo = false; retypeWatch = false                                          // the next word goes in THIS word's place now, not in that of the one that stood behind it
            // the word that stood THERE: the same letters behind the same word (the cursor may stand further back in the text, or the same word may have been tapped since)
            val behind = controller.wordEndingAt(controller.before.dropLast(if (o.offset < 0) -o.offset else 0) + controller.erasedLead(o))
            val i = standing(o.word, behind)
            if (i < 0) return                                                               // a tapped word (the typing learner's), or one learned long ago
            taken.add(0, waiting.removeAt(i)); engine()?.stats?.onErasedLater()
            erasingHalf = taken[0]
            if (diaryOn()) log?.erasedLater(taken[0].k.word)
        }
        val s = erasingHalf ?: return
        if (o.half) return
        erasingHalf = null                                                                 // gone altogether
        lastDeleted = s.k.word; lastDeletedSerial = s.k.serial; deletedAt = now(); retryAt = NEVER; afterUndo = true
        if (learnAllowed()) engine()?.glideDeleted(s.k.word, s.k.serial)
        if (learnAllowed() || diaryOn()) { retypeWatch = true; retypeLetters = 0; retypeAt = deletedAt }
    }

    /**
     * Which of [waiting] is the [word] that stood behind [prev] and is being erased or was just replaced; -1 = none. The word before it may have been put right since (we hum fir: "hum" first, then "fir"): then it is the
     * one with these letters, when they stand nowhere else in the text (another "him" further on, or one that was tapped, is left alone).
     */
    private fun standing(word: String, prev: String?): Int {
        val i = waiting.indexOfLast { it.k.word.equals(word, ignoreCase = true) && it.k.prev == prev }
        return if (i >= 0 || controller.hasWord(word)) i else waiting.indexOfLast { it.k.word.equals(word, ignoreCase = true) }
    }

    /** Takes the glide on screen out of [waiting] when it was counted as staying already (the symbols page was opened behind it, say) and is picked over or erased after all. */
    private fun unwait(): Stayed? { val w = waiting.lastOrNull() ?: return null; if (w.k.serial == 0 || w.k.serial != pendingSerial) return null; waiting.removeAt(waiting.size - 1); return w }
    private fun endErasing() { erasingHalf = null; erasingAt = -1; taken.clear() }

    /**
     * R65-3: the erased word [word] was put back from the strip (the controller has already done it): what its erasing taught is taken back too. A glide that went whole is the glide on screen again, with its other guesses on
     * the strip; a word further back waits to be learned again. [last]: the controller has it as its last glide again.
     */
    fun putBack(word: String, last: Boolean) {
        val u = undone
        retypeWatch = false; erasingHalf = null; erasingAt = -1
        if (learnAllowed() || diaryOn()) engine()?.glideRestored()
        val whole = u != null && u.word.equals(word, ignoreCase = true) && (u.at < 0 || Math.abs(controller.selStart - word.length - 1 - u.at) <= 1)          // (the same word put back somewhere else is not that glide)
        if (diaryOn()) log?.putBack(word, again = whole)
        if (whole && u != null) {
            pendingWord = u.word; pendingGuessed = u.guessed; pendingWeight = u.weight; afterUndo = u.afterUndo; lastDeleted = u.lastDeleted; lastDeletedSerial = u.lastDeletedSerial; deletedAt = u.deletedAt; undone = null
            glidedNow = u.word; glidedAt = now()
            engine()?.stats?.onUndoneBack()
            if (!last) confirmPrevious() else show(u.shown.ifEmpty { listOf(u.word) })          // (the text moved on between: it stays, like any word further back)
            return
        }
        afterUndo = false
        if (last) show(listOf(controller.lastGlide?.word ?: word))          // (the strip is this session's while the controller has a last glide: never leave the old one standing)
        val s = taken.firstOrNull()?.takeIf { it.k.word.equals(word, ignoreCase = true) } ?: return
        taken.removeAt(0); waiting.add(s)
        engine()?.stats?.onErasedLaterBack()
    }

    /**
     * R65-2: the person tapped a word in the text and took [new] from the strip instead of [old]. When [old] is a glided word that still waited to be learned this is a pick like any other, only later: true, and the caller
     * teaches nothing more about it.
     */
    fun replacedInText(old: String, new: String, prev: String?, next: String? = null): Boolean {
        val i = standing(old, prev)
        val n = if (next == null) -1 else waiting.indexOfLast { it.k.word.equals(next, ignoreCase = true) && it.k.prev == old.lowercase() }
        if (n >= 0 && n != i) waiting[n] = Stayed(waiting[n].k.behind(new.lowercase()), waiting[n].learn)          // (the [next] one stands behind the right word now)
        if (i < 0) return false
        val k = waiting[i].k
        waiting[i] = Stayed(KeptGlide(new.lowercase(), prev, if (k.prev == prev) k.prev2 else null, 3f, k.word, false, null, false, k.serial, null, k.startsSentence, false), waiting[i].learn)
        if (diaryOn()) { log?.erasedLater(k.word); log?.resolveDeleted(new) }
        return true
    }

    /** The glide that was just put in stays: the decoder learns from it where this thumb lands, and the memory learns the word (R65-2: both a few words later, see [waiting]). */
    private fun confirmPrevious() {
        if (strayHeld) { strayHeld = false; if (strayUndo) afterUndo = true }      // (R58: learned as it would have been at the letter)
        val w = pendingWord ?: return
        pendingWord = null
        val g = engine() ?: return
        logKept(w)
        waiting.add(Stayed(KeptGlide(w, pendingPrev, pendingPrev2, pendingWeight, pendingGuessed, afterUndo, lastDeleted, pendingRevised, pendingSerial, pendingShown, pendingStart, pendingHabitDone, if (afterUndo) lastDeletedSerial else 0), learnAllowed()))
        while (waiting.size > hold) teach(waiting.removeAt(0))
        pendingWeight = 1f; pendingGuessed = null; pendingShown = null; pendingStart = false; pendingHabitDone = false
        afterUndo = false
    }

    /** The word stood: it is learned. R40-6: the rule lives in GlideLearning, shared with the Kestrel browser's keyboard (R29 LearnGuard, R33 keepTrust and the unlearning of a wrong first guess are in there). */
    private fun teach(s: Stayed) { val g = engine() ?: return; GlideLearning.confirm(g, s.k, s.learn) { h -> habitChanged(h) } }

    /**
     * The person deleted a glided word and typed another one letter by letter: the word just typed (at the space) may be what the deleted glide meant, and the keyboard remembers the glide's shape
     * for it when the straight line through the word's letters is not far from it. Only the first word after the deletion, within [RETYPE_MS], after at least two letters.
     */
    private fun finishRetype() {
        if (!retypeWatch) return
        retypeWatch = false
        if (retypeLetters < 2 || now() - retypeAt > RETYPE_MS) return
        val meant = controller.previousWord() ?: return
        if (learnAllowed()) engine()?.retyped(meant)
        if (diaryOn()) log?.resolveDeleted(meant)
    }

    /** R50: a glided word that stayed in the text, for the typing check: kept as the first guess, picked over it, swapped by the next word, or the retry of a deleted glide (that deleted entry then says what was meant). */
    private fun logKept(w: String) {
        val l = log ?: return
        if (!controller.field.diaryAllowed) return
        val first = pendingFirst
        if (afterUndo && l.resolveDeleted(w)) return
        val kind = when {
            first == null || w.equals(first, ignoreCase = true) -> TypingLog.Kind.GLIDE_KEPT
            pendingWeight > 1f -> TypingLog.Kind.GLIDE_PICKED
            pendingRevised -> TypingLog.Kind.GLIDE_REVISED
            else -> TypingLog.Kind.GLIDE_KEPT
        }
        l.record(w, TypingLog.How.GLIDE, kind, first)
    }

    companion object {
        /** R65-2: a wrong word is seen and erased while the next words are written: a word is learned when this many more glided words stand behind it (or the box is left). The engine keeps the paths of a few more glides than this ([GlideTyping]). */
        const val HOLD = 4
        /** A glide within this long after a deleted glide that gives the deleted word first again is a retry (the deleted word moves to second place), when the next candidate fits the path about as well. */
        const val RETRY_MS = 6000L
        private const val NEVER = -1_000_000L
        /** A word typed letter by letter this soon after a glided word was deleted is taken as what the deleted glide meant. */
        const val RETYPE_MS = 30_000L
        const val RETRY_GAP = 1.5f
        /** R32d: a tap on one of a glide's own guesses still replaces the glided word this long after the glide, even when the keyboard lost track of it. */
        const val RESCUE_MS = 20_000L
        /** R33: the tapped word must be at least this many nats (ln, about 55 times) more likely than the glided word, in this context, to be taken as its correction when the decoder did not list it. */
        const val FIX_GAP = 4f
        /** R33: what a wrong first guess had earned is taken back, this many uses, when the person picks another word over it. */
        const val UNLEARN_WRONG = GlideLearning.UNLEARN_WRONG
        /**
         * A candidate must beat the first choice by this many cost units (nats of the language score) with the next word counted. R26a measured 1.0 = +0.8 points first choice. R42 (owner 2026-12-01, twice now: "corrects a word
         * before the latest word incorrectly which didn't need correction in the first place"): replayed on 9 506 judged words of real swipes (two slices, research/R42-glide-prediction-research.md section 4.6): margin 1.0 changes
         * 123 words, 86 mended and 15 spoiled (+0.75 points); 1.5: 60 / 9 (+0.54); **2.0: 50 changed, 39 mended, 3 spoiled (+0.38 points; 13 mended for each spoiled, wrong changes cut by 80 %)**; 3.0: 18 / 1 (+0.18).
         * A wrong change of a word the person already saw costs more than a missed fix (Golding 1996, Wilcox-O'Hearn 2014), so the bar is 2.0.
         */
        const val REVISE_MARGIN = 2.0f
    }
}
