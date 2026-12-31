package app.kestrel.core.input.glide

import app.kestrel.core.input.Key
import app.kestrel.core.input.KeyBox
import app.kestrel.core.input.KeySpec

/** Where the 26 letter keys are, in the pixels of the keyboard view; [pitch] is the distance between two neighbouring keys of a row (the unit the decoder measures in). */
class GlideKeys(val cx: FloatArray, val cy: FloatArray, val pitch: Float, val keyW: Float, val keyH: Float) {
    /** R24b: the same key pitch in dp (density independent pixels), set by whoever knows the screen density; defaults to [pitch] (the tests and tools lay the keys out in dp already). Decides [GlideParams.forPitchDp]. */
    var pitchDp: Float = pitch

    companion object {
        /** From the letter page's [rows] and their [boxes] (see MiniKeyboardGeometry). */
        fun from(rows: List<List<KeySpec>>, boxes: List<List<KeyBox>>): GlideKeys {
            val cx = FloatArray(26) { Float.NaN }; val cy = FloatArray(26) { Float.NaN }
            var w = 0f; var h = 0f
            for ((i, row) in rows.withIndex()) for ((j, k) in row.withIndex()) {
                val c = (k.key as? Key.Ch)?.text ?: continue
                if (c.length != 1) continue
                val ch = c[0].lowercaseChar()
                if (ch !in 'a'..'z') continue
                cx[ch - 'a'] = boxes[i][j].centerX; cy[ch - 'a'] = boxes[i][j].centerY
                w = boxes[i][j].width; h = boxes[i][j].height
            }
            require(cx.none { it.isNaN() }) { "the letter page has no key for every letter" }
            // neighbours on the top row: q w e r t y u i o p
            val top = "qwertyuiop"
            var sum = 0f
            for (i in 0 until top.length - 1) sum += cx[top[i + 1] - 'a'] - cx[top[i] - 'a']
            return GlideKeys(cx, cy, sum / (top.length - 1), w, h)
        }
    }
}

