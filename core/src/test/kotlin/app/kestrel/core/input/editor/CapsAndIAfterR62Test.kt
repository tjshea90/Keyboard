package app.kestrel.core.input.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R62 (owner 2026-12-17): "it is still capitalizing the first letter when i select somewhere else within a sentence ... And it is still not capitalizing the word i even though i have the option turned on ... it
 * capitalized the last "i" at the end of the last sentence but not any of the other I."
 */
class CapsAndIAfterR62Test {
    private fun irig(text: String = "", noSuggestions: Boolean = false, kind: FieldKind = FieldKind.TEXT, on: Boolean = true): Rig {
        val r = Rig(text, kind = kind, noSuggestions = noSuggestions); r.c.capitalizeI = on; return r
    }

    // ---------------------------------------------------------------- capitals after a tap in the middle of a sentence

    @Test fun aTapAfterTheKeyboardLostTrackOfTheCursorWorksOutShiftAgain() {
        // At a sentence start Shift is on by itself; then a call fails (the keyboard no longer knows where the cursor is) and the person taps into the middle of the sentence.
        val r = Rig("We went to the shop. ", caps = CapFlags.SENTENCES); r.c.autoCaps()
        assertEquals("a new sentence starts with a capital", ShiftState.ONCE, r.c.shift)
        r.ed.failing = true; r.c.type("x"); r.ed.failing = false; r.sync()
        assertTrue("the keyboard lost track", r.c.selStart < 0 || r.text == "We went to the shop. ")
        r.ed.userMove(8); r.sync()
        assertEquals("a tap in the middle of the sentence has no capital", ShiftState.OFF, r.c.shift)
        r.typeAll("all "); assertEquals("We went all to the shop. ", r.text)
    }

    @Test fun afterEnterATapInTheMiddleOfASentenceHasNoCapital() {
        val r = Rig("We went to the shop", caps = CapFlags.SENTENCES); r.act { enter() }
        assertEquals("a new line starts with a capital", ShiftState.ONCE, r.c.shift)
        r.ed.userMove(8); r.sync()
        assertEquals("but a tap back into the sentence does not", ShiftState.OFF, r.c.shift)
    }

    @Test fun aShiftThePersonPressedIsTheirsAndIsNotTakenBackOrLearnedAsTheKeyboards() {
        val r = Rig("we went to ", caps = CapFlags.SENTENCES); r.c.autoCaps(); assertEquals(ShiftState.OFF, r.c.shift)
        r.act { tapShift() }; r.typeAll("rome"); assertEquals("we went to Rome", r.text)
        assertFalse("the person's own capital", r.c.capitalWasAutomatic("Rome"))
    }

    @Test fun aShiftThePersonPressedStaysTheirsAfterACursorMove() {      // R62 review: a later autoCaps used to call any Shift that was on "automatic"
        val r = Rig("we went to  ", caps = CapFlags.SENTENCES); r.c.autoCaps(); r.act { tapShift() }
        r.ed.userMove(11); r.sync()
        assertEquals("still on", ShiftState.ONCE, r.c.shift)
        r.typeAll("rome"); assertEquals("we went to Rome ", r.text)
        assertFalse("the person's capital is learned as theirs", r.c.capitalWasAutomatic("Rome"))
        val g = Rig("we went to  ", caps = CapFlags.SENTENCES); g.c.autoCaps(); g.act { tapShift() }; g.ed.userMove(11); g.sync()
        g.act { commitGlide("rome") }; assertFalse("a glide too", g.c.lastGlideAutoCapital)
    }

    @Test fun aCapitalTheKeyboardPutInByItselfIsMarkedAsTheKeyboards() {
        val r = Rig("we went to ", caps = CapFlags.SENTENCES); r.ed.capsModeAlways = true; r.c.autoCaps()    // an app that answers "capital" in the middle of a sentence
        assertEquals(ShiftState.ONCE, r.c.shift)
        r.typeAll("when"); assertEquals("we went to When", r.text)
        assertTrue("the keyboard's capital, not the person's habit", r.c.capitalWasAutomatic("When"))
        val s = Rig("we went to ", caps = CapFlags.SENTENCES); s.ed.capsModeAlways = true; s.c.autoCaps()
        s.act { commitGlide("when") }; assertTrue("a glided word too", s.c.lastGlideAutoCapital)
        val t = Rig("we went to "); t.act { tapShift() }; t.act { commitGlide("rome") }; assertFalse("a glide after the person's Shift is theirs", t.c.lastGlideAutoCapital)
    }

    // ---------------------------------------------------------------- the word i

    @Test fun aTappedIEndedByAGlideBecomesACapital() {
        val r = irig("so "); r.typeAll("i"); r.act { commitGlide("think") }
        assertEquals("so I think ", r.text)
        val q = irig("so ", noSuggestions = true); q.typeAll("i"); q.act { commitGlide("think") }
        assertEquals("a box that asks for no suggestions too", "so I think ", q.text)
    }

    @Test fun glideThenTappedIThenGlide() {
        val r = irig(); r.act { commitGlide("so") }; r.typeAll("i"); r.act { commitGlide("went") }
        assertTrue(r.text, r.text.startsWith("so I went"))
        assertFalse(r.text, r.text.contains(" i "))
    }

    @Test fun tappedContractionsEndedByAGlide() {
        for (w in listOf("i'm", "i'll", "i've", "i'd")) {
            val r = irig("well "); r.typeAll(w); r.act { commitGlide("going") }
            assertEquals("well ${"I" + w.substring(1)} going ", r.text)
        }
    }

    @Test fun anIAtTheStartOfTheBoxAndInTheMiddleOfTheText() {
        val r = irig(); r.typeAll("i"); r.act { commitGlide("think") }; assertEquals("I think ", r.text)
        val m = irig("we  went", noSuggestions = true); m.ed.userMove(3); m.sync(); m.typeAll("i"); m.act { commitGlide("all") }
        assertTrue(m.text, m.text.startsWith("we I all"))
    }

    @Test fun anIBeforePunctuationIsStillFixed() {
        val r = irig("so ", noSuggestions = true); r.typeAll("do i, or i? then i.")
        assertEquals("so do I, or I? then I.", r.text)
    }

    @Test fun wordsThatOnlyStartWithIAndOffAndOtherBoxesAreLeftAlone() {
        val a = irig("so "); a.typeAll("in"); a.act { commitGlide("time") }; assertTrue(a.text, a.text.startsWith("so in time"))
        val off = irig("so ", on = false); off.typeAll("i"); off.act { commitGlide("think") }; assertTrue(off.text, off.text.startsWith("so i think"))
        for (k in listOf(FieldKind.EMAIL, FieldKind.URL)) { val r = irig("", kind = k); r.typeAll("i"); r.act { commitGlide("think") }; assertFalse("never in $k: ${r.text}", r.text.startsWith("I")) }
        val dot = irig("a."); dot.typeAll("i"); dot.act { commitGlide("think") }; assertTrue("a.i. stays: ${dot.text}", dot.text.startsWith("a.i"))
    }
}
