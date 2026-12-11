package app.kestrel.core.input.glide

import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Test

/** R54: the CTC sum that skips states which cannot matter must give the same bits as the full loop it replaced (kept here as the reference). */
class CtcBandTest {
    private val neg = -1e30f

    private fun fullLoop(em: FloatArray, k: Int, word: IntArray, frames: Int): Float {
        val l = word.size
        if (l == 0) return neg
        val s = 2 * l + 1; val stride = k + 1
        var prev = FloatArray(s) { neg }; var cur = FloatArray(s)
        prev[0] = em[k]; if (s > 1) prev[1] = em[word[0]]
        for (t in 1 until frames) {
            val row = t * stride
            for (i in 0 until s) {
                val lab = if (i and 1 == 0) k else word[i shr 1]
                var a = prev[i]
                if (i >= 1) a = Ctc.logAdd(a, prev[i - 1])
                if (i >= 2 && lab != k && lab != word[(i - 2) shr 1]) a = Ctc.logAdd(a, prev[i - 2])
                cur[i] = if (a <= neg / 2) neg else a + em[row + lab]
            }
            val tmp = prev; prev = cur; cur = tmp
        }
        return Ctc.logAdd(prev[s - 1], if (s >= 2) prev[s - 2] else neg)
    }

    @Test fun theBandedSumIsBitIdenticalToTheFullLoop() {
        val rnd = Random(54)
        var checked = 0
        for (round in 0 until 3000) {
            val k = if (round % 3 == 0) 26 else 2 + rnd.nextInt(30)
            val frames = if (round % 4 == 0) 32 else 1 + rnd.nextInt(40)
            val em = FloatArray(frames * (k + 1))
            for (t in 0 until frames) {           // a log-softmax row, sometimes very peaked so some sums underflow to nothing
                var sum = 0.0; val row = DoubleArray(k + 1) { Math.exp(rnd.nextGaussian() * (if (round % 7 == 0) 12.0 else 3.0)) }
                for (v in row) sum += v
                for (c in 0..k) em[t * (k + 1) + c] = Math.log(row[c] / sum).toFloat().let { if (it.isInfinite()) -1e4f else it }
            }
            val len = 1 + rnd.nextInt(if (round % 5 == 0) 22 else 9)
            val word = IntArray(len) { if (it > 0 && rnd.nextInt(4) == 0) 0 else rnd.nextInt(k) }   // repeats on purpose: the skip rule differs there
            if (len > 1 && rnd.nextBoolean()) word[1] = word[0]
            val a = fullLoop(em, k, word, frames); val b = Ctc.logP(em, k, word, frames)
            assertEquals("round $round", java.lang.Float.floatToRawIntBits(a), java.lang.Float.floatToRawIntBits(b))
            checked++
        }
        assertEquals(3000, checked)
        assertEquals(java.lang.Float.floatToRawIntBits(neg), java.lang.Float.floatToRawIntBits(Ctc.logP(FloatArray(27 * 32), 26, IntArray(0), 32)))
    }
}
