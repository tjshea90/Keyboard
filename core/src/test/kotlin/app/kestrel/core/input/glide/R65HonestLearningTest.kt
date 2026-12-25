package app.kestrel.core.input.glide

import app.kestrel.core.input.Key
import app.kestrel.core.input.editor.Rig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import java.util.concurrent.Executor

/**
 * R65 (owner 2026-12-24: "It also doesn't seem to learn very well from my daily typing"). What a person does AFTER the next word is under way (looks up, sees the wrong word, erases back to it) has to reach the keyboard's
 * memory and its own count of how often it was right. Before R65 it did not: a word erased later than the next glide stayed learned as if it had been kept, the correction was booked on the wrong word, and Diagnostics
 * counted a pick or a deletion in a run of glides as "best word kept".
 */
class R65HonestLearningTest {
    private val keys = GlideEval.keysFor(564f, 160f)
    private var clock = 1_000L
    private val list = listOf("for" to 900L, "fir" to 300L, "fur" to 100L, "hello" to 500L, "world" to 800L, "there" to 700L, "meet" to 600L, "met" to 550L, "him" to 640L, "hum" to 300L, "her" to 660L, "today" to 520L, "we" to 900L, "here" to 610L, "school" to 300L)

    private inner class Env(kind: app.kestrel.core.input.editor.FieldKind = app.kestrel.core.input.editor.FieldKind.TEXT, noLearn: Boolean = false) {
        val rig = Rig("", kind = kind, noLearn = noLearn)
        val engine = GlideTyping({ LexiconFile.build(list.map { LexiconFile.Entry(it.first, it.second) }, emptyList()) }, Executor { it.run() })
        val sim = GestureSim(keys, Random(3))
        var words: List<String> = emptyList()
        val s = GlideSession(rig.c, { engine }, { clock })
        val learner = TypingLearner(rig.c, { engine }, { clock })
        val pm get() = engine.personalForTest()
        init {
            engine.prepare(keys, null, null); assertTrue(engine.ready)
            s.ui = object : GlideSession.Ui { override fun showCandidates(words: List<String>) { this@Env.words = words }; override fun clearCandidates() { words = emptyList() }; override fun showNoWord() {} }
        }

        /** The finger draws [drawn] and the keyboard puts in [drawn]'s best reading; [want] only checks that the test's own premise holds. */
        fun glide(drawn: String, want: String? = drawn) {
            clock += 700
            val p = sim.path(drawn, SimNoise.CALM)!!
            val (prev2, prev) = s.context()
            s.glideLifted()
            var res: GlideResult? = null
            engine.decode(p.xs, p.ys, p.xs.size, prev, prev2) { res = it }
            s.onDecoded(res!!, prev, prev2); rig.sync(); rig.check()
            if (want != null) assertEquals("the test needs '$want' first", want, rig.text.trim().substringAfterLast(' '))
        }
        fun key(k: Key, word: Boolean = false) {
            clock += 150
            s.beforeKey(k); learner.beforeKey(k)
            when (k) { Key.Backspace -> if (word) rig.c.deleteWord() else rig.c.backspace(); is Key.Ch -> rig.c.type(k.text); else -> {} }
            rig.sync(); s.afterKey(k); learner.afterKey(); rig.check()
        }
        fun erase(n: Int) = repeat(n) { key(Key.Backspace) }
        fun done() { s.finish(); learner.settle() }
        fun numbers(): String = engine.stats.line()
    }

    @Test fun aPickInARunOfGlidesIsCountedAsAPick() {
        val e = Env()
        repeat(4) { e.glide("hello"); assertTrue(e.s.pick("world")) }
        e.done()
        assertTrue(e.numbers(), Regex("picked (\\d+)").find(e.numbers())!!.groupValues[1] == "4")
    }

    @Test fun aGlideDeletedRightAwayInARunOfGlidesIsCounted() {
        val e = Env()
        repeat(4) { e.glide("hello"); e.glide("world"); e.key(Key.Backspace) }
        e.done()
        assertTrue(e.numbers(), e.numbers().contains("deleted right away 4"))
    }

