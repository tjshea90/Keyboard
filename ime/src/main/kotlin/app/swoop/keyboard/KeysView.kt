package app.swoop.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.SystemClock
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.text.TextPaint
import android.text.TextUtils
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import app.kestrel.core.input.BackspaceRepeat
import app.kestrel.core.input.ImeLayout
import app.kestrel.core.input.Key
import app.kestrel.core.input.KeyBox
import app.kestrel.core.input.KeySpec
import app.kestrel.core.input.MiniKeyboardGeometry
import app.kestrel.core.input.Page
import app.kestrel.core.input.editor.FieldKind
import app.kestrel.core.input.editor.Pad
import app.kestrel.core.input.editor.ShiftState
import app.kestrel.core.input.glide.GlideKeys

/**
 * The keys, drawn and hit-tested by ONE view (no view per key; plan 6.7), ported from the browser's KeysView and widened to a full-width system keyboard.
 *  - the SAME [MiniKeyboardGeometry] function lays out the rows for drawing, touching and (KB-103) the glide decoder, so they cannot disagree;
 *  - a touch between two keys types the nearest key of that row; a thumb that drifts a little off a letter still types the letter it went down on;
 *  - the key under the finger is shown large above it; Backspace repeats; holding a top-row letter types its digit; sliding over the space key moves the cursor;
 *  - a second finger that goes down while the first still holds a letter types the first letter at once (fast two-thumb typing).
 * The view only REPORTS ([Listener]); what a key does to the text is decided by InputController (:core). Pages (letters / symbols) are the view's own business.
 */
class KeysView(context: Context) : View(context) {
    interface Listener {
        /** A key was tapped (Shift included; the symbols / letters paging is the view's own business and is not reported). */
        fun onKey(key: Key)
        /** The finger slid over the space key: the text cursor moves this many characters (negative = left). */
        fun onCursor(steps: Int)
        /** A glide is in progress: [count] touch points so far (the arrays are the view's own: copy what you need before returning). Called at most every [PREVIEW_MS] ms. */
        fun onGlideMove(xs: FloatArray, ys: FloatArray, count: Int) {}
        /** R28b, Diagnostics only (numbers, never what was typed): [kind] one of the NOTE_ constants; for [NOTE_STROKE] a = touch points, b = milliseconds of the stroke, c = milliseconds until the finger first moved. */
        fun onTouchNote(kind: Int, a: Int = 0, b: Int = 0, c: Int = 0) {}
        /** A glide ended: the whole path (copied). The strip stays empty until the owner calls [showCandidates]. */
        fun onGlideEnd(xs: FloatArray, ys: FloatArray, count: Int) {}
        /** The same glide with the time of each touch point in milliseconds since the first (R30: the shape network). Overridden by the presenter; the default is the untimed call. */
        fun onGlideEnd(xs: FloatArray, ys: FloatArray, ts: FloatArray, count: Int) { onGlideEnd(xs, ys, count) }
        /** A guess in the strip was tapped. */
        fun onCandidate(word: String) {}
        /** Backspace has been held long enough that every repeat takes a whole word (owner R23a). */
        fun onDeleteWord() {}
        /** R66: Shift was held down (420 ms): capitals until it is switched off, or off when they were on. */
        fun onShiftLock() {}
        /** The space bar was pressed and held: Android's list of keyboards opens (R67: nothing switches until the person picks one there). */
        fun onPickKeyboard() {}
        /** The first box of the strip holds what the person copied, and it was tapped: paste it (owner R20a). */
        fun onClipChip() {}
        /** The first box holds the copy and it was PRESSED AND HELD: it goes away (it is not offered again). */
        fun onClipChipLong() {}
        /** A guess in the strip was PRESSED AND HELD (owner: long press a recommended word to delete it for good). */
        fun onCandidateLong(word: String) {}
        /** The person answered "remove this word for good?" ([yes]) for a word they had held in the strip. */
        fun onRemoveWord(word: String, yes: Boolean) {}
        /** An icon of the toolbar at the left of the strip was tapped ([TOOL_SETTINGS], [TOOL_CLIPBOARD], [TOOL_TRANSLATE]). */
        fun onToolbar(tool: Int) {}
    }

    var listener: Listener? = null
    /** Called once, after the keys were drawn for the first time (the crash-loop guard counts that start as healthy). */
    var onFirstDraw: (() -> Unit)? = null
    private var drewOnce = false
    // R55: the first draw's message is posted (not called inside onDraw); if the view leaves the window before it runs, the detach purge below must deliver it, not drop it (a dropped one left this start
    // looking like a crash to the crash guard: three such starts in a minute put the keyboard in safe mode)
    private var firstDrawPending = false
    private val firstDraw = Runnable { firstDrawPending = false; onFirstDraw?.invoke() }

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density
    /** The gap inside the strip of guesses. */
    private val gap = dp(3f)
    private val pad = dp(5f)
    /**
     * The gaps between the keys (the photo, owner M1): across a row a gap is about 14 % of the key pitch (3 to 8 dp), and the rows are a little further apart than the keys are across ([GAP_Y_MUL]).
     * They scale with the keyboard's width, so the squeezed docked keyboard and the floating one keep their proportions.
     */
    private fun gapX(w: Float = width.toFloat()): Float = (((w - 2 * pad) / 10f) * GAP_FRAC).coerceIn(dp(3f), dp(8f))
    private fun gapY(w: Float = width.toFloat()): Float = gapX(w) * GAP_Y_MUL
    private val handler = Handler(Looper.getMainLooper())

    /**
     * The layer above the keys (a transparent sibling view): everything that changes while a finger is down - the lit key, the key bubble, the glide trail, the strip of guesses -
     * is drawn there, so a press, a trail segment or the bubble going away redraws a tiny layer instead of every key of the keyboard (the tablet's GPU is weak). Null when the keys
     * view stands alone (tests): it then draws the dynamic things itself.
     */
    var overlay: View? = null
    private fun dyn() { val o = overlay; if (o != null) o.invalidate() else invalidate() }

    // ---- options (the settings screen writes them, the presenter hands them over)
    /** Off by default, like the photo: the digits are small hints on the top row and a held top-row key types its digit. Settings > Layout > Number row puts a row of digits above the letters. */
    var numberRow = false; set(v) { if (field != v) { field = v; rebuildRows(); requestLayout() } }
    /** The keyboard-switch key at the left of the space bar (off by default; safe mode turns it on). */
    var showGlobe = false; set(v) { if (field != v) { field = v; rebuildRows(); requestLayout() } }
    var keyPreview = true
    var hapticsOn = true
    var trailOn = true
    var soundOn = false
    /** Press the space bar and slide: the text cursor follows the finger. */
    var spaceSlideOn = true
    /** R58: right after a glided word, a tap on the lower half of a letter just above the erase key is taken as erase ([armEraseReach]). Settings: Typing. */
    var eraseReachOn = true
    /** Owner: "turn off the letters completely, leaving a blank panel that I can type with but it still works as though the letters are there". The keys keep their places and their taps; the letters are not drawn (and no key bubble shows them). */
    var hideLetters = false; set(v) { if (field != v) { field = v; invalidate(); dyn() } }
    /** The translate icon is lit while translating is on (the presenter sets it). */
    var translateOn = false; set(v) { if (field != v) { field = v; dyn() } }
    /** The "ES" icon only when the person has the translate feature on in Settings. */
    var translateAvailable = true; set(v) { if (field != v) { field = v; dyn() } }
    /** An emoji or a word is shown in a suggestion chip; set while a long-press confirmation (remove this word for good?) is on screen. */
    var confirmWord: String? = null; set(v) { if (field != v) { field = v; dyn() } }
    /** 0 = follows the system's light / dark setting, 1 = dark, 2 = light. */
    var themeMode = 0; set(v) { if (field != v) { field = v; applyPalette(); invalidate(); dyn() } }
    /** 1.0 = normal key height; the settings offer small / normal / large. */
    var keyHeightScale = 1f; set(v) { if (field != v) { field = v; rectsW = -1; requestLayout(); invalidate() } }
    /** The floating keyboard's own height multiplier (corner drags), on top of [keyHeightScale]. */
    var floatMul = 1f; set(v) { if (field != v) { field = v; rectsW = -1; requestLayout(); invalidate() } }
    /** The palette, for the panels that replace the keys (the clipboard). */
    val colKey: Int get() = cKey
    val colSpecial: Int get() = cSpecial
    val colLit: Int get() = cLit
    val colText: Int get() = cText
    val colMuted: Int get() = cMuted
    val colAccent: Int get() = cAccent
    val colAccentText: Int get() = cAccentText
    /** The colour behind the keys (the floating frame is painted in it too). */
    val backgroundColor: Int get() = cBg
    var accent = 0xFF00DDE6.toInt(); set(v) { if (field != v) { field = v; applyPalette(); invalidate(); dyn() } }

    // ---- what is shown
    private var page = Page.LETTERS
    private var shift = ShiftState.OFF
    private var kind = FieldKind.TEXT
    /** The number pad the field wants instead of the letters (R23d), or [Pad.NONE]. */
    private var numberPad = Pad.NONE
    private var actionLabel = "⏎"
    private var rows: List<List<KeySpec>> = ImeLayout.rows(page, false, kind, actionLabel, false)
    private var rects: List<List<KeyBox>> = emptyList()
    private var rectsW = -1; private var rectsH = -1

