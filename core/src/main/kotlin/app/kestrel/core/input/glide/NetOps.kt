package app.kestrel.core.input.glide

/** The few numeric kernels the FUTO network classes share (plain loops, no allocation; the tablet's runtime does not vectorise, so the loops are blocked by hand). */
internal object NetOps {
    /**
     * out[t * outStride + outOff + o] = bias[o] + sum over i < n of x[xOff + t * xStride + i] * wt[o * n + i] for t < tn, o < on (both even; 2 x 2 results per pass over the inputs: half the loads per multiply).
     */
    fun linear(x: FloatArray, xOff: Int, xStride: Int, tn: Int, wt: FloatArray, bias: FloatArray, on: Int, n: Int, out: FloatArray, outOff: Int, outStride: Int) {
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

    /** The reader of the weight files written by tools/futo/pte_to_swen*.py (magic `SWEN`, version 1: [i32 nameLen][name][i32 ndim][i32 dims][f32 data] per tensor, little endian). Throws on a malformed file. */
    fun readSwen(bytes: ByteArray): Map<String, FloatArray> {
        val b = java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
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
        return m
    }
}