    @Test fun aWordErasedAfterTheNextGlideIsNotLearnedAsKept() {
        val e = Env()
        e.glide("for"); e.glide("him"); e.glide("today")
        e.erase(1)                                    // "today " goes whole
        e.erase(4)                                    // "him " letter by letter
        assertEquals("for ", e.rig.text)
        e.glide("hum"); e.glide("here"); e.done()
        assertEquals("the erased word earned nothing", 0f, e.pm.weightOf("him"))
        assertEquals("nor did the pair", 0f, e.pm.pairProb("for", "him"))
        assertTrue("the word written instead is learned", e.pm.weightOf("hum") >= 1f)
        assertTrue("and what it was mistaken for", e.pm.confusionWeight("him", "hum") > 0f)
        assertEquals("the word that only stood in the way is no correction", 0f, e.pm.confusionWeight("today", "hum"))
        assertTrue(e.numbers(), e.numbers().contains("erased later 1"))
    }

    @Test fun aWordErasedWithTheHeldKeyIsNotLearnedAsKept() {
        val e = Env()
        e.glide("for"); e.glide("him"); e.glide("today")
        e.key(Key.Backspace, word = true); e.key(Key.Backspace, word = true)
        assertEquals("for ", e.rig.text)
        e.glide("hum"); e.done()
        assertEquals(0f, e.pm.weightOf("him")); assertTrue(e.pm.confusionWeight("him", "hum") > 0f)
    }

    @Test fun aRightWordErasedToSaySomethingElseIsNoCorrection() {
        val e = Env(); e.glide("for"); e.glide("meet"); e.glide("him"); e.key(Key.Backspace, word = true); e.key(Key.Backspace, word = true)
        e.glide("world"); e.done()
        assertEquals("a glide of 'meet' cannot have meant 'world'", 0, e.pm.confusionCount); assertTrue(e.pm.weightOf("world") > 0f)
        val f = Env(); f.glide("hello"); f.key(Key.Backspace); f.glide("there"); f.done()
        assertEquals(0, f.pm.confusionCount)
    }

    @Test fun wordsThatStayAreLearnedAsBefore() {
        val e = Env()
        for (w in listOf("we", "meet", "him", "here", "today")) e.glide(w)
        e.done()
        for (w in listOf("we", "meet", "him", "here", "today")) assertTrue("$w is learned", e.pm.weightOf(w) > 0f)
        assertTrue(e.pm.pairProb("meet", "him") > 0f)
        assertTrue(e.numbers(), e.numbers().contains("best word kept 5 (100 %)"))
    }

    // ------------------------------------------------------------------ putting an erased word back (R65-3)

    private fun Env.back(): String? {
        val o = rig.c.putBackErased() ?: return null; rig.sync(); rig.check()
        s.putBack(o.word, rig.c.lastGlide != null); learner.putBack(o.word); return o.word
    }

    @Test fun aGlideDeletedByAccidentAndPutBackIsAsIfNothingHappened() {
        val e = Env(); e.glide("for"); e.glide("hello"); val guesses = e.words
        e.key(Key.Backspace); assertEquals("for ", e.rig.text); assertTrue(e.words.isEmpty())
        assertEquals("hello", e.back()); assertEquals("for hello ", e.rig.text)
        assertEquals("its other guesses are on the strip again", guesses, e.words)
        assertTrue("and can still replace it", e.s.pick("world")); assertEquals("for world ", e.rig.text)
        val f = Env(); f.glide("for"); f.glide("hello"); f.key(Key.Backspace); f.back(); f.glide("there"); f.done()
        assertTrue(f.pm.weightOf("hello") > 0f); assertTrue(f.pm.pairProb("hello", "there") > 0f)
        assertEquals("no word was meant instead", 0, f.pm.confusionCount)
        assertTrue(f.numbers(), f.numbers().contains("best word kept 3 (100 %)") && f.numbers().contains("deleted right away 0"))
    }

