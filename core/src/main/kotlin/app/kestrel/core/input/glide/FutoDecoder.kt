package app.kestrel.core.input.glide

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * R46: the OFFICIAL FUTO Swipe decoder ("magic_macaw", English / QWERTY, futo-org/futo-swipe on Hugging Face) run in plain Kotlin, the refinement stage that sits on the encoder ([FutoNet]).
 *
 * The weights belong to FUTO Holdings, Inc. and are used under the FUTO Model Weights License 1.0 (shipped unchanged as `futo-swipe-LICENSE.md` next to them); the keyboard shows "Powered by FUTO Swipe"
 * in Settings as that licence requires. The weight file is the official `model_fp32.pte` converted bit for bit to a plain float file by tools/futo/pte_to_swen_decoder.py (only the container changed).
 * This class is our own code, written from the model card and the graph inside the file (research/R46-futo-official-model.md section 3e) and checked against the real ExecuTorch runtime
 * (FutoDecoderGoldenTest). It carries no code of FUTO's swipe-library (GPL-3.0).
 *
 * What it does: for each of the 32 frames the encoder's 27 log-emissions (a..z, then the blank), its 64 spatial coefficients and its gate probability go through a small network over time (8 blocks of
 * "256 -> 64, a 15-frame depthwise memory over the 64 channels, 64 -> 256, residual") whose output is ADDED to the encoder's own log-emissions and normalised again: the same 27 classes, sharper where
 * the encoder confuses neighbouring English letters. Trained for the QWERTY letter layout only: the letters must be keys 0..25 = a..z, in the QWERTY geometry of the unit square.
 *
 * Not thread safe (scratch buffers are reused): one instance per decoding thread.
 */
class FutoDecoder private constructor(w: Map<String, FloatArray>) {
    companion object {
        const val FRAMES = 32
        const val CLASSES = 27
        const val COEFF = 64
        const val IN = CLASSES + COEFF + 1
        const val HIDDEN = 256
        const val PROJ = 64
        const val BLOCKS = 8
        const val CONTEXT = 7
        const val TAPS = 2 * CONTEXT + 1
        private const val LN_EPS = 1e-5f

        /** Reads the weight file written by tools/futo/pte_to_swen_decoder.py. Throws on a malformed or incomplete file. */
        fun load(bytes: ByteArray): FutoDecoder {
            val m = NetOps.readSwen(bytes)
            fun need(name: String, size: Int) { val t = m[name]; require(t != null && t.size == size) { "tensor $name missing or of the wrong size" } }
            need("in.w", HIDDEN * IN); need("in.b", HIDDEN); need("ln1.g", HIDDEN); need("ln1.b", HIDDEN); need("ln2.g", HIDDEN); need("ln2.b", HIDDEN); need("head.w", CLASSES * HIDDEN); need("head.b", CLASSES)
            for (i in 0 until BLOCKS) { need("d$i.down.w", PROJ * HIDDEN); need("d$i.down.b", PROJ); need("d$i.mem.w", TAPS * PROJ); need("d$i.up.w", HIDDEN * PROJ); need("d$i.up.b", HIDDEN) }
            return FutoDecoder(m)
        }
    }

    // R54: the weights looked up once here, not by name on every glide (the map itself is not kept)
    private val inW = w.getValue("in.w"); private val inB = w.getValue("in.b")
    private val ln1G = w.getValue("ln1.g"); private val ln1B = w.getValue("ln1.b"); private val ln2G = w.getValue("ln2.g"); private val ln2B = w.getValue("ln2.b")
    private val headW = w.getValue("head.w"); private val headB = w.getValue("head.b")
    private val downW = Array(BLOCKS) { w.getValue("d$it.down.w") }; private val downB = Array(BLOCKS) { w.getValue("d$it.down.b") }
    private val memW = Array(BLOCKS) { w.getValue("d$it.mem.w") }
    private val upW = Array(BLOCKS) { w.getValue("d$it.up.w") }; private val upB = Array(BLOCKS) { w.getValue("d$it.up.b") }

    // scratch (one set per instance)
    private val x = FloatArray(FRAMES * IN)
    private val h = FloatArray(FRAMES * HIDDEN)
    private val u = FloatArray(FRAMES * HIDDEN)
    private val p = FloatArray(FRAMES * PROJ)
    private val a = FloatArray(FRAMES * PROJ)        // the memory skip: the previous block's sum
    private val mem = FloatArray(FRAMES * PROJ)