/** Every number the decoder is tuned by, in one place (the accuracy test and the tuning run read and change them). Distances are in key pitches, costs in pitch squared. */
class GlideParams(
    /** Points the finger path is resampled to. */
    val samples: Int = 48,
    /** A word's first / last letter must lie within this many pitches (squared here) of where the finger went down / lifted. */
    val endReach2: Float = 3.2f,
    /** A letter further than this (squared pitches) from the whole path counts as this much, so one missed key does not rule a word out alone. */
    val visitCap: Float = 3.0f,
    /** A letter further than this from the path (squared) was not visited at all: the word is dropped. */
    val missLimit2: Float = 6.0f,
    /** How many words go from the quick pass to the careful one. */
    val keep: Int = 400,
    val quickEnds: Float = 0.7f,
    val quickPrior: Float = 0.10f,
    /** The careful pass: weight of the path between two letters straying from the straight line, and of the first / last letter. */
    val shapeW: Float = 2.0f,
    val endW: Float = 3.0f,
    /** The language: nats of word probability that are worth one unit of path cost. */
    val lmW: Float = 0.50f,
    /** The language weight is not fixed: a clean glide (every candidate fits well) trusts the path, a sloppy one trusts the language. It is [lmA] times the best fit's cost per letter, kept between [lmMin] and [lmMax]; [lmA] 0 = always [lmW]. */
    val lmA: Float = 1.5f,
    val lmMin: Float = 0.12f,
    val lmMax: Float = 1.2f,
    /** How much of the probability comes from the word before (when the pair is known). */
    val bigramMix: Float = 0.4f,
    /** A path shorter than this many pitches is a tap, not a glide. */
    val minLength: Float = 0.45f,
    /** First / last letter may be matched this many samples away from the very end of the path. */
    val slack: Int = 1,
    /** A thumb lands a little beside where it aims, the same way along the whole path: the best [biasKeep] words are judged a second time with the path moved by [biasGain] of its mean offset from the word's letters. */
    val biasKeep: Int = 40,
    val biasGain: Float = 0.8f,
    /** Cost of each pitch squared of that move, so a word cannot buy a good fit by sliding the whole path. */
    val biasW: Float = 3.0f,
    /** A word whose path is further than this from the finger's (squared pitches per letter) is no answer: a glide that fits nothing says so instead of typing the nearest word. */
    val maxPerLetter: Float = 3.4f,
    /** A correction the person made before (the keyboard guessed A, they meant B) lifts B by this many nats times ln(1 + how often) when A is the first guess again (AV2). 0 = no learning from corrections. */
    val confGain: Float = DEFAULT_CONF_GAIN,
    /** The lift from a correction never exceeds this many nats, however often it was made (a habit helps decide a near-tie, it never overrules the finger). */
    val confCap: Float = DEFAULT_CONF_CAP,
    /** ... and only for a word whose path fit is close to the first guess's: its cost per letter may be at most this much higher (pitch squared). A correction settles lookalike words, not a clear miss. */
    val confMaxGap: Float = 0.9f,
    /**
     * Glide shapes the person drew before (AX1): a word whose remembered shapes look like this glide is lifted by [patGain] times ln(1 + how much it looks like them, counted in confirmations), never
     * more than [patCap]. Only for words whose own path fit is within [patMaxGap] (pitch squared per letter) of the best fit's: a remembered shape settles a sloppy glide, it does not make a word
     * the finger never went near. [patGain] 0 = no pattern learning.
     */
    val patGain: Float = 2.5f,
    val patCap: Float = 4.5f,
    val patMaxGap: Float = 2.2f,
    /**
     * Rare words (owner: "it shouldn't ever predict rare words unless the glide pattern is very clear"): a word whose language prior (ln of its chance, the person's own use and the pair
     * with the word before included) is below [rareFloor] pays [rareW] cost units per nat below it, at most [rareCap] nats' worth. The price does NOT shrink with the language weight, so
     * a clean glide cannot be talked into a rare lookalike of a common word, yet a rare word whose letters the finger clearly drew still wins. A word the person uses is not rare (its
     * own mass lifts its prior), and neither is a word that the pair with the word before makes likely. [rareW] 0 = no price.
     */
    val rareFloor: Float = Rarity.FLOOR,
    val rareW: Float = 1.0f,
    val rareCap: Float = 7f,
    /**
     * ... and a rare word is not offered at all unless the finger's path fits it: its cost per letter may be at most [maxPerLetter] for a word just under the floor, shrinking to
     * [rareMaxPerLetter] for a word [rareFitSpan] nats or more below it. A glide that fits nothing says so; it does not type the nearest rare word (the keyboard used to offer "tui").
     */
    val rareMaxPerLetter: Float = 1.1f,
    val rareFitSpan: Float = 2f,
    /**
     * Owner R19d (2026-11-18): "it should always input a word, the closest word to the pattern i glided, even if it picks an incorrect word". When the strict pass above finds no word at all (the ends are not near a
     * word's first / last letter, a letter was never visited, the fit is worse than [maxPerLetter]), a second, relaxed pass drops those limits and answers with the closest word anyway (the language still breaks ties, and the
     * strip still offers the next two). It reverses the earlier "a glide that fits nothing says so" rule on purpose. False = the old behaviour (the tests and the evaluation tools that measure the refusal).
     */
    val alwaysAnswer: Boolean = true,
    /**
     * Owner R20d: besides the one shift of the whole path (the habit), a plane through where THIS thumb lands on each part of the keyboard ([TouchField]) is learned from the first and last letter of the words kept, and taken
     * off the path before it is judged. False = the old single shift only (the tests and evaluation tools compare the two).
     */
    val touchField: Boolean = true,
    /**
     * Owner R23c (2026-11-18): "the keyboard isn't very good at predicting between small words, notably 'the' often becomes 'there'. 'The' uses a shorter gesture than there, so it shouldn't confuse them." The length of
     * the gesture is evidence: a word whose ideal path (the straight lines through its letters) is much longer than what the finger drew is unlikely ("there" has e-r-e more than "the"), and one that is a little shorter is
     * only slightly unlikely (people wander). [lengthExpect] is the share of the ideal path a finger really draws (corners are cut), [lengthSigmaLow] / [lengthSigmaHigh] how far the length may stray (in ln units) below / above that,
     * [lengthW] the price of z squared / 2 in cost units, never more than [lengthCap]. [lengthW] 0 = off.
     */
    val lengthW: Float = 1.0f,
    val lengthExpect: Float = 0.92f,
    val lengthSigmaLow: Float = 0.16f,
    val lengthSigmaHigh: Float = 0.30f,
    val lengthCap: Float = 4.0f,
    /**
     * Owner R29 (2026-11-21: "our or out when i try to type or", "fur when i glide the word for"). Every extra letter on a word's path is one more bend the straight lines between letters may take, so a word with
     * an extra letter that lies ON the glide's line ("our", "out" for "or": o-u-r is one line) fits a wobbly path at least as well as the word the finger meant and often a little better, and the cost carries no
     * price for that freedom. [letterW] cost units for each letter beyond the second (letters that repeat count once) is that price (the language then has the tie to settle, which it does well: "or" is commoner).
     * 0 = no price (the earlier decoder).
     */
    val letterW: Float = 0f,
    /**
     * Owner R42 (2026-12-01: "i just typed the word in and it typed iv"). The strict pass drops every word whose path fit is worse than [maxPerLetter], and the relaxed pass above only ran when the strict one found NOTHING. A
     * real glide that ended a little far from "n" (on "v") left the strict pass with only "iv", "inc", "pub": "in" was gone for good although the language would have preferred it by 9 nats, and the relaxed pass never ran.
     * When the strict answer is itself a rare word (its prior is below [rescueBelow]) the relaxed pass now runs as well and its answer, which holds every word the strict pass found and the common words it dropped, is used:
     * the language and [CommonGuard] then decide between them. [rescueBelow] below -50 = off (the earlier decoder).
     */
    val rescueBelow: Float = -100f,
    /**
     * R42-5: with the language model, the "rare word" price is judged on the word's plain frequency (its share and what the person wrote), not on the contextual prior, which the model makes sharp: a word that is
     * rare but expected here is then still priced as rare (the language weight pays the context back). False = the earlier rule (the contextual prior). Measured on 12 703 real swipes with the model
     * (research/R42-glide-prediction-research.md 9.2): first choice 93.46 -> 93.66 %, top three 96.83 -> 96.94 %, wrong rare answers 66 -> 60; [forPitchDp] turns it on (it does nothing without the model).
     */
    val rareByUnigram: Boolean = false,
    /**
     * R45 (owner 2026-12-06: "I typed the and it predicted thee. Thee is a very rare word that I would probably never use"). Measured: ONE learned use of "of thee" made "thee" the first answer for 100 % of the glides of "the" after "of"
     * (two uses after "all of"), the common-word guard could not undo it, and one-word learning alone never did it: the pair statistics trust a single sighting far too much ("1 of 1 words after 'of' was thee" = 20 % at once, a
     * million times its share in the list). What the person's own writing adds to a word of the shipped list is therefore bounded: its language prior may exceed the list's own (context-sharp) prior by at most
     * [learnCapBase] + [learnCapPerLn] x ln(1 + the evidence) nats, the evidence being the larger of its uses, its uses after the word before and its uses after the two words before ([PersonalModel.evidenceFor]). A word the
     * person really writes (dozens of uses) can still overtake a much commoner look-alike; a rare word seen once or twice cannot. A negative [learnCapBase] = no bound (the earlier decoder).
     */
    val learnCapBase: Float = -1f,
    val learnCapPerLn: Float = 0f,
    /**
     * R65 (owner 2026-12-24: "significantly less accurate at predicting glide typed words than Gboard"). The first look asked only how near the path came to a word's keys, in any order; with a thumb as loose as the owner's the word he
     * meant was not among the 400 kept in 5 of 100 real swipes (research/R65-lab-versus-hands.md 4). With [quickPool] above 0 it also asks [quickLen] times the price the careful look puts on a gesture too short or too long for the
     * word; the best [quickPool] words by that are then asked whether the path met their letters IN ORDER ([GlideDecoder.ORDER_CUTS] pieces of the path), and the best [keep] go to the careful look. 0 = the earlier first look.
     */
    val quickPool: Int = 0,
    val quickLen: Float = 0.3f,
) {
    companion object {
        /** R29: the price per extra letter that [forPitchDp] gives the decoder (see [letterW]); measured in FocusWordsLabTest / GlideLengthEvalTest. */
        const val DEFAULT_LETTER_W = 0f
        /** Key pitch (dp) up to which the decoder is tuned on REAL swipes; from [LARGE_PITCH_DP] up it keeps its earlier, simulator-tuned values. */
        const val SMALL_PITCH_DP = 45f
        const val LARGE_PITCH_DP = 70f

        /**
         * R24b (2026-11-18): the numbers the keyboard really decodes with. On 6 000+ REAL swipes (FUTO Swipe corpus, research/R24-glide-next.md) the straight-line price [shapeW] of 2.0 was too strict: real thumbs stray
         * from the straight lines between letters more than the simulated finger did, and 1.0 raised first-choice accuracy by about 1.1 points and top-3 by about 1.2 (held-out donors confirmed it). That evidence is for a PHONE-sized keyboard
         * (the donors' keys were 32-45 dp apart). A finger's scatter is roughly the same size in dp whatever the keyboard, so on big keys (a tablet: 60+ dp apart) it is a SMALLER share of a key and the straighter-line price fits better:
         * the price therefore slides from 1.0 at [SMALL_PITCH_DP] or less to the earlier 2.0 at [LARGE_PITCH_DP] or more, and the price of a letter the path never came near ([visitCap]) from 5 to the earlier 3 (+0.2 to +0.3 points on both slices). The tablet side is NOT validated on real swipes (there are none); it keeps the values the tests were tuned on.
         */
        /**
         * R28a (2026-11-20): how far what the keyboard LEARNED (a remembered glide shape, a correction made before) may lift a word whose path fits worse than the best one's, as a share of the phone-tuned reach
         * ([GlideParams.patMaxGap], [GlideParams.confMaxGap]). The gaps are in pitch squared per letter and were tuned where the finger scatters 0.3 to 0.4 pitch. On bigger keys the same finger scatters less than 0.2 pitch, the
         * right word fits almost exactly, a look-alike is clearly worse, and the phone-sized reach let a learned lift overrule a clean path ("the" -> "there", "and" -> "access"). In a simulated long stretch of use on the
         * tablet's real key sizes (research/R28-short-vs-long-and-glide-start.md) this made the first choice 1 to 2 points worse than a keyboard that had learned nothing; the reach shrinking with the square of the pitch
         * (the finger's scatter in pitches) and halving again over the next [REACH_RAMP_DP] dp brings it level with or above it. 1 up to [SMALL_PITCH_DP] (every phone): unchanged.
         */
        fun learnedReach(pitchDp: Float): Float {
            if (pitchDp <= SMALL_PITCH_DP) return 1f
            val r = SMALL_PITCH_DP / pitchDp
            val t = ((pitchDp - SMALL_PITCH_DP) / REACH_RAMP_DP).coerceIn(0f, 1f)
            return r * r * (1f - 0.5f * t)
        }
        /** The halving of the learned reach is complete this many dp above [SMALL_PITCH_DP] (the owner's tablet in portrait is at 55 dp, 10 above). */
        const val REACH_RAMP_DP = 10f

        /**
         * R42: a strict answer below this ln prior (-11: about rank 20 000 of 140 000) starts the relaxed pass as well (see [rescueBelow]); -100 = off. On 12 703 real swipes (two slices of the FUTO corpus, research/R42-glide-prediction-research.md):
         * 58 glides change, 22 mended and 3 spoiled; first choice 92.99 -> 93.14 %, top three 96.63 -> 96.79 %; a trigger of -12.5 mends 6 / spoils 1, -9.5 mends 29 / spoils 7.
         */
        const val DEFAULT_RESCUE_BELOW = -11f
        /** R45: the bound on what learning may add to a word of the shipped list (see [learnCapBase]): 2 nats at once, 2.5 more per ln of the evidence (1 use: 3.7, 3 uses: 5.5, 10: 8.0, 30: 10.6, 100: 13.5). */
        /**
         * R45-3: the shortest stroke the decoder answers, in key widths. The touch layer calls a stroke a glide once it left its key (plus 8 dp) and went [MIN_GLIDE_DP] dp (KeysView.MIN_GLIDE_MAX_DP): on phone keys (29-35 dp) that is
         * more than 0.45 key widths, so nothing changes; on the owner's tablet keys (55 dp portrait, about 90 dp landscape) 0.45 widths is 25-41 dp, so a short flick between two neighbouring keys was a glide to the touch layer and
         * "no word" to the decoder (nothing typed). Now both agree: 16 dp.
         */
        const val DEFAULT_MIN_LENGTH = 0.45f
        const val MIN_GLIDE_DP = 16f
        /** AV2: lift per ln(1 + corrections) and its ceiling ([GlideParams.confGain], [GlideParams.confCap]). */
        const val DEFAULT_CONF_GAIN = 1.5f                              // (R59: was 0.9; a simulated person learning over three passes: +0.2 to +0.3 points with the correction lift after the network)
        const val DEFAULT_CONF_CAP = 3f                                // (R59: was 1.6)
        const val DEFAULT_LEARN_CAP_BASE = 2f
        const val DEFAULT_LEARN_CAP_PER_LN = 2.5f

        /**
         * R65: the numbers a loose hand needs, measured on 8 394 real swipes as recorded, on the owner's keys with his scatter and on wide keys (research/R65-lab-versus-hands.md 4 and 6): a short list chosen better ([quickPool]) and half as long;
         * ends within a wider reach and looser fit limits (the network and the language decide between words, a hard limit only threw the right one away); the ends and the shift of the whole path at half price on small keys, where his thumb lands
         * 0.55 key widths beside the letter it aims at, sliding back to the full price on keys of [LARGE_PITCH_DP] and more, where the same thumb is much nearer the letter; and the language never below 0.6 of its full say, which also spares the
         * network a few glides in a hundred. With these limits the second look at a rare answer (R42, [rescueBelow]) changed nothing for the better any more (89.87 against 89.85 of 100) and was what made the slowest glides slow: it is off.
         * [r65] false = the search as it was in alpha40, for the labs and tests that compare the two.
         */
        const val KEEP = 200
        const val QUICK_POOL = 1200
        const val QUICK_ENDS = 0.4f
        const val END_REACH2 = 5f
        const val MISS_LIMIT2 = 9f
        const val END_W = 1.5f
        const val BIAS_W = 1.5f
        const val LM_MIN = 0.6f
        const val MAX_PER_LETTER = 5f
        const val RARE_MAX_PER_LETTER = 2.2f

        fun forPitchDp(pitchDp: Float, touchField: Boolean = true, letterW: Float = DEFAULT_LETTER_W, rescueBelow: Float? = null, rareByUnigram: Boolean = true, lmMin: Float? = null, lmMax: Float = 1.2f, rareW: Float = 1.0f, rareFloor: Float = Rarity.FLOOR, learnCap: Boolean = true, confGain: Float = DEFAULT_CONF_GAIN, confCap: Float = DEFAULT_CONF_CAP, r65: Boolean = true): GlideParams {
            val t = ((pitchDp - SMALL_PITCH_DP) / (LARGE_PITCH_DP - SMALL_PITCH_DP)).coerceIn(0f, 1f)
            val d = GlideParams()
            val g = learnedReach(pitchDp)
            return GlideParams(shapeW = 1.0f + t, visitCap = 5.0f - 2.0f * t, lmMin = lmMin ?: if (r65) LM_MIN else 0.45f, lmMax = lmMax, rareW = rareW, rareFloor = rareFloor, rareByUnigram = rareByUnigram, touchField = touchField, letterW = letterW, patMaxGap = d.patMaxGap * g, confMaxGap = d.confMaxGap * g, rescueBelow = rescueBelow ?: if (r65) -100f else DEFAULT_RESCUE_BELOW, learnCapBase = if (learnCap) DEFAULT_LEARN_CAP_BASE else -1f, learnCapPerLn = if (learnCap) DEFAULT_LEARN_CAP_PER_LN else 0f, minLength = Math.min(DEFAULT_MIN_LENGTH, MIN_GLIDE_DP / Math.max(pitchDp, 1f)), confGain = confGain, confCap = confCap,
                keep = if (r65) KEEP else d.keep, quickPool = if (r65) QUICK_POOL else 0, quickEnds = if (r65) QUICK_ENDS else d.quickEnds, endW = if (r65) END_W + (d.endW - END_W) * t else d.endW, biasW = if (r65) BIAS_W + (d.biasW - BIAS_W) * t else d.biasW,
                endReach2 = if (r65) END_REACH2 else d.endReach2, missLimit2 = if (r65) MISS_LIMIT2 else d.missLimit2,
                maxPerLetter = if (r65) MAX_PER_LETTER else d.maxPerLetter, rareMaxPerLetter = if (r65) RARE_MAX_PER_LETTER else d.rareMaxPerLetter)      // (lmMin: the language keeps at least this weight on a CLEAN glide, where look-alike words fit equally well; +0.1 / +0.2 points first choice on both slices, fewer short-for-long slips)
        }
    }
}

