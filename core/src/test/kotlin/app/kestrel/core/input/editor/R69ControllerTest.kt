package app.kestrel.core.input.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** R69 (the audit of 2026-12-31): what changed in the text controller. */
class R69ControllerTest {
    private fun two(text: String): Pair<String?, String?> { val c = Rig(text).c; val t = c.previousTwo(); assertEquals("both readings agree on '$text'", t.second, c.previousWord()); return t }

    // F1
    @Test fun anIFixedByAccidentAndTakenBackInTheStripIsNotFixedAgain() {
        val r = Rig("")
        r.act { type("i") }.act { typeCorrected("I", " ") }
        assertEquals("I ", r.text)
        r.act { assertTrue(undoCorrection()) }
        assertEquals("i ", r.text)
        r.act { backspace() }.act { type(" ") }
        assertEquals("the small i stays, as after a Backspace that takes the fix back", "i ", r.text)
    }

    // F2
    @Test fun erasingAGlidedWordClosesItsBatchEvenWhenTheAppThrows() {
        val ed = FakeEditor("so ")
        var bomb = false; var open = 0
        val c = InputController(object : EditorBridge by ed {
            override fun beginBatch(): Boolean { open++; return ed.beginBatch() }
            override fun endBatch(): Boolean { open--; return ed.endBatch() }
            override fun deleteSurrounding(before: Int, after: Int): Boolean { if (bomb) throw IllegalStateException("the app"); return ed.deleteSurrounding(before, after) }
        })
        c.startInput(FieldInfo(initialSelStart = 3, initialSelEnd = 3))
        c.commitGlide("hello"); assertEquals("so hello ", ed.text)
        c.backspace(); assertEquals("so ", ed.text); assertEquals(0, open)
        c.commitGlide("hello"); bomb = true
        try { c.backspace(); throw AssertionError("the app's error should come through") } catch (e: IllegalStateException) { }
        assertEquals("a batch is open now", 1, open)
        c.recover(); assertEquals("and closed again", 0, open)
    }

    @Test fun erasingAGlidedWordIsStillOurOwnEdit() {
        val r = Rig("so "); r.act { commitGlide("hello") }.act { backspace() }
        assertEquals("so ", r.text); assertEquals("no report was taken for somebody else's", 0, r.foreign)
    }

    // F3
    @Test fun aFixWhoseWordWasEndedByALateReportOnlyTypesTheMark() {
        val r = Rig("", inlineReports = false)
        r.act { type("t"); type("e"); type("h") }
        r.ed.finishComposing(); r.ed.updates.clear()                                    // the app ended the word by itself, and its report arrives inside the next call
        r.ed.inlineSink = null
        r.c.onSelectionUpdate(3, 3, -1, -1)
        r.c.typeCorrected("the", " "); r.sync()
        assertEquals("nothing is lost and nothing is written twice", "teh ", r.text)
    }

    // F4
    @Test fun aWordWithCapitalsOfItsOwnKeepsThemAtTheStartOfASentence() {
        fun once(f: InputController.() -> Unit): String { val r = Rig(""); r.act { tapShift() }.act(f); return r.text }
        for ((w, want) in listOf("iPhone" to "iPhone ", "eBay" to "eBay ", "hello" to "Hello ")) {
            assertEquals(want, once { commitGlide(w) }); assertEquals(want, once { pickWord(w) })
            assertEquals("swapped", want, once { commitGlide("there"); swapGlide(w) })
            assertEquals("and swapped back", "There ", once { commitGlide(w); swapGlide("there") })
            assertEquals("auto-fixed", want, once { type("i"); type("x"); typeCorrected(w, " ") })
        }
        val r = Rig("so "); r.act { commitGlide("iPhone") }.act { swapGlide("there") }; assertEquals("no capital was asked for", "so there ", r.text)
        val l = Rig(""); l.act { lockShift() }.act { commitGlide("iPhone") }; assertEquals("IPHONE ", l.text)
    }

    // F5
    @Test fun aNewLineEndsTheWordsBefore() {
        assertEquals(null to null, two("hello\n")); assertEquals(null to null, two("hello\n  "))
        assertEquals(null to "world", two("hello\nworld ")); assertEquals("world" to "again", two("hello\nworld again "))
        assertEquals("a" to "b", two("a  b ")); assertEquals("a" to "b", two("a\tb\u00A0"))
        assertEquals(null to null, two("' ")); assertEquals(null to null, two("hello ' "))
        assertEquals(null to null, two("hello. ")); assertEquals(null to null, two("")); assertEquals(null to "hello", two("(hello "))
        assertEquals(null to "world", two("4 world ")); assertEquals("don't" to "go", two("Don't go"))
    }

    // F22
    @Test fun aCommaDoesNotWipeTheWordBeforeIt() {
        assertEquals(null to "hello", two("hello, ")); assertEquals("a" to "b", two("a, b ")); assertEquals("yes" to "but", two("yes; but, "))
        assertEquals(null to null, two("hello, , ")); assertEquals(null to null, two(", ")); assertEquals(null to null, two("3, ")); assertEquals(null to null, two("hello! "))
    }

    // F27
    @Test fun theUnfinishedWordOfASentMessageIsHandedOverOnce() {
        val r = Rig(""); r.typeAll("see you soon")
        r.ed.appSetText(""); r.sync()
        val l = r.c.takeLostWord(); assertNotNull(l); assertEquals("soon", l!!.word); assertEquals("you", l.prev); assertEquals("see", l.prev2); assertNull("once", r.c.takeLostWord())
        val f = Rig(""); f.typeAll("see you soon "); f.ed.appSetText(""); f.sync(); assertNull("a finished word was learned already", f.c.takeLostWord())
        val m = Rig(""); m.typeAll("see you soon"); m.ed.appSetText("something else"); m.sync(); assertNull("the box is not empty", m.c.takeLostWord())
        val p = Rig(""); p.act { paste("pasted") }; p.ed.appSetText(""); p.sync(); assertNull("a pasted word", p.c.takeLostWord())
        assertFalse(r.c.before.isNotEmpty())
    }
}
