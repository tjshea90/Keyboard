package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.exp

/**
 * R46: the Kotlin network against the REAL ExecuTorch runtime running the official FUTO Swipe encoder (`tools/futo/make_golden.py`; the numbers are in `src/test/resources/futo/golden.txt`).
 * Reads the weights that ship in the app, so the shipped file can never go unchecked (a missing file FAILS). Six cases: the model card's own swipe ("computer": the raw points too, so the resampling is
 * checked), four made-up smooth paths, and one path on shifted key centres (a layout the model never saw).
 */
class FutoNetGoldenTest {
    private class Case(val name: String, val v: Map<String, FloatArray>)

    private fun weights(): ByteArray {
        val f = listOf("../ime/src/main/assets/glide/futo_encoder.bin", "ime/src/main/assets/glide/futo_encoder.bin").map { File(it) }.firstOrNull { it.isFile } ?: error("futo_encoder.bin not found")
        return f.readBytes()
    }

    private fun cases(): List<Case> {
        val text = javaClass.getResourceAsStream("/futo/golden.txt")?.bufferedReader()?.readText() ?: error("futo/golden.txt not found")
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

    private fun maxDiff(a: FloatArray, b: FloatArray): Float { assertEquals(a.size, b.size); var d = 0f; for (i in a.indices) d = maxOf(d, abs(a[i] - b[i])); return d }

    @Test fun theKotlinNetworkMatchesTheRealRuntime() {
        val net = FutoNet.load(weights())
        val cs = cases(); assertEquals(6, cs.size)
        for (c in cs) {
            val xy = c.v.getValue("xy"); val keys = c.v.getValue("keys"); val k = keys.size / 2
            val em = net.emissions(xy, keys, k)
            val want = c.v.getValue("em")
            val d = maxDiff(em, want)
            var dl = 0f; val lam = c.v.getValue("lam"); for (t in 0 until 32) dl = maxOf(dl, abs(1f / (1f + exp(-net.gate[t])) - lam[t]))
            var at = 0; for (i in em.indices) if (abs(em[i] - want[i]) > abs(em[at] - want[at])) at = i
            var dNear = 0f; for (i in em.indices) if (want[i] > -15f) dNear = maxOf(dNear, abs(em[i] - want[i]))
            println("FUTO golden ${c.name}: max |log-emission diff| %.2e (at frame ${at / (k + 1)} class ${at % (k + 1)}: ours %.4f, runtime %.4f), among values above -15: %.2e, max |gate diff| %.2e".format(d, em[at], want[at], dNear, dl))
            // the runtime computes the blank as log(1 - sigmoid) in float32: with a gate near 1 the difference of two nearly equal numbers loses digits (a 3 % error on a probability of 2e-6), so judge the probabilities
            // and, where the class is at all likely, the logs
            var dp = 0f; var dLikely = 0f
            for (i in em.indices) { val a = exp(em[i]); val b = exp(want[i]); dp = maxOf(dp, abs(a - b)); if (maxOf(a, b) > 0.01f) dLikely = maxOf(dLikely, abs(em[i] - want[i])) }
            println("FUTO golden ${c.name}: max |probability diff| %.2e, log diff among classes above 1 %%: %.2e".format(dp, dLikely))
            assertTrue("${c.name}: probabilities differ by $dp", dp < 2e-4f)
            assertTrue("${c.name}: log-emissions of the likely classes differ by $dLikely", dLikely < 3e-3f)
            assertTrue("${c.name}: gate differs by $dl", dl < 2e-4f)
            c.v["coef"]?.let { val dc = maxDiff(net.coeff, it); println("FUTO golden ${c.name}: max |coefficient diff| %.2e".format(dc)); assertTrue("coefficients differ by $dc", dc < 5e-3f) }
        }
    }

    @Test fun theModelCardsSwipeIsResampledTheSameAndReadsComputer() {
        val net = FutoNet.load(weights())
        val c = cases().first { it.name == "computer" }
        val xs = c.v.getValue("raw_x"); val ys = c.v.getValue("raw_y"); val ts = c.v.getValue("raw_t")
        val tr = FutoNet.trajectoryOf(xs, ys, ts, xs.size) ?: error("no path")
        val d = maxDiff(tr, c.v.getValue("xy"))
        println("FUTO resample: max |difference| to the reference resampling %.2e".format(d))
        assertTrue("the resampled path differs by $d", d < 2e-4f)
        val em = net.emissions(tr, c.v.getValue("keys"), 26)
        val sb = StringBuilder(); var prev = -1
        for (t in 0 until 32) {
            var best = 0; for (j in 1..26) if (em[t * 27 + j] > em[t * 27 + best]) best = j
            if (best != prev && best != 26) sb.append('a' + best)
            prev = best
        }
        assertEquals("computer", sb.toString())
        // and the exact word likelihood is far above its neighbours
        fun lp(w: String) = Ctc.logP(em, 26, IntArray(w.length) { w[it] - 'a' }, 32)
        assertTrue(lp("computer") > lp("compute") + 3f && lp("computer") > lp("commuter") + 3f)
    }

    @Test fun aPathWithoutDurationIsNotRead() {
        assertEquals(null, FutoNet.trajectoryOf(floatArrayOf(0.1f, 0.2f), floatArrayOf(0.1f, 0.2f), floatArrayOf(5f, 5f), 2))
        assertEquals(null, FutoNet.trajectoryOf(floatArrayOf(0.1f), floatArrayOf(0.1f), floatArrayOf(5f), 1))
    }
}
