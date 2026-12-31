package app.kestrel.core.input.glide

import app.kestrel.core.input.Key
import app.kestrel.core.input.editor.FieldKind
import app.kestrel.core.input.editor.Rig
import app.kestrel.core.input.glide.TypingLog.How
import app.kestrel.core.input.glide.TypingLog.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import java.util.concurrent.Executor

/** R50: the typing check's list (its rules), and what the glide session and the tap learner hand it. */
class TypingLogTest {
    private var now = 1_000_000L
    private val saves = ArrayList<String>()
    private fun log(max: Int = TypingLog.MAX_ENTRIES) = TypingLog({ now }, max) { saves.add(it) }

    // ---------------------------------------------------------------- the list itself

    @Test fun onlyPlainWordsAreKept() {
        val l = log()
        for (w in listOf("hello", "Don't", "well-known", "café", "4567", "a1b2", "3.14", "1,000", "12:30", "1/2")) l.record(w, How.TAP, Kind.TAP_KNOWN)
        for (w in listOf("", "  ", "hello world", "x\ty", "'", "-", "mail@home.com", "a".repeat(41), "tab\nnew", "3.", ".5", "a.b", "7,,8")) l.record(w, How.TAP, Kind.TAP_KNOWN)
        assertEquals(listOf("hello", "don't", "well-known", "café", "4567", "a1b2", "3.14", "1,000", "12:30", "1/2"), l.snapshot().map { it.word })
    }

    @Test fun theListKeepsFiveThousandEntries() {
        assertEquals(5000, TypingLog.MAX_ENTRIES)
        val l = log(); repeat(5003) { l.record("w$it", How.TAP, Kind.TAP_UNJUDGED) }
        assertEquals(5000, l.size); assertEquals("w3", l.snapshot().first().word); assertEquals("w5002", l.snapshot().last().word)
        assertEquals("a saved list reads back whole", 5000, TypingLog.parse(l.serialize()).size)
    }

    @Test fun theOldestGoWhenTheListIsFullAndTheGuessIsNeverTheWordItself() {
        val l = log(max = 3)
        for (w in listOf("one", "two", "three", "four")) l.record(w, How.GLIDE, Kind.GLIDE_PICKED, if (w == "four") "four" else "xx")
        assertEquals(listOf("two", "three", "four"), l.snapshot().map { it.word })
        assertNull(l.snapshot().last().guess)
    }

    @Test fun verdictsFollowTheKind() {
        assertEquals(TypingLog.VERDICT_RIGHT, Kind.verdict(Kind.GLIDE_KEPT)); assertEquals(TypingLog.VERDICT_RIGHT, Kind.verdict(Kind.TAP_PICKED))
        assertEquals(TypingLog.VERDICT_WRONG, Kind.verdict(Kind.GLIDE_PICKED)); assertEquals(TypingLog.VERDICT_WRONG, Kind.verdict(Kind.TAP_FIX_UNDONE))
        assertEquals(TypingLog.VERDICT_NONE, Kind.verdict(Kind.TAP_UNJUDGED))
        for (k in 1..Kind.LAST) assertTrue(Kind.valid(k)); assertFalse(Kind.valid(0)); assertFalse(Kind.valid(Kind.LAST + 1))
    }

    @Test fun aDeletedGlideReadsAsMeantWordOnceTheReplacementIsKnown() {
        val l = log()
        l.deletedGlide("ave")
        assertEquals("ave", l.snapshot().single().word); assertTrue(l.snapshot().single().wrong)
        assertTrue(l.resolveDeleted("and"))
        val e = l.snapshot().single(); assertEquals("and", e.word); assertEquals("ave", e.guess); assertEquals(Kind.GLIDE_DELETED, e.kind)
        assertFalse("only once", l.resolveDeleted("or"))
    }

    @Test fun aDeletedGlideIsNotMatchedAfterAnotherWordOrTooLate() {
        val l = log(); l.deletedGlide("ave"); l.record("x", How.TAP, Kind.TAP_KNOWN); assertFalse(l.resolveDeleted("and"))
        val l2 = log(); l2.deletedGlide("ave"); now += TypingLog.RESOLVE_MS + 1; assertFalse(l2.resolveDeleted("and")); assertEquals("ave", l2.snapshot().single().word)
    }

