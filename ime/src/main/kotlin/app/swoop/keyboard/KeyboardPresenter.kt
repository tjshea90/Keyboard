package app.swoop.keyboard

import android.content.Context
import android.os.SystemClock
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import app.kestrel.core.input.ImeLayout
import app.kestrel.core.input.Key
import app.kestrel.core.input.editor.FieldKind
import app.kestrel.core.input.editor.InputController
import app.kestrel.core.input.editor.Correction
import app.kestrel.core.input.editor.ShiftState
import app.kestrel.core.input.glide.EmojiMap
import app.kestrel.core.input.glide.GlideResult
import app.kestrel.core.input.glide.GlideSession
import app.kestrel.core.input.glide.Suggestions
import app.kestrel.core.input.glide.TypingLearner
import app.kestrel.core.input.glide.TypingLog

/**
 * How long a copy stays the first box of the strip (owner R20a). HeliBoard, the one keyboard whose rule is public, uses 3 minutes; Gboard's own chip time is not documented (its one hour is for the clipboard history). Five minutes is
 * our pick between them, and typing, deleting, gliding, a long press or a tap dismisses the copy at once anyway. research/R20-clipboard-and-strip.md
 */
const val CLIP_CHIP_TTL_MS = 5L * 60L * 1000L

/**
 * Everything the keyboard does, minus the Android service plumbing: the keys view reports taps and glides, this decides (InputController for the text,
 * GlideSession for what a glide teaches, GlideHost for the engine) and tells the view what to show. The service is a thin shell around it, and the tests
 * drive it with a real EditText and a real view. All methods run on the UI thread; the engine's answers are posted back with [post].
 */
