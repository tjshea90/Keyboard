package app.kestrel.core.input.glide

import kotlin.math.abs

/**
 * R46: the whole official FUTO Swipe stack as ONE network for the rescorer: the encoder ([FutoNet], any layout) and, for the English QWERTY letter keys, the decoder ([FutoDecoder]) that sharpens
 * its answer. Measured on 6 000 real swipes (research/R46-futo-official-model.md section 3e) the pair is the better second opinion on our own decoder: 94.9 % first choice against 94.5 % for the
 * open network it replaced, and 94.0 % for the encoder alone.
 *
 * The weights are FUTO's ("FUTO Swipe", used under the FUTO Model Weights License 1.0; the keyboard shows "Powered by FUTO Swipe" in Settings). Not thread safe: one instance per decoding thread.
 */
class FutoStack(private val encoder: FutoNet, private val decoder: FutoDecoder?) : EmissionNet {
    override val frames: Int get() = FutoNet.T_OUT

    /** R56: the threads that share the work of both networks (null: this thread alone). The same answer either way. Set by whoever owns the stack, on the thread that runs it. */
    var gang: Gang?
        get() = encoder.gang
        set(value) { encoder.gang = value; decoder?.gang = value }

    /** True when the decoder is loaded: the answer of [emissions] is the refined one (for QWERTY letter keys). */
    val refines: Boolean get() = decoder != null

    /** The rescorer's weight that measured best for this stack (the refined stack is trusted more than the bare encoder). */
    val suggestedWeight: Float get() = if (decoder != null) 2.0f else 1.2f

    override fun trajectory(xs: FloatArray, ys: FloatArray, ts: FloatArray, n: Int): FloatArray? = FutoNet.trajectoryOf(xs, ys, ts, n)

    /** 32 x (k + 1) log-probabilities (letters = key ids, blank = k). The decoder only runs for the 26 letter keys of a QWERTY layout (a..z = ids 0..25, the model's own table within [LAYOUT_TOLERANCE]); any other layout gets the encoder's answer. */
    override fun emissions(xy: FloatArray, keys: FloatArray, k: Int): FloatArray {
        val em = encoder.emissions(xy, keys, k)
        val d = decoder
        return if (d != null && k == 26 && isQwerty(keys)) d.refine(em, encoder.coeff, encoder.gate) else em
    }

    companion object {
        /** How far (in 0..1 of the letter area) a key centre may sit from the model's QWERTY table and still count as QWERTY: a key is 0.1 wide, the next layouts (AZERTY, QWERTZ) move keys by 0.1 or more. */
        const val LAYOUT_TOLERANCE = 0.05f

        /** The model card's key centres for a..z on the unit square of the letter area (x, y pairs): the layout the decoder was trained on. */
        private val QWERTY = floatArrayOf(
            0.10f, 0.500f, 0.60f, 0.833f, 0.40f, 0.833f, 0.30f, 0.500f, 0.25f, 0.167f, 0.40f, 0.500f, 0.50f, 0.500f, 0.60f, 0.500f, 0.75f, 0.167f, 0.70f, 0.500f, 0.80f, 0.500f, 0.90f, 0.500f, 0.80f, 0.833f,
            0.70f, 0.833f, 0.85f, 0.167f, 0.95f, 0.167f, 0.05f, 0.167f, 0.35f, 0.167f, 0.20f, 0.500f, 0.45f, 0.167f, 0.65f, 0.167f, 0.50f, 0.833f, 0.15f, 0.167f, 0.30f, 0.833f, 0.55f, 0.167f, 0.20f, 0.833f)

        /** [keys] (26 centre pairs a..z, 0..1 of the letter area) are the QWERTY layout the decoder knows. */
        fun isQwerty(keys: FloatArray): Boolean {
            if (keys.size < QWERTY.size) return false
            for (i in QWERTY.indices) if (abs(keys[i] - QWERTY[i]) > LAYOUT_TOLERANCE) return false
            return true
        }

        /** Parses the two weight files (tools/futo/pte_to_swen*.py); [decoderBytes] null = encoder only. Throws on a damaged file. */
        fun load(encoderBytes: ByteArray, decoderBytes: ByteArray?): FutoStack = FutoStack(FutoNet.load(encoderBytes), decoderBytes?.let { FutoDecoder.load(it) })
    }
}
