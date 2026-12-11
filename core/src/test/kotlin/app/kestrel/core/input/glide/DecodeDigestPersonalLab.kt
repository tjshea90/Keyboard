package app.kestrel.core.input.glide

import java.io.File
import java.util.Random
import org.junit.Test

/**
 * R54, a lab like [DecodeDigestLab] but with a learned memory hung on the decoder (words, pairs after the word before, triples after the two before, recent use), so the person's part of the prior
 * is exercised too. DECODE_DUMP_PERSONAL=<file> writes every candidate's exact bits; run before and after a change that must not change any result and compare the files byte for byte.
 */
class DecodeDigestPersonalLab {
    @Test fun dump() {
        val out = System.getenv("DECODE_DUMP_PERSONAL") ?: return
        val lex = GlideEval.loadLexicon()
        val keys = GlideEval.keysFor()
        val sb = StringBuilder()
        val rnd = Random(4242L)
        val picks = GlideEval.contextPick(lex, 400, rnd)
        val pm = PersonalModel()
        // the memory: what the person "wrote" before, from the same kind of text (so pairs and triples hit)
        val learn = GlideEval.contextPick(lex, 3000, Random(99L))
        var p1: String? = null; var p2: String? = null
        for ((i, pk) in learn.withIndex()) { val w = lex.text(pk.id); pm.add(p1, w, 1f + (i % 3), p2); p2 = p1; p1 = w }
        val sim = GestureSim(keys, Random(78L))
        val dec = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp))
        System.getenv("GLIDE_GANG")?.let { dec.gang = Gang(it.toInt()) }   // GLIDE_GANG
        dec.personal = pm
        val lexicons = listOf<GlideLexicon>(lex)
        var prev2: String? = null
        for (pk in picks) {
            val word = lex.text(pk.id)
            val path = sim.path(word, SimNoise.NORMAL) ?: continue
            val prev = if (pk.prev >= 0) lex.text(pk.prev) else null
            val c = dec.decode(path.xs, path.ys, path.xs.size, lexicons, prev, 5, prev2)
            sb.append(word).append(" |")
            for (x in c) sb.append(' ').append(x.text).append(':').append(java.lang.Float.floatToRawIntBits(x.score)).append('/').append(java.lang.Float.floatToRawIntBits(x.cost)).append('/').append(java.lang.Float.floatToRawIntBits(x.prior))
            sb.append('\n')
            prev2 = prev
        }
        File(out).writeText(sb.toString())
        println("DECODE_DUMP_PERSONAL wrote ${sb.length} chars to $out")
    }
}
