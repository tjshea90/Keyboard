package app.kestrel.core.input.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/** R65-3 (owner 2026-12-24: "If I erase a word, put that same word as a suggestion in case I deleted it on accident"). The controller side: what is offered, and that putting it back gives exactly the text there was. */
class ErasedTextTest {
    private fun Rig.erase(n: Int): Rig { repeat(n) { act { backspace() } }; return this }
    private fun Rig.back(): String? { val o = c.putBackErased(); sync(); check(); return o?.label }

    @Test fun aGlidedWordDeletedWithOnePressComesBackWhole() {
        val r = Rig(); r.act { commitGlide("hello") }.act { commitGlide("world") }
        assertEquals("hello world ", r.text)
        r.erase(1); assertEquals("hello ", r.text)
        assertEquals("world", r.c.erasedOffer()!!.label)
        assertEquals("world", r.back()); assertEquals("hello world ", r.text)
        assertNotNull("it is the last glide again: one more Backspace takes it whole", r.c.lastGlide)
        assertNull("nothing more to put back", r.c.erasedOffer())
        r.erase(1); assertEquals("hello ", r.text)
    }

    @Test fun aWordErasedLetterByLetterIsOfferedFromTheFirstLetterOn() {
        val r = Rig(); r.act { commitGlide("hello") }.act { commitGlide("world") }.act { type("x") }.erase(1).act { type(" ") }        // (an extra key: the glide is no longer deleted whole)
        r.erase(2); assertEquals("hello world", r.text); assertNull("only spaces went", r.c.erasedOffer())
        r.erase(1); assertEquals("hello worl", r.text)
        val o = r.c.erasedOffer()!!; assertEquals("world", o.label); assertTrue(o.half)
        r.erase(4); assertEquals("hello ", r.text); assertEquals("world", r.c.erasedOffer()!!.label)
        r.back(); assertEquals("hello world  ", r.text)
    }

    @Test fun aHalfErasedWordIsCompletedNotDoubled() {
        val r = Rig("see you tomorrow "); r.erase(5); assertEquals("see you tomo", r.text)
        assertEquals("tomorrow", r.back()); assertEquals("see you tomorrow ", r.text)
    }

    @Test fun severalWordsComeBackOneByOneInTheirOrder() {
        val r = Rig("we met him, today. "); val was = r.text
        r.act { deleteWord() }.act { deleteWord() }.act { deleteWord() }.act { deleteWord() }.act { deleteWord() }
        assertEquals("we ", r.text)
        assertEquals("met", r.back()); assertEquals("we met ", r.text)
        assertEquals("him", r.back()); assertEquals("we met him, ", r.text)
        assertEquals("today", r.back()); assertEquals(was, r.text)
        assertNull(r.back())
    }

    @Test fun aOneLetterWordComesAlongWithTheNext() {
        val r = Rig("and I think "); r.act { deleteWord() }.act { deleteWord() }
        assertEquals("and ", r.text); assertEquals("I think", r.c.erasedOffer()!!.label)
        r.back(); assertEquals("and I think ", r.text)
    }

    @Test fun theOfferEndsWithTheFirstThingWritten() {
        for (next in listOf<InputController.() -> Unit>({ type("a") }, { commitGlide("there") }, { pickWord("there") }, { paste("x") }, { type(",") })) {
            val r = Rig("hello world "); r.erase(6); assertNotNull(r.c.erasedOffer())
            r.act(next); assertNull(r.c.erasedOffer())
        }
    }

    @Test fun aStrayLetterTypedAndErasedKeepsTheOffer() {
        val r = Rig("hello world "); r.erase(6); r.act { type("l") }; assertNull(r.c.erasedOffer())
        r.erase(1); assertEquals("world", r.c.erasedOffer()!!.label)
        r.back(); assertEquals("hello world ", r.text)
    }

    @Test fun anotherWordErasedInTheSamePlaceTakesOver() {
        val r = Rig("say "); r.act { commitGlide("hello") }.erase(1).act { commitGlide("world") }.erase(1)
        assertEquals("world", r.c.erasedOffer()!!.label)
    }

    @Test fun aMoveOfTheCursorEndsIt() {
        val r = Rig("hello world "); r.erase(6); r.ed.userMove(2); r.sync()
        assertNull(r.c.erasedOffer())
    }

    @Test fun nothingIsOfferedInAPasswordBox() {
        val r = Rig("secret word ", kind = FieldKind.PASSWORD); r.erase(6); assertNull(r.c.erasedOffer()); assertNull(r.back())
    }

    @Test fun theMiddleOfAWordIsNotOfferedAsAWord() {
        val r = Rig("hello world", sel = 9); r.erase(3); assertEquals("hello ld", r.text); assertNull(r.c.erasedOffer())
    }

    @Test fun aWordStillBeingTappedSaysSo() {
        val r = Rig("say "); r.typeAll("hello").erase(5); val o = r.c.erasedOffer()!!; assertEquals("hello", o.label); assertTrue(o.unfinished)
        r.back(); assertEquals("say hello ", r.text)
        val q = Rig("say "); q.typeAll("hello ").erase(6); assertTrue(!q.c.erasedOffer()!!.unfinished); q.back(); assertEquals("say hello ", q.text)
    }

    @Test fun aRefusingEditorChangesNothing() {
        val r = Rig("hello world "); r.erase(6); r.ed.failing = true
        assertNull(r.c.putBackErased()); r.ed.failing = false; r.sync(); assertEquals("hello ", r.text)
    }

    /** Thousands of random erasings of random texts: putting everything back always gives the text there was, and never touches what still stood. */
    @Test fun puttingEverythingBackGivesTheTextThereWas() {
        val rnd = Random(65L); val parts = listOf("hello", "I", "a", "we're", "world", "met", "x", "42", "a1", ",", ".", " ", "  ", "(", ")", "-", "\u2019", "\uD83D\uDE00", "supercalifragilisticexpialidocious", "\n")
        repeat(4000) { round ->
            val sb = StringBuilder(); repeat(1 + rnd.nextInt(9)) { sb.append(parts[rnd.nextInt(parts.size)]); if (rnd.nextInt(3) > 0) sb.append(' ') }
            val was = sb.toString(); val r = Rig(was)
            repeat(1 + rnd.nextInt(6)) { if (rnd.nextBoolean()) r.act { deleteWord() } else r.erase(1 + rnd.nextInt(3)) }
            val left = r.text; assertTrue(was.startsWith(left))
            var steps = 0
            while (steps++ < 40) {
                val o = r.c.erasedOffer() ?: break
                assertTrue("round $round: '${o.label}' did not stand there: '$was'", was.contains(o.word)); assertNotNull(r.back())
                assertTrue("round $round: '$was' -> '${r.text}'", was.startsWith(r.text) || r.text == "$was ")
            }
            assertTrue(steps < 40)
        }
    }
}