/** What counts as a rare word (shared by the glide decoder and the tap suggester). ln-probabilities are on the scale of the shipped list: -12.5 is about rank 13 000 of 140 000. */
object Rarity {
    const val FLOOR = -12.5f
    /** Nats below [floor] (at most [cap]) that a prior is under the rarity floor; 0 for any word that is not rare. */
    fun below(lnPrior: Float, floor: Float = FLOOR, cap: Float = 7f): Float { val d = floor - lnPrior; return if (d <= 0f) 0f else if (d > cap) cap else d }
}

class GlideCandidate(val text: String, val score: Float, val cost: Float, val prior: Float, val letters: Int = 1) {
    /** How far the path was from the word, per letter (pitch squared): the smaller the better. */
    val perLetter: Float get() = cost / letters
}

/**
 * Turns a finger path over the letter keys into words (AT1). The path is cut into equal steps; every word whose first and last letter are near where the finger went down and lifted is
 * judged in passes: a quick one that asks only "was each letter of the word visited" (one table of 26 distances answers that for every word), then a careful one that finds, letter by letter, the
 * place along the path where the finger was at that letter, and how far the path between two letters strays from the straight line a word would draw there; the best words get that look a second time with
 * the whole path moved by the way the finger was off. The language weighs in the same way a glide keyboard's does: how common the word is, and how likely it is after the word before. No allocation
 * per word, no Android types.
 */
class GlideDecoder(private val keys: GlideKeys, private val p: GlideParams = GlideParams()) {
    private val n = p.samples
    private val kx = FloatArray(26) { keys.cx[it] / keys.pitch }
    private val ky = FloatArray(26) { keys.cy[it] / keys.pitch }
    private val qx = FloatArray(n); private val qy = FloatArray(n)     // the path as it was drawn (moved by the learned habit)
    private val dKey = FloatArray(26)
    // R53: the straight-line distance between every two keys, worked out once (the length price asked for it with a square root for every letter of every word)
    private val keyDist = FloatArray(26 * 26).also { t -> for (a in 0 until 26) for (b in 0 until 26) t[a * 26 + b] = Math.sqrt(d2(kx[a] - kx[b], ky[a] - ky[b]).toDouble()).toFloat() }
    private val startD = FloatArray(26); private val endD = FloatArray(26)
    /** R55: changes whenever [qx]/[qy] do: every table a [Judge] worked out from the path before is stale. */
    private var pathVersion = 0
    private var gestureLen = 0f
    // the survivors of the quick pass (a small max-heap by quick score, kept as parallel arrays); R65: [heapCap] words at a time, first the pool the in-order look chooses from, then the [GlideParams.keep] it chose
    private val heapRoom = Math.max(p.keep, p.quickPool) + MAX_INJECT
    private val heapScore = FloatArray(heapRoom); private val heapLex = IntArray(heapRoom); private val heapId = IntArray(heapRoom); private var heapN = 0; private var heapCap = p.keep
    /** R65: what a gesture of this length costs a word whose straight lines are i / [LEN_PER_PITCH] pitches long (the careful look's [Judge.lengthCost], worked out once per path), and how near each key comes to each piece of the path. */
    private val lenPrice = FloatArray(if (p.quickPool > 0) LEN_STEPS else 0)
    private val cuts = FloatArray(if (p.quickPool > 0) 26 * ORDER_CUTS else 0); private val orderRow = FloatArray(ORDER_CUTS)

    /** What the person's own words and pairs add to the language (AU2); null = nothing learned yet. Set by whoever owns the model; read on the decode thread. */
    @Volatile var personal: PersonalModel? = null

    /** R27b: word classes (grammar) for the pairs the list does not know; null = none. Only for the shipped list (checked by its size). */
    @Volatile var classModel: ClassModel? = null

    /** The offset the learned finger habit adds to every path (pitches): what the finger usually lands beside the key it aims at. Set by [learnFrom]. */
    var biasX = 0f; var biasY = 0f
    /** R20d: where the thumb lands on each part of the keyboard, on top of the single shift. Learned by [learnFrom]; owned by whoever owns the decoder. */
    val field = TouchField()
    private val fo = FloatArray(2)
    private val fx0 = kx.min(); private val fx1 = kx.max(); private val fy0 = ky.min(); private val fy1 = ky.max()
    private fun fu(x: Float) = if (fx1 > fx0) (x - fx0) / (fx1 - fx0) else 0.5f
    private fun fv(y: Float) = if (fy1 > fy0) (y - fy0) / (fy1 - fy0) else 0.5f

    /** How many words the last decode looked at closely, and the language weight it used (for the diagnostics and the tests). */
    var lastCandidates = 0; private set
    var lastLm = 0f; private set

    /** The shape of the last glide as [Fingerprint] numbers (null for a tap): what is remembered when the person confirms or corrects the word. */
    var lastPrint: FloatArray? = null; private set
    /** True while the decoder holds any learned finger habit (the single shift or the touch plane): [corrected] then differs from the touch points. */
    val hasHabit: Boolean get() = biasX != 0f || biasY != 0f || (p.touchField && !this.field.isEmpty)      // (`this.`: inside a getter a bare `field` is the property's own backing field)

    /**
     * R47: the touch points (view pixels) as THIS decoder judges them: the learned single shift and the touch plane taken off every point, exactly as [decodePass] does it. The trained shape network is handed these
     * instead of the raw points, so both judges read the same thumb (before this the network read the raw path while the decoder had learned that this thumb lands a third of a key to one side).
     * Fills [outX] / [outY] (at least [count] long). Not for another thread than the one that decodes.
     */
    fun corrected(xs: FloatArray, ys: FloatArray, count: Int, outX: FloatArray, outY: FloatArray) {
        val pitch = keys.pitch; val inv = 1f / pitch
        val plane = p.touchField && !field.isEmpty
        for (i in 0 until count) {
            var x = xs[i] * inv - biasX; var y = ys[i] * inv - biasY
            if (plane) { field.at(fu(x), fv(y), fo); x -= fo[0]; y -= fo[1] }
            outX[i] = x * pitch; outY[i] = y * pitch
        }
    }

    /** The last decode: a remembered shape lifted at least one word / changed which word came first (for the Diagnostics line and the tests). */
    var lastPatternLifted = false; private set
    var lastPatternFlipped = false; private set
    private val injected = ArrayList<String>()  // the remembered words the last decode put among the survivors on top of the quick pass's own

    /**
     * [xs]/[ys] are the first [count] touch points in view pixels. [prev] is the word before (lowercase letters) or null. Returns up to [max] words, best first; empty when the path is a tap or a short wiggle (not a glide), and, only when [relax]
     * is false or [GlideParams.alwaysAnswer] is off, when nothing fits (R19d: otherwise the closest word is answered anyway).
     */
    fun decode(xs: FloatArray, ys: FloatArray, count: Int, lexicons: List<GlideLexicon>, prev: String?, max: Int = 3, prev2: String? = null, relax: Boolean = true, sentenceStart: Boolean = false): List<GlideCandidate> {
        atStart = sentenceStart
        try { return decodeAll(xs, ys, count, lexicons, prev, max, prev2, relax) } finally { atStart = false }
    }
    /** R66: the glide being decoded is the first word of a sentence ([decode]'s sentenceStart); false outside a decode. */
    private var atStart = false

    private fun decodeAll(xs: FloatArray, ys: FloatArray, count: Int, lexicons: List<GlideLexicon>, prev: String?, max: Int, prev2: String?, relax: Boolean): List<GlideCandidate> {
        lastRescued = false
        val strict = decodePass(xs, ys, count, lexicons, prev, max, prev2, relaxed = false)
        if (!relax || !p.alwaysAnswer) return strict
        if (strict.isEmpty()) return decodePass(xs, ys, count, lexicons, prev, max, prev2, relaxed = true)       // R19d: nothing fits by the strict rules: the closest word anyway
        if (strict[0].prior < p.rescueBelow) {                                                 // R42: the strict answer is a rare word: a commoner one the strict fit limit dropped may be what was meant
            val wide = decodePass(xs, ys, count, lexicons, prev, max, prev2, relaxed = true)
            if (wide.isNotEmpty()) { lastRescued = wide[0].text != strict[0].text; return wide }
        }
        return strict
    }

    /** R53: decode the path exactly as given, with neither the single shift nor the touch plane taken off (a made-up path, not a thumb's). Same thread as [decode]. */
    var ignoreHabit = false

    /** True when the last [decode] had to relax its limits to find any word (Diagnostics / tests). */
    var lastRelaxed = false; private set
    /** R42: the last [decode] ran the relaxed pass because the strict answer was a rare word ([GlideParams.rescueBelow]) and it gave another first word (Diagnostics / tests). */
    var lastRescued = false; private set
    /** The squared distance (pitches) a letter may be from the whole path before the word is dropped: [GlideParams.missLimit2], or no limit in the relaxed pass. */
    private var missLimit2 = 0f

    /** The resampled path in [qx]/[qy] moved by the learned habit (the single shift, then R20d: where this thumb lands on this part of the keyboard). */
    private fun applyHabit() {
        pathChanged()
        if (ignoreHabit) return
        for (i in 0 until n) { qx[i] -= biasX; qy[i] -= biasY }
        if (p.touchField && !field.isEmpty) for (i in 0 until n) { field.at(fu(qx[i]), fv(qy[i]), fo); qx[i] -= fo[0]; qy[i] -= fo[1] }
    }

    /**
     * R48: lay the path of an EARLIER glide back into the decoder's working state (as [decode] would leave it, with the habit as it is now), so [offsetFor] / [learnFrom] measure THAT glide, not whichever one was decoded
     * last. False when the path is too short to be a glide. Not for another thread than the one that decodes.
     */
    fun restorePath(xs: FloatArray, ys: FloatArray, count: Int): Boolean {
        if (count < 2 || !resample(xs, ys, count)) return false
        applyHabit()
        return true
    }

