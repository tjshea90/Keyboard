package app.kestrel.core.input.glide

import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

/**
 * R46: the OFFICIAL FUTO Swipe encoder ("honorable_sturgeon", futo-org/futo-swipe on Hugging Face) run in plain Kotlin (kotlin-stdlib only, no Android, no allocation per key).
 *
 * The weights belong to FUTO Holdings, Inc. and are used under the FUTO Model Weights License 1.0 (shipped unchanged as `futo-swipe-LICENSE.md` next to them); the keyboard shows "Powered by FUTO Swipe"
 * in Settings as that licence requires. The weight file is the official `model_fp32.pte` converted bit for bit to a plain float file by tools/futo/pte_to_swen.py (only the container changed).
 * This class is our own code, written from the model card, the technical report (arXiv 2606.25247) and the graph inside the file (research/R46-futo-official-model.md section 3b), and checked
 * against the real ExecuTorch runtime (FutoNetGoldenTest). It carries no code of FUTO's swipe-library (GPL-3.0).
 *
 * What it does: the touch path of a glide, resampled to 64 points on the unit square of the letter keys, goes through a temporal convolution network that emits, for 32 frames, 64 cosine
 * coefficients and a gate; a key's score is that spatial pattern read at the key's centre, so ANY layout works without retraining. The output is 32 x (K + 1) log-probabilities (letters, then the blank).
 *
 * Not thread safe (scratch buffers are reused): one instance per decoding thread.
 */
class FutoNet private constructor(private val w: Map<String, FloatArray>) : EmissionNet {
    override val frames: Int get() = T_OUT

    companion object {
        const val T_IN = 64
        const val T_OUT = 32
        const val DIM = 128
        const val HID = 512
        const val HALF = 256
        const val HEAD = 256
        const val N_COEFF = 64
        const val SE = 32
        const val BLOCKS = 5
        private val DILATIONS = intArrayOf(1, 2, 3, 5, 8)
        private const val PI_F = 3.1415927f
        private const val TWO_PI_F = 6.2831855f
        private const val SPEED_EPS = 1e-8f
        private const val GRN_EPS = 1e-6f
        private const val FLOOR = -100f

        /** Reads the weight file written by tools/futo/pte_to_swen.py (magic `SWEN`, version 1: [i32 nameLen][name][i32 ndim][i32 dims][f32 data] per tensor, little endian). Throws on a malformed file. */
        fun load(bytes: ByteArray): FutoNet {
            val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
            require(b.remaining() >= 12 && b.get().toInt() == 'S'.code && b.get().toInt() == 'W'.code && b.get().toInt() == 'E'.code && b.get().toInt() == 'N'.code) { "not a SWEN file" }
            require(b.int == 1) { "unsupported SWEN version" }
            val n = b.int
            val m = HashMap<String, FloatArray>()
            repeat(n) {
                val nameLen = b.int; val nameBytes = ByteArray(nameLen); b.get(nameBytes)
                val ndim = b.int; var size = 1
                repeat(ndim) { size *= b.int }
                val a = FloatArray(size); b.asFloatBuffer().get(a); b.position(b.position() + 4 * size)
                m[String(nameBytes, Charsets.UTF_8)] = a
            }
            fun need(name: String, size: Int) { val t = m[name]; require(t != null && t.size == size) { "tensor $name missing or of the wrong size" } }
            need("savgol.d1", 7); need("savgol.d2", 7)
            need("stem.w", DIM * 7 * 8); need("stem.b", DIM)
            need("adapter.w", HEAD * 2 * DIM); need("adapter.b", HEAD)
            need("lambda.w", HEAD); need("lambda.b", 1); need("coeff.w", N_COEFF * HEAD); need("coeff.b", N_COEFF)
            for (i in 0 until BLOCKS) {
                need("b$i.dw.w", 7 * DIM); need("b$i.dw.b", DIM); need("b$i.pw1.w", HID * DIM); need("b$i.pw1.b", HID)
                need("b$i.grn.g", HALF); need("b$i.grn.b", HALF); need("b$i.pw2.w", DIM * HALF); need("b$i.pw2.b", DIM)
                need("b$i.se1.w", SE * DIM); need("b$i.se1.b", SE); need("b$i.se2.w", DIM * SE); need("b$i.se2.b", DIM)
            }
            return FutoNet(m)
        }

        /**
         * The path the network wants, as the model card prepares it: the times start at 0; a 60 Hz linear pass (`n60 = max(2, round(duration / 16.667 ms) + 1)` points, evenly spaced in time),
         * then [T_IN] points evenly spaced over those, linearly interpolated. xs / ys are 0..1 of the letter keys' area (width / height), ts in milliseconds. x[0..63] then y[0..63]; null for a path with no duration.
         */
        fun trajectoryOf(xs: FloatArray, ys: FloatArray, ts: FloatArray, n: Int): FloatArray? {
            if (n < 2) return null
            val t0 = ts[0]; val dur = (ts[n - 1] - t0).toDouble()
            if (!(dur > 1e-3)) return null
            val n60 = max(2, Math.rint(dur / (1000.0 / 60.0)).toInt() + 1)
            val x60 = FloatArray(n60); val y60 = FloatArray(n60)
            var j = 0
            for (i in 0 until n60) {
                val g = dur * i / (n60 - 1)
                while (j < n - 2 && (ts[j + 1] - t0).toDouble() < g) j++
                val a = (ts[j] - t0).toDouble(); val c = (ts[j + 1] - t0).toDouble()
                val f = if (c > a) ((g - a) / (c - a)).coerceIn(0.0, 1.0) else 0.0
                x60[i] = (xs[j] + (xs[j + 1] - xs[j]) * f).toFloat(); y60[i] = (ys[j] + (ys[j + 1] - ys[j]) * f).toFloat()
            }
            val out = FloatArray(2 * T_IN)
            for (i in 0 until T_IN) {
                val pos = (n60 - 1).toDouble() * i / (T_IN - 1)
                val k = floor(pos).toInt().coerceAtMost(n60 - 2); val f = pos - k
                out[i] = (x60[k] + (x60[k + 1] - x60[k]) * f).toFloat(); out[T_IN + i] = (y60[k] + (y60[k + 1] - y60[k]) * f).toFloat()
            }
            return out
        }

        private fun sigmoid(x: Float): Float = 1f / (1f + exp(-x))
        private fun logSigmoid(x: Float): Float = if (x >= 0f) -ln(1f + exp(-x)) else x - ln(1f + exp(x))
    }

