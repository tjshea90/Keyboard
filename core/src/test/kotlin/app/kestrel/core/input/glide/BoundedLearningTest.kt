package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * R45 (owner 2026-12-06: "I typed 'the' and it predicted 'thee'. Thee is a very rare word that I would probably never use"). Measured with the shipped word list and language model: ONE learned use of "of thee" made "thee" the first
 * answer for every glide of "the" after "of" (two uses after "all of"); the common-word guard could not undo it, and one-word learning alone never did it. What the person's own writing adds to a word of the shipped list is bounded
 * by the evidence ([GlideParams.learnCapBase]): a rare word seen once or twice cannot overtake a common look-alike of the same key path, a word the person really writes can.
 */
class BoundedLearningTest {
    private val lex = GlideEval.loadLexicon()
    private val keys = GlideEval.keysFor(564f, 272f)
    private val paths = run { val sim = GestureSim(keys, Random(7)); val noise = SimNoise.aim(8f); (0 until 60).mapNotNull { sim.path("the", noise) } }

    private fun share(p: GlideParams, pm: PersonalModel?, prev: String?, prev2: String? = null, word: String = "thee"): Int {
        val dec = GlideDecoder(keys, p); dec.personal = pm
        var n = 0; var hit = 0
        for (path in paths) {
            val c = dec.decode(path.xs, path.ys, path.xs.size, listOf<GlideLexicon>(lex), prev, 5, prev2)
            if (c.isEmpty()) continue
            n++; if (c[0].text == word) hit++
        }
        return 100 * hit / maxOf(n, 1)
    }

    private fun taught(prev: String?, uses: Int, prev2: String? = null, weight: Float = 1f) = PersonalModel().also { pm -> repeat(uses) { pm.add(prev, "thee", weight, prev2) } }

    private val BIG_GAP = 6f
    private val bounded get() = GlideParams.forPitchDp(keys.pitch)
    private val unbounded get() = GlideParams.forPitchDp(keys.pitch, learnCap = false)

    @Test fun theMeasuredFailureIsReal_oneUseOfOfTheeTurnedEveryTheAfterOfIntoThee() {
        assertEquals("the decoder before the bound: thee came first for every glide", 100, share(unbounded, taught("of", 1), "of"))
    }

    @Test fun oneUseOfOfTheeNoLongerChangesAnything() {
        assertEquals(0, share(bounded, taught("of", 1), "of"))
        assertEquals(0, share(bounded, taught("of", 3), "of"))
    }

    @Test fun twoUsesAfterAllOfNoLongerChangeAnything() {
        assertEquals(0, share(bounded, taught("of", 2, "all"), "of", "all"))
        assertEquals(0, share(bounded, taught("of", 5, "all"), "of", "all"))
    }

    @Test fun aWordPickedFromTheStripOnceWithTheWeightOfThreeIsStillBounded() {
        assertEquals(0, share(bounded, taught("of", 1, weight = 3f), "of"))
    }

    @Test fun aWordThePersonReallyWritesCanStillOvertakeItsLookAlike() {
        // 100 uses of "of thee" (and none of "of the"): the person plainly writes it, so learning wins as it always did
        assertTrue("100 uses must be enough", share(bounded, taught("of", 100), "of") >= 90)
    }

    @Test fun learningMoreAfterTheSameWordNeverMakesTheLiftSmaller() {
        var last = -1
        for (k in listOf(0, 1, 3, 10, 30, 100, 200)) { val s = share(bounded, taught("of", k), "of"); assertTrue("k=$k gave $s after $last", s >= last); last = s }
    }

    @Test fun withNothingLearnedTheAnswersAreTheSame() {
        val none = GlideDecoder(keys, bounded); val empty = GlideDecoder(keys, bounded); empty.personal = PersonalModel()
        val before = GlideDecoder(keys, unbounded)
        for (path in paths.take(20)) {
            val a = none.decode(path.xs, path.ys, path.xs.size, listOf<GlideLexicon>(lex), "of", 5, null)
            val b = empty.decode(path.xs, path.ys, path.xs.size, listOf<GlideLexicon>(lex), "of", 5, null)
            val c = before.decode(path.xs, path.ys, path.xs.size, listOf<GlideLexicon>(lex), "of", 5, null)
            assertEquals(a.map { it.text }, b.map { it.text }); assertEquals(a.map { it.text }, c.map { it.text })
            for (i in a.indices) { assertEquals(a[i].score, b[i].score, 0f); assertEquals(a[i].score, c[i].score, 0f) }
        }
    }

    @Test fun aLearnedCommonWordKeepsItsWholeLiftBecauseItsUsesAreMany() {
        val pm = PersonalModel(); repeat(400) { pm.add("of", "the", 1f) }
        val b = GlideDecoder(keys, bounded).also { it.personal = pm }; val u = GlideDecoder(keys, unbounded).also { it.personal = pm }
        assertEquals(u.nextLnProb(listOf<GlideLexicon>(lex), "of", "the"), b.nextLnProb(listOf<GlideLexicon>(lex), "of", "the"), 0f)
    }

