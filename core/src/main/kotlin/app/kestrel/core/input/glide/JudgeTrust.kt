package app.kestrel.core.input.glide

/**
 * R60 (owner 2026-12-16: "make the keyboard learn from my glide typing in real time, so that the more i use it, the more accurate it becomes"): how much THIS person's glides should believe each judge.
 *
 * A glide's words are scored as: the decoder's fit of the path + the word list's (and the person's own) prior x [prior] + the shape network's term x its shipped weight x [net]. Shipped: 1 and 1 for
 * everybody, tuned on many people's swipes. Every time the person settles on a word (keeps it, picks it from the strip, deletes the glide and writes it again) the keyboard knows which word was meant and
 * how far the two weights were from ranking it first, and takes ONE small step (a pairwise logistic step, the standard way to learn a ranking from what people choose): towards trusting the judge that
 * favoured the meant word. A steady pull back to 1 means nothing moves far without steady evidence; a kept word teaches a fifth of a correction (the keyboard chose it, not the person).
 *
 * Measured (research/R60-realtime-glide-learning.md, R60LearnLab): on hands unlike the ones the network was trained on (simulated thumbs) it cut the words to fix by about a third after a few thousand
 * glides; on the real FUTO swipes, where the shipped weights are already right, it changed nothing. Learned only where the keyboard learns at all; saved with the personal model; Forget learning resets it.
 */
class JudgeTrust {
    @Volatile var prior = 1f; private set
    @Volatile var net = 1f; private set
    /** Lessons taken (corrections count 1, kept words [KEEP]): for Diagnostics. */
    @Volatile var lessons = 0f; private set

    /** One glide as it was judged: its first [texts] (best first), each word's prior, network term (0 when the network was not asked) and final score. */
    class Judged(val texts: Array<String>, val prior: FloatArray, val term: FloatArray, val score: FloatArray, val netRan: Boolean, val netWeight: Float)

    val isDefault: Boolean get() = prior == 1f && net == 1f

    /**
     * The word list's weight applied to [cands] (already holding the network's term at [net] x [netWeight] when [terms] is not null), best first, and the record a later lesson needs. [terms] is in the order of
     * [cands] (as [ShapeRescorer.Outcome.terms] gives it).
     */
    fun judge(cands: List<GlideCandidate>, terms: FloatArray?, netWeight: Float): Pair<List<GlideCandidate>, Judged?> {
        if (cands.isEmpty()) return cands to null
        val a = prior
        var tt = terms
        val list = if (a == 1f) cands else {
            val idx = cands.indices.sortedByDescending { cands[it].score + (a - 1f) * cands[it].prior }
            if (terms != null) tt = FloatArray(idx.size) { k -> if (idx[k] < terms.size) terms[idx[k]] else 0f }
            idx.map { val c = cands[it]; GlideCandidate(c.text, c.score + (a - 1f) * c.prior, c.cost, c.prior, c.letters) }
        }
        val n = minOf(list.size, KEEP_N)
        val j = Judged(Array(n) { list[it].text }, FloatArray(n) { list[it].prior }, FloatArray(n) { if (tt != null && it < tt.size) tt[it] else 0f }, FloatArray(n) { list[it].score }, tt != null, netWeight)
        return list to j
    }

    /** The person settled on [word] for the glide [j] records; [weight] 1 for a correction (a pick, a rewrite), [KEEP] for a word only kept. Nothing happens when [word] was not among its words. */
    @Synchronized fun teach(j: Judged, word: String, weight: Float) {
        val ti = j.texts.indexOfFirst { it.equals(word, ignoreCase = true) }; if (ti < 0 || weight <= 0f) return
        var ci = -1; for (i in j.texts.indices) if (i != ti && !j.texts[i].equals(word, true) && (ci < 0 || j.score[i] > j.score[ci])) ci = i
        if (ci < 0) return
        val d = j.score[ti] - j.score[ci]; if (d > CONFIDENT) return
        val p = (1.0 / (1.0 + Math.exp(d.toDouble()))).toFloat()
        val lr = STEP * weight
        prior = (prior + lr * p * (j.prior[ti] - j.prior[ci]) * SCALE - PULL * (prior - 1f)).coerceIn(PRIOR_MIN, PRIOR_MAX)
        if (j.netRan && j.netWeight > 0f) net = (net + lr * p * (j.term[ti] - j.term[ci]) * SCALE / j.netWeight - PULL * (net - 1f)).coerceIn(0f, NET_MAX)
        lessons = Math.min(lessons + weight, 1e6f)
    }

    @Synchronized fun set(prior: Float, net: Float, lessons: Float = 0f) {
        if (prior.isNaN() || net.isNaN()) return
        this.prior = prior.coerceIn(PRIOR_MIN, PRIOR_MAX); this.net = net.coerceIn(0f, NET_MAX); this.lessons = lessons.coerceIn(0f, 1e6f)
    }

    @Synchronized fun reset() { prior = 1f; net = 1f; lessons = 0f }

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
        /** The words of a glide kept for a later lesson. */
        const val KEEP_N = 12
    }
}
