package app.kestrel.core.input.glide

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
class FutoNet private constructor(w: Map<String, FloatArray>) : EmissionNet {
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
        /** R56: input rows (time steps) per shared part: 8 parts of 8 (the kernel takes rows two at a time). */
        private const val ROWS_IN = 8
        /** R56: output frames per shared part: 8 parts of 4. */
        private const val ROWS_OUT = 4

        /** Reads the weight file written by tools/futo/pte_to_swen.py (see [NetOps.readSwen]). Throws on a malformed or incomplete file. */
        fun load(bytes: ByteArray): FutoNet {
            val m = NetOps.readSwen(bytes)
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

    // R53: the weights looked up once, not by name (a string built and hashed for every tensor) on every glide
    private val sgD1 = w.getValue("savgol.d1"); private val sgD2 = w.getValue("savgol.d2")
    private val stemW = w.getValue("stem.w"); private val stemB = w.getValue("stem.b")
    private val adapterW = w.getValue("adapter.w"); private val adapterB = w.getValue("adapter.b")
    private val lambdaW = w.getValue("lambda.w"); private val lambdaB = w.getValue("lambda.b")
    private val coeffW = w.getValue("coeff.w"); private val coeffB = w.getValue("coeff.b")
    private class Block(w: Map<String, FloatArray>, i: Int) {
        val dww = w.getValue("b$i.dw.w"); val dwb = w.getValue("b$i.dw.b")
        val p1w = w.getValue("b$i.pw1.w"); val p1b = w.getValue("b$i.pw1.b")
        val gg = w.getValue("b$i.grn.g"); val gbeta = w.getValue("b$i.grn.b")
        val p2w = w.getValue("b$i.pw2.w"); val p2b = w.getValue("b$i.pw2.b")
        val s1w = w.getValue("b$i.se1.w"); val s1b = w.getValue("b$i.se1.b"); val s2w = w.getValue("b$i.se2.w"); val s2b = w.getValue("b$i.se2.b")
    }
    private val blocks = Array(BLOCKS) { Block(w, it) }
    // R53: the spatial read-out of the keys depends only on where the keys are, which is the same glide after glide: kept for the last key positions seen
    private var phiKeys = FloatArray(0); private var phi = FloatArray(0)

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
        val d1 = sgD1; val d2 = sgD2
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
     * The network: [xy] (x[0..63], y[0..63] from [trajectory]) and [keys] (K pairs x, y in 0..1 of the same area) -> [T_OUT] x (K+1) log-probabilities (letters = key ids, blank = K),
     * every value at least -100. Returns a new array of T_OUT * (K + 1) floats.
     */
    override fun emissions(xy: FloatArray, keys: FloatArray, k: Int): FloatArray {
        val f = features(xy)
        java.util.Arrays.fill(stemIn, 0f)
        for (t in 0 until T_IN) for (c in 0 until 8) stemIn[(t + 3) * 8 + c] = f[c * T_IN + t]
        // R56: every big step below is cut into parts by rows of time and shared by the [gang]'s threads: a row's numbers are worked out by one thread with the same steps as before, so the answer is the
        // same to the bit (NET_DUMP); what needs all the rows at once (the norm over time, the squeeze-excite, the residual) runs on this thread between the parts, as before
        share(T_IN / ROWS_IN, stemJob)
        for (bi in 0 until BLOCKS) block(bi)
        val phi = phiFor(keys, k)
        val out = FloatArray(T_OUT * (k + 1))
        val g = gang
        val workers = if (g == null) 1 else g.workers
        if (zs.size < workers || zs[0].size != k) zs = Array(workers) { FloatArray(k) }
        headK = k; headPhi = phi; headOut = out
        try { share(T_OUT / ROWS_OUT, headJob) } finally { headPhi = FloatArray(0); headOut = FloatArray(0) }
        return out
    }

    /** R56: the threads that share the network's work by rows of time (null, or a gang without helpers: this thread alone, as before). The same answer either way. Set by whoever owns the network. */
    @Volatile var gang: Gang? = null

    private fun share(parts: Int, job: Gang.Job) {
        val g = gang
        if (g == null || g.helpers == 0) { for (i in 0 until parts) job.part(i, 0) } else g.run(parts, job)
    }

    // stem: convolution 8 -> 128, 7 taps, zero padding 3, hardswish: one dot product of 56 inputs per output (the taps of one time step are contiguous in the padded rows)
    // (R55: the shared 2 x 2 blocked kernel: the same sums in the same order, half the loads; NET_DUMP byte-identical)
    private val stemJob = Gang.Job { part, _ ->
        val t0 = part * ROWS_IN
        NetOps.linear(stemIn, t0 * 8, 8, ROWS_IN, stemW, stemB, DIM, 56, h, t0 * DIM, DIM)
        for (i in t0 * DIM until (t0 + ROWS_IN) * DIM) { val s = h[i]; h[i] = s * (if (s + 3f < 0f) 0f else if (s + 3f > 6f) 6f else s + 3f) / 6f }
    }

    // the read-out, per part of the output frames: the adapter (convolution 128 -> 256, 2 taps, stride 2, T_IN -> T_OUT; the two taps of a frame are the 256 contiguous values of h at rows 2t, 2t + 1),
    // the gate, the 64 coefficients, and the keys' log-probabilities (spatial read-out: phi[key][u * 8 + v] = cos(pi u x) cos(pi v y))
    private var headK = 0; private var headPhi = FloatArray(0); private var headOut = FloatArray(0)
    private var zs: Array<FloatArray> = arrayOf(FloatArray(0))
    private val headJob = Gang.Job { part, worker ->
        val t0 = part * ROWS_OUT; val t1 = t0 + ROWS_OUT
        NetOps.linear(h, t0 * 2 * DIM, 2 * DIM, ROWS_OUT, adapterW, adapterB, HEAD, 2 * DIM, ad, t0 * HEAD, HEAD)
        val gw = lambdaW; val gb = lambdaB[0]
        for (t in t0 until t1) { var s = gb; val ao = t * HEAD; for (i in 0 until HEAD) s += gw[i] * ad[ao + i]; gate[t] = s }
        NetOps.linear(ad, t0 * HEAD, HEAD, ROWS_OUT, coeffW, coeffB, N_COEFF, HEAD, coeff, t0 * N_COEFF, N_COEFF)
        val k = headK; val phi = headPhi; val out = headOut; val z = zs[worker]
        for (t in t0 until t1) {
            var mx = -1e30f
            val co = t * N_COEFF
            for (kk in 0 until k) { var s = 0f; val po = kk * N_COEFF; for (c in 0 until N_COEFF) s += coeff[co + c] * phi[po + c]; z[kk] = s; if (s > mx) mx = s }
            var sum = 0f; for (kk in 0 until k) sum += exp(z[kk] - mx)
            val lse = mx + ln(sum)
            val gl = gate[t]; val logLam = logSigmoid(gl); val logBlank = logSigmoid(-gl)
            for (kk in 0 until k) out[t * (k + 1) + kk] = max(z[kk] - lse + logLam, FLOOR)
            out[t * (k + 1) + k] = max(logBlank, FLOOR)
        }
    }

    /** The spatial read-out for the [k] keys in [keys]: worked out again only when the keys moved (the same numbers either way). */
    private fun phiFor(keys: FloatArray, k: Int): FloatArray {
        var same = phiKeys.size == 2 * k
        if (same) for (i in 0 until 2 * k) if (java.lang.Float.floatToRawIntBits(phiKeys[i]) != java.lang.Float.floatToRawIntBits(keys[i])) { same = false; break }
        if (same) return phi
        val f = FloatArray(k * N_COEFF)
        for (kk in 0 until k) for (uu in 0 until 8) {
            val cx = cos(PI * keys[2 * kk] * uu).toFloat()
            for (vv in 0 until 8) f[kk * N_COEFF + uu * 8 + vv] = cx * cos(PI * keys[2 * kk + 1] * vv).toFloat()
        }
        phi = f; phiKeys = keys.copyOf(2 * k)
        return f
    }

    private var bi = 0

    private fun block(i: Int) {
        bi = i
        val b = blocks[i]
        share(T_IN / ROWS_IN, blockFront)
        // global response norm over time: root mean square per channel, divided by its mean over the channels (needs every row: here, between the shared parts)
        // (R53: walked time-major, the way the values lie in memory; every channel still adds its times in the same order, so the sums are the same to the bit)
        java.util.Arrays.fill(gx, 0f)
        for (t in 0 until T_IN) { val go = t * HALF; for (c in 0 until HALF) { val x = g[go + c]; gx[c] += x * x } }
        var mean = 0f
        for (c in 0 until HALF) { gx[c] = sqrt(gx[c] / T_IN + GRN_EPS); mean += gx[c] }
        mean /= HALF
        for (c in 0 until HALF) gx[c] = gx[c] / (mean + GRN_EPS)
        share(T_IN / ROWS_IN, blockBack)
        // squeeze-excite on the time mean, then the residual
        val s1w = b.s1w; val s1b = b.s1b; val s2w = b.s2w; val s2b = b.s2b
        java.util.Arrays.fill(sq, 0f)
        for (t in 0 until T_IN) { val yo = t * DIM; for (c in 0 until DIM) sq[c] += y[yo + c] }
        for (c in 0 until DIM) sq[c] = sq[c] / T_IN
        for (o in 0 until SE) { var s = s1b[o]; for (c in 0 until DIM) s += s1w[o * DIM + c] * sq[c]; se1[o] = if (s > 0f) s else 0f }
        for (c in 0 until DIM) { var s = s2b[c]; for (o in 0 until SE) s += s2w[c * SE + o] * se1[o]; se2[c] = sigmoid(s) }
        for (t in 0 until T_IN) { val o = t * DIM; for (c in 0 until DIM) h[o + c] += y[o + c] * se2[c] }
    }

    // a block's first half for the rows of one part: the depthwise convolution (7 taps, dilation d, zero padding 3 d, bias) into u, the 1x1 expansion 128 -> 512 into v, then the gate: the FIRST half
    // goes through the sigmoid and multiplies the second half (as in the official graph), into g
    private val blockFront = Gang.Job { part, _ ->
        val b = blocks[bi]; val d = DILATIONS[bi]
        val dww = b.dww; val dwb = b.dwb
        val t0 = part * ROWS_IN; val t1 = t0 + ROWS_IN
        for (t in t0 until t1) {
            val uo = t * DIM
            for (c in 0 until DIM) u[uo + c] = dwb[c]
            for (kk in 0 until 7) {
                val tt = t + (kk - 3) * d; if (tt < 0 || tt >= T_IN) continue
                val ho = tt * DIM; val wo = kk * DIM
                for (c in 0 until DIM) u[uo + c] += dww[wo + c] * h[ho + c]
            }
        }
        NetOps.linear(u, t0 * DIM, DIM, ROWS_IN, b.p1w, b.p1b, HID, DIM, v, t0 * HID, HID)
        for (t in t0 until t1) { val vo = t * HID; val go = t * HALF; for (o in 0 until HALF) g[go + o] = sigmoid(v[vo + o]) * v[vo + HALF + o] }
    }

    // a block's second half for the rows of one part: the response norm applied (with [gx] from all the rows), then the 1x1 reduction 256 -> 128 into y
    private val blockBack = Gang.Job { part, _ ->
        val b = blocks[bi]
        val gg = b.gg; val gbeta = b.gbeta
        val t0 = part * ROWS_IN; val t1 = t0 + ROWS_IN
        for (t in t0 until t1) { val go = t * HALF; for (c in 0 until HALF) { val x = g[go + c]; g[go + c] = gg[c] * (x * gx[c]) + gbeta[c] + x } }
        NetOps.linear(g, t0 * HALF, HALF, ROWS_IN, b.p2w, b.p2b, DIM, HALF, y, t0 * DIM, DIM)
    }
}
