package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R45-3 (owner 2026-12-06: "I want the sensitivity to be extremely high so it always registers glide"). The touch layer (KeysView) calls a stroke a glide once it left its key by 8 dp and went 16 dp. The decoder used to answer
 * only strokes of 0.45 key widths or more: on phone keys (29-35 dp) that is 13-16 dp, the same thing, but on the tablet's keys (55 dp portrait, about 90 dp landscape) it is 25-41 dp, so a short flick between two neighbouring keys
 * was a glide to the touch layer and "no word" to the decoder: nothing typed. [GlideParams.forPitchDp] now sets the shortest answered stroke to 16 dp (never more than 0.45 key widths).
 */
class ShortFlickTest {
    private val lex = GlideEval.loadLexicon()

    /** A straight flick along the row from the key [a] towards [b], [lenPx] long, centred on the border between the two keys. */
    private fun flick(keys: GlideKeys, a: Char, b: Char, lenPx: Float): Pair<FloatArray, FloatArray> {
        val ax = keys.cx[a - 'a']; val bx = keys.cx[b - 'a']; val y = keys.cy[a - 'a']
        val mid = (ax + bx) / 2f; val dir = if (bx > ax) 1f else -1f
        val n = 10
        val xs = FloatArray(n) { mid - dir * lenPx / 2f + dir * lenPx * it / (n - 1) }
        val ys = FloatArray(n) { y }
        return xs to ys
    }

    private fun decode(keys: GlideKeys, p: GlideParams, f: Pair<FloatArray, FloatArray>) = GlideDecoder(keys, p).decode(f.first, f.second, f.first.size, listOf<GlideLexicon>(lex), null, 5, null)

    @Test fun theShortestAnsweredStrokeIsSixteenDpOnBigKeysAndUnchangedOnPhoneKeys() {
        assertEquals(0.45f, GlideParams.forPitchDp(29f).minLength, 0f)
        assertEquals(0.45f, GlideParams.forPitchDp(35f).minLength, 0f)
        assertEquals(16f / 55f, GlideParams.forPitchDp(55f).minLength, 1e-6f)
        assertEquals(16f / 91f, GlideParams.forPitchDp(91f).minLength, 1e-6f)
        assertEquals(0.45f, GlideParams().minLength, 0f)
    }

    @Test fun aShortFlickBetweenNeighbouringKeysIsAnsweredOnTheTabletKeys() {
        for ((w, h) in listOf(564f to 272f, 916f to 272f)) {
            val keys = GlideEval.keysFor(w, h)
            for ((a, b) in listOf('a' to 's', 'w' to 'e', 'r' to 'e')) for (len in listOf(18f, 22f, 28f)) {
                val f = flick(keys, a, b, len)
                val old = decode(keys, GlideParams(), f)                                   // the decoder before: 0.45 key widths
                val now = decode(keys, GlideParams.forPitchDp(keys.pitch), f)
                assertTrue("$a to $b, $len dp on ${w.toInt()} wide keys: nothing answered", now.isNotEmpty())
                assertTrue("$a to $b, $len dp: every answer is a word of two letters or more: ${now.map { it.text }}", now.all { it.text.length >= 2 })
                if (len < 0.45f * keys.pitch) assertTrue("$a to $b, $len dp: the old decoder was expected to give no answer", old.isEmpty())
            }
        }
    }

    @Test fun theOneWordOfAFlickBetweenAAndSIsAs() {
        val keys = GlideEval.keysFor(916f, 272f)
        val c = decode(keys, GlideParams.forPitchDp(keys.pitch), flick(keys, 'a', 's', 24f))
        assertTrue("the answers for a flick from a to s: ${c.map { it.text }}", c.take(5).any { it.text == "as" })
    }

    @Test fun phoneKeysAreAnsweredAsBefore() {
        val keys = GlideEval.keysFor(292f, 161f)
        for (len in listOf(6f, 10f)) {                                                          // under 0.45 key widths (13 dp): no answer, as before
            val f = flick(keys, 'a', 's', len)
            assertTrue(decode(keys, GlideParams.forPitchDp(keys.pitch), f).isEmpty())
        }
    }
}