    /**
     * The refined log-probabilities for one glide: [emissions] (FRAMES x 27, what [FutoNet.emissions] returns for the 26 letter keys: a..z then the blank), [coeff] (FRAMES x 64) and [gate] (FRAMES
     * logits, before the sigmoid), both as left in [FutoNet] by that same call. Returns a new array of FRAMES x 27 log-probabilities (each frame sums to 1 in probability).
     */
    fun refine(emissions: FloatArray, coeff: FloatArray, gate: FloatArray): FloatArray {
        require(emissions.size >= FRAMES * CLASSES && coeff.size >= FRAMES * COEFF && gate.size >= FRAMES) { "decoder input too short" }
        for (t in 0 until FRAMES) {
            val o = t * IN
            System.arraycopy(emissions, t * CLASSES, x, o, CLASSES)
            System.arraycopy(coeff, t * COEFF, x, o + CLASSES, COEFF)
            x[o + CLASSES + COEFF] = 1f / (1f + exp(-gate[t]))
        }
        return forward(x)
    }

    /** The network on its raw input (FRAMES x 92: 27 log-emissions, 64 coefficients, the gate probability): exposed for the golden test. */
    fun forward(input: FloatArray): FloatArray {
        NetOps.linear(input, 0, IN, FRAMES, inW, inB, HIDDEN, IN, h, 0, HIDDEN)
        layerNorm(h, ln1G, ln1B)
        for (i in 0 until BLOCKS) {
            NetOps.linear(h, 0, HIDDEN, FRAMES, downW[i], downB[i], PROJ, HIDDEN, p, 0, PROJ)
            // the memory: a depthwise convolution over the frames (15 taps, zero padding 7, no bias), added to p; blocks 1.. also add the previous block's sum
            val mw = memW[i]
            for (t in 0 until FRAMES) {
                val mo = t * PROJ
                for (c in 0 until PROJ) mem[mo + c] = 0f
                for (k in 0 until TAPS) {
                    val tt = t + k - CONTEXT; if (tt < 0 || tt >= FRAMES) continue
                    val po = tt * PROJ; val wo = k * PROJ
                    for (c in 0 until PROJ) mem[mo + c] += mw[wo + c] * p[po + c]
                }
            }
            if (i == 0) for (j in 0 until FRAMES * PROJ) a[j] = p[j] + mem[j] else for (j in 0 until FRAMES * PROJ) a[j] += p[j] + mem[j]
            NetOps.linear(a, 0, PROJ, FRAMES, upW[i], upB[i], HIDDEN, PROJ, u, 0, HIDDEN)
            for (j in 0 until FRAMES * HIDDEN) { val s = u[j]; h[j] += s * (if (s + 3f < 0f) 0f else if (s + 3f > 6f) 6f else s + 3f) / 6f }
        }
        layerNorm(h, ln2G, ln2B)
        // head: 256 -> 27 added to the encoder's own log-emissions, then log_softmax
        val hw = headW; val hb = headB
        val out = FloatArray(FRAMES * CLASSES)
        for (t in 0 until FRAMES) {
            val ho = t * HIDDEN; val oo = t * CLASSES
            var mx = -1e30f
            for (o in 0 until CLASSES) {
                var s = hb[o]; val wo = o * HIDDEN
                for (i in 0 until HIDDEN) s += hw[wo + i] * h[ho + i]
                s += input[t * IN + o]
                out[oo + o] = s; if (s > mx) mx = s
            }
            var sum = 0f; for (o in 0 until CLASSES) sum += exp(out[oo + o] - mx)
            val lse = mx + ln(sum)
            for (o in 0 until CLASSES) out[oo + o] -= lse
        }
        return out
    }

    /** LayerNorm over the 256 channels of every frame, in place (biased variance, eps 1e-5). */
    private fun layerNorm(v: FloatArray, g: FloatArray, b: FloatArray) {
        for (t in 0 until FRAMES) {
            val o = t * HIDDEN
            var mean = 0f; for (c in 0 until HIDDEN) mean += v[o + c]
            mean /= HIDDEN
            var variance = 0f; for (c in 0 until HIDDEN) { val d = v[o + c] - mean; variance += d * d }
            val inv = 1f / sqrt(variance / HIDDEN + LN_EPS)
            for (c in 0 until HIDDEN) v[o + c] = (v[o + c] - mean) * inv * g[c] + b[c]
        }
    }
}
