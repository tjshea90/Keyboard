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
            System.getenv("GLIDE_GANG")?.let { dec.gang = Gang(it.toInt()) }   // GLIDE_GANG (R56: the same file with helpers sharing the careful pass)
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

    /** NET_DUMP=<file>: the exact bits of the network's output (encoder, and the encoder with the refinement decoder) for made-up paths on two key layouts, one call after another. */
    @Test fun netDump() {
        val out = System.getenv("NET_DUMP") ?: return
        val enc = listOf("../ime/src/main/assets/glide/futo_encoder.bin", "ime/src/main/assets/glide/futo_encoder.bin").map { File(it) }.first { it.isFile }
        val decF = File(enc.parentFile, "futo_decoder.bin")
        val stack = FutoStack.load(enc.readBytes(), if (decF.isFile) decF.readBytes() else null)
        System.getenv("GLIDE_GANG")?.let { stack.gang = Gang(it.toInt()) }   // GLIDE_GANG
        val rnd = Random(5)
        val keysA = FloatArray(52) { rnd.nextFloat() }
        val keysB = FloatArray(52) { rnd.nextFloat() }
        // R56: the QWERTY letter keys the refinement decoder runs on (the model card's table), so the decoder's numbers are in the file too (random keys only ever reach the encoder)
        val keysQ = floatArrayOf(
            0.10f, 0.500f, 0.60f, 0.833f, 0.40f, 0.833f, 0.30f, 0.500f, 0.25f, 0.167f, 0.40f, 0.500f, 0.50f, 0.500f, 0.60f, 0.500f, 0.75f, 0.167f, 0.70f, 0.500f, 0.80f, 0.500f, 0.90f, 0.500f, 0.80f, 0.833f,
            0.70f, 0.833f, 0.85f, 0.167f, 0.95f, 0.167f, 0.05f, 0.167f, 0.35f, 0.167f, 0.20f, 0.500f, 0.45f, 0.167f, 0.65f, 0.167f, 0.50f, 0.833f, 0.15f, 0.167f, 0.30f, 0.833f, 0.55f, 0.167f, 0.20f, 0.833f)
        val sb = StringBuilder()
        for (i in 0 until 24) {
            val xy = FloatArray(2 * FutoNet.T_IN)
            val ax = rnd.nextFloat(); val ay = rnd.nextFloat(); val bx = rnd.nextFloat(); val by = rnd.nextFloat(); val w = rnd.nextFloat() * 6f
            for (t in 0 until FutoNet.T_IN) { val f = t / (FutoNet.T_IN - 1f); xy[t] = ax + (bx - ax) * f + 0.1f * Math.sin(w * f * 3.0).toFloat(); xy[FutoNet.T_IN + t] = ay + (by - ay) * f }
            val keys = if (i % 5 == 4) keysB else if (i % 3 == 1) keysQ else keysA
            val em = stack.emissions(xy, keys, 26)
            sb.append(i)
            for (v in em) sb.append(' ').append(java.lang.Float.floatToRawIntBits(v))
            sb.append('\n')
        }
        File(out).writeText(sb.toString())
        println("NET_DUMP wrote ${sb.length} chars, decoder ${decF.isFile}")
    }
}
