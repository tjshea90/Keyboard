package app.kestrel.core.input.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** R66: caps lock and boxes that ask for capitals, for everything that puts a word in (letters, glides, the strip, a swap, a mend). */
class CapitalsTest {
    @Test fun aWordPickedWithCapsLockOnIsInCapitalsEvenWhenLettersOfItAreTyped() {
        val r = Rig(); r.act { lockShift() }.typeAll("HE"); r.act { pickWord("hello") }
        assertEquals("HELLO ", r.text); assertEquals(ShiftState.LOCK, r.c.shift)
    }
    @Test fun withoutTheLockAPickStillFollowsTheTypedLetters() {
        assertEquals("Hello ", Rig().also { it.act { tapShift() }.typeAll("he"); it.act { pickWord("Hello") } }.text)
        assertEquals("hello ", Rig().typeAll("he").also { it.act { pickWord("hello") } }.text)
    }
    @Test fun aSwapOfAnUppercaseWordWithAnApostropheStaysInCapitals() {
        val r = Rig(); r.act { lockShift(); commitGlide("don't") }; assertEquals("DON'T ", r.text)
        assertTrue(r.c.swapGlide("won't")); r.sync(); assertEquals("WON'T ", r.text)
    }
    @Test fun aSwapOfOneCapitalLetterIsACapitalisedWordUnlessLocked() {
        val r = Rig(); r.act { commitGlide("I") }; assertTrue(r.c.swapGlide("it")); r.sync(); assertEquals("It ", r.text)
        val s = Rig(); s.act { lockShift(); commitGlide("a") }; assertTrue(s.c.swapGlide("as")); s.sync(); assertEquals("AS ", s.text)
    }
    @Test fun aBoxThatAsksForCapitalsEverywhereGetsThem() {
        assertEquals("ABC1", Rig(caps = CapFlags.CHARACTERS).typeAll("abc1").text)
        assertEquals("HELLO THERE ", Rig(caps = CapFlags.CHARACTERS).also { it.act { commitGlide("hello") }; it.act { commitGlide("there") } }.text)
        assertEquals("HELLO ", Rig(caps = CapFlags.CHARACTERS).typeAll("he").also { it.act { pickWord("hello") } }.text)
    }
    @Test fun oneTapOnShiftStillGivesOneSmallLetterThere() {
        val r = Rig(caps = CapFlags.CHARACTERS).typeAll("a"); r.act { tapShift() }.typeAll("bc"); assertEquals("AbC", r.text)
    }
    @Test fun aBoxThatAsksForACapitalInEveryWordGetsOneAfterAGlideToo() {
        assertEquals("Hello There ", Rig(caps = CapFlags.WORDS).also { it.act { commitGlide("hello") }; it.act { commitGlide("there") } }.text)
        assertEquals("Hi You", Rig(caps = CapFlags.WORDS).typeAll("hi you").text)
    }
    @Test fun aSentenceBoxStillCapitalisesOnlyTheFirstWord() {
        assertEquals("Hello there ", Rig(caps = CapFlags.SENTENCES).also { it.act { commitGlide("hello") }; it.act { commitGlide("there") } }.text)
        assertEquals("Hello", Rig(caps = CapFlags.SENTENCES).typeAll("hello").text)
    }
}