    @Test fun takingAnAutomaticFixBackTurnsItIntoAWrongFix() {
        val l = log(); l.record("the", How.TAP, Kind.TAP_FIX_KEPT, "teh")
        l.fixUndone("the", "teh")
        val e = l.snapshot().single(); assertEquals(Kind.TAP_FIX_UNDONE, e.kind); assertEquals("teh", e.word); assertEquals("the", e.guess)
        l.fixUndone("the", "teh"); assertEquals(1, l.size)                           // nothing left to undo
    }

    @Test fun perWordPutsTheMostOftenWrongFirst() {
        val l = log()
        repeat(3) { l.record("and", How.GLIDE, Kind.GLIDE_KEPT) }; l.record("and", How.GLIDE, Kind.GLIDE_PICKED, "ave")
        repeat(2) { l.record("the", How.TAP, Kind.TAP_KNOWN) }
        l.record("zzyx", How.TAP, Kind.TAP_UNKNOWN); l.record("zzyx", How.TAP, Kind.TAP_UNKNOWN)
        val w = l.perWord()
        assertEquals(listOf("zzyx", "and", "the"), w.map { it.word })
        assertEquals(2, w[0].wrong); assertEquals(4, w[1].total); assertEquals(1, w[1].wrong); assertEquals("ave", w[1].lastGuess); assertEquals(4, w[1].glides)
        val s = l.summary(); assertEquals(8, s.total); assertEquals(5, s.right); assertEquals(3, s.wrong); assertEquals(4, s.glides); assertEquals(3, s.glidesRight); assertEquals(4, s.taps); assertEquals(2, s.tapsRight)
    }

    @Test fun wordsAreCutIntoStretchesOfTwentyOrAtAPause() {
        fun e(t: Long, w: String) = TypingLog.Entry(t, w, How.TAP, Kind.TAP_KNOWN, null)
        val list = (0 until 45).map { e(1_000L + it * 1000L, "w$it") }
        assertEquals(listOf(20, 20, 5), TypingLog.blocks(list).map { it.size })
        assertEquals("w0", TypingLog.blocks(list)[0][0].word); assertEquals("w20", TypingLog.blocks(list)[1][0].word)
        val gap = listOf(e(0, "a"), e(1000, "b"), e(1000 + TypingLog.PAUSE_MS, "c"), e(2000 + TypingLog.PAUSE_MS, "d"))
        assertEquals(listOf(2, 2), TypingLog.blocks(gap).map { it.size })
        assertTrue(TypingLog.blocks(emptyList()).isEmpty())
    }

    @Test fun contextIsTheWordsAroundItInTheSameStretch() {
        fun e(t: Long, w: String) = TypingLog.Entry(t, w, How.TAP, Kind.TAP_KNOWN, null)
        val list = listOf(e(0, "old"), e(TypingLog.PAUSE_MS * 2, "so"), e(TypingLog.PAUSE_MS * 2 + 10, "i"), e(TypingLog.PAUSE_MS * 2 + 20, "went"), e(TypingLog.PAUSE_MS * 2 + 30, "to"), e(TypingLog.PAUSE_MS * 2 + 40, "the"), e(TypingLog.PAUSE_MS * 2 + 50, "store"), e(TypingLog.PAUSE_MS * 2 + 60, "today"), e(TypingLog.PAUSE_MS * 2 + 70, "ok"))
        val (b, w, a) = TypingLog.context(list, 4)
        assertEquals(listOf("so", "i", "went"), b); assertEquals("to", w); assertEquals(listOf("the", "store", "today"), a)
        assertEquals("a pause ends the context", emptyList<String>(), TypingLog.context(list, 1).first)
        assertEquals(Triple(emptyList<String>(), "", emptyList<String>()), TypingLog.context(list, 99))
    }

    // ---------------------------------------------------------------- the file

    @Test fun theSavedTextReadsBackAndASavedListIsNeverReplacedBeforeItWasRead() {
        val a = log(); a.record("hello", How.GLIDE, Kind.GLIDE_PICKED, "hallo"); a.record("world", How.TAP, Kind.TAP_KNOWN); a.flush()
        val text = saves.last()
        val back = TypingLog.parse(text)
        assertEquals(listOf("hello", "world"), back.map { it.word }); assertEquals("hallo", back[0].guess); assertEquals(Kind.GLIDE_PICKED, back[0].kind); assertEquals(How.TAP, back[1].how)

        saves.clear()
        val b = log(); b.awaitPreload(); b.record("new", How.TAP, Kind.TAP_KNOWN); b.flush()
        assertTrue("nothing is written while the old list is still being read", saves.isEmpty())
        b.preload(back); b.flush()
        assertEquals(listOf("hello", "world", "new"), TypingLog.parse(saves.last()).map { it.word })
    }

