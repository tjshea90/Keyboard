package app.kestrel.core.input.glide

/**
 * R30 / R46: the trained swipe network (the official FUTO stack, [FutoStack]) as a SECOND OPINION on the shipped decoder's answer.
 *
 * The shipped decoder gives its best words with a score (higher = better; its geometric cost, the language prior, what this person has taught it). The network reads the SAME touch path and says how
 * likely each of those words is as a path (a CTC log-likelihood, [Ctc]). The hybrid is FUTO's own word score added to the shipped one: `score + weight * (logP / letters^gamma + bonus * letters)`:
 * their equation 3 (the likelihood per letter^gamma, plus about one nat for every letter, so that a short word that fits the path less well does not beat the longer word the finger meant).
 * Measured on 6 036 real swipes of three disjoint sets (research/R46-futo-official-model.md): first choice 90.2 % without the network, 94.7 % with it (the glides it is asked on), and "short word read
 * as a much longer one" cut by about two thirds, while the network alone is only as good as the shipped decoder: it is the two views together that win.
 *
 * It only runs when the shipped answer is NOT clearly ahead ([gate]: first score minus second score below it): about every second glide, which keeps nearly the whole gain (measured: 94.7 % asked
 * on 47 % of glides, 94.8 % asked on all) and halves the cost on a slow tablet. Not thread safe (the network keeps scratch buffers): one engine thread uses one instance.
 *
 * The path is handed to the network on the box round the 26 letter keys (the canvas the network was trained on is a keyboard's letter area, normalised to 0..1 on both axes).
 */
class ShapeRescorer(
    private val net: EmissionNet, keys: GlideKeys,
    private val weight: Float = (net as? FutoStack)?.suggestedWeight ?: DEFAULT_WEIGHT,
    private val gate: Float = DEFAULT_GATE, private val gamma: Float = DEFAULT_GAMMA, private val bonus: Float = DEFAULT_BONUS,
) {
    private val left: Float; private val top: Float; private val w: Float; private val h: Float
    private val keyXY = FloatArray(52)
    private val lenPow = FloatArray(MAX_LEN + 1) { if (it == 0) 1f else Math.pow(it.toDouble(), gamma.toDouble()).toFloat() }

    init {
        left = keys.cx.min() - keys.keyW / 2f; top = keys.cy.min() - keys.keyH / 2f
        w = keys.cx.max() + keys.keyW / 2f - left; h = keys.cy.max() + keys.keyH / 2f - top
        require(w > 0f && h > 0f) { "the letter keys have no area" }
        for (k in 0 until 26) { keyXY[2 * k] = (keys.cx[k] - left) / w; keyXY[2 * k + 1] = (keys.cy[k] - top) / h }
    }

    /** [candidates] in the order the network left them (best first), [ran]: the network was asked at all, [changedFirst]: another word is first now, [millis]: the time it took. */
    class Outcome(val candidates: List<GlideCandidate>, val ran: Boolean, val changedFirst: Boolean, val millis: Long, val terms: FloatArray? = null)

    /** The network's weight as shipped (before this person's [JudgeTrust] scales it). */
    val shippedWeight: Float get() = weight

    /**
     * Re-rank [cands] (the shipped decoder's list, best first) with the path of [count] touch points [xs] / [ys] in view pixels and [ts] in milliseconds (any origin; only the differences count).
     * Returns [cands] unchanged (ran = false) when the shipped answer is clearly ahead, when there are fewer than two words, or when the path carries no usable timing.
     * [scale] multiplies the network's weight (R60: how much this person's glides have shown the network to be worth); [Outcome.terms] holds each word's network term before any weight, in the order of
     * [Outcome.candidates], for that learning.
     */
    fun rescore(xs: FloatArray, ys: FloatArray, ts: FloatArray, count: Int, cands: List<GlideCandidate>, force: Boolean = false, scale: Float = 1f): Outcome {
        val none = Outcome(cands, false, false, 0L)
        if (cands.size < 2 || count < 4 || xs.size < count || ys.size < count || ts.size < count) return none
        if (!force && cands[0].score - cands[1].score >= gate) return none
        val t0 = System.nanoTime()
        val nx = FloatArray(count) { (xs[it] - left) / w }; val ny = FloatArray(count) { (ys[it] - top) / h }
        val tr = net.trajectory(nx, ny, ts, count) ?: return none
        val em = net.emissions(tr, keyXY, 26)
        val frames = net.frames
        val w = weight * scale
        val raw = FloatArray(cands.size)
        val scored = cands.mapIndexed { i, c ->
            val word = letters(c.text)
            val term = if (word.isEmpty()) FLOOR else {
                val lp = Ctc.logP(em, 26, word, frames).coerceAtLeast(FLOOR)
                lp / lenPow[word.size.coerceAtMost(MAX_LEN)] + bonus * word.size
            }
            raw[i] = term
            GlideCandidate(c.text, c.score + w * term, c.cost, c.prior, c.letters)
        }
        val order = scored.indices.sortedByDescending { scored[it].score }          // (stable: equal scores keep the shipped order)
        val out = order.map { scored[it] }
        return Outcome(out, true, out[0].text != cands[0].text, (System.nanoTime() - t0) / 1_000_000, FloatArray(order.size) { raw[order[it]] })
    }

    /** Two passes over a made-up path (a stroke from the left to the right of the keys): the runtime compiles the network's loops on the first one. */
    fun warmUp() {
        val n = 24
        val xs = FloatArray(n) { left + w * it / (n - 1) }; val ys = FloatArray(n) { top + h * (0.2f + 0.6f * it / (n - 1)) }; val ts = FloatArray(n) { it * 16f }
        repeat(2) { rescore(xs, ys, ts, n, listOf(GlideCandidate("a", 1f, 0f, 0f), GlideCandidate("b", 0.9f, 0f, 0f)), force = true) }
    }

    /** The word's letters as key indexes, read the same way the decoder reads them ([GlideLetters.keyOf]: lower-cased, letters only), so "I'm" is scored as i-m and "I" as i, not as m and as nothing. */
    private fun letters(t: String): IntArray {
        var n = 0; for (ch in t) { val c = ch.lowercaseChar(); if (c in 'a'..'z') n++ }
        val a = IntArray(n); var i = 0; for (ch in t) { val c = ch.lowercaseChar(); if (c in 'a'..'z') a[i++] = c - 'a' }
        return a
    }

    companion object {
        /** The weight of the network's term when the network is not the FUTO stack (the bare encoder measured best at 1.0 to 1.4, the refined stack at 1.4 to 2.8: [FutoStack.suggestedWeight]). */
        const val DEFAULT_WEIGHT = 1.2f
        /** Where the shipped first choice is ahead of the second by at least this (score units, about ln) the network is not asked: the measured median of the margin is 3.4, about half of the glides are below 3.5. */
        const val DEFAULT_GATE = 3.5f
        /** FUTO's length normalisation (their published 0.41 to 0.59, a flat optimum between 0.3 and 0.7 on 6 036 real swipes) and bonus per letter (their 0.7 to 1.0, flat between 0.7 and 1.25). */
        const val DEFAULT_GAMMA = 0.5f
        const val DEFAULT_BONUS = 1.0f
        /** A word the network finds (almost) impossible is capped here so one number can never swamp the sum. */
        private const val FLOOR = -300f
        private const val MAX_LEN = 64
    }
}
