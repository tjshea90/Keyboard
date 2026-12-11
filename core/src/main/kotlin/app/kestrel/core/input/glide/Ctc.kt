package app.kestrel.core.input.glide

import kotlin.math.exp
import kotlin.math.ln

/**
 * The CTC forward sum, shared by the swipe network's callers: how likely is a word's letter sequence as the reading of a path whose network output is [em]
 * ([frames] rows of K + 1 log-probabilities; the letters are the key ids 0 until K, the blank is K).
 */
object Ctc {
    private const val NEG = -1e30f

    /** The log-likelihood of [word] (key ids, 0 until [k]) under [em] ([frames] x (k + 1) log-probabilities, blank = k): the sum over all alignments. [NEG] for an empty word. */
    fun logP(em: FloatArray, k: Int, word: IntArray, frames: Int): Float {
        val l = word.size
        if (l == 0) return NEG
        val s = 2 * l + 1; val stride = k + 1
        var prev = FloatArray(s) { NEG }; var cur = FloatArray(s) { NEG }
        prev[0] = em[k]; if (s > 1) prev[1] = em[word[0]]
        for (t in 1 until frames) {
            val row = t * stride
            // R54: only the states that matter. Above 2t + 1 nothing is reachable yet (those stay exactly NEG, as the full loop leaves them); below s - 2 (frames - t) a state can no longer
            // reach the two final ones. The states in between are computed exactly as before, so the sum is the same to the bit (CtcBandTest checks it against the full loop).
            val lo = maxOf(0, s - 2 * (frames - t)); val hi = minOf(s - 1, 2 * t + 1)
            for (i in lo..hi) {
                val lab = if (i and 1 == 0) k else word[i shr 1]
                var a = prev[i]
                if (i >= 1) a = logAdd(a, prev[i - 1])
                if (i >= 2 && lab != k && lab != word[(i - 2) shr 1]) a = logAdd(a, prev[i - 2])
                cur[i] = if (a <= NEG / 2) NEG else a + em[row + lab]
            }
            val tmp = prev; prev = cur; cur = tmp
        }
        return logAdd(prev[s - 1], if (s >= 2) prev[s - 2] else NEG)
    }

    fun logAdd(a: Float, b: Float): Float {
        if (a <= NEG / 2) return b
        if (b <= NEG / 2) return a
        return if (a > b) a + ln(1f + exp(b - a)) else b + ln(1f + exp(a - b))
    }
}

/** What the shape rescorer needs from a trained swipe network: the path it wants ([trajectory]) and its log-probabilities per frame ([emissions]). */
interface EmissionNet {
    /** The network's input for a touch path (points 0..1 of the key area, times in ms): 2 x 64 floats, x then y; null for a path the network cannot read. */
    fun trajectory(xs: FloatArray, ys: FloatArray, ts: FloatArray, n: Int): FloatArray?

    /** [xy] from [trajectory], [keys]: K centre pairs (x, y) in 0..1 of the same area; returns 32 x (K + 1) log-probabilities (letters = key ids, blank = K). */
    fun emissions(xy: FloatArray, keys: FloatArray, k: Int): FloatArray

    /** Frames per path in [emissions]. */
    val frames: Int
}
