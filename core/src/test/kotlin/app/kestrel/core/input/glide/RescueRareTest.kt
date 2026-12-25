package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R42 (owner 2026-12-01: "i just typed the word in and it typed iv"). On 12 703 REAL swipes the shipped decoder gave "iv" for two glides of "in" / "on": the finger had lifted a key and a half beside the "n", the strict pass dropped every
 * word whose fit was worse than [GlideParams.maxPerLetter] ("in" among them) and kept "iv", "inc", "pub"; the relaxed pass, which would have let the language prefer "in" by nine nats, only ran when the strict pass found NOTHING.
 * Now it also runs when the strict answer is itself a rare word ([GlideParams.rescueBelow]). R65: the search's limits are wide enough to hold "in" from the start, so the second look is off; the owner's words are still checked here.
 */
class RescueRareTest {
    private val lex = GlideEval.loadLexicon()

    private class Path(val xs: FloatArray, val ys: FloatArray)

    /** A straight-pieces glide through the letters of [word] whose LAST point is moved by ([dx], [dy]) key pitches from the last letter's centre: a finger that lifted beside the key it aimed at. */
    private fun glide(keys: GlideKeys, word: String, dx: Float, dy: Float): Path {
        val pts = ArrayList<Pair<Float, Float>>()
        for (i in 0 until word.length - 1) pts.add(keys.cx[word[i] - 'a'] to keys.cy[word[i] - 'a'])
        val last = word.last() - 'a'
        pts.add((keys.cx[last] + dx * keys.pitch) to (keys.cy[last] + dy * keys.pitch))
        val xs = FloatArray(24); val ys = FloatArray(24)
        for (i in 0 until 24) { val t = i / 23f * (pts.size - 1); val a = t.toInt().coerceAtMost(pts.size - 2); val f = t - a; xs[i] = pts[a].first + (pts[a + 1].first - pts[a].first) * f; ys[i] = pts[a].second + (pts[a + 1].second - pts[a].second) * f }
        return Path(xs, ys)
    }

    private fun first(dec: GlideDecoder, p: Path, prev: String? = null) = dec.decode(p.xs, p.ys, p.xs.size, listOf(lex), prev, 5).firstOrNull()?.text

    /** The search as it was before R65, without and with R42's second look (the labs still compare with it). */
    private fun old(keys: GlideKeys) = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp, rescueBelow = -100f, r65 = false))
    private fun rescued(keys: GlideKeys) = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp, r65 = false))
    private fun shipped(keys: GlideKeys) = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp))
    private val hands = listOf("phone" to GlideEval.keysFor(292f, 161f), "tablet" to GlideEval.keysFor(564f, 272f))
    private val short = listOf("in", "on", "as", "is", "it", "of", "to", "at", "be", "by", "he", "we", "me", "my", "so", "up", "do", "go", "no", "or", "if", "an")

    @Test fun theSecondLookIsNotNeededAnyMoreAndOff() {
        assertTrue(GlideParams.DEFAULT_RESCUE_BELOW > -50f)
        assertEquals(GlideParams.DEFAULT_RESCUE_BELOW, GlideParams.forPitchDp(40f, r65 = false).rescueBelow, 0f)
        assertEquals("R65: the wider search holds the common words from the start; the second look only cost time", -100f, GlideParams.forPitchDp(40f).rescueBelow, 0f)
    }

    @Test fun anInGlideThatLiftsBesideTheNKeyIsNotTurnedIntoIv() {
        for ((label, keys) in hands) {
            for ((dx, dy) in listOf(-1.5f to 0.5f, -1.5f to 0.75f, -1.75f to 0.75f)) {
                val p = glide(keys, "in", dx, dy)
                assertEquals("$label: the old strict pass gives the rare word (this is the owner's bug, so the test proves something)", "iv", first(old(keys), p))
                assertEquals("$label: R42's second look gave the word the language prefers", "in", first(rescued(keys), p))
                assertTrue("$label: the search of today gives an everyday word without it (\"on\", drawn a key to the left, fits as well): ${first(shipped(keys), p)}", first(shipped(keys), p) in listOf("in", "on"))
            }
        }
    }

    @Test fun aShortEverydayWordComesOutRareLessOftenThanWithTheSecondLook() {
        for ((label, keys) in hands) { val d = shipped(keys); val o = rescued(keys); var n = 0; var rareBefore = 0; var rareNow = 0; var rightBefore = 0; var rightNow = 0
            for (w in short) for (dxi in -7..7 step 2) for (dyi in -4..4 step 2) {
                val p = glide(keys, w, dxi * 0.25f, dyi * 0.25f); val c = d.decode(p.xs, p.ys, 24, listOf(lex), null, 5).firstOrNull() ?: continue; val b = o.decode(p.xs, p.ys, 24, listOf(lex), null, 5).firstOrNull()
                n++; if (c.prior < GlideParams.DEFAULT_RESCUE_BELOW) rareNow++; if (c.text == w) rightNow++
                if ((b?.prior ?: 0f) < GlideParams.DEFAULT_RESCUE_BELOW) rareBefore++; if (b?.text == w) rightBefore++
            }
            println("$label: of $n lifts up to 1.75 keys off, a rare word $rareBefore times before and $rareNow now; the right word $rightBefore times before and $rightNow now")
            assertTrue("$label: the grid has cases ($n), rare words $rareBefore times with R42's second look and $rareNow with today's search", n > 500 && rareNow < rareBefore)
            assertTrue("$label: and the right word more often ($rightBefore, $rightNow)", rightNow > rightBefore)
        }
    }

    @Test fun aGlideDrawnClearlyThroughARareWordStillGivesIt() {
        // the search alone puts the common neighbour a hair ahead ("if" for "iv"), so close that the network is asked, and the network has seen where the finger lifted
        val keys = hands[1].second; val p = glide(keys, "iv", 0f, 0f); val c = shipped(keys).decode(p.xs, p.ys, 24, listOf(lex), null, 40)
        assertTrue("the rare word is among the first two and within the network's reach: ${c.take(3).map { it.text + " " + it.score }}", c.take(2).any { it.text == "iv" } && c[0].score - c.first { it.text == "iv" }.score < 1f)
        val enc = java.io.File("../ime/src/main/assets/glide/futo_encoder.bin").readBytes(); val dec = java.io.File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes()
        val o = ShapeRescorer(FutoStack.load(enc, dec), keys).rescore(p.xs, p.ys, FloatArray(24) { it * 14f }, 24, c)
        assertTrue("a clean glide of the rare word still offers it on the strip: ${o.candidates.take(3).map { it.text }}", o.candidates.take(3).any { it.text == "iv" })
    }

    @Test fun diagnosticsCountTheRareAnswersAndTheRescues() {
        val st = GlideStats()
        st.onDecoded(10, true); st.onRareFirst(learnedLifted = false); st.onRareFirst(learnedLifted = true); st.onRescued()
        val line = st.line()
        assertTrue(line, line.contains("a rare word came first 2 times (your own use had lifted 1 of them)"))
        assertTrue(line, line.contains("a rare answer replaced by a commoner word the first look had dropped 1 times"))
        assertNotEquals("", line)
    }
}
