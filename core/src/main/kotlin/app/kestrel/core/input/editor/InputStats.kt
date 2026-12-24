package app.kestrel.core.input.editor

/**
 * Counters only (plan 6.8 and 8.5 layer 1): how the keyboard was used and how often its beliefs about the editor had to be repaired. NEVER any text, word or
 * position. Read by the Diagnostics screen; single-threaded (the UI thread).
 */
class InputStats {
    @JvmField var keys = 0
    @JvmField var backspaces = 0
    @JvmField var enters = 0
    @JvmField var glides = 0
    @JvmField var swaps = 0
    @JvmField var cursorMoves = 0
    /** Selection reports that were not the keyboard's own edits: the user or the app moved or changed the text. */
    @JvmField var foreignReports = 0
    /** Times an editor call failed or surprised the keyboard and it re-read the editor. */
    @JvmField var resyncs = 0
    /** R40-3: times the editor reported that the word being tapped was no longer composing (the app ended it on its own) and the keyboard stopped treating it as composing. Counter only. */
    @JvmField var composingLost = 0
    /** R65-3: erased words put back from the strip. */
    @JvmField var putBacks = 0

    /** R28b: the touch stream of the glides (numbers only): how many strokes, their touch points and duration, the time to the first move, second-thumb hand-overs. Read by Diagnostics, so a report from the tablet says how its screen delivers touches. */
    @JvmField var strokes = 0
    @JvmField var strokePoints = 0L
    @JvmField var strokeMs = 0L
    @JvmField var firstMoveMs = 0L
    @JvmField var firstMoveMax = 0
    @JvmField var takeovers = 0
    @JvmField var restingIgnored = 0
    @JvmField var paddingStarts = 0
    /** R38: the erase key pressed by the other thumb during a glide, a finger kept that landed during a glide and had not moved yet, touches that began in the margin beside a squeezed keyboard. */
    @JvmField var sideErases = 0
    @JvmField var adoptedFingers = 0
    @JvmField var marginTouches = 0
    /**
     * R45-3 (numbers only): strokes that began on a digit, the comma, the full stop or the space bar and were turned into glides when the finger reached the letters; letter presses that moved but were typed as that one letter
     * ([tapMoved], by how far the finger travelled: [tapMovedBy] = under 3 dp / 3-5 / 5-8 / 8-12 / 12 or more); touches that landed right on top of another one that had just lifted ([retouches], [retouchesAfterGlide]: the touch screen
     * dropping a finger); touches the system cancelled ([cancels], [cancelsWhileGliding]).
     */
    @JvmField var leadGlides = 0
    @JvmField var tapMoved = 0
    @JvmField val tapMovedBy = IntArray(5)
    @JvmField var retouches = 0
    @JvmField var retouchesAfterGlide = 0
    @JvmField var cancels = 0
    @JvmField var cancelsWhileGliding = 0
    /** R58: taps low on L or K right after a glide that were taken as erase. */
    @JvmField var eraseReaches = 0
    /** R45-3: glides that ended with no word offered at all (a stroke too short for the decoder, or the engine not ready yet): the strip showed its "no word" mark and nothing was typed. */
    @JvmField var noWordGlides = 0

    /** Which of the five distances [tapMovedBy] counts a letter press that travelled [tenthsOfDp] tenths of a dp. */
    fun noteTapMoved(tenthsOfDp: Int) { tapMoved++; tapMovedBy[when { tenthsOfDp < 30 -> 0; tenthsOfDp < 50 -> 1; tenthsOfDp < 80 -> 2; tenthsOfDp < 120 -> 3; else -> 4 }]++ }

    fun touchLine(): String {
        if (strokes == 0 && takeovers == 0 && restingIgnored == 0 && paddingStarts == 0 && sideErases == 0 && adoptedFingers == 0 && marginTouches == 0 && leadGlides == 0 && tapMoved == 0 && retouches == 0 && cancels == 0 && noWordGlides == 0 && eraseReaches == 0) return ""
        val n = if (strokes == 0) 1 else strokes
        val pts = strokePoints / n; val ms = strokeMs / n
        val every = if (strokePoints > strokes) strokeMs.toFloat() / (strokePoints - strokes) else 0f
        return "$strokes glide strokes, avg $pts touch points in $ms ms (a point every ${"%.1f".format(every)} ms), first move after avg ${firstMoveMs / n} ms (worst $firstMoveMax ms); second thumb took over $takeovers times, a resting second finger was ignored $restingIgnored times; $paddingStarts strokes began on the padding above the top row; erase pressed during the other thumb's glide $sideErases times, a finger that landed during a glide and moved later was kept $adoptedFingers times, $marginTouches touches began in the margin beside a squeezed keyboard; $leadGlides strokes began on a digit, comma, full stop or the space bar and were turned into glides; $tapMoved letter presses moved a little but were typed as that one letter (moved under 3 dp: ${tapMovedBy[0]}, 3-5 dp: ${tapMovedBy[1]}, 5-8 dp: ${tapMovedBy[2]}, 8-12 dp: ${tapMovedBy[3]}, 12 dp or more: ${tapMovedBy[4]}); $retouches times the screen dropped a finger and found it again at once ($retouchesAfterGlide of them right after a glide); $cancels touches were cancelled by the system ($cancelsWhileGliding of them during a glide); $noWordGlides glides got no word at all; $eraseReaches taps low on L or K right after a glide were taken as erase"
    }

    fun line(): String = "keys $keys, backspaces $backspaces, enters $enters, glides $glides, picks $swaps, cursor moves $cursorMoves, foreign changes $foreignReports, resyncs $resyncs" + (if (composingLost > 0) ", word ended by the app $composingLost" else "") + (if (putBacks > 0) ", erased words put back $putBacks" else "")
}