    private fun decodePass(xs: FloatArray, ys: FloatArray, count: Int, lexicons: List<GlideLexicon>, prev: String?, max: Int, prev2: String?, relaxed: Boolean): List<GlideCandidate> {
        lastCandidates = 0; lastPatternLifted = false; lastPatternFlipped = false; injected.clear(); lastRelaxed = relaxed
        missLimit2 = if (relaxed) Float.MAX_VALUE else p.missLimit2
        val reach2 = if (relaxed) Float.MAX_VALUE else p.endReach2
        lastPrint = if (p.patGain > 0f) Fingerprint.of(xs, ys, count, keys) else null
        if (count < 2 || !resample(xs, ys, count)) return emptyList()
        // the path moved by the learned habit; everything after judges this one
        applyHabit()
        // how close does the path come to each key
        for (k in 0 until 26) {
            var best = Float.MAX_VALUE
            for (i in 0 until n) { val dx = qx[i] - kx[k]; val dy = qy[i] - ky[k]; val d = dx * dx + dy * dy; if (d < best) best = d }
            dKey[k] = best
        }
        val sx = qx[0]; val sy = qy[0]; val ex = qx[n - 1]; val ey = qy[n - 1]
        for (k in 0 until 26) { startD[k] = d2(sx - kx[k], sy - ky[k]); endD[k] = d2(ex - kx[k], ey - ky[k]) }

        // ---- quick pass
        heapN = 0; heapCap = p.keep
        if (p.quickPool > 0) prepareQuick()
        val g = gang
        if (g != null && g.helpers > 0) { if (!quickShared(lexicons, reach2, g)) return emptyList() }
        else for ((li, lex) in lexicons.withIndex()) {
            for (f in 0 until 26) {
                if (startD[f] > reach2) continue
                if (stopped) return emptyList()                                             // R56: a live guess the lift made stale gives up here
                for (l in 0 until 26) {
                    if (endD[l] > reach2) continue
                    val ids = lex.bucket(f, l)
                    for (id in ids) quick(lex, li, id, startD[f] + endD[l])
                }
            }
        }
        if (p.quickPool > 0) keepInOrder(lexicons)
        injectRemembered(lexicons, startD, endD)
        lastCandidates = heapN
        if (heapN == 0) return emptyList()

        // ---- careful pass
        val ids = prevIds(lexicons, prev)
        val ids2 = prevIds(lexicons, prev2)                                                  // R42-5: the word two back, for the language model
        val costs = FloatArray(heapN); val priors = FloatArray(heapN); val rare = FloatArray(heapN); val rarity = FloatArray(heapN)
        // R53: what the first look already knows, kept for the second look and the list (the same numbers as working them out again): how far the path sat off each word's letters, and its letter count
        val offX = FloatArray(heapN); val offY = FloatArray(heapN); val offOk = BooleanArray(heapN); val distinct = IntArray(heapN)
        var bestPer = Float.MAX_VALUE
        // R54: each candidate's text built once (the packed list builds a new string on every call), and the person's trust in what follows the last words looked up once for the whole pass:
        // the same strings and the same numbers as before, so every score is the same to the bit (DecodeDigestLab)
        val texts = arrayOfNulls<String>(heapN)
        // R55: the two trust numbers are LOCAL to this pass (handed down to the prior), not fields: the UI thread's post-correction ([nextLnProb]) reads the same decoder and must never see a pass's half-written numbers
        val cpm = personal?.takeIf { !it.isEmpty }
        val ctxLam = if (cpm != null && prev != null) cpm.pairWeight(prev) else Float.NaN
        val ctxLt = if (cpm != null && prev != null && prev2 != null) cpm.tripleWeight(prev2, prev) else Float.NaN
        val needText = personal?.isEmpty == false                                            // with nothing learned the prior never reads the text: build it for the list only, as before
        judgeSurvivors(lexicons, costs, offOk, offX, offY)                                  // R56: the first look, shared by the gang's threads (the same costs to the bit)
        if (stopped) return emptyList()
        for (h in 0 until heapN) {
            val lex = lexicons[heapLex[h]]; val id = heapId[h]
            distinct[h] = distinctLetters(lex, id)
            val text = if (needText) lex.text(id) else null; texts[h] = text
            priors[h] = prior(lex, id, ids[heapLex[h]], prev, prev2, ids2[heapLex[h]], text, ctxLam, ctxLt)
            rarity[h] = if (p.rareByUnigram && lex.context != null && !prev.isNullOrEmpty()) unigramPrior(lex, id, text) else priors[h]
            rare[h] = if (p.rareW > 0f) p.rareW * Rarity.below(rarity[h], p.rareFloor, p.rareCap) else 0f
            val per = costs[h] / distinct[h]
            if (per < bestPer) bestPer = per
        }                                                                                    // (later priors, a correction or a learned word, look the person's model up fresh)
        var lm = if (p.lmA > 0f) (p.lmA * bestPer).coerceIn(p.lmMin, p.lmMax) else p.lmW
        // ---- the best ones again, with the path moved by the way the finger was off
        if (p.biasKeep > 0 && p.biasGain > 0f) {
            val order = topByScore(costs, priors, rare, lm, heapN, p.biasKeep)
            var best2 = Float.MAX_VALUE
            judgeAgain(lexicons, order, costs, offOk, offX, offY)                            // R56: the second look, shared the same way
            for (h in order) {
                val per = costs[h] / distinct[h]
                if (per < best2) best2 = per
            }
            if (p.lmA > 0f && best2 < bestPer) lm = (p.lmA * best2).coerceIn(p.lmMin, p.lmMax)
        }
        lastLm = lm
        val out = ArrayList<GlideCandidate>(heapN)
        for (h in 0 until heapN) {
            val lex = lexicons[heapLex[h]]; val id = heapId[h]
            val letters = distinct[h]
            val per = costs[h] / letters
            if (costs[h] >= Float.MAX_VALUE / 8) continue                                    // the word cannot be laid on the path at all
            if (!relaxed && per > p.maxPerLetter) continue
            if (!relaxed && rare[h] > 0f && p.rareW > 0f) { // a rare word needs a path that really fits it
                val d = Math.min(1f, Rarity.below(rarity[h], p.rareFloor, p.rareCap) / p.rareFitSpan)
                if (per > p.maxPerLetter - (p.maxPerLetter - p.rareMaxPerLetter) * d) continue
            }
            out.add(GlideCandidate(texts[h] ?: lex.text(id), -costs[h] + lm * priors[h] - rare[h], costs[h], priors[h], letters))
        }
        out.sortByDescending { it.score }
        applyPatterns(out)
        applyCorrections(out)
        val seen = HashSet<String>()
        val res = ArrayList<GlideCandidate>(max)
        for (c in out) { if (seen.add(c.text)) res.add(c); if (res.size >= max) break }
        return res
    }

    /**
     * How far the finger was off the letters of word [id] on the path decoded last, on average, in pitches (x, y): what the finger tends to land beside. The words the person accepted go to
     * [learnFrom] to make the decoder expect it. Null when the word cannot be laid on the path.
     */
    fun offsetFor(lex: GlideLexicon, id: Int): FloatArray? {
        val j = judge
        if (!j.loadLetters(lex, id)) return null
        j.setWorkAtPath()
        if (j.dp(j.mCount) >= Float.MAX_VALUE / 8) return null
        j.meanOffset(j.mCount)
        return floatArrayOf(j.mo0, j.mo1)
    }

    /** The habit learns from a glide whose word was accepted: the decoder expects the finger to land [rate] of the way more towards where that glide was off. */
    fun learnFrom(lex: GlideLexicon, id: Int, rate: Float = 0.12f) {
        val o = offsetFor(lex, id) ?: return
        // the offset measured now is what is LEFT after the habit so far was taken off, so it is added to the habit
        biasX = (biasX + rate * o[0]).coerceIn(-MAX_BIAS, MAX_BIAS); biasY = (biasY + rate * o[1]).coerceIn(-MAX_BIAS, MAX_BIAS)
        val jd = judge; val mCount = jd.mCount; val assign = jd.assign; val letters = jd.letters; val wx = jd.wx; val wy = jd.wy
        if (p.touchField && mCount >= 2) {                           // R20d: where this thumb lands on the keyboard: only the first and the last letter, the points that are aimed at (the letters between are cut short at corners)
            for (j in intArrayOf(0, mCount - 1)) {
                val i = assign[j]; val l = letters[j]
                field.at(fu(kx[l]), fv(ky[l]), fo)                                      // (what the path was already corrected by there: the observation is what the plane has to explain on top of the single shift)
                field.add(fu(kx[l]), fv(ky[l]), wx[i] - kx[l] + fo[0], wy[i] - ky[l] + fo[1])
            }
        }
    }

    // ------------------------------------------------------------------ for the tests

    /** The words that went through to the careful pass in the last decode (for the accuracy tests). */
    internal fun survivorTexts(lexicons: List<GlideLexicon>): List<String> = (0 until heapN).map { lexicons[heapLex[it]].text(heapId[it]) }

    /** The careful-pass cost of word [id] for the path decoded last (both looks). */
    internal fun debugCost(lex: GlideLexicon, id: Int): Float = judge.refine(lex, id, judge.careful(lex, id))

    /** Where the careful pass put every letter of word [id] on the path, and what it cost. */
    internal fun debugTrace(lex: GlideLexicon, id: Int): String {
        val jd = judge
        if (!jd.loadLetters(lex, id)) return "?"
        jd.setWorkAtPath()
        val c = jd.dp(jd.mCount)
        val sb = StringBuilder("cost %.3f len=%.1f pitches  ".format(c, gestureLen))
        for (j in 0 until jd.mCount) sb.append("%c@%d(v=%.2f) ".format('a' + jd.letters[j], jd.assign[j], jd.visit(jd.letters[j], jd.assign[j])))
        return sb.toString()
    }

    private fun d2(dx: Float, dy: Float) = dx * dx + dy * dy

    /**
     * R53: the indexes of the [k] best of the first [count] words by score (-cost + lm * prior - rare), best first, a tie going to the lower index: the same list, in the same order, that sorting
     * every index by that score and taking the first [k] gave, without boxing every index into a list.
     */
    private fun topByScore(costs: FloatArray, priors: FloatArray, rare: FloatArray, lm: Float, count: Int, k: Int): IntArray {
        val key = FloatArray(count) { -costs[it] + lm * priors[it] - rare[it] }
        val m = Math.min(k, count)
        val taken = BooleanArray(count)
        val out = IntArray(m)
        for (r in 0 until m) {
            var b = -1
            for (i in 0 until count) if (!taken[i] && (b < 0 || java.lang.Float.compare(key[i], key[b]) > 0)) b = i
            taken[b] = true; out[r] = b
        }
        return out
    }