    // ---- palette (light / dark follows the system; KB-305 adds themes)
    private var dark = false
    private var cBg = 0; private var cKey = 0; private var cSpecial = 0; private var cLit = 0; private var cText = 0; private var cMuted = 0; private var cAccent = 0; private var cAccentText = 0; private var cBubble = 0
    private var cPale = 0; private var cPaleText = 0
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND }
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Typeface.DEFAULT }
    private val box = RectF()

    // ---- touch state (one pointer is tracked; see ACTION_POINTER_DOWN)
    private var activeId = -1
    private var down: KeySpec? = null           // the key the finger went down on (or slid to, for keys that are not letters)
    private var pressedLetter: KeySpec? = null  // a letter: what a tap that drifts a little still types
    /** R58: until when the next touch may be an erase that landed on L or K ([armEraseReach]); 0 = not armed. */
    private var eraseReachUntil = 0L
    /** R58: this touch went down in the erase reach: if it lifts as a TAP (it never glided), it types Backspace instead of its letter. */
    private var reachTap = false
    private var litKey: KeySpec? = null
    private var holdAlt: String? = null         // the finger stayed on a top-row letter: its digit
    private var bubbleKey: KeySpec? = null; private var bubbleText = ""
    private var spaceIsDown = false; private var spaceHeld = false
    private var spaceDown = false; private var sliding = false; private var slideStartX = 0f; private var slideAnchorX = 0f
    private var downX = 0f; private var downY = 0f
    private var downAt = 0L; private var firstMoveAt = 0L
    /** R45-3 (Diagnostics only): when and where the last finger lifted, and whether it was drawing a glide: a new touch right on top of it is a bounce of the screen's touch sensing, not a new key press. */
    private var lastUpAt = 0L; private var lastUpX = 0f; private var lastUpY = 0f; private var lastUpGlide = false
    // R28b: a second thumb that lands while the first one is still gliding (two-thumb typing: the next word's thumb is down before the last word's thumb is up). Its touch is recorded from the first moment and
    // takes over when the first thumb lifts, instead of being thrown away.
    private var waitId = -1
    private var wtx = FloatArray(64); private var wty = FloatArray(64); private var wtt = LongArray(64); private var wtn = 0
    /** R34d: when the waiting finger landed, and a letter it tapped and lifted while the first finger had not decided yet (typed right after the first finger's own letter, dropped when that finger glides). */
    private var waitAt = 0L
    private var pendingTap: KeySpec? = null
    /** R38: the finger now tracked landed while another one was gliding and had not moved yet when that one lifted: if it only lifts again it is no key press (a palm, a resting thumb), but if it moves it is the next word's glide. */
    private var noTap = false
    /** R38: the erase key pressed by the OTHER thumb while the first one is gliding (it used to be thrown away with every other second touch): its pointer id, when it went down, and its own repeat. */
    private var sideId = -1
    private var sideStartAt = 0L
    private val sideRepeat = object : Runnable {
        override fun run() {
            if (sideId < 0) return
            val held = SystemClock.uptimeMillis() - sideStartAt
            if (BackspaceRepeat.wordMode(held)) listener?.onDeleteWord() else listener?.onKey(Key.Backspace)
            handler.postDelayed(this, BackspaceRepeat.delayAfter(held))
        }
    }

    // ---- glide (KB-103)
    private var glideEnabled = false
    private var suggestionsEnabled = false
    private var armed = false                   // the finger went down on a letter: it may turn into a glide
    /**
     * R45-3 (owner 2026-12-06: "it still frequently types one letter when I'm trying to glide type ... I am always glide typing"): the finger went down on a key that is NOT a letter (a digit of the number row, the comma, the full stop,
     * the space bar) while glide is on. Such a touch used to follow the finger from key to key and type the key under it at the lift: for a word's glide that was its LAST letter. Now its points are recorded from the first moment, and when the
     * finger reaches the letters (and has travelled at least [LEAD_GLIDE_DP]) the touch becomes a glide that starts at the first point on the letters. A press that never reaches the letters, a cursor slide on the space bar, a held key
     * and the erase/shift/enter keys behave as before.
     */
    private var lead = false
    private var gliding = false
    private var glideDown: KeySpec? = null
    private var gx = FloatArray(256); private var gy = FloatArray(256); private var gt = LongArray(256); private var gn = 0       // (gt: when each point was touched, uptime ms: the shape network reads the timing of a glide)
    private var fadeStart = 0L
    private var lastPreviewAt = 0L; private var lastPreviewN = 0
    private var cands: List<String> = emptyList()
    private var noWordUntil = 0L
    private var stripDown = -1
    private var toolDown = -1
    private var stripLong = false
    private val trail = Path()
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    private val fadeStep = object : Runnable {
        override fun run() { if (SystemClock.uptimeMillis() - fadeStart < TRAIL_FADE_MS) { dyn(); postOnAnimation(this) } else { gn = 0; fadeStart = 0L; dyn() } }
    }
    private val noWordOff = Runnable { noWordUntil = 0L; dyn() }
    /** A guess in the strip was held: ask to remove it for good (the person confirms with a tap). */
    private val stripHold = Runnable {
        val i = stripDown
        if (i >= 0 && confirmWord == null && i in cands.indices) { stripLong = true; haptic(); if (clipChip && i == 0) listener?.onClipChipLong() else listener?.onCandidateLong(cands[i]) }
    }

    private val unlight = Runnable { litKey = null; dyn() }
    /** When Backspace went down: how long it has been held decides how fast it repeats and when it starts deleting whole words ([BackspaceRepeat], owner R23a). */
    private var repeatStartAt = 0L
    private val repeat = object : Runnable {
        override fun run() {
            val held = SystemClock.uptimeMillis() - repeatStartAt
            val k = down?.key
            if (k != null) { if (k === Key.Backspace && BackspaceRepeat.wordMode(held)) listener?.onDeleteWord() else listener?.onKey(k) }
            handler.postDelayed(this, BackspaceRepeat.delayAfter(held))
        }
    }
    private val hold = Runnable { holdFired() }
    /** R66 (owner 2026-12-29: "long press the uppercase button to uppercase all letters until it is toggled off"): this press of Shift was a long one and has done its work: its lift is no tap. */
    private var shiftHeld = false
    /** The space bar was held (and not slid): the keyboard picker opens (the globe key is gone by default). R67: it used to send the globe key's event, which switches to the next keyboard at once and for good, so a resting thumb ended in another app's keyboard. */
    private val spaceHold = Runnable { if (spaceIsDown && !sliding) { if (lead) { lead = false; gn = 0 }; spaceHeld = true; haptic(); dyn(); listener?.onPickKeyboard() } }

    init {
        contentDescription = context.getString(R.string.app_name)
        applyPalette()
    }

    /** Every option from the settings in one call (the keyboard opening, the settings preview). */
    fun applyOptions(s: Settings) {
        numberRow = s.numberRow; keyPreview = s.keyPreview; hapticsOn = s.haptics; soundOn = s.sound; trailOn = s.trail
        keyHeightScale = s.keyHeightScale; accent = s.accentColor; themeMode = s.theme; spaceSlideOn = s.spaceSlide; showGlobe = s.showGlobe
        hideLetters = s.hideLetters; translateAvailable = s.translateEnabled; eraseReachOn = s.eraseReach
    }

    // ------------------------------------------------------------------ what the service tells the view

    /** The controller owns the shift state; the view only shows it (capitals on the keys, a lit Shift key). */
    fun setShift(state: ShiftState) { if (shift != state) { shift = state; rebuildRows() } }

    /** The field being edited: which bottom row / keypad, and what the action key says. */
    fun setField(newKind: FieldKind, newActionLabel: String, newPad: Pad = Pad.of(newKind)) {
        if (kind == newKind && actionLabel == newActionLabel && numberPad == newPad) return
        kind = newKind; actionLabel = newActionLabel; numberPad = newPad; page = Page.LETTERS; rebuildRows()
    }

    /** Glide typing on or off (off in password fields: the guesses would show what is being typed). Switching it changes the height: the strip of guesses sits above the keys. */
    fun setGlideEnabled(on: Boolean) { if (glideEnabled != on) { glideEnabled = on; if (!on) { cands = emptyList(); gn = 0 }; rectsW = -1; requestLayout(); invalidate() } }

    /** Word suggestions while tapping on or off: the strip above the keys is there for them even when glide typing is off. */
    fun setSuggestionsEnabled(on: Boolean) { if (suggestionsEnabled != on) { suggestionsEnabled = on; if (!on && !glideEnabled) { cands = emptyList(); gn = 0 }; rectsW = -1; requestLayout(); invalidate() } }

    /**
     * The guesses in the strip, left to right. [accent] is the box that gets the accent outline (the one a Space would take): the first by default, the middle one after a glide, where that box is the NEXT word and the others
     * replace the glided one (owner R20b). An empty string is a box that is not filled yet: nothing is drawn there and it takes no touch.
     */
    fun showCandidates(words: List<String>, accent: Int = 0, clip: Boolean = false) { cands = words; accentChip = accent; clipChip = clip && words.isNotEmpty(); noWordUntil = 0L; dyn() }
    private var accentChip = 0
    /** The first box holds what the person copied (owner R20a): it shows a small clipboard and a tap pastes the whole copy ([Listener.onClipChip]), not the shortened text shown. */
    private var clipChip = false
    fun clearCandidates() { if (cands.isNotEmpty() || noWordUntil != 0L) { cands = emptyList(); accentChip = 0; clipChip = false; noWordUntil = 0L; dyn() } }
    private var notice: String? = null
    /** A short message in the strip (translating, an error) for a few seconds. */
    fun showNotice(msg: String) { notice = msg; cands = emptyList(); noWordUntil = SystemClock.uptimeMillis() + NOTICE_MS; handler.removeCallbacks(noWordOff); handler.postDelayed(noWordOff, NOTICE_MS); dyn() }
    fun showNoWord() { notice = null; cands = emptyList(); noWordUntil = SystemClock.uptimeMillis() + NO_WORD_MS; handler.removeCallbacks(noWordOff); handler.postDelayed(noWordOff, NO_WORD_MS); dyn() }
    val isGliding: Boolean get() = gliding
    /** R57 (audit Q2): counts the glides begun on this view, so a live guess can tell which glide it was asked for (a cancelled glide never ends, but the next one still has a new number). */
    var glideNumber = 0; private set
    /** The strip above the keys always exists now: the toolbar (settings, clipboard, translate) lives at its left, the guesses fill the rest. */
    private fun stripPx() = dp(STRIP_H_DP)

    /** Everything in flight stops (the keyboard closed or the field changed). */
    fun reset() {
        handler.removeCallbacks(repeat); handler.removeCallbacks(unlight); handler.removeCallbacks(hold); handler.removeCallbacks(spaceHold); handler.removeCallbacks(stripHold); toolDown = -1; stripLong = false; confirmWord = null; popup = null; spaceIsDown = false; spaceHeld = false; handler.removeCallbacks(noWordOff); removeCallbacks(fadeStep)
        armed = false; gliding = false; gn = 0; fadeStart = 0L; cands = emptyList(); clipChip = false; noWordUntil = 0L; stripDown = -1
        activeId = -1; waitId = -1; wtn = 0; down = null; pressedLetter = null; litKey = null; holdAlt = null; bubbleKey = null; spaceDown = false; sliding = false; lead = false; shiftHeld = false
        stopSideErase(); noTap = false; pendingTap = null; eraseReachUntil = 0L; reachTap = false                    // (R53: the other thumb's erase key kept repeating into the next field, and a resting-finger flag outlived the field)
        invalidate()
    }

    /**
     * R53: the view left the window (the keyboard closed): nothing it started may keep running on the main thread (the second thumb's erase repeat stopped only on a touch event).
     * R54: all of it: every timer this view posted (key flash, long press, space hold, strip hold, notices, the fade) and every key still marked as held, as a field change does.
     */
    override fun onDetachedFromWindow() {
        reset()
        handler.removeCallbacksAndMessages(null)
        if (firstDrawPending) { firstDrawPending = false; try { onFirstDraw?.invoke() } catch (_: Exception) { } }   // R55: the keys WERE drawn: tell the crash guard now rather than never
        super.onDetachedFromWindow()
    }

    private fun rebuildRows() {
        rows = ImeLayout.rows(page, shift != ShiftState.OFF, kind, actionLabel, numberRow, showGlobe, numberPad)
        rectsW = -1
        invalidate()
        if (Diag.enabled) post { keymapLine()?.let { Diag.d(it) } }          // (debug builds: the tools see the new page's keys)
    }

    private fun applyPalette() {
        dark = when (themeMode) { 1 -> true; 2 -> false; else -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES }
        // Owner M1: the dark colours are measured from the photo (Gboard, dark teal): background 0d1d1d, letter keys 253535, Shift / Backspace / comma / full stop 35494a, ?123 a4cedc,
        // text f1ffff, digit hints 9babab, Enter and the lit translate icon in the accent colour (cyan 00dde6 by default).
        cBg = if (dark) 0xFF0D1D1D.toInt() else 0xFFE4EDED.toInt()
        cKey = if (dark) 0xFF253535.toInt() else 0xFFFFFFFF.toInt()
        cSpecial = if (dark) 0xFF35494A.toInt() else 0xFFC4D4D5.toInt()
        cLit = if (dark) 0xFF4D6A6B.toInt() else 0xFF9FB8BA.toInt()
        cText = if (dark) 0xFFF1FFFF.toInt() else 0xFF0D1D1D.toInt()
        cMuted = if (dark) 0xFF9BABAB.toInt() else 0xFF566B6C.toInt()
        cAccent = accent
        cAccentText = if (luma(accent) > 0.5f) 0xFF062020.toInt() else 0xFFFFFFFF.toInt()      // dark ink on the bright accents, white ink on the dark ones
        cPale = if (dark) 0xFFA4CEDC.toInt() else 0xFF9CC7D6.toInt()
        cPaleText = 0xFF0D1D1D.toInt()
        cBubble = if (dark) 0xFF0C161D.toInt() else 0xFFFFFFFF.toInt()
        onPaletteChanged?.invoke()
    }

    /** Called after the colours were chosen again (a new setting, or the phone changed between day and night): the keyboard's frame paints its own background in the same colour. */
    var onPaletteChanged: (() -> Unit)? = null

    private fun luma(c: Int): Float = (0.299f * ((c shr 16) and 0xFF) + 0.587f * ((c shr 8) and 0xFF) + 0.114f * (c and 0xFF)) / 255f
    private fun mix(v: Int, f: Float): Int = (v + (255 - v) * f).toInt().coerceIn(0, 255)
    private fun lighten(c: Int, f: Float): Int {
        val alpha = c and 0xFF000000.toInt()
        return alpha or (mix((c shr 16) and 0xFF, f) shl 16) or (mix((c shr 8) and 0xFF, f) shl 8) or mix(c and 0xFF, f)
    }

    override fun onConfigurationChanged(newConfig: Configuration) { super.onConfigurationChanged(newConfig); applyPalette(); invalidate() }

    // ------------------------------------------------------------------ layout

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, heightFor(w, floatMul))
    }

    /** The height this keyboard has when [w] pixels wide and its rows are [mul] times as tall as the settings say (the floating keyboard asks this to turn a corner drag into a height). */
    fun heightFor(w: Int, mul: Float): Int = (fixedHeight(w) + rowHeight(w) * mul * ImeLayout.rowWeights(rows).sum()).toInt()

    /** What does not scale with the row multiplier: the strip, the gaps between the rows and the padding. */
    private fun fixedHeight(w: Int): Float = stripPx() + (rows.size - 1) * gapY(w.toFloat()) + 2 * pad

    /** The height of one row of weight 1 at [w] pixels wide with the settings' key height, before the floating multiplier. The photo's rows were 1.35 key pitches tall (up to 56 dp); the owner asked for a keyboard about 15 % shorter (2026-12-29), so a row is now at most 45.5 dp, on the phone and on the tablet. */
    private fun rowHeight(w: Int): Float = (((w - 2 * pad) / 10f) * ROW_H_PITCHES).coerceIn(dp(ROW_H_MIN_DP), dp(ROW_H_MAX_DP)) * keyHeightScale

    /**
     * The row multiplier that makes this view [keysH] pixels tall at [w] pixels wide: the exact inverse of [heightFor] (the strip, gaps and padding do not scale, so "target over the height at 1" is only an
     * approximation, and a corner drag that used it drifted a few pixels from the finger).
     */
    fun mulFor(w: Int, keysH: Int): Float {
        val per = rowHeight(w) * ImeLayout.rowWeights(rows).sum()
        return if (per <= 0f) 1f else ((keysH - fixedHeight(w)) / per).coerceAtLeast(0f)
    }

    private fun layoutKeys() {
        if (rectsW == width && rectsH == height && rects.isNotEmpty()) return
        rectsW = width; rectsH = height
        rects = MiniKeyboardGeometry.slots(rows, width - 2 * pad, height - 2 * pad - stripPx(), gapX(), gapY(), 0f, ImeLayout.rowWeights(rows)).mapIndexed { i, r -> r.mapIndexed { j, it ->
            val kb = KeyBox(it.left + pad, it.top + pad + stripPx(), it.right + pad, it.bottom + pad + stripPx())
            if (rows[i][j].key === Key.Backspace) widenErase(kb) else kb
        } }
    }

    /**
     * R38 (owner 2026-11-27: "I have a hard time pressing the erase key because I'm moving fast. Try to make it bigger and easier to press ... without ruining anything else"): the erase key is drawn and hit bigger. No letter may move
     * to make room (the glide shapes and the learned thumb habit are measured on the letters' places), so it grows into the gaps around it: half a gap to the left, a bit into the margin at the right, half of the gap above and
     * below. The neighbours keep their own boxes; what stays between them and it is still shared by nearest edge ([keyAt]).
     */
    private fun widenErase(b: KeyBox): KeyBox {
        val gx = gapX(); val gy = gapY()
        return KeyBox(b.left - gx * ERASE_GROW_X, b.top - gy * ERASE_GROW_Y, Math.min(b.right + pad * ERASE_GROW_RIGHT, width.toFloat()), Math.min(b.bottom + gy * ERASE_GROW_Y, height.toFloat()))
    }

    /** The 26 letter keys' centres as laid out now (the same function that draws them), for the glide decoder (KB-103). Null before the first layout. */
    fun glideKeys(): GlideKeys? {
        if (width <= 0 || height <= 0) return null
        val letters = ImeLayout.rows(Page.LETTERS, false, FieldKind.TEXT, "⏎", numberRow)
        val b = MiniKeyboardGeometry.slots(letters, width - 2 * pad, height - 2 * pad - stripPx(), gapX(), gapY(), 0f, ImeLayout.rowWeights(letters)).map { r -> r.map { KeyBox(it.left + pad, it.top + pad + stripPx(), it.right + pad, it.bottom + pad + stripPx()) } }
        return try { GlideKeys.from(letters, b).also { it.pitchDp = it.pitch / resources.displayMetrics.density } } catch (e: IllegalArgumentException) { null }
    }

    // ------------------------------------------------------------------ drawing

    override fun onDraw(c: Canvas) {
        layoutKeys()
        c.drawColor(cBg)
        if (!drewOnce) { drewOnce = true; firstDrawPending = true; handler.post(firstDraw) }
        if (!blankSlate()) for ((i, row) in rows.withIndex()) for ((j, k) in row.withIndex()) { if (k.key != null) drawKey(c, k, rects[i][j], false, i == 0) }
        if (overlay == null) drawOverlay(c)
    }

    /**
     * Owner R18e: "for the setting to hide letters on the keyboard, don't even show the blank keys. just make it one solid blank slate". With the setting on, a page that has letter keys draws NO key at all (no shape,
     * no icon, no lit key): the key area is one solid colour. The keys are still where they were and still type and glide. The symbols and number pages have no letters to hide and show their keys as usual.
     */
    private fun blankSlate(): Boolean = hideLetters && rows.any { row -> row.any { isLetter(it) } }

    /** The dynamic layer: the lit key, the strip of guesses, the key bubble and the glide trail. Called by the overlay view (or by [onDraw] when there is none). */
    fun drawOverlay(c: Canvas) {
        layoutKeys()
        val lit = litKey
        if (lit != null && !blankSlate()) { val kb = boxOf(lit); if (kb != null) drawKey(c, lit, kb, true, rows[0].contains(lit)) }
        drawStrip(c)
        if (!gliding && keyPreview && !hideLetters && popup == null) drawBubble(c)
        if (trailOn) drawTrail(c)
        drawPopup(c)
    }

    /** The corner radius of a letter key: about a fifth of its width, like the photo. */
    private fun keyRadius(): Float = Math.max(dp(5f), (pitch() - gapX()) * KEY_R_FRAC)

    /** The two round keys of the photo: ?123 / abc at the left of the bottom row and the action key (Enter) at the right of it. */
    private fun isPill(k: KeySpec): Boolean {
        val key = k.key ?: return false
        return key === Key.Go || ((key === Key.ToSymbols || key === Key.ToLetters) && rows.lastOrNull()?.firstOrNull() === k)
    }

    /** The small keys of the bottom row (comma, full stop, slash, at sign, .com) are the lighter slate in the photo; letters, digits, symbols and the space bar are the darker one. */
    private fun isPunctuation(k: KeySpec): Boolean { val t = (k.key as? Key.Ch)?.text ?: return false; return t != " " && rows.lastOrNull()?.contains(k) == true }

    private fun drawKey(c: Canvas, k: KeySpec, kb: KeyBox, lit: Boolean, topRow: Boolean) {
        val key = k.key ?: return
        box.set(kb.left, kb.top, kb.right, kb.bottom)
        val h = box.height()
        val pill = isPill(k)
        val r = if (pill) h / 2f else keyRadius()
        val locked = key === Key.Shift && shift == ShiftState.LOCK
        val pale = pill && key !== Key.Go
        val bg = when {
            key === Key.Go || locked -> cAccent
            pale -> cPale
            key === Key.Backspace || key === Key.Shift || key === Key.ToSymbols || key === Key.ToLetters || key === Key.NextKeyboard || isPunctuation(k) -> cSpecial
            else -> cKey
        }
        fill.color = if (!lit) bg else if (bg == cAccent || bg == cPale) lighten(bg, 0.3f) else cLit
        c.drawRoundRect(box, r, r, fill)
        val ink = if (bg == cAccent) cAccentText else if (bg == cPale) cPaleText else cText
        text.color = ink
        if (key === Key.NextKeyboard) { drawGlobe(c, box, ink); return }
        if (key === Key.Shift) { drawShift(c, box, ink, shift != ShiftState.OFF, locked); return }
        if (key === Key.Backspace) { drawBackspace(c, box, ink); return }
        if (key === Key.Go && k.label == "⏎") { drawEnter(c, box, ink); return }
        val t = (key as? Key.Ch)?.text
        if (t == " " && numberPad == Pad.NONE) return          // the space bar is blank, like the photo
        val label = if (key === Key.ToLetters) "ABC" else k.label
        text.textSize = if (label.length > 1) h * 0.30f else if (topRow && ImeLayout.hasNumberRow(rows)) h * 0.52f else minOf(h * 0.50f, box.width() * 1.05f)     // (a wide letter such as W still fits a narrow key)
        val fm = fmA; text.getFontMetrics(fm)                                                     // R57 (audit R3-12): into a kept object, not a new one per key per frame
        val low = (t == "." || t == ",") && rows.lastOrNull()?.contains(k) == true      // the photo sets the comma and the full stop low in their keys
        c.drawText(label, box.centerX(), if (low) box.top + h * 0.80f else box.centerY() - (fm.ascent + fm.descent) / 2f, text)
        if (!numberRow && topRow && page == Page.LETTERS && numberPad == Pad.NONE && label.length == 1) {   // without the number row: the digit a held top-row letter types, small in its corner
            val d = TOP_ROW.indexOf(label[0].lowercaseChar())
            if (d >= 0) {
                text.color = cMuted; text.textSize = h * 0.25f
                val hf = fmB; text.getFontMetrics(hf)
                c.drawText(DIGITS.substring(d, d + 1), box.right - dp(7f), box.top + dp(3f) - hf.ascent, text)
            }
        }
    }

    private val ico = Path()
    /** Shift: an arrow pointing up, drawn (no font symbol: the tablet's fonts may lack one): an outline while off, solid while on, with a bar under it when locked. */
    private fun drawShift(c: Canvas, b: RectF, ink: Int, solid: Boolean, locked: Boolean) {
        val a = Math.min(b.height() * 0.21f, b.width() * 0.24f)
        val cx = b.centerX(); val cy = b.centerY() - (if (locked) a * 0.12f else 0f)
        ico.reset()
        ico.moveTo(cx, cy - a); ico.lineTo(cx + a, cy + a * 0.05f); ico.lineTo(cx + a * 0.45f, cy + a * 0.05f); ico.lineTo(cx + a * 0.45f, cy + a * 0.85f)
        ico.lineTo(cx - a * 0.45f, cy + a * 0.85f); ico.lineTo(cx - a * 0.45f, cy + a * 0.05f); ico.lineTo(cx - a, cy + a * 0.05f); ico.close()
        if (solid) { fill.color = ink; c.drawPath(ico, fill) } else { line.color = ink; line.strokeWidth = dp(2f); c.drawPath(ico, line) }
        if (locked) { fill.color = ink; box2.set(cx - a * 0.45f, cy + a * 1.05f, cx + a * 0.45f, cy + a * 1.25f); c.drawRect(box2, fill) }
    }

    /** Backspace: a tag pointing left with a cross in it (an outline, like the photo). */
    private fun drawBackspace(c: Canvas, b: RectF, ink: Int) {
        val w = Math.min(b.width() * 0.46f, b.height() * 0.66f); val hh = w * 0.72f
        val l = b.centerX() - w / 2f; val rt = b.centerX() + w / 2f; val tp = b.centerY() - hh / 2f; val bt = b.centerY() + hh / 2f
        ico.reset(); ico.moveTo(l + w * 0.30f, tp); ico.lineTo(rt, tp); ico.lineTo(rt, bt); ico.lineTo(l + w * 0.30f, bt); ico.lineTo(l, b.centerY()); ico.close()
        line.color = ink; line.strokeWidth = dp(2f); c.drawPath(ico, line)
        val x0 = l + w * 0.6f; val d = hh * 0.17f
        c.drawLine(x0 - d, b.centerY() - d, x0 + d, b.centerY() + d, line); c.drawLine(x0 - d, b.centerY() + d, x0 + d, b.centerY() - d, line)
    }

    /** Enter: the return arrow (down, then left with a head), as in the photo. */
    private fun drawEnter(c: Canvas, b: RectF, ink: Int) {
        val a = Math.min(b.height() * 0.19f, b.width() * 0.19f)
        val cx = b.centerX(); val cy = b.centerY()
        line.color = ink; line.strokeWidth = dp(2.4f)
        ico.reset(); ico.moveTo(cx + a, cy - a * 0.9f); ico.lineTo(cx + a, cy + a * 0.35f); ico.lineTo(cx - a, cy + a * 0.35f); c.drawPath(ico, line)
        ico.reset(); ico.moveTo(cx - a * 0.3f, cy - a * 0.35f); ico.lineTo(cx - a, cy + a * 0.35f); ico.lineTo(cx - a * 0.3f, cy + a * 1.05f); c.drawPath(ico, line)
    }

    /** The globe on the next-keyboard key: a circle, an equator and two meridians (no font symbol: the tablet's fonts may lack one). */
    private fun drawGlobe(c: Canvas, b: RectF, ink: Int) {
        val r = Math.min(b.width(), b.height()) * 0.24f
        line.color = ink; line.strokeWidth = dp(1.6f)
        c.drawCircle(b.centerX(), b.centerY(), r, line)
        c.drawLine(b.centerX() - r, b.centerY(), b.centerX() + r, b.centerY(), line)
        box2.set(b.centerX() - r * 0.45f, b.centerY() - r, b.centerX() + r * 0.45f, b.centerY() + r); c.drawOval(box2, line)
        c.drawLine(b.centerX(), b.centerY() - r, b.centerX(), b.centerY() + r, line)
    }
    private val box2 = RectF()

    private fun drawBubble(c: Canvas) {
        val k = bubbleKey ?: return
        val kb = boxOf(k) ?: return
        val room = kb.top - dp(2f)
        if (room < dp(30f)) return                    // the top row has no room above it until the candidate strip exists (KB-103)
        val w = Math.max((kb.right - kb.left) * 1.35f, dp(44f)); val h = Math.min(dp(52f), room)
        var left = (kb.left + kb.right) / 2f - w / 2f; if (left < 0f) left = 0f; if (left + w > width) left = width - w
        box.set(left, kb.top - dp(2f) - h, left + w, kb.top - dp(2f))
        val r = dp(8f)
        fill.color = cBubble; c.drawRoundRect(box, r, r, fill)
        line.strokeWidth = dp(1.2f); line.color = cAccent; c.drawRoundRect(box, r, r, line)
        text.color = cText; text.textSize = h * 0.6f
        val fm = fmA; text.getFontMetrics(fm)
        c.drawText(bubbleText, box.centerX(), box.centerY() - (fm.ascent + fm.descent) / 2f, text)
    }

    // ---- the strip: the toolbar icons at the left, the guesses in the rest
    private fun toolCount() = if (translateAvailable) 3 else 2
    private fun toolId(i: Int) = if (i == 0) TOOL_SETTINGS else if (i == 1) TOOL_CLIPBOARD else TOOL_TRANSLATE
    /** With nothing beside the toolbar (no guesses, no message) its icons are spread evenly across the strip, like the photo; with guesses they sit small at the left and the guesses fill the rest. */
    private fun spread(): Boolean = chips().isEmpty() && SystemClock.uptimeMillis() >= noWordUntil
    private val icon = RectF()
    private fun toolBox(i: Int): RectF = toolBox(i, RectF())
    /** R57 (audit R3-12): the box of tool [i] into [out] (the strip is drawn on every frame of a glide's trail: no new box per frame). */
    private fun toolBox(i: Int, out: RectF): RectF {
        if (spread()) { val w = (width - 2 * pad) / toolCount().toFloat(); out.set(pad + i * w, pad, pad + (i + 1) * w, stripPx() - gap); return out }
        val w = dp(TOOL_W_DP); out.set(pad + i * w, pad, pad + (i + 1) * w - gap, stripPx() - gap); return out
    }
    // R57 (audit R3-12): what drawing the strip reuses from frame to frame (it ran on every frame of a glide and every tap): the same pixels, no new objects
    private val toolRect = RectF(); private val chipRect = RectF(); private val clipIcon = RectF()
    private val fmA = Paint.FontMetrics(); private val fmB = Paint.FontMetrics()
    /** R28b: the strip ends where the keys begin. The 5 dp of padding above the top row used to belong to the strip, so a glide that started on the top edge of a top-row key (t of "the", o, p, e ...) hit nothing and never started. */
    private fun inStrip(y: Float) = y < stripPx()
    private fun toolAt(x: Float, y: Float): Int {
        if (!inStrip(y)) return -1
        for (i in 0 until toolCount()) { val r = toolBox(i, toolRect); if (x >= r.left - gap / 2 && x < r.right + gap / 2) return i }
        return -1
    }
    private fun chipsLeft() = pad + toolCount() * dp(TOOL_W_DP) + gap
    /** What the chips show: the guesses, or, while a long press asks "remove this word for good?", the question's two answers. */
    private fun chips(): List<String> {
        val w = confirmWord ?: return cands
        if (w != confirmFor) { confirmChips = listOf(context.getString(R.string.strip_remove, w), context.getString(R.string.strip_keep)); confirmFor = w }   // R57: made once per question, not per frame
        return confirmChips
    }
    private var confirmFor: String? = null; private var confirmChips: List<String> = emptyList()
    private fun chipBoxes(): List<RectF> {
        val n = chips().size
        if (stripPx() <= 0f || n == 0 || width <= 0) return emptyList()
        return List(n) { i -> chipBox(i, n, RectF()) }
    }
    /** R57 (audit R3-12): the box of chip [i] of [n] into [out] (the same numbers as [chipBoxes]). */
    private fun chipBox(i: Int, n: Int, out: RectF): RectF {
        val h = stripPx(); val left = chipsLeft(); val cw = (width - pad - left - gap * (n - 1)) / n
        out.set(left + i * (cw + gap), pad, left + i * (cw + gap) + cw, h - gap); return out
    }

    /**
     * R57 (audit R3-12): the shortened text of a chip, kept while the chip's word, room and type stay the same (the strip was shortening every word anew on every frame of a glide's trail).
     * The same string [TextUtils.ellipsize] gives for the same text, paint size and room.
     */
    private fun ellipsized(src: String, avail: Float, at: TextUtils.TruncateAt): String {
        val size = text.textSize; val face = text.typeface
        for (e in ellCache) if (e.src == src && e.avail == avail && e.size == size && e.at == at && e.face === face) return e.out
        val out = TextUtils.ellipsize(src, text, avail, at).toString()
        val e = ellCache[ellNext]; ellNext = (ellNext + 1) % ellCache.size
        e.src = src; e.avail = avail; e.size = size; e.at = at; e.face = face; e.out = out
        return out
    }
    private class Ell { var src: String? = null; var avail = 0f; var size = 0f; var at: TextUtils.TruncateAt? = null; var face: Typeface? = null; var out = "" }
    private val ellCache = Array(12) { Ell() }; private var ellNext = 0
    private fun chipAt(x: Float, y: Float): Int {
        if (!inStrip(y) || chips().isEmpty()) return -1
        val list = chips()
        for ((i, r) in chipBoxes().withIndex()) if (x >= r.left - gap / 2 && x < r.right + gap / 2) return if (list[i].isEmpty()) -1 else i       // (a box not filled yet takes no touch)
        return -1
    }

    private fun drawStrip(c: Canvas) {
        val h = stripPx(); if (h <= 0f) return
        val r = dp(6f)
        // the toolbar: settings, clipboard, (translate)
        for (i in 0 until toolCount()) {
            val tb = toolBox(i, toolRect); val id = toolId(i)
            val lit = id == TOOL_TRANSLATE && translateOn
            val rr = Math.min(tb.height(), dp(36f)) / 2f
            icon.set(tb.centerX() - rr, tb.centerY() - rr, tb.centerX() + rr, tb.centerY() + rr)          // a square the icon is drawn in; a circle behind it only while pressed or lit (the photo's cyan button)
            if (lit || i == toolDown) {
                fill.color = if (lit) cAccent else cSpecial
                if (id == TOOL_TRANSLATE) { box.set(icon.centerX() - rr * 1.45f, icon.centerY() - rr, icon.centerX() + rr * 1.45f, icon.centerY() + rr); c.drawRoundRect(box, rr, rr, fill) }
                else c.drawCircle(icon.centerX(), icon.centerY(), rr, fill)
            }
            val ink = if (lit) cAccentText else cText
            when (id) { TOOL_SETTINGS -> drawGear(c, icon, ink); TOOL_CLIPBOARD -> drawClipboard(c, icon, ink); else -> drawTranslate(c, icon, ink) }
        }
        text.textSize = h * 0.45f
        val fm = fmA; text.getFontMetrics(fm)
        val list = chips()
        val left = chipsLeft()
        if (list.isEmpty()) {
            val miss = SystemClock.uptimeMillis() < noWordUntil
            if (!miss) return                                                        // the icons are spread across the strip then (no hint text next to them)
            val msg = notice ?: context.getString(R.string.strip_no_word)
            text.color = if (miss) cAccent else cMuted; text.textSize = h * 0.38f
            c.drawText(ellipsized(msg, width - left - dp(8f), TextUtils.TruncateAt.END), (left + width) / 2f, (h - gap) / 2f + pad - (fm.ascent + fm.descent) / 2f, text)
            return
        }
        val n = list.size
        for (i in 0 until n) {
            val w = list[i]
            if (w.isEmpty()) continue
            val rect = chipBox(i, n, chipRect)
            fill.color = if (i == stripDown) cLit else if (confirmWord != null && i == 0) cAccent else cKey
            c.drawRoundRect(rect, r, r, fill)
            if (i == accentChip && confirmWord == null) { line.strokeWidth = dp(1.2f); line.color = cAccent; box.set(rect); box.inset(dp(0.6f), dp(0.6f)); c.drawRoundRect(box, r, r, line) }
            text.color = if (confirmWord != null && i == 0) cAccentText else cText
            if (clipChip && i == 0) {                                                    // what was copied: a small clipboard, then the start of the text
                val iw = dp(18f); val ib = clipIcon; ib.set(rect.left + dp(4f), rect.centerY() - iw / 2f, rect.left + dp(4f) + iw, rect.centerY() + iw / 2f)
                drawClipboard(c, ib, cAccent)
                val tx = rect.left + dp(4f) + iw + dp(2f)
                c.drawText(ellipsized(w, rect.right - tx - dp(6f), TextUtils.TruncateAt.MIDDLE), (tx + rect.right - dp(4f)) / 2f, rect.centerY() - (fm.ascent + fm.descent) / 2f, text)
                continue
            }
            c.drawText(ellipsized(w, rect.width() - dp(8f), TextUtils.TruncateAt.END), rect.centerX(), rect.centerY() - (fm.ascent + fm.descent) / 2f, text)
        }
    }

    /** A cog: eight teeth round a body with a hole, drawn (no font symbol: the tablet's fonts may lack one). */
    private fun drawGear(c: Canvas, b: RectF, ink: Int) {
        val cx = b.centerX(); val cy = b.centerY()
        val r = Math.min(b.width(), b.height()) * 0.36f; val body = r * 0.76f; val hole = r * 0.32f
        val d = Math.toRadians(15.0); val t = Math.toRadians(8.5)
        val ico = gear
        if (cx != gearX || cy != gearY || r != gearR) {                                     // R57 (audit R3-12): the same cog in the same place is not worked out again (32 sines and cosines a frame)
            gearX = cx; gearY = cy; gearR = r
            ico.reset(); ico.fillType = Path.FillType.EVEN_ODD
            for (k in 0 until 8) {
                val a = Math.PI / 4.0 * k
                val x1 = (cx + Math.cos(a - d) * body).toFloat(); val y1 = (cy + Math.sin(a - d) * body).toFloat()
                if (k == 0) ico.moveTo(x1, y1) else ico.lineTo(x1, y1)
                ico.lineTo((cx + Math.cos(a - t) * r).toFloat(), (cy + Math.sin(a - t) * r).toFloat())
                ico.lineTo((cx + Math.cos(a + t) * r).toFloat(), (cy + Math.sin(a + t) * r).toFloat())
                ico.lineTo((cx + Math.cos(a + d) * body).toFloat(), (cy + Math.sin(a + d) * body).toFloat())
            }
            ico.close(); ico.addCircle(cx, cy, hole, Path.Direction.CCW)
        }
        fill.color = ink; c.drawPath(ico, fill)
    }
    private val gear = Path(); private var gearX = Float.NaN; private var gearY = Float.NaN; private var gearR = Float.NaN

    /** A clipboard: a board, its clip and two lines of text. */
    private fun drawClipboard(c: Canvas, b: RectF, ink: Int) {
        val w = Math.min(b.width(), b.height()) * 0.52f; val h = w * 1.2f
        line.color = ink; line.strokeWidth = dp(1.8f)
        box2.set(b.centerX() - w / 2f, b.centerY() - h / 2f + dp(2f), b.centerX() + w / 2f, b.centerY() + h / 2f + dp(2f)); c.drawRoundRect(box2, dp(3f), dp(3f), line)
        fill.color = ink; box.set(b.centerX() - w * 0.28f, box2.top - dp(2.5f), b.centerX() + w * 0.28f, box2.top + dp(2.5f)); c.drawRoundRect(box, dp(2f), dp(2f), fill)
        c.drawLine(box2.left + w * 0.22f, box2.top + h * 0.45f, box2.right - w * 0.22f, box2.top + h * 0.45f, line)
        c.drawLine(box2.left + w * 0.22f, box2.top + h * 0.72f, box2.right - w * 0.40f, box2.top + h * 0.72f, line)
    }

    /** The translate icon: an A, an arrow and ES (English to Spanish), drawn with lines for the arrow (no font symbol). */
    private fun drawTranslate(c: Canvas, b: RectF, ink: Int) {
        val h = b.height()
        text.color = ink; text.typeface = Typeface.DEFAULT_BOLD; text.textSize = h * 0.40f; text.textAlign = Paint.Align.LEFT
        val fm = fmB; text.getFontMetrics(fm); val base = b.centerY() - (fm.ascent + fm.descent) / 2f
        val wA = text.measureText("A"); val wEs = text.measureText("ES"); val arrow = h * 0.30f; val g = h * 0.08f
        var x = b.centerX() - (wA + g + arrow + g + wEs) / 2f
        c.drawText("A", x, base, text); x += wA + g
        line.color = ink; line.strokeWidth = dp(1.8f)
        val ay = b.centerY(); c.drawLine(x, ay, x + arrow, ay, line)
        c.drawLine(x + arrow - h * 0.08f, ay - h * 0.08f, x + arrow, ay, line); c.drawLine(x + arrow - h * 0.08f, ay + h * 0.08f, x + arrow, ay, line)
        x += arrow + g
        c.drawText("ES", x, base, text)
        text.textAlign = Paint.Align.CENTER; text.typeface = Typeface.DEFAULT
    }

    private fun drawTrail(c: Canvas) {
        if (gn < 2 || lead) return
        val alpha = if (gliding || fadeStart == 0L) 1f else (1f - (SystemClock.uptimeMillis() - fadeStart).toFloat() / TRAIL_FADE_MS).coerceIn(0f, 1f)
        if (alpha <= 0f) return
        trail.reset(); trail.moveTo(gx[0], gy[0])
        for (i in 1 until gn) trail.lineTo(gx[i], gy[i])
        trailPaint.strokeWidth = dp(8f); trailPaint.color = (cAccent and 0x00FFFFFF) or ((80 * alpha).toInt() shl 24); c.drawPath(trail, trailPaint)
        trailPaint.strokeWidth = dp(2.5f); trailPaint.color = (cAccent and 0x00FFFFFF) or ((235 * alpha).toInt() shl 24); c.drawPath(trail, trailPaint)
    }

    // ------------------------------------------------------------------ touch

    /**
     * R58 (owner 2026-12-14: "i frequently glide type the wrong word and when i go to erase it, i miss the erase key and accidentally press letters like the letter l or k which are close to the erase key"): the keyboard
     * just put in a glided word. Until [ERASE_REACH_MS] from now, the FIRST touch may be a thumb that reached for erase and landed a little high: see [inEraseReach]. Called by the presenter when the word is in.
     * An anchored, likelihood-based key target (Gunawardana, Paek & Meek, IUI 2010; research/R58-erase-after-glide.md): right after a glide, a lone tapped L or K is rare and erase is likely.
     */
    fun armEraseReach() { eraseReachUntil = if (eraseReachOn) SystemClock.uptimeMillis() + ERASE_REACH_MS else 0L }

    /**
     * R58: a touch at ([x], [y]) on [k] counts as erase when [k] is a letter in the row right above the erase key, the touch is in that letter's LOWER half (the upper half is the anchor: always the letter) and it is
     * within [ERASE_REACH_ROWS] of a row height of the (already widened) erase box. Only the letters page. Nothing is drawn differently and no key moves.
     */
    private fun inEraseReach(x: Float, y: Float, k: KeySpec?): Boolean {
        if (page != Page.LETTERS || !isLetter(k)) return false
        val e = rows.firstNotNullOfOrNull { row -> row.firstOrNull { it.key === Key.Backspace } } ?: return false
        val eb = boxOf(e) ?: return false; val lb = boxOf(k) ?: return false
        if (lb.bottom > eb.top + 1f) return false                                   // only the row above erase (M, beside it, stays M)
        if (y < (lb.top + lb.bottom) / 2f) return false                             // the anchor: the upper half is always the letter
        val dx = if (x < eb.left) eb.left - x else if (x > eb.right) x - eb.right else 0f
        val dy = if (y < eb.top) eb.top - y else 0f
        val reach = (lb.bottom - lb.top) * ERASE_REACH_ROWS
        return dx * dx + dy * dy <= reach * reach
    }

    private fun keyAt(x: Float, y: Float): KeySpec? {
        layoutKeys()
        if (rects.isEmpty()) return null
        // inside a drawn key: the key (the erase key's box reaches into the gaps around it, so this comes before the rows are compared)
        for ((i, row) in rects.withIndex()) for ((j, b) in row.withIndex()) { val k = rows[i][j]; if (k.key != null && b.contains(x, y)) return k }
        // the row under (or nearest to) the finger: the pad around the keys and the gaps between rows belong to the closest row
        var ri = 0; var best = Float.MAX_VALUE
        for ((i, row) in rects.withIndex()) {
            val top = row[0].top; val bottom = row[0].bottom
            val d = if (y < top) top - y else if (y > bottom) y - bottom else 0f
            if (d < best) { best = d; ri = i }
        }
        if (best > dp(10f)) return null
        // else the nearest key of that row horizontally (a thumb that lands on a gap still types). R38: nearest by the distance to the key's EDGE; by the distance to its centre a wide key (erase, shift, enter) lost the gap beside it to a narrow neighbour
        var near: KeySpec? = null; var nearD = Float.MAX_VALUE
        for ((j, b) in rects[ri].withIndex()) {
            val k = rows[ri][j]; if (k.key == null) continue
            val d = if (x < b.left) b.left - x else if (x > b.right) x - b.right else 0f
            if (d < nearD) { nearD = d; near = k }
        }
        return near
    }

    /**
     * Debug builds only (the emulator tools read it from logcat, tag SwoopDiag): the centre of every key of the page shown, in SCREEN pixels, as the app itself laid them out, so a test driver never has to
     * repeat the geometry formulas. Format: `keymap page=letters key=x,y ...` where a one-character key is `k<hex code point>` and the others are shift, back, sym, abc, go, globe. Geometry only, never text.
     */
    fun keymapLine(): String? {
        if (width <= 0 || height <= 0) return null
        layoutKeys()
        val loc = IntArray(2); getLocationOnScreen(loc)
        val sb = StringBuilder("keymap page=").append(page.name.lowercase()).append(" shift=").append(if (shift == ShiftState.OFF) 0 else 1)
        for ((i, row) in rows.withIndex()) for ((j, s) in row.withIndex()) {
            val key = s.key ?: continue
            val name = when (key) {
                is Key.Ch -> if (key.text.codePointCount(0, key.text.length) == 1) "k" + Integer.toHexString(key.text.codePointAt(0)) else "t" + key.text.length + "_" + Integer.toHexString(key.text.hashCode() and 0xffff)
                Key.Shift -> "shift"; Key.Backspace -> "back"; Key.ToSymbols -> "sym"; Key.ToLetters -> "abc"; Key.Go -> "go"; Key.NextKeyboard -> "globe"
                else -> continue
            }
            val b = rects[i][j]
            sb.append(' ').append(name).append('=').append(Math.round(loc[0] + b.centerX)).append(',').append(Math.round(loc[1] + b.centerY))
        }
        // R40: the centre of every filled suggestion chip (chip0, chip1 ...), geometry only, never the words: the daily-use simulation taps one to prove "delete half of a glided word, tap the suggestion" in a real Gecko field.
        val cs = chips(); val cb = chipBoxes()
        for (i in cb.indices) if (i < cs.size && cs[i].isNotEmpty()) sb.append(" chip").append(i).append('=').append(Math.round(loc[0] + cb[i].centerX())).append(',').append(Math.round(loc[1] + cb[i].centerY()))
        return sb.toString()
    }

    private fun boxOf(k: KeySpec?): KeyBox? {
        if (k == null) return null
        layoutKeys()
        for ((i, row) in rows.withIndex()) for ((j, s) in row.withIndex()) if (s === k) return rects[i][j]
        return null
    }

    private fun isLetter(k: KeySpec?): Boolean { val c = (k?.key as? Key.Ch)?.text ?: return false; return c.length == 1 && c[0].isLetter() }
    private fun isBubbleKey(k: KeySpec?): Boolean { val c = (k?.key as? Key.Ch)?.text ?: return false; return c.length == 1 && c != " " }
    /** The digit a top-row letter types when it is held (null for every other key and page). */
    private fun altOf(k: KeySpec?): String? {
        if (numberRow || page != Page.LETTERS || numberPad != Pad.NONE || k == null || k.label.length != 1) return null
        val i = TOP_ROW.indexOf(k.label.lowercase()); return if (i >= 0 && rows[0].contains(k)) DIGITS.substring(i, i + 1) else null
    }

    private fun light(k: KeySpec?) { litKey = k; dyn(); handler.removeCallbacks(unlight); if (k != null) handler.postDelayed(unlight, FLASH_MS) }
    private fun haptic() { if (hapticsOn) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
    private fun click() { if (soundOn) try { (context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager).playSoundEffect(android.media.AudioManager.FX_KEYPRESS_STANDARD) } catch (_: Exception) { } }
    private fun clearHold() { handler.removeCallbacks(hold); holdAlt = null; bubbleKey = null }
    // ---- the symbols grid: HOLD the full stop or the comma (the 123 key is gone: owner, 2026-11-17)
    /** [own] is what lifting the finger without choosing a cell types, and [forgiving] says a lift anywhere outside the cells types it (a held digit: it used to type the digit wherever the finger lifted); [sel] is the cell lit now. */
    private class SymbolPopup(val owner: KeySpec, val chars: List<String>, val cells: List<RectF>, val panel: RectF, val own: Key? = null, val forgiving: Boolean = false) { var sel = if (forgiving) 0 else -1 }
    private var popup: SymbolPopup? = null

    private fun isSymbolKey(k: KeySpec?): Boolean {
        val t = (k?.key as? Key.Ch)?.text ?: return false
        return (t == "." || t == ",") && numberPad == Pad.NONE
    }

    private fun openPopup(k: KeySpec) {
        val kb = boxOf(k) ?: return
        val grid = ImeLayout.symbolRows
        val cols = grid.maxOf { it.size }
        val cw = minOf(dp(44f), (width - 2 * pad) / cols.toFloat()); val chh = dp(46f); val m = dp(6f)
        val pw = cw * cols + 2 * m; val ph = chh * grid.size + 2 * m
        val left = (kb.centerX - pw / 2f).coerceIn(0f, maxOf(0f, width - pw)); val top = maxOf(0f, kb.top - ph - dp(8f))
        val cells = ArrayList<RectF>(); val chars = ArrayList<String>()
        for ((r, row) in grid.withIndex()) {
            val x0 = left + m + (cols - row.size) * cw / 2f
            for ((c, ch) in row.withIndex()) { cells.add(RectF(x0 + c * cw, top + m + r * chh, x0 + (c + 1) * cw, top + m + (r + 1) * chh)); chars.add(ch) }
        }
        popup = SymbolPopup(k, chars, cells, RectF(left, top, left + pw, top + ph))
        bubbleKey = null; holdAlt = null
        haptic(); dyn()
    }

    /** A digit key (the number row, or the digits of the symbols page): holding it opens the row of special characters of that digit. Never on a number pad (a phone or number field wants the plain digit). */
    private fun isDigitKey(k: KeySpec?): Boolean { val t = (k?.key as? Key.Ch)?.text ?: return false; return t.length == 1 && t[0] in '0'..'9' && numberPad == Pad.NONE }

    /**
     * R32b: the row of a held digit: the digit itself first (lifting without choosing types it), then its superscript and fractions ([ImeLayout.digitHolds]). Opens above the key like the symbols grid. [own] is the key a lift
     * outside the row types.
     */
    private fun openDigitPopup(k: KeySpec, digit: String) {
        val kb = boxOf(k) ?: return
        val chars = listOf(digit) + (ImeLayout.digitHolds[digit] ?: emptyList())
        val cw = minOf(dp(46f), (width - 2 * pad) / chars.size.toFloat()); val chh = dp(48f); val m = dp(6f)
        val pw = cw * chars.size + 2 * m; val ph = chh + 2 * m
        val left = (kb.centerX - pw / 2f).coerceIn(0f, maxOf(0f, width - pw)); val top = maxOf(0f, kb.top - ph - dp(6f))
        val cells = ArrayList<RectF>()
        for (c in chars.indices) cells.add(RectF(left + m + c * cw, top + m, left + m + (c + 1) * cw, top + m + chh))
        popup = SymbolPopup(k, chars, cells, RectF(left, top, left + pw, top + ph), own = Key.Ch(digit), forgiving = true)
        haptic(); dyn()
    }

    private fun popupSelect(p: SymbolPopup, x: Float, y: Float): Int {
        for ((i, r) in p.cells.withIndex()) if (x >= r.left - dp(2f) && x < r.right + dp(2f) && y >= r.top - dp(2f) && y < r.bottom + dp(2f)) return i
        return -1
    }

    private fun drawPopup(c: Canvas) {
        val p = popup ?: return
        val r = dp(12f)
        fill.color = cBubble; c.drawRoundRect(p.panel, r, r, fill)
        line.strokeWidth = dp(1.4f); line.color = cAccent; c.drawRoundRect(p.panel, r, r, line)
        for ((i, cell) in p.cells.withIndex()) {
            val on = i == p.sel
            if (on) { fill.color = cAccent; box.set(cell); box.inset(dp(2f), dp(2f)); c.drawRoundRect(box, dp(8f), dp(8f), fill) }
            text.color = if (on) cAccentText else cText; text.textSize = cell.height() * 0.52f
            val fm = fmA; text.getFontMetrics(fm)
            c.drawText(p.chars[i], cell.centerX(), cell.centerY() - (fm.ascent + fm.descent) / 2f, text)
        }
    }

    private fun holdFired() {
        if (lead) { lead = false; gn = 0 }                                                    // R45-3: a key held on purpose (its popup opens) is no glide
        val k0 = pressedLetter ?: down ?: return
        if (k0.key === Key.Shift) { shiftHeld = true; haptic(); litKey = null; dyn(); listener?.onShiftLock(); return }
        if (isSymbolKey(k0)) { openPopup(k0); return }
        if (isDigitKey(k0)) { openDigitPopup(k0, (k0.key as Key.Ch).text); return }          // R32b
        val k = k0
        val alt = altOf(k) ?: return
        holdAlt = alt; bubbleKey = k; bubbleText = alt
        openDigitPopup(k, alt)                                                                 // R32b: a held top-row letter shows its digit AND the digit's special characters; lifting types the digit as before
    }

    @SuppressLint("ClickableViewAccessibility") // KB-305 adds TalkBack key descriptions; this view is a keyboard, not a button
    override fun onTouchEvent(e: MotionEvent): Boolean = try { touch(e) } catch (t: Throwable) {          // R67: a touch that fails costs that touch, not the keyboard; every finger is let go, so the next touch starts clean
        CrashLog.caught("touch", t)
        try { reset() } catch (_: Throwable) { }
        true
    }

    private fun touch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { requestUnbufferedDispatch(e); stopSideErase(); waitId = -1; wtn = 0; pendingTap = null; activeId = e.getPointerId(0); noteRetouch(e.eventTime, e.getX(0), e.getY(0)); pressDown(e.getX(0), e.getY(0), at = e.eventTime) }   // unbuffered: every touch sample at once, not batched to the frame (a fast trail)
            MotionEvent.ACTION_POINTER_DOWN -> {
                val ni = e.actionIndex
                // R38 (owner 2026-11-27: "I have a hard time pressing the erase key because I'm moving fast"): the other thumb presses erase while this one is drawing a word. That touch used to be recorded as "a second finger during a glide" and
                // thrown away, so the erase key did nothing. It is a real press: it erases at once (the first thumb's glide goes on untouched) and repeats while held.
                if (gliding && !firstUndecided() && sideId < 0 && waitId < 0 && popup == null && !inStrip(e.getY(ni)) && keyAt(e.getX(ni), e.getY(ni))?.key === Key.Backspace) { startSideErase(e.getPointerId(ni)); return true }
                // R34d (owner 2026-11-26: "make the delay from first key to glide instant so it doesn't erroneously type one letter"): a finger that has rested on a letter for a while is a thumb that holds the tablet (or a palm), not a key press:
                // it types nothing, and the finger that lands now is the one that types or glides
                if (armed && waitId < 0 && popup == null && holdAlt == null && firstUndecided() && SystemClock.uptimeMillis() - downAt >= RESTING_MS) {
                    dropFirstFinger(); activeId = e.getPointerId(ni); pressDown(e.getX(ni), e.getY(ni), at = e.eventTime); return true
                }
                // a glide in progress is never cut short by a second touch (a resting palm); the new finger is only recorded, and takes over if it moves (R28b). R34d: the same while the first finger is on a letter and has not moved yet
                // (it used to type that letter at once and lose the glide it was about to draw), when the new finger lands on a letter too; a tap on the strip or a function key still types the first letter first
                if (gliding || (armed && popup == null && holdAlt == null && !inStrip(e.getY(ni)) && isLetter(keyAt(e.getX(ni), e.getY(ni))))) {
                    if (waitId < 0) {
                        val undecided = firstUndecided()
                        waitId = e.getPointerId(ni); wtn = 0; waitAt = SystemClock.uptimeMillis(); pendingTap = null; addWait(e.getX(ni), e.getY(ni), e.eventTime)
                        if (undecided) { haptic(); click() }          // it may be a tap: it gets its key click now
                    }
                    return true
                }
                // the second thumb: the key the first one holds is typed NOW (in the order they were pressed), then the new finger is the tracked one
                finishHeldKey(e)
                val i = e.actionIndex; activeId = e.getPointerId(i); pressDown(e.getX(i), e.getY(i), at = e.eventTime)
            }
            MotionEvent.ACTION_MOVE -> {
                val i = e.findPointerIndex(activeId); if (i >= 0) pressMove(e, i)
                if (waitId >= 0) {
                    val j = e.findPointerIndex(waitId)
                    if (j >= 0) {
                        for (h in 0 until e.historySize) addWait(e.getHistoricalX(j, h), e.getHistoricalY(j, h), e.getHistoricalEventTime(h)); addWait(e.getX(j), e.getY(j), e.eventTime)
                        if (firstUndecided() && waitMoved()) handOverToWaiting(e)          // R34d: the newer finger is the one that moves: it is the glide, the first finger was a tap
                    }
                }
            }
            MotionEvent.ACTION_POINTER_UP -> {
                val i = e.actionIndex; val id = e.getPointerId(i)
                if (id == sideId) { stopSideErase(); return true }
                if (id == activeId) { val undecided = firstUndecided(); lastUp(e.eventTime, e.getX(i), e.getY(i)); pressUp(e, i); activeId = -1; takeOverWaiting(e, restingOk = undecided) }
                else if (id == waitId) noteWaitLift()
            }
            MotionEvent.ACTION_UP -> { stopSideErase(); if (activeId >= 0) { val i = e.findPointerIndex(activeId).let { if (it < 0) 0 else it }; lastUp(e.eventTime, e.getX(i), e.getY(i)); pressUp(e, i) }; activeId = -1 }
            MotionEvent.ACTION_CANCEL -> { stopSideErase(); if (activeId >= 0 && (armed || gliding || lead)) listener?.onTouchNote(NOTE_CANCEL, if (gliding) 1 else 0); pressCancel(); activeId = -1; waitId = -1; wtn = 0; pendingTap = null }
        }
        return true
    }

    /** R45-3 (Diagnostics only): remember where and when a finger lifted, and whether it was drawing a glide. */
    private fun lastUp(t: Long, x: Float, y: Float) { lastUpAt = t; lastUpX = x; lastUpY = y; lastUpGlide = gliding }

    /** R45-3 (Diagnostics only): a finger that lands within [RETOUCH_MS] of another one lifting, and within [RETOUCH_DP] of where it lifted, is the touch screen dropping and re-finding one finger (no hand can lift and land that fast). */
    private fun noteRetouch(t: Long, x: Float, y: Float) {
        if (lastUpAt == 0L) return
        val gap = t - lastUpAt; if (gap < 0L || gap > RETOUCH_MS) return
        val d = Math.hypot((x - lastUpX).toDouble(), (y - lastUpY).toDouble()).toFloat()
        if (d > dp(RETOUCH_DP)) return
        listener?.onTouchNote(NOTE_RETOUCH, gap.toInt(), (d / dp(1f)).toInt(), if (lastUpGlide) 1 else 0)
    }

    private fun startSideErase(id: Int) {
        sideId = id; sideStartAt = SystemClock.uptimeMillis()
        listener?.onTouchNote(NOTE_SIDE_ERASE)
        haptic(); click()
        val k = rows.firstNotNullOfOrNull { row -> row.firstOrNull { it.key === Key.Backspace } }
        if (k != null) light(k)
        listener?.onKey(Key.Backspace)
        handler.removeCallbacks(sideRepeat); handler.postDelayed(sideRepeat, BackspaceRepeat.FIRST_MS)
    }

    private fun stopSideErase() { sideId = -1; handler.removeCallbacks(sideRepeat) }

    private fun addWait(x: Float, y: Float, t: Long) {
        if (wtn == wtx.size) { if (wtn >= 1024) return; wtx = wtx.copyOf(wtn * 2); wty = wty.copyOf(wtn * 2); wtt = wtt.copyOf(wtn * 2) }
        wtx[wtn] = x; wty[wtn] = y; wtt[wtn] = t; wtn++
    }

    /** R34d: the first finger is on a letter and has not decided yet: it has not left its key (a roll of a few dp does not count), so it may still be a tap or the start of a glide. */
    private fun firstUndecided(): Boolean = armed && (!gliding || stayedOnKey(glideDown))

    /** R34d: the waiting finger has moved far enough from where it landed to be a glide. */
    private fun waitMoved(): Boolean {
        if (wtn < 2) return false
        val lim = dp(GLIDE_START_DP); val dx = wtx[wtn - 1] - wtx[0]; val dy = wty[wtn - 1] - wty[0]
        return dx * dx + dy * dy > lim * lim
    }

    /** R34d: the finger that rested on a letter is let go without typing it (a thumb that holds the tablet). */
    private fun dropFirstFinger() {
        handler.removeCallbacks(repeat); handler.removeCallbacks(unlight); clearHold(); popup = null
        pressedLetter = null; down = null; armed = false; gliding = false; glideDown = null; litKey = null; gn = 0
        removeCallbacks(fadeStep); fadeStart = 0L; pendingTap = null; dyn()
        listener?.onTouchNote(NOTE_RESTING_IGNORED)
    }

    /** R34d: the first finger was a tap: its letter is typed now (it was pressed first) and its touch is over. */
    private fun typeFirstFingerNow() {
        val k = glideDown ?: pressedLetter
        handler.removeCallbacks(repeat); clearHold(); popup = null
        pressedLetter = null; down = null; armed = false; gliding = false; glideDown = null; gn = 0
        if (k?.key != null) { light(k); emit(k.key!!) }
    }

    /** R34d: the newer finger moved while the first had only just landed and not moved: the first was a tap (a thumb that has rested for long is let go instead), the newer one is the glide, its path from the first touch on. */
    private fun handOverToWaiting(e: MotionEvent) {
        if (SystemClock.uptimeMillis() - downAt >= RESTING_MS) dropFirstFinger() else typeFirstFingerNow()
        activeId = -1
        takeOverWaiting(e)
    }

    /** R34d: the waiting finger lifted first. A quick tap on a letter while the first finger had not decided is typed right after the first finger's letter; anything else (a palm, a tap during a glide) types nothing, as before. */
    private fun noteWaitLift() {
        var tap: KeySpec? = null
        if (firstUndecided() && wtn > 0 && SystemClock.uptimeMillis() - waitAt < RESTING_MS) {
            val lim = dp(GLIDE_START_DP); var still = true
            for (k in 1 until wtn) { val dx = wtx[k] - wtx[0]; val dy = wty[k] - wty[0]; if (dx * dx + dy * dy > lim * lim) { still = false; break } }
            if (still) keyAt(wtx[0], wty[0])?.let { if (isLetter(it)) tap = it }
        }
        pendingTap = tap; waitId = -1; wtn = 0
        if (tap == null) listener?.onTouchNote(NOTE_RESTING_IGNORED)
    }

    private fun flushPendingTap() { val p = pendingTap; pendingTap = null; if (p?.key != null) { light(p); emit(p.key!!) } }

    /**
     * R28b: the first thumb lifted while a second one is still down. When the second one has moved (it is drawing the next word), its recorded path becomes the glide in progress, as if it had been tracked since
     * it landed. A finger that stayed put (a palm, a thumb resting on the screen) types nothing, as before. R34d: unless the first finger was only a tap ([restingOk]) and this one landed a moment ago: then it is the next tap
     * (or the start of the next glide) and carries on as a finger that just went down.
     */
    private fun takeOverWaiting(e: MotionEvent, restingOk: Boolean = false) {
        val id = waitId; val n = wtn; waitId = -1; wtn = 0
        if (id < 0 || n == 0 || !glideEnabled || page != Page.LETTERS) return
        val j = e.findPointerIndex(id); if (j < 0) return
        val lim = dp(GLIDE_START_DP) * dp(GLIDE_START_DP)
        var moved = false
        for (k in 1 until n) { val dx = wtx[k] - wtx[0]; val dy = wty[k] - wty[0]; if (dx * dx + dy * dy > lim) { moved = true; break } }
        if (!isLetter(keyAt(wtx[0], wty[0]))) { listener?.onTouchNote(NOTE_RESTING_IGNORED); return }
        if (!moved) {
            // R38 (owner 2026-11-27: "it still often does not register that I'm glide typing"): people rest about 100 ms on the first key before they move (their own file: median 106 ms, up to 213 ms). A thumb that
            // landed moments ago while the other one was still drawing, and has not moved yet when that one lifts, is the NEXT word's glide beginning: it is kept and glides when it moves. It used to be dropped whole
            // (activeId = -1 above, every later move ignored). A finger that has been resting longer than that is a palm or a thumb that holds the tablet, as before.
            val fresh = SystemClock.uptimeMillis() - waitAt < RESTING_MS
            if (!fresh) { listener?.onTouchNote(NOTE_RESTING_IGNORED); return }
            activeId = id
            if (!restingOk) listener?.onTouchNote(NOTE_ADOPTED)
            pressDown(wtx[0], wty[0], quiet = true, at = wtt[0], noTap = !restingOk)          // (its key click was played when it landed)
            for (k in 1 until n) addPoint(wtx[k], wty[k], wtt[k])
            return
        }
        activeId = id
        pressDown(wtx[0], wty[0], quiet = true, at = wtt[0])
        if (!armed) { activeId = -1; return }
        for (k in 1 until n) addPoint(wtx[k], wty[k], wtt[k])
        addPoint(e.getX(j), e.getY(j), e.eventTime)
        beginGlide(); dyn(); maybePreview()
        listener?.onTouchNote(NOTE_TAKEOVER)
    }

    private fun pressDown(x: Float, y: Float, quiet: Boolean = false, at: Long = SystemClock.uptimeMillis(), noTap: Boolean = false) {
        handler.removeCallbacks(repeat); handler.removeCallbacks(stripHold); handler.removeCallbacks(spaceHold); clearHold()   // R69: the first finger's strip and space timers would fire early for the second
        armed = false; gliding = false; lead = false; stripDown = -1; toolDown = -1; shiftHeld = false; pendingTap = null; this.noTap = noTap          // (R66: toolDown: a finger resting on a toolbar icon swallowed the next letter)
        val reachLive = eraseReachUntil != 0L && SystemClock.uptimeMillis() < eraseReachUntil; eraseReachUntil = 0L; reachTap = false     // R58: only the first touch after a glide
        if (inStrip(y)) {                                             // the strip was touched: a toolbar icon or a guess
            toolDown = toolAt(x, y); stripDown = if (toolDown >= 0) -1 else chipAt(x, y); stripLong = false
            if (toolDown >= 0) haptic()
            if (stripDown >= 0 && confirmWord == null) handler.postDelayed(stripHold, STRIP_HOLD_MS)
            dyn(); return
        }
        removeCallbacks(fadeStep); gn = 0; fadeStart = 0L
        val k = keyAt(x, y); down = k; light(k)
        if (reachLive && !noTap) reachTap = inEraseReach(x, y, k)
        spaceDown = spaceSlideOn && (k?.key as? Key.Ch)?.text == " "; sliding = false; slideStartX = x; slideAnchorX = x
        pressedLetter = if (isLetter(k)) k else null
        if (isBubbleKey(k)) { bubbleKey = k; bubbleText = k!!.label }
        spaceIsDown = (k?.key as? Key.Ch)?.text == " "; spaceHeld = false
        if (spaceIsDown) handler.postDelayed(spaceHold, SPACE_HOLD_MS)
        if (k != null) { if (!quiet) { haptic(); click() }; if (!noTap && (altOf(k) != null || isSymbolKey(k) || isDigitKey(k) || k.key === Key.Shift)) handler.postDelayed(hold, HOLD_MS) }
        if (k?.key === Key.Backspace) { listener?.onKey(Key.Backspace); repeatStartAt = SystemClock.uptimeMillis(); handler.postDelayed(repeat, BackspaceRepeat.FIRST_MS) }
        downX = x; downY = y; downAt = SystemClock.uptimeMillis(); firstMoveAt = 0L
        if (glideEnabled && page == Page.LETTERS && pressedLetter != null) {
            armed = true; glideDown = k; addPoint(x, y, at)
            if (y < stripPx() + pad) listener?.onTouchNote(NOTE_PADDING_START)       // (a touch that used to hit the strip's padding and do nothing)
        } else if (glideEnabled && page == Page.LETTERS && numberPad == Pad.NONE && k?.key is Key.Ch) {
            lead = true; addPoint(x, y, at)                      // R45-3: not a letter, but a stroke that goes on to the letters is a glide (see [lead])
        }
    }

    /**
     * R45-3: a touch that began on a digit, the comma, the full stop or the space bar has moved. Its points are kept; as soon as the finger is over a letter, has travelled [LEAD_GLIDE_DP] from where it landed and is not sliding the
     * text cursor along the space bar, it is a glide that begins at its first point on the letters (what came before is the thumb landing high, on the number row or the gap above the top row). Returns true when the move is dealt with.
     */
    private fun leadMove(e: MotionEvent, i: Int, x: Float, y: Float): Boolean {
        for (h in 0 until e.historySize) addPoint(e.getHistoricalX(i, h), e.getHistoricalY(i, h), e.getHistoricalEventTime(h))
        addPoint(x, y, e.eventTime)
        if (sliding) { lead = false; gn = 0; return false }                                  // the cursor slide goes on as before
        if (!isLetter(keyAt(x, y))) return false
        val dx = x - downX; val dy = y - downY; val lim = dp(LEAD_GLIDE_DP)
        if (dx * dx + dy * dy < lim * lim) return false
        var s = 0
        while (s < gn && !isLetter(keyAt(gx[s], gy[s]))) s++                                  // the first point on the letters (the finger is on one now, so there is one)
        if (s >= gn) return false
        if (s > 0) { System.arraycopy(gx, s, gx, 0, gn - s); System.arraycopy(gy, s, gy, 0, gn - s); System.arraycopy(gt, s, gt, 0, gn - s); gn -= s }
        lead = false; armed = true; glideDown = keyAt(gx[0], gy[0])
        handler.removeCallbacks(spaceHold); handler.removeCallbacks(hold); spaceIsDown = false; spaceDown = false; sliding = false; spaceHeld = false
        beginGlide(); dyn(); maybePreview()
        listener?.onTouchNote(NOTE_LEAD_GLIDE)
        return true
    }

    private fun pressMove(e: MotionEvent, i: Int) {
        val x = e.getX(i); val y = e.getY(i)
        popup?.let { p -> val ns = popupSelect(p, x, y).let { if (it < 0 && p.forgiving) 0 else it }; if (ns != p.sel) { p.sel = ns; dyn() }; return }
        if (shiftHeld || stripDown >= 0 || toolDown >= 0) return
        if (armed) {                                     // a letter: nothing happens until the finger leaves its key (a glide) or lifts (a tap)
            for (h in 0 until e.historySize) addPoint(e.getHistoricalX(i, h), e.getHistoricalY(i, h), e.getHistoricalEventTime(h))
            addPoint(x, y, e.eventTime)
            if (!gliding && movedFar(x, y)) beginGlide()          // a glide starts as soon as the finger has really moved: no waiting for the edge of the key
            if (gliding) { dyn(); maybePreview() }
            return
        }
        if (lead && leadMove(e, i, x, y)) return
        if (pressedLetter != null) return                // (glide off) a letter: a tap types the letter it went down on
        if (spaceDown) {                                 // press the space key and slide sideways: the text cursor follows the finger
            // R45-3: a stroke that leaves the space bar upwards (towards the letters) is no cursor slide: it needs to be mostly sideways
            if (!sliding && Math.abs(x - slideStartX) > dp(SLIDE_START_DP) && (!lead || Math.abs(x - slideStartX) > SLIDE_FLAT * Math.abs(y - downY))) { sliding = true; handler.removeCallbacks(spaceHold); slideAnchorX = x; litKey = down; dyn() }
            if (sliding) {
                val steps = ((x - slideAnchorX) / dp(SLIDE_STEP_DP)).toInt()
                if (steps != 0) { slideAnchorX += steps * dp(SLIDE_STEP_DP); haptic(); listener?.onCursor(steps) }
                return
            }
        }
        val k = keyAt(x, y)
        if (k !== down) { down = k; handler.removeCallbacks(repeat); clearHold(); if (isBubbleKey(k)) { bubbleKey = k; bubbleText = k!!.label }; light(k) }
    }

    private fun pressUp(e: MotionEvent, i: Int) {
        val x = e.getX(i); val y = e.getY(i)
        handler.removeCallbacks(spaceHold)
        if (lead) { lead = false; gn = 0 }                                                    // R45-3: it never reached the letters: the key under the finger is typed as before
        popup?.let { p ->                                  // the symbols grid is open: the cell under the finger is typed; lifting on the held key itself types that key; anywhere else types nothing
            val sel = popupSelect(p, x, y); popup = null; clearHold(); down = null; pressedLetter = null; litKey = null; spaceDown = false; dyn()
            if (sel >= 0) emit(Key.Ch(p.chars[sel])) else if (p.forgiving && p.own != null) emit(p.own) else if (keyAt(x, y) === p.owner) emit(p.owner.key!!)
            return
        }
        if (spaceHeld) { spaceHeld = false; spaceIsDown = false; spaceDown = false; sliding = false; down = null; litKey = null; dyn(); return }    // the picker was opened: no space is typed
        if (shiftHeld) { shiftHeld = false; down = null; litKey = null; dyn(); return }                                                               // the lock was switched by the hold: no tap on Shift
        spaceIsDown = false
        handler.removeCallbacks(stripHold)
        if (toolDown >= 0) { val t = toolAt(x, y); val was = toolDown; toolDown = -1; dyn(); if (t == was) listener?.onToolbar(toolId(was)); return }
        if (stripDown >= 0) {
            val c = chipAt(x, y); val was = stripDown; stripDown = -1; dyn()
            if (stripLong) { stripLong = false; return }             // the long press already asked its question
            val cw = confirmWord
            if (c == was && cw != null) { confirmWord = null; listener?.onRemoveWord(cw, c == 0) }
            else if (c == was && c in cands.indices) { if (clipChip && c == 0) listener?.onClipChip() else listener?.onCandidate(cands[c]) }
            return
        }
        if (gliding) { for (h in 0 until e.historySize) addPoint(e.getHistoricalX(i, h), e.getHistoricalY(i, h), e.getHistoricalEventTime(h)); addPoint(x, y, e.eventTime); endGlide(); return }
        // R34d: a flick whose only events were the touch down and the lift (a panel that sent no move in between): the lift point already says it went somewhere, so it is a glide and not a press of the key it began on
        if (armed && movedFar(x, y)) { beginGlide(); addPoint(x, y, e.eventTime); endGlide(); return }
        armed = false
        handler.removeCallbacks(repeat)
        val alt = holdAlt; clearHold(); dyn()          // the bubble goes away BEFORE the key is sent to the app (which can take a moment)
        if (sliding) { sliding = false; spaceDown = false; down = null; litKey = null; return }   // the end of a cursor slide: no space is typed
        spaceDown = false
        val letter = pressedLetter
        if (letter != null) {                              // a tap on a letter types the letter it went down on, even when the finger drifted (held: its digit)
            pressedLetter = null; down = null; gn = 0
            if (noTap) { noTap = false; dyn(); listener?.onTouchNote(NOTE_RESTING_IGNORED); return }          // R38: it landed during another finger's glide and never moved: not a key press
            if (reachTap && alt == null) {                // R58: a tap that reached for erase right after a glide and landed low on L or K: erase (a glide from the same spot never gets here)
                reachTap = false
                light(rows.firstNotNullOfOrNull { row -> row.firstOrNull { it.key === Key.Backspace } }); emit(Key.Backspace); listener?.onTouchNote(NOTE_ERASE_REACH)
                flushPendingTap()
                return
            }
            reachTap = false
            light(letter); emit(if (alt != null) Key.Ch(alt) else letter.key!!)
            flushPendingTap()
            return
        }
        val k = keyAt(x, y)
        val d = down; down = null
        if (k != null && k === d && k.key !== Key.Backspace) { light(k); emit(k.key!!) }      // Backspace fired on the way down
    }

    private fun pressCancel() {
        reachTap = false; shiftHeld = false
        handler.removeCallbacks(stripHold); toolDown = -1; handler.removeCallbacks(repeat); handler.removeCallbacks(spaceHold); clearHold(); popup = null; spaceIsDown = false; spaceHeld = false; down = null; pressedLetter = null; armed = false; stripDown = -1; spaceDown = false; sliding = false; litKey = null; dyn()
        if (lead) { lead = false; gn = 0 }
        pendingTap = null
        if (gliding) { gliding = false; fadeStart = SystemClock.uptimeMillis(); postOnAnimation(fadeStep) }
    }

    /** A second finger arrived: type the letter the first one is holding, once. */
    private fun finishHeldLetter() {
        val l = pressedLetter ?: return
        handler.removeCallbacks(repeat)
        val alt = holdAlt; clearHold(); popup = null
        pressedLetter = null; down = null; armed = false; gliding = false; gn = 0
        if (noTap) { noTap = false; return }                                                              // R38: not a key press (see [noTap])
        light(l); emit(if (alt != null) Key.Ch(alt) else l.key!!)
    }

    /**
     * R66: a second finger arrived while the first one holds a key: what it holds is typed first, once, in the order the keys were pressed. Until R66 that was so for a letter only: a space, Shift, full stop, digit, ?123 or
     * Enter still down when the other thumb landed was lost. Its own lift says nothing any more (it is neither [activeId] nor [waitId]). Not typed: a key that has already done its work (Backspace, a held Shift, an open
     * grid, the keyboard picker, a cursor slide), a finger that slid off its key, and one that has rested there for [RESTING_MS] (a thumb that holds the tablet), except on Shift, which people do hold for the next letter.
     */
    private fun finishHeldKey(e: MotionEvent) {
        if (pressedLetter != null) { finishHeldLetter(); return }
        val d = down ?: return; val key = d.key ?: return
        if (key === Key.Backspace || popup != null || sliding || spaceHeld || shiftHeld || noTap) return
        val j = e.findPointerIndex(activeId)
        if (j < 0 || keyAt(e.getX(j), e.getY(j)) !== d) return
        if (key !== Key.Shift && SystemClock.uptimeMillis() - downAt >= RESTING_MS) return
        handler.removeCallbacks(spaceHold); clearHold()
        lead = false; gn = 0; spaceIsDown = false; spaceDown = false; down = null
        light(d); emit(key)
    }

    // ---- glide
    private fun addPoint(x: Float, y: Float, t: Long) {
        if (gn == gx.size) { if (gn >= MAX_TRAIL_POINTS) return; gx = gx.copyOf(gn * 2); gy = gy.copyOf(gn * 2); gt = gt.copyOf(gn * 2) }
        gx[gn] = x; gy[gn] = y; gt[gn] = t; gn++
    }
    private fun pitch(): Float = if (rects.isNotEmpty() && rects[0].size > 1) rects[0][1].centerX - rects[0][0].centerX else dp(29f)
    private fun movedFar(x: Float, y: Float): Boolean {
        val dx = x - downX; val dy = y - downY
        val lim = dp(if (holdAlt != null) GLIDE_START_HELD_DP else GLIDE_START_DP)      // (a long press that already shows its digit is not turned into a glide by a thumb that rolls a little)
        return dx * dx + dy * dy > lim * lim
    }
    private fun pathLen(): Float { var len = 0f; for (i in 1 until gn) len += Math.hypot((gx[i] - gx[i - 1]).toDouble(), (gy[i] - gy[i - 1]).toDouble()).toFloat(); return len }
    /**
     * R34d: how far (px) a thumb may roll outside the key it went down on and still have pressed it, and how short (px) a stroke has to be to be no glide at all. Both were measured in KEY WIDTHS ([TAP_MARGIN_PITCH], [MIN_GLIDE_PITCHES]),
     * which grows with the keys: on a landscape tablet 0.45 key widths is 41 dp and a flick of that length typed the letter it began on. A thumb rolls the same few dp on every keyboard (Android's own tap slop is 8 dp), so the
     * limits are capped in dp ([TAP_MARGIN_MAX_DP], [MIN_GLIDE_MAX_DP]); on phone-sized keys the key-width figure is the smaller one and nothing changes.
     */
    private fun tapMargin(): Float = Math.min(pitch() * TAP_MARGIN_PITCH, dp(TAP_MARGIN_MAX_DP))
    private fun minGlideLen(): Float = Math.min(pitch() * MIN_GLIDE_PITCHES, dp(MIN_GLIDE_MAX_DP))

    /**
     * Owner, 2026-11-17: "always glide unless I am clearly only pressing one key". A touch is a tap only when every point of it stayed on the key it went down on (plus a margin of
     * [TAP_MARGIN_PITCH] key widths for a thumb that rolls) or the whole path is shorter than [MIN_GLIDE_PITCHES] pitches. Before, a quick swipe to the NEXT key ("as", "it", "no") was shorter than
     * 1.2 pitches, counted as a tap and typed one letter.
     */
    private fun stayedOnKey(k: KeySpec?): Boolean {
        if (k == null) return true
        val b = boxOf(k) ?: return pathLen() < minGlideLen()
        val m = tapMargin()
        for (i in 0 until gn) if (gx[i] < b.left - m || gx[i] > b.right + m || gy[i] < b.top - m || gy[i] > b.bottom + m) return pathLen() < minGlideLen()
        return true
    }

    private fun beginGlide() {
        lastPreviewAt = SystemClock.uptimeMillis(); lastPreviewN = 0; firstMoveAt = lastPreviewAt
        clearHold(); gliding = true; glideNumber++; down = null; pressedLetter = null
        handler.removeCallbacks(repeat); handler.removeCallbacks(unlight); litKey = null
        removeCallbacks(fadeStep); fadeStart = 0L
    }

    /** While the finger is still gliding, now and then (not faster than the decoder, not for every touch point) ask for a live guess of the path so far. */
    private fun maybePreview() {
        val now = SystemClock.uptimeMillis()
        if (now - lastPreviewAt < PREVIEW_MS || gn - lastPreviewN < PREVIEW_POINTS) return
        if (pathLen() < minGlideLen()) return                      // R28b: a glide now starts at 2.5 dp; a press that only wobbled is not asked about (it would clear the strip's guesses)
        lastPreviewAt = now; lastPreviewN = gn
        listener?.onGlideMove(gx, gy, gn)
    }

    private fun endGlide() {
        gliding = false; armed = false
        val k = glideDown; glideDown = null
        if (stayedOnKey(k)) {                            // a tap that slid a little (the finger never left its own key): the key it went down on
            if (gn > 1 && k?.key != null) { var far = 0f; for (q in 1 until gn) { val d = Math.hypot((gx[q] - gx[0]).toDouble(), (gy[q] - gy[0]).toDouble()).toFloat(); if (d > far) far = d }; listener?.onTouchNote(NOTE_TAP_MOVED, Math.round(far / dp(1f) * 10f)) }
            gn = 0; dyn()
            if (noTap) { noTap = false; listener?.onTouchNote(NOTE_RESTING_IGNORED); return }          // R38: (a finger that landed during another finger's glide and only wobbled)
            if (k?.key != null) { light(k); emit(k.key!!) }
            flushPendingTap()
            return
        }
        noTap = false                                    // (a real glide: the flag only keeps a wobble of a finger that landed during another glide from being typed)
        pendingTap = null                                // (a glide: a quick tap of another finger during it types nothing)
        val now = SystemClock.uptimeMillis()
        listener?.onTouchNote(NOTE_STROKE, gn, (now - downAt).toInt(), (firstMoveAt - downAt).toInt().coerceAtLeast(0))
        fadeStart = now; postOnAnimation(fadeStep)
        val t0 = gt[0]
        listener?.onGlideEnd(gx.copyOf(gn), gy.copyOf(gn), FloatArray(gn) { (gt[it] - t0).toFloat() }, gn)
    }

    /** Paging between letters and symbols is the view's own; everything else goes to the listener. */
    private fun emit(key: Key) {
        when (key) {
            // ?123 on the letters opens the first symbols page; the =\< key there opens the second one and ?123 on the second goes back to the first (the same Key.ToSymbols cycles them, like Gboard)
            Key.ToSymbols -> { page = if (page == Page.SYMBOLS) Page.SYMBOLS2 else Page.SYMBOLS; rebuildRows() }
            Key.ToLetters -> { page = Page.LETTERS; rebuildRows() }
            else -> {
                listener?.onKey(key)
                // Owner, 2026-11-17 (like Gboard): after ONE special character the keyboard goes straight back to the letters (digits stay: several are typed in a row; Backspace and Shift change nothing)
                if (page != Page.LETTERS && key is Key.Ch && !(key.text.length == 1 && key.text[0].isDigit())) { page = Page.LETTERS; rebuildRows() }
            }
        }
    }

    // ------------------------------------------------------------------ tests

    /** Tests: the centre of the key labelled [label] in this view's pixels. */
    fun centerOf(label: String): Pair<Float, Float>? {
        layoutKeys()
        for ((i, row) in rows.withIndex()) for ((j, k) in row.withIndex()) if (k.label == label && k.key != null) return rects[i][j].centerX to rects[i][j].centerY
        return null
    }
    /** Tests: the centre of the first key that types [key] (the erase key, the shift key ...). */
    fun centerOfKeyForTest(key: Key): Pair<Float, Float>? {
        layoutKeys()
        for ((i, row) in rows.withIndex()) for ((j, k) in row.withIndex()) if (k.key == key) return rects[i][j].centerX to rects[i][j].centerY
        return null
    }
    /** Tests: the drawn (and hit) box of the key labelled [label], in this view's pixels. */
    fun boxForTest(label: String): RectF? { layoutKeys(); for ((i, row) in rows.withIndex()) for ((j, k) in row.withIndex()) if (k.label == label && k.key != null) return rects[i][j].let { RectF(it.left, it.top, it.right, it.bottom) }; return null }
    fun bubbleTextForTest(): String? = if (bubbleKey != null) bubbleText else null
    fun pageForTest(): Page = page
    fun candidatesForTest(): List<String> = cands
    /** The guesses the strip shows now. */
    fun currentCandidates(): List<String> = cands
    fun popupOpenForTest(): Boolean = popup != null
    fun popupCellCenterForTest(ch: String): Pair<Float, Float>? { val p = popup ?: return null; val i = p.chars.indexOf(ch); return if (i < 0) null else p.cells[i].let { it.centerX() to it.centerY() } }
    fun toolCenterForTest(tool: Int): Pair<Float, Float>? { for (i in 0 until toolCount()) if (toolId(i) == tool) return toolBox(i).let { it.centerX() to it.centerY() }; return null }
    fun chipCenterForTest(i: Int): Pair<Float, Float>? { val r = chipBoxes().getOrNull(i) ?: return null; return r.centerX() to r.centerY() }

    companion object {
        /** Sliding over the space key: the finger must move this far sideways before it is a cursor slide and not a space, and every step of this width moves the cursor one character. */
        const val SLIDE_START_DP = 10f
        const val SLIDE_STEP_DP = 11f
        /** ... and be this many times as far sideways as up: flatter than that is a cursor slide, steeper is a glide that began on the space bar (it was 2 while the rows stood 68 dp apart; they are 55 dp apart now). */
        const val SLIDE_FLAT = 2.5f
        /** How long a pressed key stays lit. */
        const val FLASH_MS = 130L
        const val REPEAT_FIRST_MS = BackspaceRepeat.FIRST_MS
        /** Holding a top-row letter this long types its digit. */
        const val HOLD_MS = 420L
        /** Holding the space bar this long (without sliding) opens the keyboard picker. */
        const val SPACE_HOLD_MS = 600L
        private const val TOP_ROW = "qwertyuiop"
        private const val DIGITS = "1234567890"
        /** The strip above the keys: the toolbar icons (settings, clipboard, translate) and the guesses. */
        const val STRIP_H_DP = 40f
        /** The photo's geometry: the gap across a row is this share of the key pitch, the gap between rows this many times the gap across, a row is this many pitches tall (within the dp bounds), a letter key's corner is this share of its width. */
        const val GAP_FRAC = 0.14f
        const val GAP_Y_MUL = 1.2f
        const val ROW_H_PITCHES = 1.35f
        const val ROW_H_MIN_DP = 44f
        const val ROW_H_MAX_DP = 45.5f
        const val KEY_R_FRAC = 0.22f
        /** One toolbar icon is this wide. */
        const val TOOL_W_DP = 40f
        const val STRIP_HOLD_MS = 500L
        const val TOOL_SETTINGS = 1
        const val TOOL_CLIPBOARD = 2
        const val TOOL_TRANSLATE = 3
        /** A finger that has moved this far (dp) from where it went down has started a glide (a path that never leaves its own key and stays short is still a tap, see [stayedOnKey]). R28b: 5 -> 2.5 (owner: "as soon as I start moving my finger it recognizes that I'm glide typing"). */
        /** R38: how far the erase key grows into the gaps around it, in gaps (left, above and below) and in margins (right). */
        const val ERASE_GROW_X = 0.5f
        const val ERASE_GROW_Y = 0.5f
        const val ERASE_GROW_RIGHT = 0.7f
        /** R58: how long after a glided word the first touch may still be an erase that landed on L or K, and how far (in row heights of that letter) from the erase box it may be. */
        const val ERASE_REACH_MS = 5000L
        const val ERASE_REACH_ROWS = 0.55f
        const val GLIDE_START_DP = 2.5f
        /** R45-3: a touch that began on a digit, the comma, the full stop or the space bar becomes a glide once its finger is over a letter and has travelled this far (dp; Android's own tap slop) from where it landed. */
        const val LEAD_GLIDE_DP = 8f
        /** R45-3 (Diagnostics only): a finger landing within this many ms and dp of another one lifting is counted as a bounce of the touch screen. */
        const val RETOUCH_MS = 80L
        const val RETOUCH_DP = 40f
        /** ... but a long press that already shows its digit needs this much, so the digit is not lost to a rolling thumb. */
        const val GLIDE_START_HELD_DP = 8f
        const val NOTE_STROKE = 1
        const val NOTE_TAKEOVER = 2
        const val NOTE_RESTING_IGNORED = 3
        const val NOTE_PADDING_START = 4
        /** R38: the erase key pressed by the other thumb during a glide / a finger that landed during a glide and moved only later was kept / a touch began in the margin beside a squeezed keyboard. */
        const val NOTE_SIDE_ERASE = 5
        const val NOTE_ADOPTED = 6
        const val NOTE_MARGIN = 7
        /** R45-3 (Diagnostics only): a touch that began on a key that is not a letter became a glide / a letter press that moved but was still typed as a tap (a = how far it travelled, tenths of a dp) / a touch that began right after another one lifted close by (a = ms between, b = dp apart, c = 1 when the one before was a glide) / a touch the system cancelled (a = 1 while it was a glide). */
        const val NOTE_LEAD_GLIDE = 8
        const val NOTE_TAP_MOVED = 9
        const val NOTE_RETOUCH = 10
        const val NOTE_CANCEL = 11
        /** R58: a tap low on L or K right after a glide was taken as erase. */
        const val NOTE_ERASE_REACH = 12
        /** R34d: a finger that has stayed on a letter this long (ms) without moving when another finger lands is a thumb that holds the tablet, not a key press: it types nothing. A fast two-thumb tap overlaps by far less. */
        const val RESTING_MS = 300L
        /** A path shorter than this (in key pitches) is a tap that slid a little, not a glide. */
        const val MIN_GLIDE_PITCHES = 0.45f
        /** A path that never strays further than this (key widths) outside the key it started on is a tap. */
        const val TAP_MARGIN_PITCH = 0.22f
        /** R34d: ... but never more than this many dp (Android's tap slop is 8 dp), and a stroke shorter than [MIN_GLIDE_PITCHES] key widths is no glide, never more than this many dp. */
        const val TAP_MARGIN_MAX_DP = 8f
        const val MIN_GLIDE_MAX_DP = 16f
        const val TRAIL_FADE_MS = 260L
        const val NO_WORD_MS = 1500L
        const val NOTICE_MS = 5000L
        /** The live guess while gliding: at most this often, and only after this many new touch points. */
        const val PREVIEW_MS = 110L
        const val PREVIEW_POINTS = 4
        private const val MAX_TRAIL_POINTS = 4096
    }
}
