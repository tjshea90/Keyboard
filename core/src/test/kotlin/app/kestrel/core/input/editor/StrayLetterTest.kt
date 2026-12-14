package app.kestrel.core.input.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** R58 (owner 2026-12-14): a thumb that reached for erase after a wrong glide typed L or K instead. Taking that letter back must leave "one Backspace deletes the glided word" as it was. */
class StrayLetterTest {
    @Test fun theBackspaceThatTakesAStrayLetterBackGivesTheGlideBack() {
        val r = Rig("hi"); r.act { commitGlide("there") }; r.act { type("l") }
        assertEquals("hi there l", r.text); assertNull(r.c.lastGlide); assertTrue(r.c.strayPending)
        r.act { backspace() }
        assertEquals("hi there ", r.text); assertNotNull("the glide is the last thing again", r.c.lastGlide); assertTrue(r.c.strayUndone)
        r.act { backspace() }
        assertEquals("one more Backspace deletes the glided word whole", "hi", r.text); assertFalse(r.c.strayUndone)
    }

    @Test fun twoLettersAreAWordNotAStrayLetter() {
        val r = Rig("hi"); r.act { commitGlide("there") }; r.act { type("l"); type("o") }
        r.act { backspace() }; r.act { backspace() }
        assertEquals("hi there ", r.text); assertNull(r.c.lastGlide)
        r.act { backspace() }; assertEquals("hi there", r.text)
    }

    @Test fun aLetterNotRightAfterAGlideGivesNothingBack() {
        val r = Rig("hi "); r.act { type("l") }; assertFalse(r.c.strayPending)
        r.act { backspace() }; assertEquals("hi ", r.text); assertNull(r.c.lastGlide)
    }

    @Test fun aSpaceAfterTheStrayLetterEndsIt() {
        val r = Rig(); r.act { commitGlide("hello") }; r.act { type("l"); space() }
        assertFalse(r.c.strayPending)
        r.act { backspace() }; r.act { backspace() }
        assertEquals("hello ", r.text); assertNull(r.c.lastGlide)
    }

    @Test fun anAppThatChangedTheTextMeanwhileGetsNoGlideBack() {
        val r = Rig(); r.act { commitGlide("hello") }; r.act { type("l") }
        r.ed.appSetText("bye l"); r.sync()
        r.act { backspace() }
        assertNull("the text no longer ends with the glide: nothing is given back", r.c.lastGlide); assertFalse(r.c.strayUndone)
    }
}