    override fun trajectory(xs: FloatArray, ys: FloatArray, ts: FloatArray, n: Int): FloatArray? = trajectoryOf(xs, ys, ts, n)

    // scratch (one set per instance)
    private val feat = FloatArray(8 * T_IN)                  // channel-major: x, y, dx, dy, d2x, d2y, speed, heading change
    private val th = FloatArray(T_IN)
    private val stemIn = FloatArray((T_IN + 6) * 8)          // time-major, zero padded by 3 rows each side
    private val h = FloatArray(T_IN * DIM)
    private val u = FloatArray(T_IN * DIM)
    private val v = FloatArray(T_IN * HID)
    private val g = FloatArray(T_IN * HALF)
    private val y = FloatArray(T_IN * DIM)
    private val ad = FloatArray(T_OUT * HEAD)
    private val zeroBias = FloatArray(HEAD)
    private val sq = FloatArray(DIM); private val se1 = FloatArray(SE); private val se2 = FloatArray(DIM)
    private val gx = FloatArray(HALF)
    /** The last call's coefficients (32 x 64) and gate logits (32): the inputs of the optional refinement decoder. */
    val coeff = FloatArray(T_OUT * N_COEFF)
    val gate = FloatArray(T_OUT)

    private fun conv7(src: FloatArray, srcOff: Int, k: FloatArray, dst: FloatArray, dstOff: Int) {
        for (t in 0 until T_IN) {
            var s = 0f
            for (j in 0 until 7) { var i = t + j - 3; if (i < 0) i = 0 else if (i > T_IN - 1) i = T_IN - 1; s += k[j] * src[srcOff + i] }
            dst[dstOff + t] = s
        }
    }

