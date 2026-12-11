package app.kestrel.core.input.glide

import java.io.File
import java.util.Random
import org.junit.Test

/**
 * A lab, not a check: DECODE_DUMP=<file> writes every candidate (text and the exact bits of its score, cost and prior), the words kept for the careful pass and the careful cost of the
 * intended word for simulated glides, with and without a learned thumb habit. Run it before and after a change that must not change any result, then compare the two files: they must
 * be byte for byte the same. Without the variable it does nothing.
 */
class DecodeDigestLab {
    @Test fun dump() {
        val out = System.getenv("DECODE_DUMP") ?: return
        val lex = GlideEval.loadLexicon()
        val keys = GlideEval.keysFor()
        val sb = StringBuilder()
        val noises = listOf(SimNoise.CALM, SimNoise.NORMAL, SimNoise.SLOPPY, SimNoise.NORMAL.withUserBias(6f))
        for ((ni, noise) in noises.withIndex()) {
            val rnd = Random(1000L + ni)
            val picks = GlideEval.contextPick(lex, 250, rnd)
            val sim = GestureSim(keys, Random(77L + ni))
            val dec = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp))
            val lexicons = listOf<GlideLexicon>(lex)
            for ((k, pk) in picks.withIndex()) {
                val word = lex.text(pk.id)
                val path = sim.path(word, noise) ?: continue
                val prev = if (pk.prev >= 0) lex.text(pk.prev) else null
                val c = dec.decode(path.xs, path.ys, path.xs.size, lexicons, prev, 5)
                sb.append(ni).append(' ').append(word).append(" |")
                for (x in c) sb.append(' ').append(x.text).append(':').append(java.lang.Float.floatToRawIntBits(x.score)).append('/').append(java.lang.Float.floatToRawIntBits(x.cost)).append('/').append(java.lang.Float.floatToRawIntBits(x.prior))
                sb.append(" | ").append(dec.survivorTexts(lexicons).sorted().joinToString(","))
                sb.append(" | ").append(java.lang.Float.floatToRawIntBits(dec.debugCost(lex, pk.id))).append('\n')
                if (ni == 3 && k % 3 == 0) dec.learnFrom(lex, pk.id)        // the habit case: the decoder learns from every third accepted word, so the habit path is exercised too
            }
        }
        File(out).writeText(sb.toString())
        println("DECODE_DUMP wrote ${sb.length} chars to $out")
    }
}