class KeyboardPresenter(
    private val context: Context,
    private val connection: () -> InputConnection?,
    private val glideProvider: () -> GlideHost,
    private val post: (Runnable) -> Unit,
    stats: app.kestrel.core.input.editor.InputStats = Engine.inputStats,
    now: () -> Long = { SystemClock.uptimeMillis() },
    /** R51: runs something on the UI thread after a delay (the watchdog of [lane]); the default does nothing, so a test or a caller without a timer simply has no watchdog. */
    private val postLater: (Runnable, Long) -> Unit = { _, _ -> },
) : KeysView.Listener, GlideSession.Ui {
    // ------------------------------------------------------------------ R51: events in the order the finger made them
    /**
     * R51 (owner 2026-12-10: "sometimes if i type fast a strange glitch happens that enters the second word before the first word that i typed in"): a glide's word is read on the engine thread and put in when the answer is
     * posted back, a moment after the finger lifted. A key or a strip tap that came in meanwhile used to be handled at once, so the NEXT word (a tapped "a", "to", a space) went into the text BEFORE the glided word, which
     * then landed behind it. Now the glide takes its place in this queue when the finger lifts, and every key and strip tap behind it waits until its word is in (a few tens of milliseconds); with nothing waiting, an event is
     * handled at once, as before. A glide whose answer never comes is given up after [LANE_STALL_MS] so typing can never freeze. UI thread only.
     */
    private class Step(var action: () -> Unit, var ready: Boolean, val at: Long) { var cancelled = false }
    private val lane = ArrayDeque<Step>()

    private fun inOrder(run: () -> Unit) { if (lane.isEmpty()) contained(run) else lane.addLast(Step(run, true, clock())) }

    /**
     * R67: one event of the person's (a key, a strip tap, a glide's word). When it fails, it is written down and only that event is lost: the ones waiting behind it in [lane] still run (a queue nobody empties would swallow
     * every later key), and the controller forgets what it believed about the text, closes an edit left open in the app and reads the box again.
     */
    private inline fun contained(run: () -> Unit) {
        try { run() } catch (e: Throwable) {
            CrashLog.caught("key", e)
            latest = null; literalShown = null; suggestSeq++
            try { controller.recover() } catch (_: Throwable) { }
        }
    }

    /** Runs the steps at the front of the queue that are ready (a waiting glide stops the line). */
    private fun pump() {
        while (true) {
            val s = lane.firstOrNull() ?: return
            if (!s.ready) return
            lane.removeFirst()
            if (!s.cancelled) contained(s.action)
        }
    }

    /** The field is gone (or changed): what waits for it is dropped, a late glide answer is ignored. */
    private fun dropLane() { for (s in lane) s.cancelled = true; lane.clear() }

    /** The stall check: the glide at the front has not been answered for [LANE_STALL_MS]: it is given up (its word never comes) and the keys behind it go on. */
    private fun unstick(step: Step) {
        if (step.ready || step.cancelled) return
        step.cancelled = true; step.ready = true
        pump()
    }

    val controller = InputController(InputConnectionBridge(connection), stats)
    private var glideOn = false
    private val session = GlideSession(controller, { if (glideOn) glide.engine else null }, now) { h -> if (!safeMode) glide.saveHabit(h) }
    private var learnOn = false
    private var suggestOn = false
    private var autoFixOn = false
    private var capitalizeI = false
    // ---- owner R20a: what was just copied is the first box of the strip
    /** The newest copy still fresh enough to offer (set by the service from its clipboard host). */
    var clipChipSource: () -> ClipOffer? = { null }
    private var clipOn = false
    /** The copy that is on the strip now, and the time of the copy that was already pasted from it (not offered again). */
    private var clipShown: ClipOffer? = null
    private var clipUsedAt = -1L
    /** The middle box after a glide is the next word (Settings, owner R20b). */
    private var glideNextOn = true
    private var doubleSpaceOn = false
    private var emojiOn = false
    /**
     * R18a: the cursor was PUT in a word that is already in the text (a tap, a slide over the space bar): the strip offers words with a close glide pattern in its place. Cleared by the next key, pick or glide.
     * [editWord] is the word the offers on the strip are for; [editRaw] maps what the strip shows to the word itself.
     */
    private var userMoved = false
    private var editWord: String? = null
    private var editRaw: Map<String, String> = emptyMap()
    /** R18b: names, days and months typed or glided in small letters are written with their capital (the auto-capitals setting). */
    private var properOn = false
    private var lastSpaceAt = Long.MIN_VALUE / 2
    /** R50: the typing check's list while it is switched on (null = off: nothing is recorded and no list exists). */
    private var typingLog: TypingLog? = null
    private val learner = TypingLearner(controller, { if (learnOn && !safeMode) glide.engine else null }, now).also { l ->
        l.log = { typingLog?.takeIf { !it.isClosed } }
        l.wordKnown = { w -> latest?.takeIf { it.typed.equals(w, ignoreCase = true) }?.typedKnown }
    }
    // ---- R32c: the e-mail addresses typed are remembered and offered in e-mail boxes
    private var emailOn = false
    private val emailLearner = app.kestrel.core.input.glide.EmailLearner(controller) { if (emailOn && !safeMode) glide.emails else null }
    /** The addresses on the strip now (an e-mail box only): a tap on one replaces what was typed of the address. */
    private var emailShown: List<String> = emptyList()
    /** R34c: what each chip of the address strip shows (a domain only, once the part before the @ is typed) -> the whole address a tap puts in. */
    private var emailLabels: Map<String, String> = emptyMap()
    /** R34a2: the box is the glide practice screen's (its private option) and the screen is open: every glide in it is handed over, in no other box. */
    private var practiceBox = false
    private fun saveEmailsIfChanged() { if (emailOn && !safeMode) try { glide.saveEmails() } catch (_: Exception) { } }
    /** Bumped for every request to the engine: an answer for an older one is dropped. */
    private var suggestSeq = 0
    /** The engine's latest answer for the word being tapped (so a space can apply its automatic fix) and the typed word shown in quotes in the strip, when it is. */
    private var latest: Suggestions? = null
    private var literalShown: String? = null
    /** R59-5: the strip box that takes the last automatic fix back ("↩ teh"), or null when none is shown. */
    private var undoShown: String? = null
    /** The typed word whose automatic fix the person just took back: it is not fixed again, whatever the engine still thinks. */
    private var noFixSrc: Correction? = null
    private var noFixFor: String? = null
    private var lastShiftTap = NEVER                // "never": a first tap shortly after boot must not count as a double tap
    private val clock = now
    private val glide: GlideHost get() = glideProvider()
    /** True while the crash-loop guard has put the keyboard in safe mode: plain keys only, nothing that loads or learns. */
    var safeMode = false
    /** The globe key: the service switches to the next keyboard. */
    var onNextKeyboard: () -> Unit = {}
    /** The space bar was held: the service opens Android's list of keyboards. */
    var onShowPicker: () -> Unit = {}
    override fun onPickKeyboard() = inOrder { onShowPicker() }
    // ------------------------------------------------------------------ emoji among the guesses (M11) and removing a guess for good (M15)

    private var emojiMap: EmojiMap? = null
    private var emojiLoading = false
    private val glyphPaint by lazy { android.graphics.Paint() }
    private val glyphOk = HashMap<String, Boolean>()
    /** Whether the font can draw an emoji (tests replace it). */
    var canDraw: (String) -> Boolean = { e -> try { glyphPaint.hasGlyph(e) } catch (_: Exception) { false } }
    private fun loadEmoji() {
        if (emojiMap != null || emojiLoading) return
        emojiLoading = true
        Io.exec { val m = try { EmojiMap(context.assets.open("emoji/en.tsv").use { String(it.readBytes(), Charsets.UTF_8) }) } catch (e: Throwable) { CrashLog.caught("emoji list", e); null }; post(Runnable { emojiMap = m; emojiLoading = false }) }
    }
    /** The emoji for [word] when the person has the option on and this phone's font can draw it (an emoji the font lacks would show as an empty box). */
    private fun emojiFor(word: String?): String? {
        if (!emojiOn || word == null || safeMode) return null
        val m = emojiMap ?: return null
        return m.forWord(word) { e -> glyphOk.getOrPut(e) { canDraw(e) } }
    }
    /** The strip with the emoji for [word] as its last chip (three chips at most; an emoji already there stays where it is). */
    private fun withEmoji(strip: List<String>, word: String?): List<String> {
        val e = emojiFor(word) ?: return strip
        if (e in strip) return strip
        return strip.take(2) + e
    }

    /** An emoji chip was tapped: it takes the place of the word the person typed or glided (and a space follows, as after any suggestion). The emoji is never learned as a word. */
    private fun chooseEmoji(emoji: String) {
        if (controller.lastGlide != null) { controller.swapGlide(emoji); session.settle() }
        else { session.settle(); learner.settle(); controller.pickWord(emoji) }
        latest = null; literalShown = null; suggestSeq++
        view?.setShift(controller.shift)
        refreshSuggestions()
    }

    override fun onCandidateLong(word: String) {
        if (EmojiMap.isEmoji(word) || word == literalShown || word.startsWith(UNDO_MARK) || emailLabels.containsKey(word)) return          // (an e-mail address or a domain is no word of the dictionary: nothing to remove)
        view?.confirmWord = word
    }

    override fun onRemoveWord(word: String, yes: Boolean) {
        if (!yes) return
        glide.engine.blockWord(word) { post(Runnable {
            val rest = (view?.currentCandidates() ?: emptyList()).filter { !it.equals(word, ignoreCase = true) }
            view?.showCandidates(rest)
            latest = null; suggestSeq++
            refreshSuggestions()
        }) }
    }

    /** The toolbar: the cog opens the settings screen, the clipboard icon shows or hides the clipboard, the translate icon switches translating. */
    var onOpenSettings: () -> Unit = {}
    var onToggleClipboard: () -> Unit = {}
    var onToggleTranslate: () -> Unit = {}

    /** A clipboard card was tapped: its text goes in at the cursor. */
    /** R53: a paste (clipboard panel or the copied-text chip) keeps its place behind a glide whose word is still being read, like a key does. */
    fun pasteText(text: String) = inOrder { userMoved = false; session.settle(); learner.settle(); controller.paste(text); view?.setShift(controller.shift); refreshSuggestions(); translateTyped() }

    // ------------------------------------------------------------------ translate (M7): Enter translates the box to Mexican Spanish, Enter again sends

    private val flow = app.kestrel.core.translate.TranslateFlow(autoOffMs = 10 * 60_000L)
    private var translator: app.swoop.keyboard.translate.Translator? = null
    /** A short message for the strip (an error or a hint); shown until the next suggestion. */
    var onTranslateMessage: (String) -> Unit = {}

    private fun fieldText(): String? = try {
        val c = connection()
        val b = c?.getTextBeforeCursor(MAX_FIELD, 0)
        if (c == null || b == null) null else {
            val sel = c.getSelectedText(0)?.toString() ?: ""          // (the selection is part of the field: replaceField replaces it too)
            val a = c.getTextAfterCursor(MAX_FIELD, 0) ?: ""
            b.toString() + sel + a.toString()
        }
    } catch (e: Exception) { null }

    private fun replaceField(text: String) {
        val c = connection() ?: return
        try {
            c.beginBatchEdit()
            c.deleteSurroundingText(MAX_FIELD, MAX_FIELD)
            c.commitText(text, 1)
        } catch (e: Exception) { /* an editor that throws is left as it is */ } finally { try { c.endBatchEdit() } catch (e: Exception) { } }
    }

    /**
     * The toolbar toggle. R24c (2026-11-18, the owner could not turn translating OFF): turning it OFF always works, in every field (it used to refuse in a password box, an address
     * bar and with the setting off, because "not available in this box" was checked first); only turning it ON needs a field where translating is allowed.
     */
    private fun toggleTranslate() {
        if (flow.isOn()) { turnTranslateOff(); onTranslateMessage(context.getString(R.string.translate_off)); return }
        if (translateAllowed.not()) { onTranslateMessage(context.getString(R.string.translate_not_here)); return }
        flow.setOn(true, clock())
        view?.translateOn = true
        onTranslateMessage(context.getString(R.string.translate_on_hint))
    }

    /** Off: forget everything that was going on, cancel a request in flight (its answer is dropped) and show the key unlit. */
    private fun turnTranslateOff() {
        flow.setOn(false, clock())
        translator?.cancel()
        view?.translateOn = false
    }
    /** R69: what he types keeps translating on (only the app's own changes and Enter used to); after the quiet minutes it still goes off, and he is told. */
    private fun translateTyped() { if (flow.isOn() && flow.typed(clock())) { translator?.cancel(); view?.translateOn = false; onTranslateMessage(context.getString(R.string.translate_off)) } }
    private var translateAllowed = true
    /** R34e: the box translating was switched on in (its app and its own facts), whether the keyboard has been off the screen since, and whether the person is told that translating switched itself off. */
    private var translateBox: String? = null
    private var viewLeft = false
    private var autoOffNotice = false
    /** Who a text box is: the app and what the box says about itself. Not its action key or flags (apps change those while typing); a new app, tab or field gives a new key. */
    private fun boxKeyOf(i: EditorInfo): String =
        "${i.packageName}|${i.fieldId}|${i.inputType and (android.text.InputType.TYPE_MASK_CLASS or android.text.InputType.TYPE_MASK_VARIATION)}|${i.fieldName}|${i.hintText}|${i.label}|${i.privateImeOptions}"

    /** Enter with translating on. True when the flow took the key (translating, or a message shown); false means "do the normal Enter". */
    private fun translateEnter(): Boolean {
        if (!flow.isOn() || !translateAllowed) return false        // (R24c: never translate in a password box or an address bar, whatever the toggle says: the text would go to the internet)
        val field = fieldText() ?: return false
        when (flow.enter(field, clock())) {
            app.kestrel.core.translate.TranslateFlow.Do.SEND -> { controller.enter(); flow.sent(); view?.translateOn = flow.isOn(); return true }
            app.kestrel.core.translate.TranslateFlow.Do.NOTHING -> return true
            app.kestrel.core.translate.TranslateFlow.Do.TOO_LONG -> { onTranslateMessage(flow.why()); return true }
            app.kestrel.core.translate.TranslateFlow.Do.TRANSLATE -> {
                val n = flow.start(field, clock())
                val t = translator ?: app.swoop.keyboard.translate.Translator(app.swoop.keyboard.translate.ConnectionLog).also { translator = it }
                onTranslateMessage(context.getString(R.string.translate_working))
                t.translate(field) { res -> post(Runnable {
                    val out = flow.answer(n, fieldText() ?: "", res, clock())
                    if (out != null) { session.settle(); learner.settle(); replaceField(out); onTranslateMessage(context.getString(R.string.translate_done, flow.by())) }
                    else onTranslateMessage(flow.why())
                }) }
                return true
            }
        }
    }

    override fun onToolbar(tool: Int) {
        when (tool) {
            KeysView.TOOL_SETTINGS -> onOpenSettings()
            KeysView.TOOL_CLIPBOARD -> onToggleClipboard()
            KeysView.TOOL_TRANSLATE -> { toggleTranslate(); onToggleTranslate() }
        }
    }

    var view: KeysView? = null
        set(v) { field = v; v?.listener = this; v?.translateOn = flow.isOn(); session.ui = this; prepareGlide() }

    // ------------------------------------------------------------------ lifecycle (the service forwards these)

    fun startInput(info: EditorInfo, restarting: Boolean = false) {
        val field = FieldInfos.from(info)
        // R34b: a focus that moves to the next box of the same window (a login page: e-mail box, then password box) never "finishes" the old box: its typed address is learned HERE, before the new box starts (it was lost before)
        emailLearner.finishField(); saveEmailsIfChanged()
        // R34e (owner 2026-11-26: "if i have translation feature on, then switch apps or tabs, automatically turn translation off. It should only stay on if I'm actively using it"): translating belongs to the box it was switched on in
        val box = boxKeyOf(info)
        val sameBox = restarting && box == translateBox && !viewLeft
        val wasOn = flow.isOn()
        if (wasOn && !sameBox) turnTranslateOff()
        val offNotice = (wasOn && !sameBox) || autoOffNotice
        translateBox = box; viewLeft = false; autoOffNotice = false
        if (Diag.enabled) Diag.d("startInput kind=${field.kind} noLearn=${field.noPersonalizedLearning} noSuggest=${field.noSuggestions} caps=${field.capsFlags} action=${field.imeAction} pkgIsKestrel=${info.packageName?.startsWith("app.kestrel.browser") == true} omnibox=${FieldInfos.hasOmniboxOption(info.privateImeOptions)}")     // (debug builds: facts only, never text)
        session.finish(); learner.settle()
        if (!restarting) dropLane()
        val st = Settings(context)
        typingLog = if (safeMode) null else glide.typingLog(st.typingCheck); session.log = typingLog
        controller.autoCapsOn = st.autoCaps; controller.sentenceCaps = st.autoCaps          // (before the field starts: its first Shift state already depends on them)
        val keepLock = sameBox && controller.shift == ShiftState.LOCK && field.kind != FieldKind.PASSWORD          // R66: an app that only restarts the box (many do after every message or line) does not switch the capitals off
        controller.startInput(field)
        if (keepLock) controller.lockShift()
        glideOn = !safeMode && st.glide && field.kind != FieldKind.PASSWORD
        learnOn = !safeMode && st.learn && field.learningAllowed; session.learnEnabled = !safeMode && st.learn       // R66: the switch covers glided words too (they were learned with it off)
        suggestOn = !safeMode && st.suggest && field.composingAllowed
        autoFixOn = suggestOn && st.autoFix && field.kind != FieldKind.OMNIBOX            // (never rewrite what is typed into an address box)
        capitalizeI = !safeMode && st.capitalizeI && field.composingAllowed && field.kind != FieldKind.OMNIBOX
        clipOn = !safeMode && st.suggestCopied; clipShown = null; glideNextOn = st.glideNextWord; session.reviseBefore = !safeMode && st.reviseBefore
        if (!safeMode) { glide.engine.shapeModel = st.shapeModel; if (st.shapeModel) glide.engine.warmShape() }            // R30 (safe mode never creates the engine)
        controller.capitalizeI = !safeMode && st.capitalizeI && field.kind != FieldKind.OMNIBOX          // (R20c: also in boxes that show no composing text, for glided and strip words, and at Enter)
        properOn = !safeMode && st.autoCaps && field.composingAllowed && field.kind != FieldKind.OMNIBOX
        doubleSpaceOn = !safeMode && st.doubleSpace
        emojiOn = !safeMode && st.emojiSuggestions && field.composingAllowed && field.kind != FieldKind.OMNIBOX
        if (emojiOn) loadEmoji()
        controller.autoSpace = !safeMode && st.autoSpace
        controller.caseForm = { w, prev -> if (properOn) glide.engine.caseFormOf(w, prev) else null }
        latest = null; literalShown = null; noFixFor = null; suggestSeq++
        userMoved = false; editWord = null; editRaw = emptyMap()
        emailOn = !safeMode && st.emailSuggestions; emailLearner.reset(); emailShown = emptyList(); emailLabels = emptyMap()
        practiceBox = !safeMode && Practice.sink != null && Practice.isPracticeBox(info.privateImeOptions)
        flow.leaveField(); translator?.cancel(); translateAllowed = !safeMode && field.kind != FieldKind.PASSWORD && field.kind != FieldKind.OMNIBOX && st.translateEnabled
        if (safeMode || !st.translateEnabled) flow.setOn(false, clock())      // (R24c: the feature switched off in Settings is OFF, not just hidden)
        else flow.tick(clock())                                               // (the inactivity timer may have switched it off meanwhile)
        view?.let {
            it.reset()
            it.applyOptions(st)
            if (safeMode) it.showGlobe = true                // (the crash-loop safe layout always has the key that leaves this keyboard)
            it.translateOn = flow.isOn()                      // (R24c: the key always shows the real state, also after the keyboard view was rebuilt)
            it.setField(field.kind, ImeLayout.actionLabel(field.imeAction, field.noEnterAction), field.pad)
            it.setGlideEnabled(glideOn)
            it.setSuggestionsEnabled(suggestOn || (emailOn && field.kind == FieldKind.EMAIL))
            it.setShift(controller.shift)
        }
        prepareGlide()
        refreshSuggestions()
        if (offNotice && !safeMode) onTranslateMessage(context.getString(R.string.translate_auto_off))
    }

    /** R66: [startInput] failed half way: what it knows of the box may still be the box before, so nothing is learned, recorded or suggested here; the keys type. */
    fun startFailed() {
        learnOn = false; session.learnEnabled = false; typingLog = null; session.log = null; emailOn = false
        glideOn = false; suggestOn = false; autoFixOn = false; practiceBox = false; translateAllowed = false; latest = null; suggestSeq++
        // R67: nothing of the box before stays switched on either (a copied secret could be offered undotted in a password box): no copy chip, no correcting, capitalising or spacing
        properOn = false; emojiOn = false; clipOn = false; clipShown = null; doubleSpaceOn = false; capitalizeI = false; session.reviseBefore = false
        controller.capitalizeI = false; controller.autoSpace = false; controller.caseForm = { _, _ -> null }
        view?.let { it.reset(); it.setGlideEnabled(false); it.setSuggestionsEnabled(false) }
    }

    fun finishInput() { dropLane(); translateLeft(); session.finish(); learner.settle(); suggestSeq++; emailLearner.finishField(); saveEmailsIfChanged(); controller.finishInput(); typingLog?.flush(); if (!safeMode) glide.engine.saveLearned() }

    /** The keyboard went off the screen (Back, another app or tab, the screen turned off, a rotation): R34e, translating that was on is over; the strip says so the next time the keyboard shows. */
    fun inputViewFinished() { translateLeft(); viewLeft = true }
    private fun translateLeft() { if (flow.isOn()) { turnTranslateOff(); autoOffNotice = true } }

    /** The keyboard goes off the screen: writes what was learned (cheap when nothing changed), the newest glide too (R69: it waited for a next word, and was lost when Android ended the process meanwhile). */
    fun saveLearned() { if (!safeMode) try { session.finish(); typingLog?.flush(); glide.engine.saveLearned() } catch (_: Exception) { } }

    fun onUpdateSelection(newSelStart: Int, newSelEnd: Int, candStart: Int, candEnd: Int) {
        val ours = controller.onSelectionUpdate(newSelStart, newSelEnd, candStart, candEnd)
        if (Diag.enabled) Diag.d("sel report new=$newSelStart/$newSelEnd cand=$candStart/$candEnd ours=$ours believed=${controller.selStart}/${controller.selEnd} composing=${controller.composing != null} lost=${controller.stats.composingLost}")
        view?.setShift(controller.shift)
        if (!ours) { userMoved = true; if (controller.lastGlide == null) session.settle(); controller.takeLostWord()?.let { learner.boxEmptied(it) }; learner.settle(); refreshSuggestions(); if (flow.isOn()) { val t = fieldText(); if (t != null && flow.fieldChanged(t, clock())) translator?.cancel() } }       // the person or the app moved the cursor or changed the text: new word, new guesses
    }

    /** The decoder needs the real key positions: known once the keys view has a size (and again when it changes). Cheap when nothing changed. */
    fun prepareGlide() {
        val v = view ?: return
        if (safeMode || (!glideOn && v.width <= 0)) return
        glide.prepare("${v.width}x${v.height}") { v.glideKeys() }          // (R53: the key layout is only worked out when the size changed)
    }

    // ------------------------------------------------------------------ KeysView.Listener

    /** Debug build only (the emulator smoke test): which conditions behind "space after punctuation" and "capital after a sentence end" hold as a key is typed. Booleans, counts and state names: never a character. */
    private fun traceKey(key: Key.Ch, fixed: Boolean, stage: String) {
        val b = controller.before
        Diag.d("key $stage letter=${key.text.length == 1 && key.text[0].isLetter()} autoSpace=${controller.autoSpace} composing=${controller.composing != null} fix=$fixed sel=${controller.selStart}/${controller.selEnd} beforeLen=${b.length} lastPunct=${b.isNotEmpty() && b.last() in InputController.AUTO_SPACE_AFTER} lastSpace=${b.isNotEmpty() && b.last() == ' '} shift=${controller.shift} kind=${controller.field.kind} caps=${controller.field.capsFlags}")
    }

    /** A held Backspace now deletes a word per repeat (owner R23a): the same handling as one Backspace, with the word-sized delete. */
    private var deleteWordPending = false
    /** R66: Shift was held: capitals until it is switched off (a tap, or holding it again). In its place in the line and with everything a Shift tap does around it, like every key. */
    private var shiftHold = false
    override fun onShiftLock() { val at = clock(); inOrder { shiftHold = true; try { handleKey(Key.Shift, at) } finally { shiftHold = false } } }
    override fun onDeleteWord() { deleteWordPending = true; try { onKey(Key.Backspace) } finally { deleteWordPending = false } }

    override fun onKey(key: Key) {
        val wholeWord = deleteWordPending; val at = clock()                 // (R69: when it was pressed: a key may wait here behind a glide that is still being read)
        inOrder { val before = deleteWordPending; deleteWordPending = wholeWord; try { handleKey(key, at) } finally { deleteWordPending = before } }
    }

    private fun handleKey(key: Key, at: Long) {
        userMoved = false
        if (key != Key.Shift) lastShiftTap = NEVER                          // R66: a double tap is two taps with nothing between them (Shift, a letter, Shift typed fast locked the capitals)
        if (key is Key.Ch || key == Key.Backspace) dismissClip()
        session.beforeKey(key)
        val fix = autoFixFor(key)
        val endsWord = key is Key.Ch && key.text in FIX_AT && controller.composing != null     // (R62: a space or mark ends the word being tapped)
        if (Diag.enabled && key is Key.Ch) traceKey(key, fix != null, "before")
        learner.beforeKey(key, fix)
        emailLearner.beforeKey(key)
        when (key) {
            is Key.Ch -> if (fix != null) controller.typeCorrected(fix, key.text) else if (key.text == " " && doubleSpaceOn && at - lastSpaceAt < DOUBLE_SPACE_MS && controller.doubleSpace()) { /* ". " is in */ } else controller.type(key.text)
            Key.Backspace -> if (deleteWordPending) controller.deleteWord() else controller.backspace()
            Key.Go -> if (!translateEnter()) controller.enter()
            Key.NextKeyboard -> onNextKeyboard()
            Key.Shift -> {
                val now = at; val locked = controller.shift == ShiftState.LOCK
                if (shiftHold) { if (locked) controller.tapShift() else controller.lockShift(); lastShiftTap = NEVER }
                else if (!locked && now - lastShiftTap < DOUBLE_TAP_MS) { controller.lockShift(); lastShiftTap = NEVER }
                else { controller.tapShift(); lastShiftTap = if (locked) NEVER else now }          // (R66: the tap that switches the lock off is no first half of a double tap)
            }
            else -> Unit
        }
        if (key is Key.Ch && key.text == " ") lastSpaceAt = at
        if (Diag.enabled && key is Key.Ch) traceKey(key, fix != null, "after")
        session.afterKey(key)
        learner.afterKey()
        emailLearner.afterKey(); saveEmailsIfChanged()
        // R62 (owner 2026-12-17: "it is still not capitalizing the word i"): a fix the person took back stays taken back for that one word only. It used to stay blocked until the box closed, so one Backspace over an
        // "I" left every later "i" in the box small.
        if (endsWord || key == Key.Go) noFixFor = null
        controller.revertedCorrection?.let { if (it !== noFixSrc) { noFixSrc = it; noFixFor = it.typed } }       // (once per take-back: Shift or Enter after it must not block the word again)
        if (key == Key.Backspace && controller.strayUndone) view?.armEraseReach()          // R58: the stray letter is gone and the glided word is back: the next tap may reach for erase again
        view?.setShift(controller.shift)
        refreshSuggestions()
        if (key is Key.Ch || key == Key.Backspace) translateTyped()
    }

    /** R53: a cursor move keeps its place behind a glide whose word is still being read (it used to move first, and the word then landed at the new place). */
    override fun onCursor(steps: Int) = inOrder { session.settle(); learner.settle(); controller.moveCursor(steps); userMoved = true; view?.setShift(controller.shift); refreshSuggestions() }

    // ------------------------------------------------------------------ word suggestions while tapping (N4) and the automatic fix

    /** The word an automatic fix will put in when [key] ends the word being tapped: the engine's latest answer for exactly this word, only for a space or sentence punctuation, never for one just taken back. */
    private fun autoFixFor(key: Key): String? {
        if (key !is Key.Ch || key.text !in FIX_AT) return null
        val typed = controller.composing ?: return null
        if (typed == noFixFor) return null
        if (capitalizeI) { val i = capitalizedI(typed); if (i != null) return i }
        if (properOn) { val p = properNoun(typed); if (p != null) return p }
        if (!autoFixOn) return null
        if (looksLikeNameOrAcronym(typed)) return null
        val l = latest ?: return null
        return if (l.typed == typed) l.autoCorrect else null
    }

    /**
     * R40 (what AOSP LatinIME and HeliBoard do, research/R40-correction-policies.md section 2): a word typed in CAPITALS (an acronym, shouting) and a word with a capital in the middle of a sentence (a name) are never
     * changed by a space, however close a plain word is: "Niall" is not "Nail", "LMAO" is not "LAO". A capital at the start of a sentence says nothing (the keyboard puts it there itself), so "Teh" there is still fixed.
     */
    private fun looksLikeNameOrAcronym(typed: String): Boolean {
        val letters = typed.filter { it.isLetter() }
        if (letters.length >= 2 && letters.all { it.isUpperCase() }) return true
        if (typed.isEmpty() || !typed[0].isUpperCase()) return false
        return !InputController.startsSentence(controller.before.dropLast(typed.length), controller.selStart - typed.length)
    }

    /** R18b: "monday" -> "Monday", "sarah" -> "Sarah", "iphone" -> "iPhone": a word typed all in small letters that is written with a capital wherever it stands (the case book: the names the person writes with capitals, then the built-in list). */
    private fun properNoun(typed: String): String? {
        if (typed.length < 2 || typed != typed.lowercase()) return null
        val f = glide.engine.caseFormOf(typed, controller.contextBefore(typed).second) ?: return null
        return f.takeIf { it != typed && it.lowercase() == typed }
    }

    /** "i" -> "I", "i'm" -> "I'm", "i'll", "i've", "i'd": the one fix that needs no word list. */
    private fun capitalizedI(typed: String): String? = if (InputController.isPronounI(typed)) InputController.pronounI(typed) else null

    /** Asks the engine what to offer for the word at the cursor (or the likely next word); the answer is shown only if it still fits what is on screen. */
    private fun refreshSuggestions() {
        undoShown = null
        if (safeMode) return
        if (controller.lastGlide != null || view?.isGliding == true) return          // the strip shows a glide's other guesses
        if (emailBoxStrip()) return
        if (!suggestOn) { showClipOnly(); return }
        if (offerOtherWords()) return
        editWord = null
        val typed = controller.wordBeforeCursor()
        val b = controller.before
        val startsWord = typed == null && controller.selStart == controller.selEnd && (b.isEmpty() || b.last().isWhitespace())
        if (typed == null && !startsWord) {
            latest = null; literalShown = null; suggestSeq++
            if (!showErased(emptyList(), false)) view?.clearCandidates()
            return
        }
        val (p2, p1) = if (typed != null) controller.contextBefore(typed) else controller.previousTwo()
        val my = ++suggestSeq
        glide.engine.suggest(typed ?: "", p1, p2, 3) { res -> post(Runnable { if (my == suggestSeq) applySuggestions(res) }) }
    }

    // ------------------------------------------------------------------ R32c: the e-mail addresses in an e-mail box

    /**
     * An e-mail box shows the addresses the person types, best first: all of them while the box is empty, then only those that start with what was typed (and the domains seen behind an @). R34c (owner 2026-11-26): once "name@" is
     * typed, the strip offers the domains: the ones this person uses, then outlook.com, gmail.com, proton.me and the other popular ones, filtered by what is typed of the domain; one tap finishes the address. The same in an ordinary
     * text box as soon as an @ stands inside the word being typed (an address typed into a chat or a note). True when the strip was taken.
     * A password box or an app that asked for no personalised learning still gets the saved addresses (nothing is learned there).
     */
    private fun emailBoxStrip(): Boolean {
        val had = emailShown.isNotEmpty()
        val kind = controller.field.kind
        val here = emailOn && controller.selStart == controller.selEnd && when (kind) {
            FieldKind.EMAIL -> true
            FieldKind.TEXT, FieldKind.SEARCH -> controller.atSignNear()
            else -> false
        }
        if (!here) { emailShown = emptyList(); emailLabels = emptyMap(); if (had) view?.clearCandidates(); return false }
        val prefix = controller.addressPrefix()
        val list = glide.emails.suggest(prefix, 3)
        emailShown = list
        val at = prefix.indexOf('@')
        val labels = LinkedHashMap<String, String>()
        for (a in list) labels[if (at > 0 && a.length > at + 1 && a.regionMatches(0, prefix, 0, at + 1, ignoreCase = true)) a.substring(at + 1) else a] = a
        emailLabels = labels
        if (list.isEmpty()) { if (had) view?.clearCandidates(); return false }
        suggestSeq++                                       // (a word suggestion still on its way for what was typed before the @ must not replace the domains)
        clipShown = null
        view?.showCandidates(labels.keys.toList())
        return true
    }

    /** An address of the strip was tapped in an e-mail box: it takes the place of what was typed of it. */
    private fun pickEmail(address: String) {
        val n = controller.addressPrefix().length
        session.settle(); learner.settle()
        if (controller.pickAddress(n, address)) { emailLearner.picked(address); saveEmailsIfChanged() }
        emailShown = emptyList(); emailLabels = emptyMap()
        view?.setShift(controller.shift)
        refreshSuggestions()
    }

    // ------------------------------------------------------------------ R18a: tap a word that is already there, get other words for it

    /**
     * The cursor stands in (or was put at the edge of) a word that is already in the text, so the strip offers words in its place, the ones whose glide pattern is closest to it ([app.kestrel.core.input.glide.Alternatives]).
     * Typing the end of a word, or starting a new word in front of an old one, is not this: the strip then completes the word and guesses the next. True when this took the strip.
     */
    private fun offerOtherWords(): Boolean {
        val f = controller.field
        if (f.kind != FieldKind.TEXT && f.kind != FieldKind.SEARCH) return false
        val span = controller.wordAround() ?: return false
        val inside = span.left > 0 && span.right > 0
        if (!inside && !userMoved) return false
        val (p2, p1, next) = controller.contextAround(span)
        val my = ++suggestSeq
        glide.engine.alternatives(span.text, p2, p1, next, 3) { res -> post(Runnable { if (my == suggestSeq) applyOtherWords(span.text, res, p1) }) }
        return true
    }

    private fun applyOtherWords(word: String, words: List<String>, prev: String?) {
        if (!suggestOn || controller.lastGlide != null || view?.isGliding == true) return
        if (controller.wordAround()?.text != word) return                                // the text moved on while the engine worked
        latest = null; literalShown = null
        val shown = words.map { shapeLike(word, it, prev) }
        editWord = word; editRaw = shown.zip(words).toMap()
        if (shown.isEmpty()) view?.clearCandidates() else view?.showCandidates(shown)
    }

    /** [w] written like [old] was: ALL CAPITALS after capitals, a capital first letter after one, the way a name is written otherwise. */
    private fun shapeLike(old: String, w: String, prev: String?): String {
        if (old.length > 1 && old.any { it.isUpperCase() } && old.all { !it.isLetter() || it.isUpperCase() }) return w.uppercase()
        if (old.firstOrNull()?.isUpperCase() == true) return if (w == "i" || w.startsWith("i'")) "I" + w.substring(1) else w.replaceFirstChar { it.uppercase() }
        if (w == "i" || w.startsWith("i'")) return "I" + w.substring(1)
        return (if (properOn) glide.engine.caseFormOf(w, prev)?.takeIf { it.lowercase() == w } else null) ?: w
    }

    /** A word of the strip was tapped while it offered other words for the one under the cursor: it replaces that word where it stands (no space), is learned, and its own offers (the old word among them) stay on the strip. */
    private fun replaceTappedWord(shown: String) {
        val span = controller.wordAround()
        if (span == null || span.text != editWord) { editWord = null; refreshSuggestions(); return }
        val (p2, p1, next) = controller.contextAround(span)
        session.settle(); learner.settle()
        if (!controller.replaceWordAround(shown)) { refreshSuggestions(); return }
        if (!controller.wasPasted(span.text) && !session.replacedInText(span.text, shown, p1, next)) learner.replaced(span.text, shown, p2, p1)          // (R65-2: a glided word not learned yet is a pick, only later; R23b: a correction of text that came from the clipboard teaches nothing)
        editWord = null; userMoved = true; suggestSeq++
        view?.setShift(controller.shift)
        refreshSuggestions()
    }

    private fun applySuggestions(res: Suggestions) {
        if (!suggestOn || controller.lastGlide != null || view?.isGliding == true) return
        if ((controller.wordBeforeCursor() ?: "") != res.typed) return                // the text moved on while the engine worked
        latest = res
        val strip = ArrayList<String>(3)
        literalShown = null
        if (res.typed.isNotEmpty() && !res.typedKnown) {
            val lit = "\u201C" + res.typed + "\u201D"
            val fix = res.autoCorrect
            if (fix != null) { strip.add(fix); strip.add(lit) } else strip.add(lit)
            literalShown = lit
        }
        for (w in res.words) if (strip.size < 3 && strip.none { it.equals(w, ignoreCase = true) }) strip.add(w)
        if (res.typed.isEmpty() && controller.shift == app.kestrel.core.input.editor.ShiftState.ONCE) for (i in strip.indices) strip[i] = InputController.withCapital(strip[i])       // the next word starts a sentence: it will be written with its capital
        // R59-5 (owner 2026-12-16): right after an automatic fix the first box offers the word as it was typed; one tap puts it back (a fix that only added a capital is not offered: Backspace still takes it back)
        val fix = if (res.typed.isEmpty()) controller.undoableFix?.takeIf { !it.typed.equals(it.word, ignoreCase = true) } else null
        if (fix != null) {
            val label = UNDO_MARK + fix.typed
            undoShown = label; clipShown = null
            view?.showCandidates(listOf(label) + strip.filter { !it.equals(fix.typed, ignoreCase = true) }.take(2), accent = 0)
            return
        }
        if (showErased(strip, res.typed.isNotEmpty())) { clipShown = null; return }
        val clip = if (res.typed.isEmpty() && controller.wordBeforeCursor() == null) clipChipNow() else null
        clipShown = clip
        if (clip != null) { view?.showCandidates(listOf(clipLabel(clip)) + strip.take(2), accent = 0, clip = true); return }          // owner R20a: what was just copied comes first
        val shown = withEmoji(strip, res.typed.ifEmpty { null })
        if (shown.isEmpty()) view?.clearCandidates() else view?.showCandidates(shown)
    }

    /**
     * R65-3 (owner 2026-12-24: "If I erase a word, put that same word as a suggestion in case I deleted it on accident"): the word Backspace just took away here is the first box, with the take-back arrow in front of it; [others]
     * fill the other two. A word that was still being tapped is offered only once it is gone and only when it is a word the keyboard knows (a typo being mended is not worth a box). [tapping]: letters of a word stand before
     * the cursor, so the accent stays on the word a Space would take. False: nothing to offer.
     */
    private fun showErased(others: List<String>, tapping: Boolean): Boolean {
        val o = controller.erasedOffer() ?: return false
        if (o.unfinished && (o.half || !glide.engine.knows(o.word))) return false
        val label = UNDO_MARK + o.label
        val rest = others.filter { !it.equals(o.label, ignoreCase = true) }.take(2)
        view?.showCandidates(listOf(label) + rest, accent = if (tapping && rest.isNotEmpty()) 1 else 0)
        return true
    }

    /** The erased word's box was tapped: it goes back exactly as it stood and its erasing is forgotten by everything that learned from it; the word erased before it, if any, is offered next. */
    private fun putBackErased() {
        userMoved = false
        latest = null; literalShown = null; noFixFor = null; suggestSeq++
        val o = controller.putBackErased()
        if (o != null) { for (w in o.words) learner.putBack(w); session.putBack(o.word, controller.lastGlide != null) }          // (the session last: a glide that is on screen again fills the strip with its other guesses)
        view?.setShift(controller.shift)
        refreshSuggestions()
    }

    // ------------------------------------------------------------------ R20a: the copied text as the first box

    /** The copy to offer now (fresh, not already pasted from the strip, not a password box), or null. */
    private fun clipChipNow(): ClipOffer? {
        if (!clipOn) return null
        val c = clipChipSource() ?: return null
        return if (c.at == clipUsedAt) null else c
    }
    /** One line for the box: the copy with its line breaks and runs of spaces squeezed (the view shortens it to fit). */
    private fun clipLabel(c: ClipOffer): String =
        if (c.sensitive || controller.field.kind == FieldKind.PASSWORD) "\u2022".repeat(minOf(c.text.length, 16))           // a secret (a password manager's copy, or a password box) is shown as dots, and still pastes
        else c.text.take(2000).trim().replace(WHITESPACE_RUN, " ").take(200)

    /** Suggestions are off: the strip still offers the copy (and nothing else) where a word starts. */
    private fun showClipOnly() {
        val b = controller.before
        val atWordStart = controller.wordBeforeCursor() == null && controller.selStart == controller.selEnd && (b.isEmpty() || b.last().isWhitespace())
        val clip = if (atWordStart) clipChipNow() else null
        if (clip != null) { clipShown = clip; view?.showCandidates(listOf(clipLabel(clip)), accent = 0, clip = true) }
        else if (clipShown != null) { clipShown = null; view?.clearCandidates() }
    }

    /** The Android clipboard changed (the service noticed a copy): the strip offers it at once when a word starts here. */
    fun onClipboardChanged() { refreshSuggestions() }

    /** R68: every copy was erased: the one on the strip goes at once, not when the next words arrive. */
    fun copiesErased() { if (clipShown != null) { clipShown = null; view?.clearCandidates() }; refreshSuggestions() }

    override fun onClipChip() {
        val c = clipShown ?: return
        clipUsedAt = c.at; clipShown = null
        pasteText(c.text)
    }

    override fun onClipChipLong() { dismissClip(); refreshSuggestions() }

    /** The copy that is on the strip is not offered again (typing, deleting, gliding, a long press): a NEW copy, even of the same text, brings it back. */
    private fun dismissClip() { clipShown?.let { clipUsedAt = it.at; clipShown = null } }

    /** R28b: the numbers behind the glide start (Diagnostics only, never what was typed). */
    override fun onTouchNote(kind: Int, a: Int, b: Int, c: Int) {
        val st = controller.stats
        when (kind) {
            KeysView.NOTE_STROKE -> { st.strokes++; st.strokePoints += a; st.strokeMs += b; st.firstMoveMs += c; if (c > st.firstMoveMax) st.firstMoveMax = c }
            KeysView.NOTE_TAKEOVER -> st.takeovers++
            KeysView.NOTE_RESTING_IGNORED -> st.restingIgnored++
            KeysView.NOTE_PADDING_START -> st.paddingStarts++
            KeysView.NOTE_SIDE_ERASE -> st.sideErases++
            KeysView.NOTE_ADOPTED -> st.adoptedFingers++
            KeysView.NOTE_MARGIN -> st.marginTouches++
            KeysView.NOTE_LEAD_GLIDE -> st.leadGlides++
            KeysView.NOTE_TAP_MOVED -> st.noteTapMoved(a)
            KeysView.NOTE_RETOUCH -> { st.retouches++; if (c == 1) st.retouchesAfterGlide++ }
            KeysView.NOTE_CANCEL -> { st.cancels++; if (a == 1) st.cancelsWhileGliding++ }
            KeysView.NOTE_ERASE_REACH -> st.eraseReaches++
        }
    }

    /** R55: how many glides have ended: a live guess carries the number it was asked under and is dropped when a glide ended since (it belonged to that one, not to the glide now on the glass). */
    private var glidesEnded = 0

    /** R69: the word being tapped when the last glide began, when the strip held an automatic fix for it. */
    private var fixHeld: String? = null

    override fun onGlideMove(xs: FloatArray, ys: FloatArray, count: Int) {
        if (!glideOn) return
        dismissClip()
        userMoved = false; editWord = null
        latest?.let { fixHeld = if (it.autoCorrect != null) it.typed else null }              // (R69: asked when the glide's word goes in: a tapped word the strip had a fix for is probably a slip)
        suggestSeq++; latest = null                                                        // a glide began: no tap suggestion may land on the strip now
        val (p2, p1) = session.context()
        val no = glidesEnded
        val glideNo = view?.glideNumber ?: -1                                              // R57 (audit Q2): and the glide it was asked for: a glide the system cancelled never ends, so the count alone let its guess into the next glide
        glide.engine.preview(xs, ys, count, p1, p2, session.atSentenceStart(p1)) { res -> post(Runnable { val v = view; if (v?.isGliding == true && no == glidesEnded && v.glideNumber == glideNo) session.onPreview(res) }) }
    }

    override fun onGlideEnd(xs: FloatArray, ys: FloatArray, count: Int) = onGlideEnd(xs, ys, FloatArray(0), count)

    override fun onGlideEnd(xs: FloatArray, ys: FloatArray, ts: FloatArray, count: Int) {
        glidesEnded++; lastShiftTap = NEVER
        if (!glideOn) return
        session.glideLifted()
        val practice = practiceBox
        val step = Step({}, false, clock())                                                                         // R51: this glide's place in the line: what is typed after it waits for its word
        // R53: the words before this glide are read when its turn in the line comes, not at the lift: a quick second glide lifted while the first one's word was still
        // being read used to be decoded (and learned) with the word BEFORE the first glide as its context. With nothing waiting it starts at once, as before.
        val begin = { startGlideDecode(step, xs, ys, ts, count, practice) }
        if (lane.isEmpty()) { lane.addLast(step); begin() }
        else { lane.addLast(Step(begin, true, clock())); lane.addLast(step) }
    }

    /** Reads the words before the glide now, sends the glide to the engine and starts [step]'s stall check; the answer makes [step] ready. */
    private fun startGlideDecode(step: Step, xs: FloatArray, ys: FloatArray, ts: FloatArray, count: Int, practice: Boolean) {
        val (p2, p1) = session.context()
        postLater(Runnable { unstick(step) }, LANE_STALL_MS)
        glide.engine.decode(xs, ys, count, p1, p2, ts, session.atSentenceStart(p1)) { res: GlideResult -> post(Runnable {
            if (step.cancelled) return@Runnable                                                                       // the field changed or the answer took too long: nothing is put in now
            step.action = {
                if (controller.composing != null) noFixFor = null                                                   // (R62 review: the glide ends the word being tapped, so a fix taken back on it no longer blocks later words)
                val tapped = if (practice || res.candidates.isEmpty()) null else learner.beforeGlide(fixWaiting = fixHeld != null && fixHeld == controller.composing)       // R69: the word tapped before this glide
                session.onDecoded(res, p1, p2); view?.setShift(controller.shift)
                if (controller.lastGlide != null) { tapped?.let { learner.glideEnded(it) }; translateTyped() }
                if (controller.lastGlide != null) view?.armEraseReach()                                             // R58: the next tap low on L or K may be a thumb that reached for erase
                if (practice) {                                                                                      // (R34a2: the prompted word's glide, nothing else)
                    val offered = res.candidates.take(3).map { it.text }
                    val asked = Practice.sink?.glide(xs, ys, ts, count, offered, view?.glideKeys(), view?.width ?: 0, view?.height ?: 0, p1, p2)
                    if (asked != null && !safeMode) glide.engine.teach(asked, offered.firstOrNull(), res.serial, { h -> glide.saveHabit(h) })   // R36: the Glide training lets the keyboard learn this hand from a word it asked for
                }
            }
            step.ready = true
            pump()
        }) }
    }

    override fun onCandidate(word: String) { if (word.isNotEmpty()) inOrder { handleCandidate(word); translateTyped() } }

    private fun handleCandidate(word: String) {
        if (word.isEmpty()) return
        if (word.startsWith(UNDO_MARK) && word != undoShown && controller.erasedOffer()?.let { UNDO_MARK + it.label } == word) { putBackErased(); return }          // R65-3 (asked of the text itself, not of what the strip showed last)
        if (word.startsWith(UNDO_MARK) && word != undoShown) { refreshSuggestions(); return }                  // a take-back box that is already out of date (the strip is waiting for its next answer): never typed into the text
        if (word == undoShown) {                                                                                  // R59-5: the automatic fix goes, what was typed comes back (and is learned as theirs)
            undoShown = null; userMoved = false
            session.settle()
            if (learner.undoFix()) { latest = null; literalShown = null; suggestSeq++; noFixFor = null }
            view?.setShift(controller.shift)
            refreshSuggestions()
            return
        }
        emailLabels[word]?.let { if (emailShown.isNotEmpty()) { pickEmail(it); return } }
        if (word in glideNextShown && controller.lastGlide != null && !session.looksLikeFix(glideRaw[word] ?: word)) { pickNextAfterGlide(word); return }
        if (editWord != null && controller.lastGlide == null && editRaw.containsKey(word)) { replaceTappedWord(word); return }
        userMoved = false
        if (EmojiMap.isEmoji(word)) { chooseEmoji(word); return }
        if (controller.lastGlide != null || session.hasCandidates()) session.pick(glideRaw[word] ?: word)        // (the strip still shows a glide's guesses even when an app rewrote the field)
        else if (suggestOn) {
            // R32d: the keyboard lost track of the glide (an app or a late report), the strip shows the next words, and the person taps one of that glide's own guesses: it replaces the glided word
            if (session.replaceLookalike(glideRaw[word] ?: word)) { latest = null; literalShown = null; suggestSeq++; noFixFor = null; view?.setShift(controller.shift); refreshSuggestions(); return }
            val typed = controller.wordBeforeCursor()
            val w = if (word == literalShown && typed != null) typed else word      // the typed word in quotes: keep it as it is (and learn it)
            session.settle()
            latest = null; literalShown = null; suggestSeq++
            learner.pick(w)
            noFixFor = null
        }
        view?.setShift(controller.shift)
        refreshSuggestions()
    }

    // ------------------------------------------------------------------ GlideSession.Ui -> the view

    /** What the strip shows for a glide's guesses -> the word the decoder gave (a name shows with its capital; tapping it picks the decoder's word). */
    private var glideRaw: Map<String, String> = emptyMap()
    /**
     * Owner R20b (2026-11-18): after a glide the strip is [other guess] [NEXT word] [other guess]: the sides replace the word the glide just put in (they are what the finger may have meant, by its pattern), the middle box
     * is the word that probably comes next (the person's own pairs and triples, then the shipped list's), and one tap on it puts it in. The decoder's best guess is already in the text, so it is not shown again. The middle box
     * is empty (nothing drawn, no touch) for the instant it takes the engine to answer, so nothing jumps; with no prediction at all the strip is the plain list of guesses, best first.
     */
    private var glideBest: String = ""
    private var glideAlts: List<String> = emptyList()
    private var glideMore: List<String> = emptyList()
    internal fun glideMoreForTest(): List<String> = glideMore
    private var glideNext: List<String> = emptyList()
    private var glideNextWaiting = false
    /** The next words the glide layout shows (the middle box, and a side box that has no other guess to hold): a tap on exactly one of them is "this word comes next", not a replacement of the glided word. */
    private var glideNextShown: Set<String> = emptySet()

    override fun showCandidates(words: List<String>) {
        val cased = if (properOn) words.map { w -> glide.engine.caseFormOf(w.lowercase(), controller.previousWord())?.takeIf { it.lowercase() == w.lowercase() } ?: w } else words
        val shown = if (controller.capitalizeI) cased.map { InputController.pronounI(it) } else cased                  // (R20c: the strip shows I'm, as the text will)
        // R32d: the decoder's 4th and 5th guesses are written the same way, so a tap on one maps back to the word itself
        val more = session.moreGuesses().let { m -> val c = if (properOn) m.map { w -> glide.engine.caseFormOf(w.lowercase(), controller.previousWord())?.takeIf { it.lowercase() == w.lowercase() } ?: w } else m; if (controller.capitalizeI) c.map { InputController.pronounI(it) } else c }
        val moreRaw = session.moreGuesses()
        glideRaw = if (properOn || controller.capitalizeI) (words.indices.filter { shown[it] != words[it] }.associate { shown[it] to words[it] } + moreRaw.indices.filter { more[it] != moreRaw[it] }.associate { more[it] to moreRaw[it] }) else emptyMap()
        glideNextShown = emptySet()
        if (view?.isGliding == true || controller.lastGlide == null || !suggestOn || !glideNextOn || shown.isEmpty()) { view?.showCandidates(withEmoji(shown, words.firstOrNull())); return }     // (the live guess while the finger is down, or no suggestions: the plain list)
        glideBest = shown[0]; glideAlts = shown.drop(1).take(2); glideMore = more.filter { m -> shown.none { it.equals(m, ignoreCase = true) } }; glideNext = emptyList(); glideNextWaiting = true
        renderGlideStrip()
        val (p2, p1) = controller.previousTwo()
        val my = ++suggestSeq
        glide.engine.suggest("", p1, p2, 4) { res -> post(Runnable { if (my == suggestSeq && controller.lastGlide != null) { glideNext = res.words; glideNextWaiting = false; renderGlideStrip() } }) }
    }

    /**
     * R32d (owner 2026-11-24: "when i press the word and in the recommendations to fix it, sometimes it keeps ave and just adds and behind it"): a box that REPLACES the glided word and a box that ADDS the next word must never
     * be mixed up. The middle box is the only one that adds, and it never holds a word the decoder itself guessed for this glide (any of its five): such a word is what the finger may have meant, so it goes to a side box
     * and a tap replaces. A word the language also expects next AND the shape fits is the best replacement there is, so it goes first. The side boxes never hold a filler "next word": an empty side box stays empty.
     */
    private fun renderGlideStrip() {
        val guesses = (listOf(glideBest) + glideAlts + glideMore).map { it.lowercase() }.toSet()
        // R33: a predicted next word that is spelled like the glided word and far likelier ("and" after the glide "ave") is what the finger probably meant: it stands among the replacements, never as "the next word"
        val fixes = glideNext.filter { it.lowercase() !in guesses && session.looksLikeFix(glideRaw[it] ?: it) }
        val agreeing = (fixes + glideMore.filter { m -> glideNext.any { it.equals(m, ignoreCase = true) } }).distinct()
        val sides = (agreeing + glideAlts + glideMore.filter { it !in agreeing }).distinct().take(2)
        val next = glideNext.filter { it.lowercase() !in guesses && it !in fixes }
        if (next.isEmpty() && !glideNextWaiting) { glideNextShown = emptySet(); view?.showCandidates(listOf(glideBest) + sides); return }          // no prediction: the plain guesses
        val mid = next.firstOrNull() ?: ""
        glideNextShown = if (mid.isEmpty()) emptySet() else setOf(mid)
        view?.showCandidates(listOf(sides.getOrElse(0) { "" }, mid, sides.getOrElse(1) { "" }), accent = 1)                                   // the middle box carries the accent outline: it is the one that adds a word
    }

    /** The middle box was tapped: the glided word stays (and is learned), the predicted word goes in after it, with its space, and counts double like any word taken from the strip. */
    private fun pickNextAfterGlide(word: String) {
        userMoved = false
        session.settle()
        latest = null; literalShown = null; suggestSeq++; glideNextShown = emptySet()
        glide.engine.stats.onStripAdded()
        learner.pick(word)
        noFixFor = null
        view?.setShift(controller.shift)
        refreshSuggestions()
    }
    override fun clearCandidates() { if (!suggestOn) view?.clearCandidates() }   // (with suggestions on, the next answer replaces the strip: no flicker)
    override fun showNoWord() { controller.stats.noWordGlides++; view?.showNoWord() }
    override fun showNotReady() { view?.showNotice(context.getString(R.string.strip_not_ready)) }

    private companion object {
        const val DOUBLE_TAP_MS = 350L
        const val NEVER = Long.MIN_VALUE / 2
        const val MAX_FIELD = 6000
        /** A second space this soon after the first makes a full stop. */
        const val DOUBLE_SPACE_MS = 600L
        /** R51: a glide whose answer has not come back after this long is given up, and what waits behind it goes on. */
        const val LANE_STALL_MS = 1500L
        /** The keys after which an automatic fix may happen: the space and the punctuation that ends a sentence or a clause. */
        val FIX_AT = setOf(" ", ".", ",", "!", "?", ";", ":")
        /** R59-5: the mark in front of the typed word in the strip box that undoes an automatic fix (an arrow drawn as text, not as an emoji). */
        const val UNDO_MARK = "\u21A9\uFE0E "
    }
}

private val WHITESPACE_RUN = Regex("\\s+")
