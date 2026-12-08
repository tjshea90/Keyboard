package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.exp

/**
 * R46: the Kotlin decoder against the REAL ExecuTorch runtime running the official FUTO decoder (`tools/futo/make_golden_decoder.py`; the numbers are in `src/test/resources/futo/golden_decoder.txt`).
 * Reads the weights that ship in the app (a missing file FAILS). Seven cases: the model card's own swipe, four made-up smooth paths (the decoder's input is what the encoder makes of them) and two inputs
 * of plain noise. The last test runs the whole chain, Kotlin encoder then Kotlin decoder, on the model card's swipe.
 */
class FutoDecoderGoldenTest {
    private class Case(val name: String, val v: Map<String, FloatArray>)

    private fun file(name: String): ByteArray {
        val f = listOf("../ime/src/main/assets/glide/$name", "ime/src/main/assets/glide/$name").map { File(it) }.firstOrNull { it.isFile } ?: error("$name not found")
        return f.readBytes()
    }

    private fun cases(): List<Case> {
        val text = javaClass.getResourceAsStream("/futo/golden_decoder.txt")?.bufferedReader()?.readText() ?: error("futo/golden_decoder.txt not found")
        val out = ArrayList<Case>(); var name = ""; var cur = HashMap<String, FloatArray>()
        for (line in text.lineSequence()) {
            if (line.startsWith("#") || line.isBlank()) continue
            if (line.startsWith("case ")) { name = line.substring(5).trim(); cur = HashMap(); continue }
            if (line == "end") { out.add(Case(name, cur)); continue }
            val p = line.split(' '); val n = p[1].toInt()
            cur[p[0]] = FloatArray(n) { p[2 + it].toFloat() }
        }
        return out
    }

    @Test fun theKotlinDecoderMatchesTheRealRuntime() {
        val dec = FutoDecoder.load(file("futo_decoder.bin"))
        val cs = cases(); assertEquals(7, cs.size)
        for (c in cs) {
            val got = dec.forward(c.v.getValue("x")); val want = c.v.getValue("y")
            assertEquals(want.size, got.size)
            var dLog = 0f; var dProb = 0f; var worstLog = 0f
            for (i in got.indices) {
                dProb = maxOf(dProb, abs(exp(got[i]) - exp(want[i])))
                if (want[i] > -15f) dLog = maxOf(dLog, abs(got[i] - want[i]))
                worstLog = maxOf(worstLog, abs(got[i] - want[i]))
            }
            println("FUTO decoder golden ${c.name}: max |probability diff| %.2e, max |log diff| among values above -15: %.2e (any value: %.2e)".format(dProb, dLog, worstLog))
            assertTrue("${c.name}: probabilities differ by $dProb", dProb < 2e-4f)
            assertTrue("${c.name}: log-probabilities differ by $dLog", dLog < 3e-3f)
            // every frame is a probability distribution
            for (t in 0 until FutoDecoder.FRAMES) { var s = 0f; for (o in 0 until FutoDecoder.CLASSES) s += exp(got[t * FutoDecoder.CLASSES + o]); assertEquals(1f, s, 1e-3f) }
        }
    }

    /** The whole chain on the model card's swipe: path -> encoder -> decoder; the greedy reading is still "computer" and the exact word likelihood stays far above its neighbours. */
    @Test fun theChainReadsTheModelCardsSwipe() {
        val enc = FutoNet.load(file("futo_encoder.bin")); val dec = FutoDecoder.load(file("futo_decoder.bin"))
        val text = javaClass.getResourceAsStream("/futo/golden.txt")?.bufferedReader()?.readText() ?: error("futo/golden.txt not found")
        val lines = text.lines(); val start = lines.indexOfFirst { it == "case computer" }
        fun arr(tag: String): FloatArray { val l = lines.drop(start).first { it.startsWith("$tag ") }.split(' '); return FloatArray(l[1].toInt()) { l[2 + it].toFloat() } }
        val tr = FutoNet.trajectoryOf(arr("raw_x"), arr("raw_y"), arr("raw_t"), arr("raw_x").size) ?: error("no path")
        val em = enc.emissions(tr, arr("keys"), 26)
        val ref = dec.refine(em, enc.coeff, enc.gate)
        val sb = StringBuilder(); var prev = -1
        for (t in 0 until 32) {
            var best = 0; for (j in 1..26) if (ref[t * 27 + j] > ref[t * 27 + best]) best = j
            if (best != prev && best != 26) sb.append('a' + best)
            prev = best
        }
        assertEquals("computer", sb.toString())
        fun lp(w: String) = Ctc.logP(ref, 26, IntArray(w.length) { w[it] - 'a' }, 32)
        assertTrue(lp("computer") > lp("compute") + 3f && lp("computer") > lp("commuter") + 3f)
        println("FUTO chain: log P(computer) %.2f, compute %.2f, commuter %.2f".format(lp("computer"), lp("compute"), lp("commuter")))
    }
}
