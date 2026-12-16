package app.kestrel.core.input.glide

/**
 * R32e (owner 2026-11-24: "make it better at not predicting rare words such as fur or ave when I'm typing common words like for and and"). The last word of the glide pipeline, after the decoder and the trained shape
 * network have ordered their guesses: when the FIRST guess is a word that is hundreds of times rarer than another guess ("ave" at ln -11 against "and" at -4: [GAP] nats) and that other guess fits the finger path almost
 * as well (its score is within [MARGIN] of the first's), the common word goes first. The rare word stays among the guesses, so one tap on the strip still gets it.
 *
 * "Rare" is judged on the contextual prior the decoder already computed ([GlideCandidate.prior]: the word's share in the list, plus what this person has typed and glided of it, mixed with the word before). So a rare word the
 * person really uses (a name, a street) is not rare here, and the guard cannot fight what has been learned. Measured on real swipes (research/R32-punctuation-suggestions.md section 6): on everyday words it mends
 * several glides for each one it spoils; on encyclopaedia text full of names it is about even, which is why the margin is modest.
 */
object CommonGuard {
    /** The first guess must be at least this many nats (ln) less probable than the one that replaces it: about 55 times rarer (R59: was 6, about 400 times; 12,703 real swipes: same first-choice rate, 8 fewer rare-over-common slips). */
    const val GAP = 4f
    /** The replacing guess may trail the first by at most this many score units (at a gap of [AT] nats; see [SLOPE]). */
    const val MARGIN = 3f
    /** R59: the margin grows by this much for every nat of gap beyond [AT] (and shrinks below it): the rarer the first guess is, the less shape evidence the common word needs. 0 = one margin for every gap. */
    const val SLOPE = 0.75f
    /** R59: the gap at which the margin is [MARGIN]. */
    const val AT = 6f
    /** Only the guesses the keyboard keeps (three shown, two more) are looked at. */
    const val DEPTH = 5

    /** [c] best first; the same list, or the same guesses with one common word moved to the front. */
    fun apply(c: List<GlideCandidate>, gap: Float = GAP, margin: Float = MARGIN, slope: Float = SLOPE): List<GlideCandidate> {
        if (c.size < 2) return c
        val first = c[0]
        var pick = -1
        for (j in 1 until minOf(c.size, DEPTH)) {
            val x = c[j]
            val d = x.prior - first.prior
            if (d >= gap && first.score - x.score <= margin + slope * (d - AT) && (pick < 0 || x.score > c[pick].score)) pick = j
        }
        if (pick < 0) return c
        val out = ArrayList<GlideCandidate>(c.size)
        out.add(c[pick])
        for (i in c.indices) if (i != pick) out.add(c[i])
        return out
    }
}

/**
 * R59 (owner 2026-12-16: "consider all the viable ways the keyboard can learn my glide patterns as i type"). The person's own corrections, asked once more AFTER the trained shape network has spoken: when this person has
 * mended the first guess to another guess before (n times, from the strip or by retyping) and that guess trails by at most min([CAP], [GAIN] ln(1 + n)), it goes first. The decoder already lifts corrected words before the
 * network, but the network, which knows nothing of this person, can push the mended word back down; this is the step that keeps a lesson learned. Gboard does the same with its personal models, which rescore the final
 * lattice rather than the first pass. Simulated person typing the same text three times: +0.4 to +0.6 points first choice once learned (research/R59-glide-like-gboard.md).
 */
object CorrectionLift {
    const val GAIN = GlideParams.DEFAULT_CONF_GAIN
    const val CAP = GlideParams.DEFAULT_CONF_CAP

    fun apply(pm: PersonalModel, out: List<GlideCandidate>, gain: Float = GAIN, cap: Float = CAP): List<GlideCandidate> {
        if (out.size < 2 || pm.confusionCount == 0) return out
        val first = out[0]; var pick = -1; var best = 0f
        for (j in 1 until minOf(out.size, CommonGuard.DEPTH)) {
            val n = pm.confusionWeight(first.text, out[j].text); if (n <= 0f) continue
            val lift = Math.min(cap, gain * Math.log(1.0 + n).toFloat())
            val behind = first.score - out[j].score
            if (behind <= lift && lift - behind > best) { best = lift - behind; pick = j }
        }
        return if (pick < 0) out else listOf(out[pick]) + out.filterIndexed { i, _ -> i != pick }
    }
}