    /**
     * The 8 x [T_IN] feature rows (channel-major) the network reads: x, y, first derivative x, y and second derivative x, y (Savitzky-Golay, 7 taps, edge values repeated), speed
     * `sqrt(dx^2 + dy^2 + 1e-8)`, and the change of the (unwrapped) heading, its first derivative, clamped to +-2. Exposed for the tests.
     */
    fun features(xy: FloatArray): FloatArray {
        val d1 = w.getValue("savgol.d1"); val d2 = w.getValue("savgol.d2")
        System.arraycopy(xy, 0, feat, 0, 2 * T_IN)
        conv7(xy, 0, d1, feat, 2 * T_IN); conv7(xy, T_IN, d1, feat, 3 * T_IN)
        conv7(xy, 0, d2, feat, 4 * T_IN); conv7(xy, T_IN, d2, feat, 5 * T_IN)
        var prev = atan2(feat[3 * T_IN], feat[2 * T_IN]); var corr = 0f
        th[0] = prev
        for (t in 1 until T_IN) {
            val cur = atan2(feat[3 * T_IN + t], feat[2 * T_IN + t]); val d = cur - prev
            if (d > PI_F) corr -= TWO_PI_F else if (d < -PI_F) corr += TWO_PI_F
            th[t] = cur + corr; prev = cur
        }
        conv7(th, 0, d1, feat, 7 * T_IN)
        for (t in 0 until T_IN) {
            val dx = feat[2 * T_IN + t]; val dy = feat[3 * T_IN + t]
            feat[6 * T_IN + t] = sqrt(dx * dx + dy * dy + SPEED_EPS)
            val c = feat[7 * T_IN + t]; feat[7 * T_IN + t] = if (c < -2f) -2f else if (c > 2f) 2f else c
        }
        return feat
    }

    /**
     * out[t * outStride + outOff + o] = bias[o] + sum over i < n of x[xOff + t * xStride + i] * w[o * n + i] for t < tn, o < on (both even; 2 x 2 results per pass over the inputs: half the loads per multiply).
     */
    private fun linear(x: FloatArray, xOff: Int, xStride: Int, tn: Int, wt: FloatArray, bias: FloatArray, on: Int, n: Int, out: FloatArray, outOff: Int, outStride: Int) {
        var t = 0
        while (t < tn) {
            val x0 = xOff + t * xStride; val x1 = x0 + xStride
            val r0 = outOff + t * outStride; val r1 = r0 + outStride
            var o = 0
            while (o < on) {
                val w0 = o * n; val w1 = w0 + n
                var s00 = bias[o]; var s01 = bias[o + 1]; var s10 = s00; var s11 = s01
                for (i in 0 until n) {
                    val a0 = x[x0 + i]; val a1 = x[x1 + i]; val c0 = wt[w0 + i]; val c1 = wt[w1 + i]
                    s00 += a0 * c0; s01 += a0 * c1; s10 += a1 * c0; s11 += a1 * c1
                }
                out[r0 + o] = s00; out[r0 + o + 1] = s01; out[r1 + o] = s10; out[r1 + o + 1] = s11
                o += 2
            }
            t += 2
        }
    }

    /**
     * The network: [xy] (x[0..63], y[0..63] from [trajectory]) and [keys] (K pairs x, y in 0..1 of the same area) -> [T_OUT] x (K+1) log-probabilities (letters = key ids, blank = K),
     * every value at least -100. Returns a new array of T_OUT * (K + 1) floats.
     */
    override fun emissions(xy: FloatArray, keys: FloatArray, k: Int): FloatArray {
        val f = features(xy)
        java.util.Arrays.fill(stemIn, 0f)
        for (t in 0 until T_IN) for (c in 0 until 8) stemIn[(t + 3) * 8 + c] = f[c * T_IN + t]
        // stem: convolution 8 -> 128, 7 taps, zero padding 3, hardswish: one dot product of 56 inputs per output (the taps of one time step are contiguous in the padded rows)
        val sw = w.getValue("stem.w"); val sb = w.getValue("stem.b")
        for (t in 0 until T_IN) {
            val xo = t * 8
            for (o in 0 until DIM) {
                var s = sb[o]; val wo = o * 56
                for (i in 0 until 56) s += sw[wo + i] * stemIn[xo + i]
                h[t * DIM + o] = s * (if (s + 3f < 0f) 0f else if (s + 3f > 6f) 6f else s + 3f) / 6f
            }
        }
        for (bi in 0 until BLOCKS) block(bi, DILATIONS[bi])
        // adapter: convolution 128 -> 256, 2 taps, stride 2 (T_IN -> T_OUT); the two taps of a frame are the 256 contiguous values of h at rows 2t, 2t + 1
        linear(h, 0, 2 * DIM, T_OUT, w.getValue("adapter.w"), w.getValue("adapter.b"), HEAD, 2 * DIM, ad, 0, HEAD)
        val gw = w.getValue("lambda.w"); val gb = w.getValue("lambda.b")[0]
        for (t in 0 until T_OUT) { var s = gb; val ao = t * HEAD; for (i in 0 until HEAD) s += gw[i] * ad[ao + i]; gate[t] = s }
        linear(ad, 0, HEAD, T_OUT, w.getValue("coeff.w"), w.getValue("coeff.b"), N_COEFF, HEAD, coeff, 0, N_COEFF)
        // spatial read-out: phi[key][u * 8 + v] = cos(pi u x) cos(pi v y)
        val phi = FloatArray(k * N_COEFF)
        for (kk in 0 until k) for (uu in 0 until 8) {
            val cx = cos(PI * keys[2 * kk] * uu).toFloat()
            for (vv in 0 until 8) phi[kk * N_COEFF + uu * 8 + vv] = cx * cos(PI * keys[2 * kk + 1] * vv).toFloat()
        }
        val out = FloatArray(T_OUT * (k + 1)); val z = FloatArray(k)
        for (t in 0 until T_OUT) {
            var mx = -1e30f
            val co = t * N_COEFF
            for (kk in 0 until k) { var s = 0f; val po = kk * N_COEFF; for (c in 0 until N_COEFF) s += coeff[co + c] * phi[po + c]; z[kk] = s; if (s > mx) mx = s }
            var sum = 0f; for (kk in 0 until k) sum += exp(z[kk] - mx)
            val lse = mx + ln(sum)
            val gl = gate[t]; val logLam = logSigmoid(gl); val logBlank = logSigmoid(-gl)
            for (kk in 0 until k) out[t * (k + 1) + kk] = max(z[kk] - lse + logLam, FLOOR)
            out[t * (k + 1) + k] = max(logBlank, FLOOR)
        }
        return out
    }