    @Test fun severalWordsPutBackAreLearnedAsIfTheyHadStayed() {
        val e = Env(); e.glide("for"); e.glide("meet"); e.glide("him"); e.key(Key.Backspace); e.erase(5); assertEquals("for ", e.rig.text)
        assertEquals("meet", e.back()); assertEquals("him", e.back()); assertEquals("for meet him ", e.rig.text)
        e.glide("today"); e.done()
        for (w in listOf("for", "meet", "him", "today")) assertTrue("$w is learned", e.pm.weightOf(w) > 0f)
        assertEquals(0, e.pm.confusionCount)
        assertTrue(e.numbers(), e.numbers().contains("best word kept 4 (100 %)") && e.numbers().contains("erased later 0"))
    }

    @Test fun aHalfErasedWordPutBackIsLearnedAndWhatFollowsIsNoCorrection() {
        val e = Env(); e.glide("for"); e.glide("today"); e.glide("him"); e.key(Key.Backspace); e.erase(3); assertEquals("for tod", e.rig.text)
        assertEquals("today", e.back()); assertEquals("for today ", e.rig.text)
        e.glide("there"); e.done()
        assertTrue(e.pm.weightOf("today") > 0f); assertEquals(0, e.pm.confusionCount)
    }

    @Test fun aHalfErasedWordFollowedByAnotherIsNoCorrection() {
        val e = Env(); e.glide("for"); e.glide("today"); e.glide("him"); e.key(Key.Backspace); e.erase(3)
        e.glide("there"); e.done()
        assertEquals("'tod' was left standing: 'there' is a word of its own", 0, e.pm.confusionCount); assertEquals(0f, e.pm.weightOf("today"))
    }

    @Test fun aTappedWordPutBackIsLearnedAgain() {
        val e = Env()
        fun type(t: String) { for (c in t) e.key(Key.Ch(c.toString())) }
        type("we meet him "); e.done(); val was = e.pm.weightOf("him"); assertTrue(was > 0f)
        val f = Env(); fun typeF(t: String) { for (c in t) f.key(Key.Ch(c.toString())) }
        typeF("we meet him "); f.erase(9); assertEquals("we ", f.rig.text); assertEquals("both words are taken back", 0f, f.pm.weightOf("him")); assertEquals(0f, f.pm.weightOf("meet"))
        assertEquals("meet", f.back()); assertEquals("him", f.back()); assertEquals("we meet him ", f.rig.text)
        f.done(); assertEquals(was, f.pm.weightOf("him"), 0.01f); assertTrue(f.pm.weightOf("meet") > 0f); assertEquals(0, f.pm.confusionCount)
    }

    @Test fun whereNothingMayBeLearnedPuttingBackTeachesNothing() {
        val e = Env(noLearn = true); e.glide("for"); e.glide("hello"); e.key(Key.Backspace); e.back(); e.glide("there"); e.done()
        assertTrue(e.pm.isEmpty)
    }

    @Test fun aWordTappedInTheTextAndReplacedIsALatePick() {
        val e = Env(); e.glide("for"); e.glide("meet"); e.glide("him"); e.s.settle()
        assertFalse("the same word behind another one is another word", e.s.replacedInText("meet", "world", "him")); assertTrue(e.s.replacedInText("Meet", "world", "for")); assertFalse(e.s.replacedInText("nowhere", "world", "for")); e.done()
        assertEquals(0f, e.pm.weightOf("meet")); assertTrue(e.pm.weightOf("world") >= 3f); assertTrue(e.pm.confusionWeight("meet", "world") >= 1f)
        assertTrue(e.numbers(), e.numbers().contains("picked 1"))
    }