    @Test fun aDamagedFileIsReadAsFarAsItGoes() {
        val text = TypingLog.MAGIC + "\n1\t0\t1\tgood\t\ngarbage\n2\t9\t1\tbadhow\t\n3\t0\t77\tbadkind\t\n4\t1\t5\tfine\t\n5\t1\t5\t12345\t\n6\t1\t5\tbad word\t\n"
        assertEquals("(R51: a number is a good entry now)", listOf("good", "fine", "12345"), TypingLog.parse(text).map { it.word })
        assertTrue(TypingLog.parse("some other file\n1\t0\t1\tword\t\n").isEmpty()); assertTrue(TypingLog.parse(null).isEmpty()); assertTrue(TypingLog.parse("").isEmpty())
    }

    @Test fun theListIsSavedEveryTwentyChangesAndWhenFlushed() {
        val l = log()
        repeat(19) { l.record("word", How.TAP, Kind.TAP_KNOWN) }; assertTrue(saves.isEmpty())
        l.record("word", How.TAP, Kind.TAP_KNOWN); assertEquals(1, saves.size)
        l.record("more", How.TAP, Kind.TAP_KNOWN); l.flush(); assertEquals(2, saves.size); l.flush(); assertEquals("nothing changed: nothing written", 2, saves.size)
    }

    // ---------------------------------------------------------------- off means gone

    @Test fun aClosedListHoldsNothingAndTakesNothing() {
        val l = log(); l.record("hello", How.TAP, Kind.TAP_KNOWN); l.deletedGlide("x")
        l.close()
        assertTrue(l.isClosed); assertEquals(0, l.size)
        saves.clear()
        l.record("later", How.TAP, Kind.TAP_KNOWN); l.deletedGlide("later"); l.fixUndone("a", "b"); l.flush(); l.clear(); l.preload(listOf(TypingLog.Entry(1, "old", How.TAP, Kind.TAP_KNOWN, null)))
        assertEquals(0, l.size); assertTrue("a closed list writes nothing", saves.isEmpty()); assertFalse(l.resolveDeleted("y"))
    }

    // ---------------------------------------------------------------- what the glide session hands it

    private val keys = GlideEval.keysFor(564f, 160f)
    private val sim = GestureSim(keys, Random(3))
    private var clock = 1_000L

    private class Strip : GlideSession.Ui {
        var words: List<String> = emptyList()
        override fun showCandidates(words: List<String>) { this.words = words }
        override fun clearCandidates() { words = emptyList() }
        override fun showNoWord() {}
    }

    private inner class G(kind: FieldKind = FieldKind.TEXT, noLearn: Boolean = false, on: Boolean = true) {
        val rig = Rig("", kind = kind, noLearn = noLearn)
        val engine = GlideTyping({ LexiconFile.build(listOf("for" to 900L, "fir" to 300L, "fur" to 100L, "hello" to 500L, "world" to 800L, "there" to 700L).map { LexiconFile.Entry(it.first, it.second) }, emptyList()) }, Executor { it.run() }, savePersonal = {})
        val ui = Strip()
        val tl = log()
        val s = GlideSession(rig.c, { engine }, { clock }, hold = 0)
        init { engine.prepare(keys, null, null); s.ui = ui; if (on) s.log = tl }
        fun glide(word: String) {
            val p = sim.path(word, SimNoise.CALM)!!
            val (prev2, prev) = s.context()
            s.glideLifted(); s.beforeKey(Key.Ch("~glide"))
            var res: GlideResult? = null
            engine.decode(p.xs, p.ys, p.xs.size, prev, prev2) { res = it }
            s.onDecoded(res!!, prev, prev2); rig.sync(); rig.check()
        }
        fun key(k: Key) { s.beforeKey(k); when (k) { Key.Backspace -> rig.c.backspace(); is Key.Ch -> rig.c.type(k.text); else -> {} }; rig.sync(); s.afterKey(k); rig.check() }
    }

    @Test fun aGlideThatStaysIsARightGuess() {
        val g = G(); g.glide("hello"); g.key(Key.Ch(" "))
        val e = g.tl.snapshot().single(); assertEquals("hello", e.word); assertEquals(How.GLIDE, e.how); assertEquals(Kind.GLIDE_KEPT, e.kind)
    }