    private fun block(i: Int, d: Int) {
        val dww = w.getValue("b$i.dw.w"); val dwb = w.getValue("b$i.dw.b")
        val p1w = w.getValue("b$i.pw1.w"); val p1b = w.getValue("b$i.pw1.b")
        val gg = w.getValue("b$i.grn.g"); val gbeta = w.getValue("b$i.grn.b")
        val p2w = w.getValue("b$i.pw2.w"); val p2b = w.getValue("b$i.pw2.b")
        val s1w = w.getValue("b$i.se1.w"); val s1b = w.getValue("b$i.se1.b"); val s2w = w.getValue("b$i.se2.w"); val s2b = w.getValue("b$i.se2.b")
        // depthwise convolution (7 taps, dilation d, zero padding 3 d, bias): u[t][c]
        for (t in 0 until T_IN) {
            val uo = t * DIM
            for (c in 0 until DIM) u[uo + c] = dwb[c]
            for (kk in 0 until 7) {
                val tt = t + (kk - 3) * d; if (tt < 0 || tt >= T_IN) continue
                val ho = tt * DIM; val wo = kk * DIM
                for (c in 0 until DIM) u[uo + c] += dww[wo + c] * h[ho + c]
            }
        }
        // 1x1 expansion 128 -> 512, then the gate: the FIRST half goes through the sigmoid and multiplies the second half (as in the official graph)
        linear(u, 0, DIM, T_IN, p1w, p1b, HID, DIM, v, 0, HID)
        for (t in 0 until T_IN) { val vo = t * HID; val go = t * HALF; for (o in 0 until HALF) g[go + o] = sigmoid(v[vo + o]) * v[vo + HALF + o] }
        // global response norm over time: root mean square per channel, divided by its mean over the channels
        var mean = 0f
        for (c in 0 until HALF) { var s = 0f; for (t in 0 until T_IN) { val x = g[t * HALF + c]; s += x * x }; gx[c] = sqrt(s / T_IN + GRN_EPS); mean += gx[c] }
        mean /= HALF
        for (c in 0 until HALF) { val nx = gx[c] / (mean + GRN_EPS); for (t in 0 until T_IN) { val x = g[t * HALF + c]; g[t * HALF + c] = gg[c] * (x * nx) + gbeta[c] + x } }
        // 1x1 reduction 256 -> 128 into y
        linear(g, 0, HALF, T_IN, p2w, p2b, DIM, HALF, y, 0, DIM)
        // squeeze-excite on the time mean, then the residual
        for (c in 0 until DIM) { var s = 0f; for (t in 0 until T_IN) s += y[t * DIM + c]; sq[c] = s / T_IN }
        for (o in 0 until SE) { var s = s1b[o]; for (c in 0 until DIM) s += s1w[o * DIM + c] * sq[c]; se1[o] = if (s > 0f) s else 0f }
        for (c in 0 until DIM) { var s = s2b[c]; for (o in 0 until SE) s += s2w[c * SE + o] * se1[o]; se2[c] = sigmoid(s) }
        for (t in 0 until T_IN) { val o = t * DIM; for (c in 0 until DIM) h[o + c] += y[o + c] * se2[c] }
    }
}
