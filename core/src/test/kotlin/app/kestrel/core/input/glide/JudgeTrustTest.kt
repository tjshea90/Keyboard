package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** R60: the per-person weights of the word list and the shape network learn from what the person settles on, slowly, within bounds, and are saved with the personal model. */
class JudgeTrustTest {
    private fun c(text: String, score: Float, prior: Float) = GlideCandidate(text, score, 0f, prior, text.length)

    @Test fun shippedWeightsChangeNothing() {
        val t = JudgeTrust()
        val l = listOf(c("ave", -10f, -11f), c("and", -10.5f, -4f))
        val (out, j) = t.judge(l, floatArrayOf(-3f, -1f), 2f)
        assertSame(l, out)
        assertNotNull(j); assertEquals(listOf("ave", "and"), j!!.texts.toList()); assertTrue(j.netRan)
        assertEquals(-1f, j.term[1], 0f)
    }

    @Test fun aWordTheNetworkFavouredTeachesTrustInTheNetwork() {
        val t = JudgeTrust()
        // "and" was second; the network liked it better (term -1 against -6), the word list liked it no better
        repeat(200) { val (_, j) = t.judge(listOf(c("ave", -10f, -6f), c("and", -10.4f, -6f)), floatArrayOf(-6f, -1f), 2f); t.teach(j!!, "and", 1f) }
        assertTrue("net ${t.net}", t.net > 1.2f); assertEquals(1f, t.prior, 0.05f)
    }

    @Test fun aWordTheListFavouredTeachesTrustInTheList() {
        val t = JudgeTrust()
        repeat(200) { val (_, j) = t.judge(listOf(c("ave", -10f, -11f), c("and", -10.4f, -4f)), null, 2f); t.teach(j!!, "and", 1f) }
        assertTrue("prior ${t.prior}", t.prior > 1.2f); assertEquals(1f, t.net, 0f)
        // and with more trust in the list, "and" goes first
        val (out, _) = t.judge(listOf(c("ave", -10f, -11f), c("and", -10.4f, -4f)), null, 2f)
        assertEquals("and", out[0].text)
    }

    @Test fun boundsHoldAndAConfidentWordTeachesNothing() {
        val t = JudgeTrust()
        repeat(20000) { val (_, j) = t.judge(listOf(c("ave", -10f, -20f), c("and", -10.4f, -4f)), floatArrayOf(-40f, -1f), 2f); t.teach(j!!, "and", 1f) }
        assertTrue(t.prior <= JudgeTrust.PRIOR_MAX && t.net <= JudgeTrust.NET_MAX)
        val u = JudgeTrust()
        val (_, j) = u.judge(listOf(c("and", -2f, -4f), c("ave", -10f, -11f)), floatArrayOf(-1f, -8f), 2f)
        u.teach(j!!, "and", 1f)
        assertEquals(0f, u.lessons, 0f); assertTrue(u.isDefault)
        u.teach(j, "absent", 1f); assertEquals(0f, u.lessons, 0f)
    }

    @Test fun keptWordsTeachLessThanCorrections() {
        val a = JudgeTrust(); val b = JudgeTrust()
        repeat(50) {
            val l = listOf(c("ave", -10f, -11f), c("and", -10.4f, -4f))
            a.teach(a.judge(l, null, 2f).second!!, "and", 1f); b.teach(b.judge(l, null, 2f).second!!, "and", JudgeTrust.KEEP)
        }
        assertTrue(a.prior - 1f > 2f * (b.prior - 1f))
    }

    @Test fun savedWithThePersonalModelAndForgotten() {
        val m = PersonalModel()
        m.add(null, "and"); m.trust.set(1.3f, 0.7f, 42f)
        val back = PersonalModel.parse(m.serialize())
        assertEquals(1.3f, back.trust.prior, 0.001f); assertEquals(0.7f, back.trust.net, 0.001f); assertEquals(42f, back.trust.lessons, 0.01f)
        m.trust.set(1.3f, 0.7f, 42f, 5f); val on = PersonalModel.parse(m.serialize()); assertTrue(on.trust.inUse); assertEquals(5f, on.trust.edge, 0.01f)
        assertTrue("an older 4-number line still reads", PersonalModel.parse("j 1.2 0.9 3\n").trust.let { it.prior == 1.2f && !it.inUse })
        back.clear(); assertTrue(back.trust.isDefault); assertEquals(0f, back.trust.lessons, 0f)
        val fresh = PersonalModel(); fresh.mergeFrom(PersonalModel.parse(m.serialize())); assertEquals(1.3f, fresh.trust.prior, 0.001f)
        assertTrue("an untaught model writes no line", !PersonalModel().serialize().contains("j "))
    }

    @Test fun learnedWeightsAreNotUsedUntilTheyWin() {
        val t = JudgeTrust(); t.set(1.5f, 1f, 10f)
        assertTrue(!t.inUse); assertEquals(1f, t.usePrior, 0f)
        val l = listOf(c("ave", -10f, -11f), c("and", -10.4f, -4f))
        assertSame("waiting weights glide as shipped", l, t.judge(l, null, 2f).first)
        // corrections the learned weights would have got right and the shipped ones wrong switch them on
        repeat(5) { t.teach(t.judge(l, null, 2f).second!!, "and", 1f) }
        assertTrue("edge ${t.edge}", t.inUse); assertEquals("and", t.judge(l, null, 2f).first[0].text)
        // corrections they get wrong switch them off again
        repeat(30) { if (t.inUse) t.teach(t.judge(l, null, 2f).second!!, "ave", 1f) }
        assertTrue("edge ${t.edge}", !t.inUse); assertSame(l, t.judge(l, null, 2f).first)
    }

    @Test fun keptWordsAloneNeverSwitchTheLearnedWeightsOn() {
        val t = JudgeTrust()
        repeat(500) { val l = listOf(c("ave", -10f, -11f), c("and", -10.4f, -4f)); val (out, j) = t.judge(l, null, 2f); t.teach(j!!, out[0].text, JudgeTrust.KEEP) }
        assertTrue(!t.inUse)
    }

    @Test fun aLessonCountThatIsNoNumberIsRefused() {
        val t = JudgeTrust()
        t.set(1.5f, 1.5f, Float.NaN)
        assertTrue(t.isDefault); assertEquals(0f, t.lessons, 0f)
    }
}