    private fun distinctLetters(lex: GlideLexicon, id: Int): Int { var m = 0; var p0 = -1; for (i in 0 until lex.length(id)) { val l = lex.letter(id, i); if (l != p0) { m++; p0 = l } }; return maxOf(m, 1) }

    /** Cut the path into [n] equal steps in pitches; false when it is too short to be a glide. */
    private fun resample(xs: FloatArray, ys: FloatArray, count: Int): Boolean {
        pathChanged()
        val inv = 1f / keys.pitch
        // drop repeated points
        var m = 0
        val px = FloatArray(count); val py = FloatArray(count)
        for (i in 0 until count) {
            val x = xs[i] * inv; val y = ys[i] * inv
            if (m == 0 || d2(x - px[m - 1], y - py[m - 1]) > 1e-6f) { px[m] = x; py[m] = y; m++ }
        }
        if (m < 2) return false
        var len = 0f
        for (i in 1 until m) len += Math.sqrt(d2(px[i] - px[i - 1], py[i] - py[i - 1]).toDouble()).toFloat()
        if (len < p.minLength) return false
        gestureLen = len
        var seg = 1; var segStart = 0f
        var segLen = Math.sqrt(d2(px[1] - px[0], py[1] - py[0]).toDouble()).toFloat()
        for (k in 0 until n) {
            val target = len * k / (n - 1)
            while (seg < m - 1 && target > segStart + segLen) {
                segStart += segLen; seg++
                segLen = Math.sqrt(d2(px[seg] - px[seg - 1], py[seg] - py[seg - 1]).toDouble()).toFloat()
            }
            val t = if (segLen > 0f) ((target - segStart) / segLen).coerceIn(0f, 1f) else 0f
            qx[k] = px[seg - 1] + (px[seg] - px[seg - 1]) * t
            qy[k] = py[seg - 1] + (py[seg] - py[seg - 1]) * t
        }
        return true
    }

    // ------------------------------------------------------------------ quick pass

    private fun quick(lex: GlideLexicon, li: Int, id: Int, ends: Float) {
        val score = quickScore(lex, id, ends)
        if (score.isNaN()) return
        if (heapN < heapCap) { heapPush(score, li, id) }
        else if (score < heapScore[0]) { heapReplaceTop(score, li, id) }
    }

    /** The quick score of word [id] (lower is better), or NaN when a letter of it was not visited at all. */
    private fun quickScore(lex: GlideLexicon, id: Int, ends: Float): Float {
        val len = lex.length(id)
        if (len < 2 || len > MAX_LETTERS) return Float.NaN
        if (p.quickPool > 0) return quickWithLength(lex, id, len, ends)
        var cov = 0f; var m = 0; var prevL = -1
        for (i in 0 until len) {
            val l = lex.letter(id, i)
            if (l == prevL) continue
            prevL = l
            val d = dKey[l]
            if (d > missLimit2) return Float.NaN
            cov += if (d < p.visitCap) d else p.visitCap
            m++
        }
        if (m < 2) return Float.NaN
        return cov / m + p.quickEnds * ends * 0.5f - p.quickPrior * lex.logProb(id) // lower is better
    }

    /** R65: what [quickWithLength] and [keepInOrder] need to know of the path, once per path. */
    private fun prepareQuick() {
        heapCap = Math.max(p.keep, p.quickPool)
        for (i in 0 until LEN_STEPS) {
            val ideal = (i + 0.5f) / LEN_PER_PITCH
            lenPrice[i] = if (p.lengthW <= 0f || ideal < 0.5f) 0f else {
                val d = Math.log((gestureLen / (ideal * p.lengthExpect)).toDouble()).toFloat()
                val z = if (d < 0f) d / p.lengthSigmaLow else d / p.lengthSigmaHigh
                Math.min(p.lengthCap, p.lengthW * 0.5f * z * z)
            }
        }
        for (k in 0 until 26) for (c in 0 until ORDER_CUTS) {
            var best = p.visitCap
            for (i in c * n / ORDER_CUTS until (c + 1) * n / ORDER_CUTS) { val d = d2(qx[i] - kx[k], qy[i] - ky[k]); if (d < best) best = d }
            cuts[k * ORDER_CUTS + c] = best
        }
    }

    private fun lengthPriceOf(ideal: Float): Float { val i = (ideal * LEN_PER_PITCH).toInt(); return lenPrice[if (i < LEN_STEPS) i else LEN_STEPS - 1] }

    /** [quickScore] with the price of the gesture's length (R65, see [GlideParams.quickPool]). */
    private fun quickWithLength(lex: GlideLexicon, id: Int, len: Int, ends: Float): Float {
        var cov = 0f; var m = 0; var prevL = -1; var ideal = 0f
        for (i in 0 until len) {
            val l = lex.letter(id, i)
            if (l == prevL) continue
            val d = dKey[l]
            if (d > missLimit2) return Float.NaN
            if (prevL >= 0) ideal += keyDist[prevL * 26 + l]
            prevL = l
            cov += if (d < p.visitCap) d else p.visitCap
            m++
        }
        if (m < 2) return Float.NaN
        return cov / m + p.quickEnds * ends * 0.5f + p.quickLen * lengthPriceOf(ideal) - p.quickPrior * lex.logProb(id)
    }

    /** R65: of the words in the heap, the [GlideParams.keep] whose letters the path met best IN ORDER (the rest of the score as in [quickWithLength]). */
    private fun keepInOrder(lexicons: List<GlideLexicon>) {
        val count = heapN; heapCap = p.keep
        if (count <= p.keep) return
        val lexOf = heapLex.copyOf(count); val idOf = heapId.copyOf(count)
        heapN = 0
        for (h in 0 until count) {
            val lex = lexicons[lexOf[h]]; val id = idOf[h]; val len = lex.length(id)
            java.util.Arrays.fill(orderRow, 0f)
            var prevL = -1; var ideal = 0f; val first = lex.letter(id, 0); var last = first; var m = 0
            for (i in 0 until len) {
                val l = lex.letter(id, i)
                if (l == prevL) continue
                if (prevL >= 0) ideal += keyDist[prevL * 26 + l]
                prevL = l; last = l; m++
                var best = Float.MAX_VALUE; val at = l * ORDER_CUTS
                for (c in 0 until ORDER_CUTS) { if (orderRow[c] < best) best = orderRow[c]; orderRow[c] = best + cuts[at + c] }
            }
            var cov = Float.MAX_VALUE
            for (c in 0 until ORDER_CUTS) if (orderRow[c] < cov) cov = orderRow[c]
            val score = cov / m + p.quickEnds * (startD[first] + endD[last]) * 0.5f + p.quickLen * lengthPriceOf(ideal) - p.quickPrior * lex.logProb(id)
            if (heapN < heapCap) heapPush(score, lexOf[h], id) else if (score < heapScore[0]) heapReplaceTop(score, lexOf[h], id)
        }
    }

    /**
     * The words this person has drawn before get a place among the survivors of the quick pass whatever their score (AX1): a sloppy habit moves the path off the word's letters, the quick pass ranks
     * thousands of words by how well they cover it, and the word the person writes every day can fall just below the 200 it keeps. Only words whose first and last letter are where the finger went down and
     * lifted, and whose letters were all visited (the same checks as the quick pass), and only when the memory has a shape of the word that looks like THIS glide.
     */
    private fun injectRemembered(lexicons: List<GlideLexicon>, startD: FloatArray, endD: FloatArray) {
        val pm = personal?.patterns ?: return
        val print = lastPrint ?: return
        if (p.patGain <= 0f || pm.isEmpty) return
        for (w in pm.words()) {
            val f = w[0] - 'a'; val l = w[w.length - 1] - 'a'
            if (f !in 0..25 || l !in 0..25 || startD[f] > p.endReach2 || endD[l] > p.endReach2) continue
            if (pm.evidence(w, print) < INJECT_MIN) continue
            for ((li, lex) in lexicons.withIndex()) {
                val id = lex.idOf(w)
                if (id < 0) continue
                var there = false
                for (h in 0 until heapN) if (heapLex[h] == li && heapId[h] == id) { there = true; break }
                if (there) break
                val score = quickScore(lex, id, startD[f] + endD[l])
                if (score.isNaN()) break
                if (heapN >= p.keep + MAX_INJECT) return // room for this many extra, no more
                heapPush(score, li, id); injected.add(w)
                break
            }
        }
    }

    // R56: the quick pass with helpers. The scores of every word of every bucket the finger can reach are worked out by the gang into one array, in the order the one-thread loop visits the words; then
    // this thread feeds them to the heap in that order, exactly as [quick] does: the same survivors in the same places of the heap (DecodeDigestLab).
    private var qLex = IntArray(26 * 26 * 2); private var qF = IntArray(26 * 26 * 2); private var qL = IntArray(26 * 26 * 2)
    private var qStart = IntArray(26 * 26 * 2 + 1); private var qBuckets = 0
    private var qScores = FloatArray(0)
    private var qLexicons: List<GlideLexicon> = emptyList()

    private val quickJob = Gang.Job { part, _ ->
        val total = qStart[qBuckets]
        val lo = part * QUICK_PER_PART; val hi = Math.min(lo + QUICK_PER_PART, total)
        if (stopped) return@Job
        // the bucket that holds word [lo] of the flat order
        var b = java.util.Arrays.binarySearch(qStart, 0, qBuckets + 1, lo).let { if (it >= 0) it else -it - 2 }
        while (b < qBuckets - 1 && qStart[b + 1] <= lo) b++
        var pos = lo
        while (pos < hi) {
            val lex = qLexicons[qLex[b]]; val f = qF[b]; val l = qL[b]
            val ids = lex.bucket(f, l)
            val ends = startD[f] + endD[l]
            val end = Math.min(hi, qStart[b + 1])
            for (k in pos - qStart[b] until end - qStart[b]) qScores[qStart[b] + k] = quickScore(lex, ids[k], ends)
            pos = end; b++
        }
    }