    @Test fun aWordPickedFromTheStripIsAWrongGuessAndNamesTheGuess() {
        val g = G(); g.glide("for")
        val first = g.rig.text.trim(); val other = g.ui.words.first { it != first }
        assertTrue(g.s.pick(other)); g.key(Key.Ch(" "))
        val e = g.tl.snapshot().single(); assertEquals(other, e.word); assertEquals(first, e.guess); assertEquals(Kind.GLIDE_PICKED, e.kind); assertTrue(e.wrong)
    }

    @Test fun pickingTheFirstGuessAgainIsStillARightGuess() {
        val g = G(); g.glide("hello"); assertTrue(g.s.pick("hello")); g.key(Key.Ch(" "))
        assertEquals(Kind.GLIDE_KEPT, g.tl.snapshot().single().kind)
    }

    @Test fun aDeletedGlideIsAMissAndTheWordTypedInsteadSaysWhatWasMeant() {
        val g = G(); g.glide("hello"); val guessed = g.rig.text.trim()
        g.key(Key.Backspace)
        assertEquals(1, g.tl.size); assertEquals(Kind.GLIDE_DELETED, g.tl.snapshot().single().kind)
        for (c in "world") g.key(Key.Ch(c.toString())); g.key(Key.Ch(" "))
        val e = g.tl.snapshot().single(); assertEquals("world", e.word); assertEquals(guessed, e.guess)
    }

    @Test fun aPrivateTabIsRecordedToo_butTheKeyboardLearnsNothingThere() {          // R51 (owner: "even when i use private mode in my kestrel browser")
        val inc = G(noLearn = true); inc.glide("hello"); inc.key(Key.Ch(" ")); inc.glide("world"); inc.key(Key.Ch(" "))
        assertEquals(listOf("hello", "world"), inc.tl.snapshot().map { it.word }); assertTrue(inc.tl.snapshot().all { it.how == How.GLIDE })
        inc.glide("hello"); inc.key(Key.Backspace); inc.key(Key.Ch("w")); inc.key(Key.Ch("o")); inc.key(Key.Ch(" "))
        assertTrue("a deleted glide is a miss there as well", inc.tl.snapshot().any { it.kind == Kind.GLIDE_DELETED })
    }

    @Test fun nothingIsRecordedInAPasswordBoxOrWhenTheCheckIsOff() {
        val pw = G(kind = FieldKind.PASSWORD); pw.glide("hello"); pw.key(Key.Ch(" ")); assertEquals(0, pw.tl.size)
        val off = G(on = false); off.glide("hello"); off.key(Key.Ch(" ")); assertEquals(0, off.tl.size); assertNull(off.s.log)
    }

    // ---------------------------------------------------------------- what the tap learner hands it

    private inner class T(kind: FieldKind = FieldKind.TEXT, noLearn: Boolean = false, learning: Boolean = true, on: Boolean = true, var known: Boolean? = true) {
        val rig = Rig("", kind = kind, noLearn = noLearn)
        val engine = GlideTyping({ LexiconFile.build(listOf("hello" to 500_000L, "help" to 400_000L, "the" to 9_000_000L, "world" to 800_000L).map { LexiconFile.Entry(it.first, it.second) }, emptyList()) }, Executor { it.run() }, savePersonal = {})
        val tl = log()
        val learner = TypingLearner(rig.c, { if (learning) engine else null }, { clock }).also { l -> if (on) l.log = { tl }; l.wordKnown = { known } }
        init { engine.prepare(keys, null, null) }
        fun key(k: Key, fix: String? = null) {
            learner.beforeKey(k, fix)
            when (k) { Key.Backspace -> rig.c.backspace(); is Key.Ch -> if (fix != null) rig.c.typeCorrected(fix, k.text) else rig.c.type(k.text); Key.Go -> rig.c.enter(); else -> {} }
            rig.sync(); learner.afterKey(); rig.check()
        }
        fun type(w: String) { for (c in w) key(Key.Ch(c.toString())) }
    }

    @Test fun aTypedWordIsRightWhenTheKeyboardKnowsItAndWrongWhenItDoesNot() {
        val t = T(known = true); t.type("hello "); t.known = false; t.type("zork "); t.known = null; t.type("blah ")
        assertEquals(listOf(Kind.TAP_KNOWN, Kind.TAP_UNKNOWN, Kind.TAP_UNJUDGED), t.tl.snapshot().map { it.kind })
        assertEquals(listOf("hello", "zork", "blah"), t.tl.snapshot().map { it.word }); assertTrue(t.tl.snapshot().all { it.how == How.TAP })
    }