    /** Random long typing: glides, picks, erasing of every kind and putting back; the counts always add up and nothing is learned that was erased for good. */
    @Test fun everyGlideIsCountedOnceWhateverHappens() {
        val rnd = Random(9L); val ws = listOf("for", "hello", "world", "there", "meet", "him", "today", "here", "school")
        repeat(60) { round ->
            val e = Env(); var n = 0; val story = StringBuilder()
            repeat(60) {
                val act = rnd.nextInt(10)
                when (act) {
                    in 0..5 -> { e.glide(ws[rnd.nextInt(ws.size)], null); n++ }
                    6 -> if (e.rig.c.lastGlide != null) e.s.pick(ws[rnd.nextInt(ws.size)])
                    7 -> e.erase(1 + rnd.nextInt(8))
                    8 -> e.key(Key.Backspace, word = true)
                    else -> e.back()
                }
                story.append(act).append('[').append(e.rig.text).append("] ")
            }
            e.done()
            val m = Regex("best word kept (\\d+) .*?picked (\\d+), deleted right away (\\d+), erased later (\\d+)").find(e.numbers()) ?: throw AssertionError(e.numbers())
            assertEquals("round $round: ${e.numbers().take(160)} STORY $story", n, m.groupValues.drop(1).sumOf { it.toInt() })
        }
    }

    // ---------------------------------------------------------------- what the reviews of 2026-12-24 found

    @Test fun twoCorrectionsAFewWordsApartAreBothLearned() {
        val e = Env(); e.glide("we"); e.glide("hum"); e.key(Key.Backspace); e.glide("him"); e.glide("today"); e.glide("fir"); e.key(Key.Backspace); e.glide("for"); e.glide("here"); e.done()
        assertEquals("we him today for here", e.rig.text.trim())
        assertTrue("the first correction asks ITS deleted glide, not the one deleted since", e.pm.confusionWeight("hum", "him") > 0f); assertTrue(e.pm.confusionWeight("fir", "for") > 0f)
        assertTrue(e.numbers(), e.numbers().contains("best word kept 5") && e.numbers().contains("deleted right away 2"))
    }

    @Test fun aWordErasedInTheMiddleOfTheTextTakesNoOtherLessonWithIt() {
        val e = Env(); for (w in listOf("we", "hum", "today", "here", "world")) e.glide(w)
        e.rig.ed.userMove(6); e.rig.sync(); e.s.settle(); e.learner.settle(); e.erase(3); e.glide("him", null); e.done()
        assertEquals(0f, e.pm.weightOf("hum")); for (w in listOf("we", "today", "here", "world")) assertTrue("$w still stands", e.pm.weightOf(w) > 0f); assertTrue(e.pm.weightOf("him") > 0f)
        assertTrue(e.numbers(), e.numbers().contains("erased later 1"))
    }

    @Test fun theSameWordSomewhereElseIsAnotherWord() {
        val e = Env(); for (c in "him ") e.key(Key.Ch(c.toString())); e.glide("school"); e.glide("him"); e.glide("today"); e.glide("here")
        e.rig.ed.userMove(3); e.rig.sync(); e.s.settle(); e.learner.settle(); e.erase(3); for (c in "her") e.key(Key.Ch(c.toString())); e.done()
        assertTrue("the glided him further on was not touched", e.pm.weightOf("him") > 0f); assertTrue(e.pm.weightOf("today") > 0f)
        assertTrue(e.numbers(), e.numbers().contains("best word kept 4") && e.numbers().contains("erased later 0"))
    }

    @Test fun aPickAfterALookAtTheSymbolsPageCountsOnce() {
        val e = Env(); e.glide("for"); e.key(Key.ToSymbols); assertTrue(e.s.pick("fur")); e.glide("hello"); e.done()
        assertEquals(0f, e.pm.weightOf("for")); assertEquals(3f, e.pm.weightOf("fur"), 0.01f)
        assertTrue(e.numbers(), e.numbers().contains("2 glides: best word kept 1") && e.numbers().contains("picked 1"))
    }

    @Test fun aKeyboardThatChangesItsSizeDoesNotLearnTheOldKeysForTheNewOnes() {
        fun habitAfter(change: Boolean): Float {
            val e = Env(); for (w in listOf("we", "him", "today", "here", "world")) e.glide(w)
            if (change) e.engine.prepare(GlideEval.keysFor(846f, 160f), null, null)          // (the tablet was turned while they still waited)
            e.done(); return Math.abs(e.engine.habitX)
        }
        val still = habitAfter(false); assertTrue("the premise: calm glides move the habit next to nothing ($still)", still < 0.08f)
        assertTrue("nothing comes of the size: ${habitAfter(true)}", habitAfter(true) < 0.08f)
    }