    @Test fun theBoundOnlyAppliesToTheShippedList() {
        val own = ArrayLexicon(listOf("of" to 1000L, "thee" to 1L, "the" to 100000L))
        assertTrue(!own.isShipped); assertTrue(lex.isShipped)
        val pm = taught("of", 1)
        val b = GlideDecoder(keys, bounded).also { it.personal = pm }; val u = GlideDecoder(keys, unbounded).also { it.personal = pm }
        assertEquals("a list of the person's own words: learning lifts it as before", u.nextLnProb(listOf<GlideLexicon>(own), "of", "thee"), b.nextLnProb(listOf<GlideLexicon>(own), "of", "thee"), 0f)
        assertTrue("the shipped list: one sighting is bounded", b.nextLnProb(listOf<GlideLexicon>(lex), "of", "thee") < u.nextLnProb(listOf<GlideLexicon>(lex), "of", "thee") - 2f)
    }

    /**
     * The table the task asked for: pairs of a common word and a RARE look-alike with the same key path (a doubled letter counts once). When the rare word is at least [BIG_GAP] nats below the common one in that context
     * (the bound lets two sightings lift a word by 2 + 2.5 ln 3 = 4.75 nats), one or two sightings of the rare word after the word before it must never make it win more glides of the common word than the clean decoder
     * (no learning at all) lets it win; the decoder without the bound did, for the/thee at least. Pairs closer than that (bone/boone: two rare words, 1-3 nats apart) CAN flip from two sightings: that is the bound working as
     * designed (the evidence is the person's, the words are about equally likely), and a pick from the strip puts the other one first again.
     */
    @Test fun aTableOfRareLookAlikesNeverWinsFromOneOrTwoSightings() {
        val table = listOf(Triple("the", "thee", "of"), Triple("in", "inn", "live"), Triple("bone", "boone", "the"), Triple("me", "mee", "to"), Triple("be", "bee", "to"), Triple("so", "soo", "and"), Triple("do", "doo", "to"), Triple("at", "att", "look"))
        var tested = 0
        for ((common, rare, prev) in table) {
            if (lex.idOf(common) < 0 || lex.idOf(rare) < 0 || LearningReview.collapsed(common) != LearningReview.collapsed(rare)) continue
            val sim = GestureSim(keys, Random(11)); val noise = SimNoise.aim(8f)
            val ps = (0 until 40).mapNotNull { sim.path(common, noise) }
            if (ps.size < 20) continue
            val judge = GlideDecoder(keys, bounded)
            val gap = judge.cleanPrior(listOf<GlideLexicon>(lex), common, prev) - judge.cleanPrior(listOf<GlideLexicon>(lex), rare, prev)
            if (gap < BIG_GAP) { println("BOUNDED table: $common/$rare after $prev is only %.1f nats apart: not judged".format(gap)); continue }
            tested++
            fun wins(p: GlideParams, uses: Int): Int {
                val dec = GlideDecoder(keys, p); if (uses > 0) dec.personal = PersonalModel().also { pm -> repeat(uses) { pm.add(prev, rare, 1f) } }
                return ps.count { path -> dec.decode(path.xs, path.ys, path.xs.size, listOf<GlideLexicon>(lex), prev, 5, null).firstOrNull()?.text == rare }
            }
            val clean = wins(bounded, 0)
            for (uses in 1..2) assertTrue("$common/$rare after $prev (%.1f nats apart): $uses sighting(s) gave ${wins(bounded, uses)} of ${ps.size} wins for the rare word, the clean decoder $clean".format(gap), wins(bounded, uses) <= clean)
        }
        assertTrue("the table found only $tested usable pairs", tested >= 3)
    }

    @Test fun theEvidenceIsTheLargestOfTheWordThePairAndThePhrase() {
        val pm = PersonalModel()
        assertEquals(0f, pm.evidenceFor("thee", "of", "all"), 0f)
        pm.add("of", "thee", 1f); assertEquals(1f, pm.evidenceFor("thee", "of", null), 0f)
        pm.add("all of", "thee", 1f, "x"); pm.add("of", "thee", 1f, "all")
        assertTrue(pm.evidenceFor("thee", "of", "all") >= 2f)
        assertEquals(0f, pm.evidenceFor("the", "of", "all"), 0f)
    }

    @Test fun theCleanPriorIgnoresWhatWasLearned() {
        val dec = GlideDecoder(keys, bounded); dec.personal = taught("of", 50)
        val clean = dec.cleanPrior(listOf<GlideLexicon>(lex), "thee", "of")
        val plain = GlideDecoder(keys, bounded).cleanPrior(listOf<GlideLexicon>(lex), "thee", "of")
        assertEquals(plain, clean, 0f)
        assertTrue("thee is far rarer than the after of: $clean", clean < dec.cleanPrior(listOf<GlideLexicon>(lex), "the", "of") - 4f)
    }
}
