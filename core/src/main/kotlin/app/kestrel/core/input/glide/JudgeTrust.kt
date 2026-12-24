package app.kestrel.core.input.glide

/**
 * R60 (owner 2026-12-16: "make the keyboard learn from my glide typing in real time, so that the more i use it, the more accurate it becomes"): how much THIS person's glides should believe each judge.
 *
 * A glide's words are scored as: the decoder's fit of the path + the word list's (and the person's own) prior x [prior] + the shape network's term x its shipped weight x [net]. Shipped: 1 and 1 for
 * everybody, tuned on many people's swipes. Every time the person settles on a word (keeps it, picks it from the strip, deletes the glide and writes it again) the keyboard knows which word was meant and
 * how far the two weights were from ranking it first, and takes ONE small step (a pairwise logistic step, the standard way to learn a ranking from what people choose): towards trusting the judge that
 * favoured the meant word. A steady pull back to 1 means nothing moves far without steady evidence; a kept word teaches a fifth of a correction (the keyboard chose it, not the person).
 *
 * Measured (research/R60-realtime-glide-learning.md, R60LearnLab): on simulated thumbs unlike the ones the network was trained on it cut the words to fix by about a third; on the real FUTO swipes the
 * learned weights were no better than the shipped ones, and on one long mixed stream a little worse. So the learned weights are only USED while they win: every lesson also asks which weights, the learned or
 * the shipped, would have put the meant word first, and a decaying tally of those disagreements ([edge]) switches the learned weights on ([EDGE_ON]) and off again ([EDGE_OFF]). Until then the keyboard
 * glides exactly as shipped. Learned only where the keyboard learns at all; saved with the personal model; Forget learning resets it.
 */
class JudgeTrust {
    @Volatile var prior = 1f; private set
    @Volatile var net = 1f; private set
    /** Lessons taken (corrections count 1, kept words [KEEP]): for Diagnostics. */
    @Volatile var lessons = 0f; private set
    /** Recent lessons the learned weights got right and the shipped ones wrong, minus the other way round (decaying by [DECAY] a lesson, corrections count 1, kept words [KEEP]). */
    @Volatile var edge = 0f; private set
    /** The learned weights are in use (they have been winning: [edge] reached [EDGE_ON] and has not fallen to [EDGE_OFF]). */
    @Volatile var inUse = false; private set
    /** The weights the keyboard glides with now: the learned ones while [inUse], else the shipped 1 and 1. */
    val usePrior: Float get() = if (inUse && lab != 1) prior else 1f
    val useNet: Float get() = if (inUse && lab != 1) net else 1f
    /** R65 lab switch: 0 as shipped, 1 never used, 2 the tally counts a kept word like a correction. */
    internal var lab = 0

    /** One glide as it was judged: its first [texts] (best first), each word's prior, network term (0 when the network was not asked) and final score. */
    class Judged(val texts: Array<String>, val prior: FloatArray, val term: FloatArray, val score: FloatArray, val netRan: Boolean, val netWeight: Float, val priorUsed: Float = 1f, val netUsed: Float = 1f)

    val isDefault: Boolean get() = prior == 1f && net == 1f

    /**
     * The word list's weight in use ([usePrior]) applied to [cands] (already holding the network's term at [useNet] x [netWeight] when [terms] is not null), best first, and the record a later lesson needs. [terms] is in the order of
     * [cands] (as [ShapeRescorer.Outcome.terms] gives it).
     */
    fun judge(cands: List<GlideCandidate>, terms: FloatArray?, netWeight: Float): Pair<List<GlideCandidate>, Judged?> {
        if (cands.isEmpty()) return cands to null
        val a = usePrior; val nu = useNet
        var tt = terms
        val list = if (a == 1f) cands else {
            val idx = cands.indices.sortedByDescending { cands[it].score + (a - 1f) * cands[it].prior }
            if (terms != null) tt = FloatArray(idx.size) { k -> if (idx[k] < terms.size) terms[idx[k]] else 0f }
            idx.map { val c = cands[it]; GlideCandidate(c.text, c.score + (a - 1f) * c.prior, c.cost, c.prior, c.letters) }
        }
        val n = minOf(list.size, KEEP_N)
        val j = Judged(Array(n) { list[it].text }, FloatArray(n) { list[it].prior }, FloatArray(n) { if (tt != null && it < tt.size) tt[it] else 0f }, FloatArray(n) { list[it].score }, tt != null, netWeight, a, nu)
        return list to j
    }

