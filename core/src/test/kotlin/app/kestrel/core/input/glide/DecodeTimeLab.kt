package app.kestrel.core.input.glide

import java.util.Random
import org.junit.Test

/**
 * R55, a rough speed lab (JVM, not the tablet): DECODE_TIME=1 decodes the same 300 simulated glides (with a learned memory) several rounds and prints the mean time per glide of the best round,
 * so a change that must give the same results can be checked to be faster at all. The tablet's numbers are what count (Diagnostics); this only says which way a change goes.
 */
class DecodeTimeLab {
    @Test fun time() {
        if (System.getenv("DECODE_TIME") == null) return
        val lex = GlideEval.loadLexicon()
        val keys = GlideEval.keysFor()
        val pm = PersonalModel()
        val learn = GlideEval.contextPick(lex, 3000, Random(99L))
        var p1: String? = null; var p2: String? = null
        for ((i, pk) in learn.withIndex()) { val w = lex.text(pk.id); pm.add(p1, w, 1f + (i % 3), p2); p2 = p1; p1 = w }
        val sim = GestureSim(keys, Random(78L))
        val picks = GlideEval.contextPick(lex, 300, Random(4242L))
        val paths = picks.mapNotNull { pk -> sim.path(lex.text(pk.id), SimNoise.NORMAL)?.let { Triple(it, if (pk.prev >= 0) lex.text(pk.prev) else null, pk) } }
        val dec = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp))
        System.getenv("GLIDE_GANG")?.let { dec.gang = Gang(it.toInt()) }   // GLIDE_GANG
        dec.personal = pm
        val lexicons = listOf<GlideLexicon>(lex)
        var best = Long.MAX_VALUE
        repeat(8) {
            val t0 = System.nanoTime()
            for ((path, prev, _) in paths) dec.decode(path.xs, path.ys, path.xs.size, lexicons, prev, 5)
            val t = System.nanoTime() - t0
            if (t < best) best = t
        }
        println("DECODE_TIME best round: ${"%.3f".format(best / 1e6 / paths.size)} ms per glide over ${paths.size} glides")
    }
}