    @Test fun anAutomaticFixThatStaysIsRightAndOneThatBackspaceTakesBackIsWrong() {
        val t = T(); t.type("teh"); t.key(Key.Ch(" "), fix = "the")
        var e = t.tl.snapshot().single(); assertEquals("the", e.word); assertEquals("teh", e.guess); assertEquals(Kind.TAP_FIX_KEPT, e.kind)
        t.key(Key.Backspace)
        e = t.tl.snapshot().single(); assertEquals(Kind.TAP_FIX_UNDONE, e.kind); assertEquals("teh", e.word); assertEquals("the", e.guess)
    }

    @Test fun aWordPickedAboveTheKeysIsARightGuess() {
        val t = T(); t.type("hel"); assertTrue(t.learner.pick("hello"))
        val e = t.tl.snapshot().single(); assertEquals("hello", e.word); assertEquals(Kind.TAP_PICKED, e.kind); assertNull(e.guess)
        val t2 = T(); t2.type("hwllo"); assertTrue(t2.learner.pick("hello"))
        assertEquals("hwllo", t2.tl.snapshot().single().guess)
    }

    @Test fun keepingTheTypedWordWhenTheKeyboardDidNotKnowItIsAWrongGuess() {
        val t = T(); t.type("zork"); assertTrue(t.learner.pick("zork"))
        assertEquals(Kind.TAP_UNKNOWN, t.tl.snapshot().single().kind)
    }

    @Test fun numbersAreRecordedAsTheyAreTyped() {                                  // R51 (owner: "all typed words and numbers")
        val t = T(); t.type("call 555 or 3.14, then 12:30 "); t.type("abc123 "); t.type("7"); t.key(Key.Backspace); t.type("8 ")
        assertEquals(listOf("call", "555", "or", "3.14", "then", "12:30", "8"), t.tl.snapshot().map { it.word })
        assertTrue(t.tl.snapshot().filter { it.word[0].isDigit() }.all { it.kind == Kind.TAP_UNJUDGED })
        val p = T(noLearn = true); p.type("buy 20 "); assertEquals(listOf("buy", "20"), p.tl.snapshot().map { it.word })
        val pw = T(kind = FieldKind.PASSWORD); pw.type("1234 "); assertEquals(0, pw.tl.size)
    }

    @Test fun aPrivateTabIsRecordedWhenTapping_butNeverAPasswordOrAnAddress() {
        val inc = T(noLearn = true); inc.type("hello "); assertEquals(listOf("hello"), inc.tl.snapshot().map { it.word })
        val inc2 = T(noLearn = true, learning = false); inc2.type("hello "); assertEquals(listOf("hello"), inc2.tl.snapshot().map { it.word })
        val omni = T(kind = FieldKind.OMNIBOX, noLearn = true); omni.type("hello "); assertEquals(listOf("hello"), omni.tl.snapshot().map { it.word })
    }

    @Test fun theTypingCheckDoesNotNeedLearningToBeOnButStillIgnoresPasswordsAndAddresses() {
        val t = T(learning = false); t.type("hello "); assertEquals(listOf("hello"), t.tl.snapshot().map { it.word })
        for (k in listOf(FieldKind.PASSWORD, FieldKind.URL, FieldKind.EMAIL)) { val x = T(kind = k); x.type("hello "); assertEquals("$k", 0, x.tl.size); val y = T(kind = k, learning = false); y.type("hello "); assertEquals("$k", 0, y.tl.size) }
        val off = T(on = false); off.type("hello "); assertEquals(0, off.tl.size)
    }

    @Test fun aWordThatWasPastedIsNotRecorded() {
        val t = T(); t.rig.c.paste("hello"); t.rig.sync(); t.key(Key.Ch(" "))
        assertEquals(0, t.tl.size)
    }

    @Test fun whatWasForgottenBeforeTheSavedListCameInStaysForgotten() {          // R67
        val old = listOf(TypingLog.Entry(1, "old", How.TAP, Kind.TAP_KNOWN, null))
        for (forget in listOf(true, false)) {
            var file = "old list"; val l = TypingLog(saver = { file = it }); l.awaitPreload(); assertFalse(l.isLoaded)
            if (forget) l.clear(); l.flush(); assertEquals("nothing is written before the list is in", "old list", file)
            l.record("new", How.TAP, Kind.TAP_KNOWN); l.preload(old); assertTrue(l.isLoaded); l.flush()
            assertEquals(if (forget) listOf("new") else listOf("old", "new"), l.snapshot().map { it.word }); assertEquals(!forget, file.contains("old")); assertTrue(file.contains("new"))
        }
    }
}