    /** The person settled on [word] for the glide [j] records; [weight] 1 for a correction (a pick, a rewrite), [KEEP] for a word only kept. Nothing happens when [word] was not among its words. */
    @Synchronized fun teach(j: Judged, word: String, weight: Float) {
        val ti = j.texts.indexOfFirst { it.equals(word, ignoreCase = true) }; if (ti < 0 || weight <= 0f) return
        var ci = -1; for (i in j.texts.indices) if (i != ti && !j.texts[i].equals(word, true) && (ci < 0 || j.score[i] > j.score[ci])) ci = i
        if (ci < 0) return
        // which weights, the learned or the shipped, would have put the meant word first (the in-use weights are taken out of each score first)
        val learned = firstUnder(j, ti, prior, net); val shipped = firstUnder(j, ti, 1f, 1f)
        if (learned != shipped) {
            val wt = if (lab == 2) 1f else weight
            edge = (edge * DECAY + (if (learned) wt else -wt)).coerceIn(-EDGE_CAP, EDGE_CAP)
            if (!inUse && edge >= EDGE_ON) inUse = true else if (inUse && edge <= EDGE_OFF) inUse = false
        }
        val d = j.score[ti] - j.score[ci]; if (d > CONFIDENT) return
        val p = (1.0 / (1.0 + Math.exp(d.toDouble()))).toFloat()
        val lr = STEP * weight
        prior = (prior + lr * p * (j.prior[ti] - j.prior[ci]) * SCALE - PULL * (prior - 1f)).coerceIn(PRIOR_MIN, PRIOR_MAX)
        if (j.netRan && j.netWeight > 0f) net = (net + lr * p * (j.term[ti] - j.term[ci]) * SCALE / j.netWeight - PULL * (net - 1f)).coerceIn(0f, NET_MAX)
        lessons = Math.min(lessons + weight, 1e6f)
    }

    private fun firstUnder(j: Judged, ti: Int, a: Float, n: Float): Boolean {
        fun s(i: Int) = j.score[i] + (a - j.priorUsed) * j.prior[i] + (if (j.netRan) j.netWeight * (n - j.netUsed) * j.term[i] else 0f)
        val st = s(ti)
        for (i in j.texts.indices) if (i != ti && !j.texts[i].equals(j.texts[ti], true) && s(i) >= st) return false
        return true
    }

    @Synchronized fun set(prior: Float, net: Float, lessons: Float = 0f, edge: Float = 0f) {
        if (prior.isNaN() || net.isNaN() || edge.isNaN()) return
        this.prior = prior.coerceIn(PRIOR_MIN, PRIOR_MAX); this.net = net.coerceIn(0f, NET_MAX); this.lessons = lessons.coerceIn(0f, 1e6f)
        this.edge = edge.coerceIn(-EDGE_CAP, EDGE_CAP); inUse = this.edge >= EDGE_ON
    }

    @Synchronized fun reset() { prior = 1f; net = 1f; lessons = 0f; edge = 0f; inUse = false }

    companion object {
        /** The step (R60LearnLab: 0.05 and 0.2 measured alike; the smaller one moves more calmly). */
        const val STEP = 0.05f
        /** The pull back to the shipped weights, per lesson. */
        const val PULL = 0.002f
        const val SCALE = 0.1f
        /** A meant word already this far ahead (nats) teaches nothing. */
        const val CONFIDENT = 6f
        /** A word that was only kept teaches this much of a correction. */
        const val KEEP = 0.2f
        const val PRIOR_MIN = 0.6f; const val PRIOR_MAX = 1.6f; const val NET_MAX = 2f
        /** The tally of disagreements forgets this much a lesson (about the last 100 lessons count). */
        const val DECAY = 0.99f
        /** The learned weights are used once they have won this many more recent corrections than they lost, and dropped again when the tally falls to [EDGE_OFF]. */
        const val EDGE_ON = 3f; const val EDGE_OFF = 0f; const val EDGE_CAP = 20f
        /** The words of a glide kept for a later lesson. */
        const val KEEP_N = 12
    }
}