    /** The quick pass shared by [g]; false when a stop came in the middle. */
    private fun quickShared(lexicons: List<GlideLexicon>, reach2: Float, g: Gang): Boolean {
        val most = lexicons.size * 26 * 26
        if (qLex.size < most) { qLex = IntArray(most); qF = IntArray(most); qL = IntArray(most); qStart = IntArray(most + 1) }
        var nb = 0; var total = 0
        for ((li, lex) in lexicons.withIndex()) for (f in 0 until 26) {
            if (startD[f] > reach2) continue
            for (l in 0 until 26) {
                if (endD[l] > reach2) continue
                val size = lex.bucket(f, l).size
                if (size == 0) continue
                qLex[nb] = li; qF[nb] = f; qL[nb] = l; qStart[nb] = total; total += size; nb++
            }
        }
        qStart[nb] = total; qBuckets = nb
        if (qScores.size < total) qScores = FloatArray(total + total / 4)
        qLexicons = lexicons
        try { g.run((total + QUICK_PER_PART - 1) / QUICK_PER_PART, quickJob) } finally { qLexicons = emptyList() }
        if (stopped) return false
        var pos = 0
        for (b in 0 until nb) {
            val li = qLex[b]; val ids = lexicons[li].bucket(qF[b], qL[b])
            for (id in ids) {
                val score = qScores[pos++]
                if (score.isNaN()) continue
                if (heapN < heapCap) { heapPush(score, li, id) }
                else if (score < heapScore[0]) { heapReplaceTop(score, li, id) }
            }
        }
        return true
    }

    // a max-heap on the quick score (the worst survivor sits on top and is replaced by a better word)
    private fun heapPush(s: Float, li: Int, id: Int) {
        var i = heapN++
        heapScore[i] = s; heapLex[i] = li; heapId[i] = id
        while (i > 0) { val par = (i - 1) / 2; if (heapScore[par] >= heapScore[i]) break; swap(par, i); i = par }
    }
    private fun heapReplaceTop(s: Float, li: Int, id: Int) {
        heapScore[0] = s; heapLex[0] = li; heapId[0] = id
        var i = 0
        while (true) {
            val l = 2 * i + 1; val r = l + 1; var big = i
            if (l < heapN && heapScore[l] > heapScore[big]) big = l
            if (r < heapN && heapScore[r] > heapScore[big]) big = r
            if (big == i) break
            swap(big, i); i = big
        }
    }
    private fun swap(a: Int, b: Int) {
        val s = heapScore[a]; heapScore[a] = heapScore[b]; heapScore[b] = s
        val l = heapLex[a]; heapLex[a] = heapLex[b]; heapLex[b] = l
        val d = heapId[a]; heapId[a] = heapId[b]; heapId[b] = d
    }

    // ------------------------------------------------------------------ careful pass

    /** R55: [qx]/[qy] are about to change: every table worked out from the old path is stale. */
    private fun pathChanged() { pathVersion++ }

    /**
     * R56: everything the careful look at ONE word writes while it works (the path as judged, the DP rows, the tables of the path, where each letter landed): one set per thread that judges words,
     * the decoding thread's own ([judge]) and one for each helper of the [gang]. Every set works the numbers out with the same steps, so which thread judged a word never changes its cost.
     */
    // R57 (audit R3-04): the tables of the path as drawn that every word's first look reads (see [Judge]): how far each step is from each key, and the sums along the path for each letter
    // pair. One copy per decoder (they were one per thread: 4 x about 135 KB). Made lazily by the decoding thread, or before a shared first look for every pair its survivors need.
    private val visitTab = FloatArray(26 * n); private var visitStamp = -1
    private var segCache: FloatArray? = null                                    // 26 x 26 rows of n + 1 prefix sums (about 130 KB), made at the first careful pass
    private val segStamp = IntArray(26 * 26) { -1 }
    /** True while the gang's threads judge the survivors: the tables above are read, never written (see [prepareTables]). */
    @Volatile private var tablesReadOnly = false

    private inner class Judge {
        val wx = FloatArray(n); val wy = FloatArray(n)     // the path as judged (moved a bit more for the second look)
        /** R55: [wx]/[wy] hold the path as drawn for this [pathVersion] (copied from it); -1: moved for a second look, or not set yet. */
        var workAt = -1
        // scratch for the careful pass: prefix sums of squared distance to each segment, two DP rows, the choices
        val pre = FloatArray(MAX_LETTERS * (n + 1))
        // R55 (audit S1): in the first look of the careful pass the path is not moved, so how far each step is from each key, and the sums along the path for one letter PAIR, are the same for every
        // one of the ~400 words judged: worked out once per path (lazily, per pair), not once per word. The same expressions on the same numbers: every cost is the same to the bit (DecodeDigestLab).
        // The second look moves the path and computes as before.
        // R57 (audit R3-04): those tables are the decoder's ([visitTab], [segCache]), one copy for all the judges, not one per thread: the same numbers whichever thread worked them out
        val segBase = IntArray(MAX_LETTERS)
        var fPrev = FloatArray(n); var fCur = FloatArray(n)
        val from = IntArray(MAX_LETTERS * n)
        val assign = IntArray(MAX_LETTERS)
        val letters = IntArray(MAX_LETTERS)
        var mCount = 0
        // R53: how far the path sat off the letters of the word the last [careful] judged (valid when [cOffOk]): the second look starts from it rather than judging the word a second time
        var cOffX = 0f; var cOffY = 0f; var cOffOk = false
        var mo0 = 0f; var mo1 = 0f

        /** Puts the letters of word [id] (a letter that repeats counts once) into [letters]; false when there are fewer than two. */
        fun loadLetters(lex: GlideLexicon, id: Int): Boolean {
            val len = lex.length(id)
            if (len > MAX_LETTERS) return false
            var m = 0; var prevL = -1
            for (i in 0 until len) { val l = lex.letter(id, i); if (l != prevL) { letters[m++] = l; prevL = l } }
            mCount = m
            return m >= 2
        }

        fun setWork(dx: Float, dy: Float) { workAt = -1; for (i in 0 until n) { wx[i] = qx[i] - dx; wy[i] = qy[i] - dy } }

        /** R55: [setWork] (0, 0), done once per path rather than once per word: [wx]/[wy] already hold exactly that when [workAt] is this path's version. */
        fun setWorkAtPath() { if (workAt == pathVersion) return; setWork(0f, 0f); workAt = pathVersion }

        /** The cost of the path as the word [id] (first look: the path as drawn). */
        fun careful(lex: GlideLexicon, id: Int): Float {
            cOffOk = false
            if (!loadLetters(lex, id)) return Float.MAX_VALUE / 8
            setWorkAtPath()
            val c = dp(mCount)
            if (c >= Float.MAX_VALUE / 8) return c
            meanOffset(mCount); cOffX = mo0; cOffY = mo1; cOffOk = true
            return c + lengthCost() + letterCost()
        }

        /** R29: the price of the freedom of every letter beyond the second ([GlideParams.letterW]). Call after [loadLetters]. */
        fun letterCost(): Float = if (p.letterW > 0f && mCount > 2) p.letterW * (mCount - 2) else 0f

        /**
         * R23c: what the length of the gesture says against the length of the ideal path through the letters in [letters] (call after [loadLetters]): z squared / 2 of how far the ratio is from what a finger draws, priced by
         * [GlideParams.lengthW]. "there" is 2 key widths longer than "the": a gesture of "the" is too short for it.
         */
        fun lengthCost(): Float {
            if (p.lengthW <= 0f || mCount < 2 || gestureLen <= 0f) return 0f
            var ideal = 0f
            for (j in 1 until mCount) ideal += keyDist[letters[j - 1] * 26 + letters[j]]
            if (ideal < 0.5f) return 0f
            val d = Math.log((gestureLen / (ideal * p.lengthExpect)).toDouble()).toFloat()
            val z = if (d < 0f) d / p.lengthSigmaLow else d / p.lengthSigmaHigh
            return Math.min(p.lengthCap, p.lengthW * 0.5f * z * z)
        }

        /** The second look: move the whole path by [GlideParams.biasGain] of how far it sat off the word's letters, and judge again (the better of the two, with the move charged). */
        fun refine(lex: GlideLexicon, id: Int, cost1: Float): Float {
            if (!loadLetters(lex, id)) return cost1
            setWorkAtPath()
            if (dp(mCount) >= Float.MAX_VALUE / 8) return cost1
            meanOffset(mCount)
            return refineFrom(lex, id, cost1, true, mo0, mo1)
        }

        /** [refine] when the first look already measured how far the path sat off the word ([ok], [ox], [oy]: what [careful] left), so the word is not judged a second time to learn it. */
        fun refineFrom(lex: GlideLexicon, id: Int, cost1: Float, ok: Boolean, ox: Float, oy: Float): Float {
            if (!ok || !loadLetters(lex, id)) return cost1
            val mx = ox * p.biasGain; val my = oy * p.biasGain
            setWork(mx, my)
            val c2 = dp(mCount) + p.biasW * (mx * mx + my * my) * mCount + lengthCost() + letterCost()
            return if (c2 < cost1) c2 else cost1
        }

        /** Mean (x, y) of the judged path's points minus the letters they were assigned to, in the last [dp], into ([mo0], [mo1]). */
        fun meanOffset(m: Int) {
            var sx = 0f; var sy = 0f
            for (j in 0 until m) { val i = assign[j]; sx += wx[i] - kx[letters[j]]; sy += wy[i] - ky[letters[j]] }
            mo0 = sx / m; mo1 = sy / m
        }

        /** The decoder's [visitTab] for the path in [wx]/[wy] (call after [setWorkAtPath]). */
        fun fillVisitTab() { for (k in 0 until 26) for (i in 0 until n) visitTab[k * n + i] = visit(k, i) }

        fun visit(k: Int, i: Int): Float { val d = d2(wx[i] - kx[k], wy[i] - ky[k]); return if (d < p.visitCap) d else p.visitCap }

        /** The prefix sums of the squared distance of every step of [wx]/[wy] to the straight segment from key [la] to key [lb], into [out] from [base] (n + 1 values, the first 0). */
        fun segmentRow(out: FloatArray, base: Int, la: Int, lb: Int) {
            val ax = kx[la]; val ay = ky[la]; val bx = kx[lb]; val by = ky[lb]
            val vx = bx - ax; val vy = by - ay; val vv = vx * vx + vy * vy
            out[base] = 0f
            for (i in 0 until n) {
                var t = if (vv > 0f) ((wx[i] - ax) * vx + (wy[i] - ay) * vy) / vv else 0f
                if (t < 0f) t = 0f else if (t > 1f) t = 1f
                val dx = wx[i] - (ax + vx * t); val dy = wy[i] - (ay + vy * t)
                out[base + i + 1] = out[base + i] + dx * dx + dy * dy
            }
        }

        /**
         * The best way to put the [m] letters on the path, in order: letter j at step i_j, the first at the start and the last at the end, minimising how far each step is from its letter plus how far
         * the path strays from the straight line between two neighbouring letters. Fills [assign]; returns the cost.
         */
        fun dp(m: Int): Float {
            val n = n                                                       // (R56: the hot numbers in locals: the same values, so the same sums)
            val shapeW = p.shapeW
            val shapeScale = gestureLen / n // every step stands for this many pitches of path
            // squared distance of every step to each straight segment between two letters, as prefix sums (R55: on the path as drawn, one row per letter pair and path, shared by every word)
            val version = pathVersion
            val atPath = workAt == version
            // R57 (audit R3-04): while the gang shares the first look the decoder's tables are only read ([tablesReadOnly]: every row the survivors need was made before); a row that is
            // somehow missing is worked out into this judge's own scratch instead, with the same steps (the same numbers), so no two threads ever write a table
            val ro = tablesReadOnly
            var sp: FloatArray = pre
            var cached = false
            if (atPath) {
                var sc = segCache
                if (sc == null && !ro) { sc = FloatArray(26 * 26 * (n + 1)); segCache = sc }
                if (sc != null) {
                    cached = true
                    for (j in 0 until m - 1) {
                        val pair = letters[j] * 26 + letters[j + 1]
                        val base = pair * (n + 1)
                        if (segStamp[pair] != version) { if (ro) { cached = false; break }; segmentRow(sc, base, letters[j], letters[j + 1]); segStamp[pair] = version }
                        segBase[j] = base
                    }
                    if (cached) sp = sc
                }
                if (visitStamp != version && !ro) { fillVisitTab(); visitStamp = version }
            }
            if (!cached) for (j in 0 until m - 1) { val base = j * (n + 1); segmentRow(pre, base, letters[j], letters[j + 1]); segBase[j] = base }
            val useVt = atPath && visitStamp == version
            val vt = visitTab
            val from = from
            val inf = Float.MAX_VALUE / 4
            val k0 = letters[0]
            var fPrev = fPrev; var fCur = fCur
            val slack = p.slack
            for (i in 0 until n) fPrev[i] = if (i <= slack) p.endW * (if (useVt) vt[k0 * n + i] else visit(k0, i)) else inf
            for (j in 1 until m) {
                val kj = letters[j]
                val last = j == m - 1
                val w = if (last) p.endW else 1f
                val base = segBase[j - 1]
                // R57 (audit R3-09): the same sums with less looking: the steps a letter cannot sit on are set first; after the first letter only its first [slack] + 1 steps are reachable, so
                // the steps beyond them (all unreachable: skipped before too) are not visited; the row's numbers that do not change with [a] are read once
                val fromRow = j * n; val vtRow = kj * n
                val iStart = if (last) Math.max(j, n - 1 - slack) else j
                for (i in 0 until Math.min(iStart, n)) { fCur[i] = inf; from[fromRow + i] = -1 }
                val aCap = if (j == 1) slack + 1 else n
                for (i in iStart until n) {
                    var best = inf; var arg = -1
                    val spI = sp[base + i]
                    val aEnd = if (i < aCap) i else aCap
                    for (a in j - 1 until aEnd) {
                        val fa = fPrev[a]
                        if (fa >= inf) continue
                        val c = fa + shapeW * (spI - sp[base + a]) * shapeScale
                        if (c < best) { best = c; arg = a }
                    }
                    from[fromRow + i] = arg
                    fCur[i] = if (best >= inf) inf else best + w * (if (useVt) vt[vtRow + i] else visit(kj, i))
                }
                val t = fPrev; fPrev = fCur; fCur = t
            }
            this.fPrev = fPrev; this.fCur = fCur
            var best = inf; var bi = -1
            for (i in 0 until n) if (fPrev[i] < best) { best = fPrev[i]; bi = i }
            if (bi < 0) return inf
            var cur = bi
            for (j in m - 1 downTo 0) { assign[j] = cur; if (j > 0) cur = from[j * n + cur] }
            return best
        }
    }

