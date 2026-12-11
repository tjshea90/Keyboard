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
        println("DECODE_TIME best round: ${"%.3f".format(best / 1e6 / paths.size)} ms per glide over ${paths.size} glides" + (dec.gang?.let { ", gang ${it.helpers} helpers, ${it.sharedJobs} jobs shared" } ?: ""))
    }

    /** R56: NET_TIME=1: the shape model (encoder + decoder on QWERTY keys) on 200 made-up paths, best of 8 rounds, per pass; GLIDE_GANG=n shares it with n helpers. */
    @Test fun netTime() {
        if (System.getenv("NET_TIME") == null) return
        val enc = listOf("../ime/src/main/assets/glide/futo_encoder.bin", "ime/src/main/assets/glide/futo_encoder.bin").map { java.io.File(it) }.first { it.isFile }
        val stack = FutoStack.load(enc.readBytes(), java.io.File(enc.parentFile, "futo_decoder.bin").readBytes())
        val gang = System.getenv("GLIDE_GANG")?.let { Gang(it.toInt()) }
        stack.gang = gang
        val keysQ = floatArrayOf(
            0.10f, 0.500f, 0.60f, 0.833f, 0.40f, 0.833f, 0.30f, 0.500f, 0.25f, 0.167f, 0.40f, 0.500f, 0.50f, 0.500f, 0.60f, 0.500f, 0.75f, 0.167f, 0.70f, 0.500f, 0.80f, 0.500f, 0.90f, 0.500f, 0.80f, 0.833f,
            0.70f, 0.833f, 0.85f, 0.167f, 0.95f, 0.167f, 0.05f, 0.167f, 0.35f, 0.167f, 0.20f, 0.500f, 0.45f, 0.167f, 0.65f, 0.167f, 0.50f, 0.833f, 0.15f, 0.167f, 0.30f, 0.833f, 0.55f, 0.167f, 0.20f, 0.833f)
        val rnd = Random(11)
        val paths = List(200) { FloatArray(2 * FutoNet.T_IN) { rnd.nextFloat() } }
        var best = Long.MAX_VALUE
        repeat(8) {
            val t0 = System.nanoTime()
            for (xy in paths) stack.emissions(xy, keysQ, 26)
            val t = System.nanoTime() - t0
            if (t < best) best = t
        }
        println("NET_TIME best round: ${"%.3f".format(best / 1e6 / paths.size)} ms per pass over ${paths.size} paths" + (gang?.let { ", gang ${it.helpers} helpers, ${it.sharedJobs} jobs shared" } ?: ""))
    }
}