    /** A wrong word is seen late, the held key takes the word before it along, and that one is glided again: it was right and must come back. Only the glide just made and taken back at once is a word they did not want. */
    @Test fun aRightWordErasedAlongWithAWrongOneComesBackWhenItIsGlidedAgain() {
        val e = Env(); e.glide("we"); e.glide("for"); e.glide("hum"); e.key(Key.Backspace); e.key(Key.Backspace, word = true); assertEquals("we ", e.rig.text)
        e.glide("for"); assertEquals("we for ", e.rig.text); assertTrue(e.numbers(), !e.numbers().contains("went to second place"))
        e.key(Key.Backspace); e.glide("for", null); assertEquals("taken back at once and glided again: now it is not what they want", "we fir", e.rig.text.trim().replace("fur", "fir"))
    }

    @Test fun aWordPutBackAfterALookAtTheSymbolsPageIsTheGlideItWas() {
        val e = Env(); e.glide("for"); e.glide("hello"); e.key(Key.Backspace); assertEquals("hello", e.back()); e.key(Key.ToSymbols); e.key(Key.Backspace); assertEquals("hello", e.back()); e.glide("there"); e.done()
        assertEquals("for hello there", e.rig.text.trim()); assertEquals(1f, e.pm.weightOf("hello"), 0.01f); assertTrue(e.numbers(), e.numbers().contains("best word kept 3"))
    }

    /** The person taps the word [old] in the text and takes [new] from the strip (what the keyboard does with it: KeyboardPresenter.replaceTappedWord). */
    private fun Env.mend(old: String, new: String): Boolean {
        clock += 900; rig.ed.userMove(rig.text.indexOf(old) + 1); rig.sync(); s.settle(); learner.settle()
        val span = rig.c.wordAround()!!; val (_, p1, next) = rig.c.contextAround(span); assertTrue(rig.c.replaceWordAround(new)); rig.sync(); return s.replacedInText(span.text, new, p1, next)
    }

    @Test fun twoNeighboursMendedInTheTextLeaveNoWrongWordBehind() {
        for (order in listOf(listOf("hum" to "him", "fir" to "for"), listOf("fir" to "for", "hum" to "him"))) {
            val e = Env(); for (w in listOf("we", "hum", "fir", "today")) e.glide(w)
            for ((old, new) in order) assertTrue("$old is one of the words that still wait", e.mend(old, new))
            e.done(); assertEquals("we him for today", e.rig.text.trim())
            for (w in listOf("hum", "fir")) assertEquals("$order: '$w' was wrong", 0f, e.pm.weightOf(w)); for (w in listOf("him", "for")) assertEquals("$order: '$w' was chosen", 3f, e.pm.weightOf(w), 0.01f)
            assertTrue("the pair is the one that stands there", e.pm.pairProb("him", "for") > 0.5f); assertEquals(0f, e.pm.pairProb("hum", "for"), 0f)
        }
        // the first one erased and glided again, the second one tapped; and the second one erased letter by letter
        for (tap in listOf(true, false)) {
            val e = Env(); for (w in listOf("we", "hum", "fir", "today")) e.glide(w)
            e.rig.ed.userMove(6); e.rig.sync(); e.s.settle(); e.learner.settle(); e.erase(3); e.glide("him", null)
            if (tap) assertTrue(e.mend("fir", "for")) else { e.rig.ed.userMove(e.rig.text.indexOf("fir") + 3); e.rig.sync(); e.s.settle(); e.learner.settle(); e.erase(3); e.glide("for", null) }
            e.done(); assertEquals("we him for today", e.rig.text.trim().replace(Regex(" +"), " "))
            for (w in listOf("hum", "fir")) assertEquals("tap $tap: '$w' was wrong", 0f, e.pm.weightOf(w)); assertTrue(e.pm.weightOf("him") > 0f && e.pm.weightOf("for") > 0f)
        }
    }