    /** The decoding thread's own judge (worker 0 of the [gang]; every look outside the shared careful pass uses it). */
    private val judge = Judge()
    /** R56: one judge per worker of the [gang] (index = worker; 0 is [judge]), the helpers' made at the first shared pass. */
    private var judges: Array<Judge> = arrayOf(judge)

    /**
     * R56: the threads that share the careful look at the survivors (owner 2026-12-11: speed over battery). Null, or a gang without helpers: this thread alone, as before. The same answers either way:
     * every word is judged by one thread with its own scratch, and everything that depends on the order of the words runs afterwards on this thread, in the old order. Set by whoever owns the decoder.
     */
    @Volatile var gang: Gang? = null

    /**
     * R56: set from any thread to make a decode under way on this decoder give up soon (within a few words) with an empty answer: a live guess whose glide has ended would only take a core from the
     * real decode. The owner clears it before the next decode; while it is false nothing changes.
     */
    @Volatile var stopped = false

    // what the shared jobs read and write (set on the decoding thread before the job, read by the workers; the gang's hand-over makes them visible)
    private var jLex: List<GlideLexicon> = emptyList()
    private var jCosts = FloatArray(0); private var jOffOk = BooleanArray(0); private var jOffX = FloatArray(0); private var jOffY = FloatArray(0)
    private var jOrder = IntArray(0); private var jCount = 0

    private val carefulJob = Gang.Job { part, worker ->
        val j = judges[worker]
        val hi = Math.min((part + 1) * WORDS_PER_PART, jCount)
        for (h in part * WORDS_PER_PART until hi) {
            if (stopped) return@Job                                                         // (the pass gives up right after: what is left unjudged is never read)
            jCosts[h] = j.careful(jLex[heapLex[h]], heapId[h])
            jOffOk[h] = j.cOffOk; jOffX[h] = j.cOffX; jOffY[h] = j.cOffY
        }
    }

    private val refineJob = Gang.Job { part, worker ->
        val j = judges[worker]
        val hi = Math.min((part + 1) * REFINES_PER_PART, jOrder.size)
        for (k in part * REFINES_PER_PART until hi) { val h = jOrder[k]; jCosts[h] = j.refineFrom(jLex[heapLex[h]], heapId[h], jCosts[h], jOffOk[h], jOffX[h], jOffY[h]) }
    }

    /** Runs [job] over [count] items, [per] to a part: on the [gang] when there is one with helpers, else on this thread (worker 0) in order. [before] runs first when the job is shared. */
    private fun share(count: Int, per: Int, job: Gang.Job, before: (() -> Unit)? = null) {
        val parts = (count + per - 1) / per
        val g = gang
        if (g == null || g.helpers == 0 || parts < 2) { for (i in 0 until parts) job.part(i, 0); return }
        if (judges.size < g.workers) { val old = judges; judges = Array(g.workers) { if (it < old.size) old[it] else Judge() } }
        before?.invoke()
        g.run(parts, job)
    }

    /**
     * R57 (audit R3-04): before the gang shares the first look, the decoding thread makes every table row the survivors will read (each letter pair once, not once per thread), so the helpers
     * only read them. The same rows with the same steps as the lazy way: the same costs to the bit (DecodeDigestLab).
     */
    private fun prepareTables(lexicons: List<GlideLexicon>) {
        val j = judge
        j.setWorkAtPath()
        val version = pathVersion
        if (visitStamp != version) { j.fillVisitTab(); visitStamp = version }
        val sc = segCache ?: FloatArray(26 * 26 * (n + 1)).also { segCache = it }
        for (h in 0 until heapN) {
            if (!j.loadLetters(lexicons[heapLex[h]], heapId[h])) continue
            for (k in 0 until j.mCount - 1) {
                val a = j.letters[k]; val b = j.letters[k + 1]; val pair = a * 26 + b
                if (segStamp[pair] != version) { j.segmentRow(sc, pair * (n + 1), a, b); segStamp[pair] = version }
            }
        }
        tablesReadOnly = true
    }

    /** The first look at the [heapN] survivors: [costs] and how far the path sat off each one (the second look starts from it). Shared by the [gang]. */
    private fun judgeSurvivors(lexicons: List<GlideLexicon>, costs: FloatArray, offOk: BooleanArray, offX: FloatArray, offY: FloatArray) {
        jLex = lexicons; jCosts = costs; jOffOk = offOk; jOffX = offX; jOffY = offY; jCount = heapN
        try { share(heapN, WORDS_PER_PART, carefulJob) { prepareTables(lexicons) } } finally { tablesReadOnly = false; jLex = emptyList() }
    }

    /** The second look at the survivors in [order] (their [costs] replaced by the better of the two looks). Shared by the [gang]. */
    private fun judgeAgain(lexicons: List<GlideLexicon>, order: IntArray, costs: FloatArray, offOk: BooleanArray, offX: FloatArray, offY: FloatArray) {
        jLex = lexicons; jCosts = costs; jOffOk = offOk; jOffX = offX; jOffY = offY; jOrder = order
        try { share(order.size, REFINES_PER_PART, refineJob) } finally { jLex = emptyList(); jOrder = IntArray(0) }
    }

    // ------------------------------------------------------------------ the language

    private fun prevIds(lexicons: List<GlideLexicon>, prev: String?): IntArray {
        val ids = IntArray(lexicons.size) { -1 }
        if (prev.isNullOrEmpty()) return ids
        for (i in lexicons.indices) ids[i] = lexicons[i].idOf(prev)
        return ids
    }

    /** R29: ln of [word]'s share in [lex] alone (no personal use, no pair); a word the list does not have counts as very rare (-20). */
    fun staticLn(lex: GlideLexicon, word: String): Float { val id = lex.idOf(word); return if (id < 0) -20f else lex.logProb(id) }

    /**
     * R26a: ln P([next] | [cand] as the word before it), in the decoder's own terms (the word's share, the pair's share, the person's own pairs and the three-word phrase with [candPrev]
     * before [cand]). NaN when [next] is in none of the lists. Reads only the lists and the personal model: safe to call between decodes.
     */
    fun nextLnProb(lexicons: List<GlideLexicon>, cand: String, next: String, candPrev: String? = null): Float {
        for (lx in lexicons) {
            val nid = lx.idOf(next); if (nid < 0) continue
            return prior(lx, nid, lx.idOf(cand), cand, candPrev, if (candPrev.isNullOrEmpty()) -1 else lx.idOf(candPrev))
        }
        return Float.NaN
    }

