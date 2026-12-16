package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** R32e: a rare first guess gives way to a much commoner one that fits almost as well, and to nothing else. */
class CommonGuardTest {
    private fun c(text: String, score: Float, prior: Float) = GlideCandidate(text, score, 0f, prior, text.length)
    private fun texts(l: List<GlideCandidate>) = l.map { it.text }

    @Test fun aRareFirstGuessGivesWayToACommonOneThatFitsAlmostAsWell() {
        val l = listOf(c("ave", -10.0f, -11.2f), c("and", -11.5f, -3.7f), c("ace", -12f, -9f))
        assertEquals(listOf("and", "ave", "ace"), texts(CommonGuard.apply(l)))
        val f = listOf(c("fur", -5f, -11.3f), c("for", -6f, -4.5f))
        assertEquals(listOf("for", "fur"), texts(CommonGuard.apply(f)))
    }

    @Test fun theRareWordStaysAmongTheGuesses() {
        val out = CommonGuard.apply(listOf(c("ave", -10f, -11.2f), c("and", -11f, -3.7f)))
        assertEquals(2, out.size); assertEquals("ave", out[1].text)
    }

    @Test fun nothingChangesWhenTheCommonOneFitsMuchWorse() {
        val allowed = CommonGuard.MARGIN + CommonGuard.SLOPE * ((11.2f - 3.7f) - CommonGuard.AT)
        val l = listOf(c("ave", -10f, -11.2f), c("and", -10f - allowed - 0.5f, -3.7f))
        assertSame(l, CommonGuard.apply(l))
        assertEquals("just inside the margin it moves", "and", CommonGuard.apply(listOf(l[0], c("and", -10f - allowed + 0.2f, -3.7f)))[0].text)
    }

    @Test fun aSmallerGapNeedsTheCommonWordToFitNearlyAsWell() {
        // R59: from 4 nats (about 55 times rarer) the guard looks, but at 4.5 nats the margin is only 3 - 0.75 x 1.5 = 1.875
        val near = listOf(c("biz", -10f, -9.5f), c("by", -11.5f, -5.0f))
        assertEquals("by", CommonGuard.apply(near)[0].text)
        val far = listOf(c("biz", -10f, -9.5f), c("by", -12.2f, -5.0f))
        assertSame(far, CommonGuard.apply(far))
        val small = listOf(c("reap", -10f, -8.0f), c("real", -10.1f, -4.5f))
        assertSame("3.5 nats is below the gap the guard looks at", small, CommonGuard.apply(small))
    }

    @Test fun aWordThisPersonMendedBeforeIsPutBackFirstAfterTheNetwork() {
        val pm = PersonalModel()
        val l = listOf(c("access", -10f, -8f), c("and", -12f, -3.7f), c("ave", -12.5f, -11f))
        assertSame("nothing learned: nothing changes", l, CorrectionLift.apply(pm, l))
        pm.addConfusion("access", "and", 3f)
        assertEquals(listOf("and", "access", "ave"), texts(CorrectionLift.apply(pm, l)))
        val far = listOf(c("access", -10f, -8f), c("and", -14f, -3.7f))
        assertSame("never more than the cap: a path that clearly is the other word wins", far, CorrectionLift.apply(pm, far))
        assertSame("a mend for another pair does nothing here", l, CorrectionLift.apply(PersonalModel().also { it.addConfusion("ave", "and", 3f) }, l))
    }

    @Test fun nothingChangesWhenTheDifferenceInCommonnessIsSmall() {
        val l = listOf(c("make", -10f, -6.7f), c("made", -10.5f, -5.5f), c("fur", -10.2f, -11f))
        val two = listOf(l[0], l[1])
        assertSame("a gap of 1.2 nats is no reason: both are ordinary words", two, CommonGuard.apply(two))
        assertEquals("make", CommonGuard.apply(l)[0].text)
    }

    @Test fun aRareWordThePersonUsesIsNotRareBecauseItsPriorCarriesWhatTheyTyped() {
        val l = listOf(c("maggie", -10f, -4.0f), c("make", -10.5f, -6.7f))     // (a name this person writes: its prior is high)
        assertSame(l, CommonGuard.apply(l))
    }

    @Test fun ofSeveralCommonGuessesTheBestFittingOneWins() {
        val l = listOf(c("ave", -10f, -11.2f), c("and", -12f, -3.7f), c("any", -11f, -5f))
        assertEquals("any", CommonGuard.apply(l)[0].text)
    }

    @Test fun aCommonFirstGuessIsLeftAloneAndShortListsAreSafe() {
        val l = listOf(c("and", -10f, -3.7f), c("ave", -9.5f, -11.2f)); assertSame(l, CommonGuard.apply(l))
        val one = listOf(c("ave", -10f, -11.2f)); assertSame(one, CommonGuard.apply(one)); assertEquals(emptyList<GlideCandidate>(), CommonGuard.apply(emptyList()))
    }

    @Test fun onlyTheFirstFiveGuessesAreLookedAt() {
        val l = listOf(c("ave", -10f, -11.2f), c("a1", -10.1f, -11f), c("a2", -10.2f, -11f), c("a3", -10.3f, -11f), c("a4", -10.4f, -11f), c("and", -10.5f, -3.7f))
        assertSame(l, CommonGuard.apply(l))
    }
}