    @Test fun theLastWordMendedAfterATappedOneBeforeItLeavesNoWrongWordBehind() {
        val e = Env(); for (c in "meet ") e.key(Key.Ch(c.toString())); e.glide("fir")
        assertFalse("a tapped word is the typing learner's", e.mend("meet", "met")); assertTrue(e.mend("fir", "for")); e.done()
        assertEquals("met for", e.rig.text.trim()); assertEquals(0f, e.pm.weightOf("fir")); assertEquals(3f, e.pm.weightOf("for"), 0.01f); assertTrue(e.pm.pairProb("met", "for") > 0f)
        val o = Env(); for (c in "meet ") o.key(Key.Ch(c.toString())); o.glide("fir"); o.mend("meet", "met"); o.done(); assertEquals("'fir' stays and stands behind 'met' now", 0f, o.pm.pairProb("meet", "fir"), 0f); assertTrue(o.pm.pairProb("met", "fir") > 0f)
    }

    @Test fun aReplacementErasedByAccidentAndPutBackTeachesAsIfNothingHadHappened() {
        fun lessons(accident: Boolean): String {
            val e = Env(); e.glide("for"); e.glide("meet"); e.key(Key.Backspace); e.glide("world"); if (accident) { e.key(Key.Backspace); assertEquals("world", e.back()) }; e.glide("there"); e.glide("here"); e.done()
            assertEquals("for world there here", e.rig.text.trim()); assertEquals("'meet' was no misread 'world'", 0f, e.pm.confusionWeight("meet", "world"), 0f); return e.pm.serialize()
        }
        assertEquals(lessons(false), lessons(true))
    }

    @Test fun aWordDeletedToPutAForgottenOneInFrontOfItIsNotARetry() {
        val e = Env(); e.glide("hello"); e.glide("for"); e.key(Key.Backspace); e.glide("we"); e.glide("for"); assertEquals("hello we for ", e.rig.text)
    }

    /** Random stories (glides, picks, tapped words, erasing of every kind, putting back): a glide teaches at most once, never another word than the one that stands for it, and what stands is learned. */
    @Test fun everyWordThatStandsIsLearnedOnceAndAsWhatItIs() {
        val ws = listOf("for", "hello", "world", "there", "meet", "him", "today", "here", "school", "we"); var lessons = 0
        for (round in 0 until 250) { val rnd = Random(round.toLong()); val e = Env(); val got = ArrayList<Triple<Int, String, String?>>(); e.engine.onLesson = { s, w, p -> if (s > 0) got.add(Triple(s, w, p)) }
            val left = ws.shuffled(rnd).toMutableList(); val story = StringBuilder()
            repeat(4 + rnd.nextInt(10)) {
                when (rnd.nextInt(8)) {
                    in 0..3 -> if (left.isNotEmpty()) { val w = left.removeAt(0); e.glide(w, null); story.append("glide $w, ") }
                    4 -> { val o = e.words.filter { it.lowercase() in left }; if (e.rig.c.lastGlide != null && o.isNotEmpty()) { left.remove(o[0]); e.s.pick(o[0]); story.append("pick ${o[0]}, ") } }
                    5 -> { val n = 1 + rnd.nextInt(8); e.erase(n); story.append("erase $n, ") }
                    6 -> { e.key(Key.Backspace, word = true); story.append("erase a word, ") }
                    7 -> { e.back(); story.append("put back, ") }
                }
            }
            e.done(); val text = " " + e.rig.text.lowercase() + " "
            assertTrue("$story -> '$text': one glide taught twice: $got", got.map { it.first }.let { it.size == it.toSet().size })
            for (w in Regex("[a-z]{2,}").findAll(text).map { it.value }.toList()) if (w in ws) assertTrue("$story -> '$text': '$w' stands and was not learned: $got", got.any { it.second == w })
            lessons += got.size
        }
        assertTrue("the stories teach something ($lessons)", lessons > 500)
    }
}