    /**
     * ln P(word | the word before): the word's own share (plus what the person's own use adds), mixed with the pair's share when the pair is known (the shipped list's, and the person's own pairs
     * weighted by how often the person wrote something after that word).
     */
    private fun prior(lex: GlideLexicon, id: Int, prevId: Int, prevText: String?, prev2Text: String? = null, prev2Id: Int = -1, textHint: String? = null, ctxLam: Float = Float.NaN, ctxLt: Float = Float.NaN): Float {
        val withPersonal = priorCore(lex, id, prevId, prevText, prev2Text, prev2Id, true, textHint, ctxLam, ctxLt)
        val pm = personal?.takeIf { !it.isEmpty } ?: return withPersonal
        if (p.learnCapBase < 0f || !lex.isShipped) return withPersonal
        val e = pm.evidenceFor(textHint ?: lex.text(id), prevText, prev2Text)
        if (e <= 0f) return withPersonal                                   // nothing learned about this word here (the pair's trust can only lower it a little)
        val clean = priorCore(lex, id, prevId, prevText, prev2Text, prev2Id, false)
        return Math.min(withPersonal, clean + p.learnCapBase + p.learnCapPerLn * Math.log(1.0 + e).toFloat())      // R45: learning is bounded by the evidence (see [GlideParams.learnCapBase])
    }

    /** R45: ln P(word | the words before it) from the shipped lists ALONE (nothing the person wrote), in the decoder's own terms; -20 for a word the first list does not have. */
    fun cleanPrior(lexicons: List<GlideLexicon>, word: String, prev: String?, prev2: String? = null): Float {
        for (lx in lexicons) {
            val id = lx.idOf(word); if (id < 0) continue
            val prevId = if (prev.isNullOrEmpty()) -1 else lx.idOf(prev)
            val prev2Id = if (prev2.isNullOrEmpty()) -1 else lx.idOf(prev2)
            return priorCore(lx, id, prevId, prev, prev2, prev2Id, false)
        }
        return -20f
    }

    /**
     * [ctxLam] / [ctxLt]: the person's trust in their own pairs after [prevText] and triples after [prev2Text] [prevText] when the caller already looked them up for exactly these words (R54: once per careful
     * pass; R55: handed down, never kept in a field); NaN = look them up here.
     */
    private fun priorCore(lex: GlideLexicon, id: Int, prevId: Int, prevText: String?, prev2Text: String?, prev2Id: Int, withPersonal: Boolean, textHint: String? = null, ctxLam: Float = Float.NaN, ctxLt: Float = Float.NaN): Float {
        val pm = if (withPersonal) personal?.takeIf { !it.isEmpty } else null
        var pu = Math.exp(lex.logProb(id).toDouble())
        var text: String? = textHint
        var puPersonal = 0.0
        if (pm != null) { if (text == null) text = lex.text(id); puPersonal = pm.unigramMass(text, lex.totalCount()) + pm.recentMass(text, lex.totalCount()) }
        var pb = 0.0
        var known = false
        val lm = lex.context
        if (lm != null && !prevText.isNullOrEmpty() && lm.known(id)) {
            // R42-5: the language model over the list's ids (two words of context, back-off) replaces what the shipped list says (the word's share and its pair); what the person wrote stays on top, so with nothing learned
            // the prior is exactly the model's
            val c1 = if (prevId >= 0 && lm.known(prevId)) prevId else -1
            val c2 = if (prev2Text.isNullOrEmpty()) lm.start else if (prev2Id >= 0 && lm.known(prev2Id)) prev2Id else -1
            pu = Math.exp(lm.lnProb(c2, c1, id).toDouble()); pb = pu; known = true
        } else if (atStart && lm != null && prevText.isNullOrEmpty() && lm.known(id)) {
            // R66: no word before because a sentence begins: what the language model says sentences begin with ("I'm", "do", "it's") has a say. A small one: with more of it real swipes of other words got worse (research/R66-sentence-start.md)
            pu = (1.0 - START_MIX) * pu + START_MIX * Math.exp(lm.lnProb(-1, lm.start, id).toDouble())
            // R69: and so have the words this person begins with; nothing learned: nothing changes
            if (pm != null) { val w = text ?: lex.text(id); val s = pm.startShare(w); if (s > 0f) pu = (1.0 - MY_START_MIX) * pu + MY_START_MIX * s }
        } else if (prevId >= 0) {
            val b = lex.bigramLogProb(prevId, id); known = true
            if (!b.isNaN()) pb = Math.exp(b.toDouble())
            else { val cm = classModel; if (cm != null && cm.size == lex.size) pb = cm.prob(prevId, id, pu + puPersonal) }    // R27b: the exact pair is not in the list: the word CLASSES still say how well this word follows that one
        }
        pu += puPersonal
        if (pm != null && prevText != null) {
            val lam = if (!ctxLam.isNaN()) ctxLam else pm.pairWeight(prevText)
            if (lam > 0f) { val w = text ?: lex.text(id); pb = (1.0 - lam) * pb + lam * pm.pairProb(prevText, w); known = true }
            if (prev2Text != null) { // the last TWO words: what the person wrote after this pair before
                val lt = if (!ctxLt.isNaN()) ctxLt else pm.tripleWeight(prev2Text, prevText)
                if (lt > 0f) { val w = text ?: lex.text(id); pb = (1.0 - lt) * pb + lt * pm.tripleProb(prev2Text, prevText, w); known = true }
            }
        }
        if (!known) return Math.log(pu).toFloat()
        return Math.log((1.0 - p.bigramMix) * pu + p.bigramMix * pb).toFloat()
    }

    /** R42-5: ln of the word's plain frequency in [lex] plus what the person wrote of it, no context: what "rare" is judged on when [GlideParams.rareByUnigram] is set. */
    private fun unigramPrior(lex: GlideLexicon, id: Int, textHint: String? = null): Float {
        var pu = Math.exp(lex.logProb(id).toDouble())
        val pm = personal?.takeIf { !it.isEmpty }
        if (pm != null) { val t = textHint ?: lex.text(id); pu += pm.unigramMass(t, lex.totalCount()) + pm.recentMass(t, lex.totalCount()) }
        return Math.log(pu).toFloat()
    }

    /**
     * What this person's glides looked like before (AX1): every candidate whose remembered shapes look like this glide gets a lift that grows with how often they were confirmed and how close this
     * one is; a word nobody ever drew like this gets nothing, so it can only lose to the words the person actually means by this shape.
     */
    private fun applyPatterns(out: ArrayList<GlideCandidate>) {
        val pm = personal?.patterns ?: return
        val print = lastPrint ?: return
        if (p.patGain <= 0f || out.isEmpty() || pm.isEmpty) return
        var bestPer = Float.MAX_VALUE
        for (c in out) if (c.perLetter < bestPer) bestPer = c.perLetter
        // the word that would have come first without the memory: the best of the candidates the quick pass found by itself
        val firstBefore = out.firstOrNull { injected.isEmpty() || it.text !in injected }?.text ?: out[0].text
        var changed = false
        for (i in out.indices) {
            val c = out[i]
            if (c.perLetter - bestPer > p.patMaxGap) continue
            val e = pm.evidence(c.text, print)
            if (e < 0.05f) continue
            val lift = Math.min(p.patCap, p.patGain * Math.log(1.0 + e).toFloat())
            out[i] = GlideCandidate(c.text, c.score + lift, c.cost, c.prior, c.letters); changed = true
        }
        if (changed) out.sortByDescending { it.score }
        lastPatternLifted = changed || injected.isNotEmpty()
        lastPatternFlipped = out[0].text != firstBefore
    }

    /**
     * What the person corrected before (AV2): when the best word is one the keyboard got wrong for them earlier and the word they then meant is among the other candidates, that word gets a lift
     * of [GlideParams.confGain] times ln(1 + how often). Only the pair "guessed the first, meant the second" counts, so one correction never makes a common word worse everywhere.
     */
    private fun applyCorrections(out: ArrayList<GlideCandidate>) {
        val pm = personal ?: return
        if (p.confGain <= 0f || out.size < 2 || pm.confusionCount == 0) return
        val first = out[0]
        var changed = false
        for (i in 1 until out.size) {
            val c = out[i]
            if (c.perLetter - first.perLetter > p.confMaxGap) continue // the path fits this word clearly worse: a habit does not overrule the finger
            val n = pm.confusionWeight(first.text, c.text)
            if (n > 0f) {
                val lift = Math.min(p.confCap, p.confGain * Math.log(1.0 + n).toFloat())
                out[i] = GlideCandidate(c.text, c.score + lift, c.cost, c.prior, c.letters); changed = true
            }
        }
        if (changed) out.sortByDescending { it.score }
    }

    companion object {
        const val MAX_LETTERS = 24
        /** R66: how much of the first word of a sentence is judged by what sentences begin with (the rest by the word's plain frequency). */
        const val START_MIX = 0.25
        /** R69: how much of it is then judged by what this person begins sentences with. */
        const val MY_START_MIX = 0.15
        /** At most this many remembered words are added to the careful pass on top of the survivors of the quick pass. */
        const val MAX_INJECT = 48
        /** R65: the pieces the path is cut into for the in-order look, and the steps of the first look's length price (eighths of a key width, up to 48 key widths of straight line). */
        const val ORDER_CUTS = 12
        private const val LEN_PER_PITCH = 8f
        private const val LEN_STEPS = 384
        /** R56: survivors judged per part of the shared careful pass (about 50 parts for the 400 kept: small enough that four threads finish together). */
        private const val WORDS_PER_PART = 8
        /** R56: words per part of the shared second look (40 words: 10 parts). */
        private const val REFINES_PER_PART = 4
        /** R56: words scored per part of the shared quick pass (tens of thousands of words: a few dozen parts). */
        private const val QUICK_PER_PART = 2048
        /** A remembered word is put among the survivors of the quick pass when its shapes look like the glide at least this much (confirmations x closeness). */
        const val INJECT_MIN = 0.3f
        /** The learned habit never moves a path by more than this many pitches. */
        const val MAX_BIAS = 0.6f
    }
}
