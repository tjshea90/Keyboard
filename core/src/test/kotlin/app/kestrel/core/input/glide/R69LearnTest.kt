package app.kestrel.core.input.glide

import app.kestrel.core.input.Key
import app.kestrel.core.input.editor.FieldKind
import app.kestrel.core.input.editor.Rig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Executor

/** R69 (the audit of 2026-12-31): what is learned from tapped words and how the learned memory is kept. The real engine (synchronous executor) behind a real controller on a fake editor. */
class R69LearnTest {
    private val keys = GlideEval.keysFor(564f, 160f)
    private var clock = 1_000L
    private val list = LexiconFile.build(listOf("hello" to 500_000L, "help" to 400_000L, "world" to 800_000L, "the" to 9_000_000L, "there" to 700_000L, "soon" to 300_000L, "see" to 900_000L, "you" to 9_000_000L, "zzfiller" to 500_000_000_000L).map { LexiconFile.Entry(it.first, it.second) }, emptyList())

    private inner class Env(kind: FieldKind = FieldKind.TEXT, noLearn: Boolean = false, val own: UserWords = UserWords(1400), dict: String? = null, start: String? = null) {
        val saved = ArrayList<String>(); val owned = ArrayList<String>()
        val rig = Rig("", kind = kind, noLearn = noLearn)
        val engine = GlideTyping({ list }, Executor { it.run() }, savePersonal = { saved.add(it) }, saveOwn = { owned.add(it) }, loadDictionary = { dict }, loadPersonal = { start })
        val learner = TypingLearner(rig.c, { engine }, { clock })
        val session = GlideSession(rig.c, { engine }, { clock })
        init { engine.prepare(keys, null, own); assertTrue(engine.ready) }
        fun key(k: Key) {
            session.beforeKey(k); learner.beforeKey(k)
            when (k) { Key.Backspace -> rig.c.backspace(); is Key.Ch -> rig.c.type(k.text); Key.Go -> rig.c.enter(); else -> {} }
            rig.sync(); session.afterKey(k); learner.afterKey(); rig.check()
        }
        fun type(w: String) { for (c in w) key(Key.Ch(c.toString())) }
        /** As the presenter does it: what stands there is asked before the glide's word goes in, and learned once it is in. */
        fun glide(word: String?, fixWaiting: Boolean = false) {
            clock += 1000; session.glideLifted()
            val (p2, p1) = session.context()
            val t = if (word == null) null else learner.beforeGlide(fixWaiting)
            session.onDecoded(GlideResult(if (word == null) emptyList() else listOf(GlideCandidate(word, 0f, 0f, 0f)), 1), p1, p2); rig.sync()
            if (rig.c.lastGlide != null) t?.let { learner.glideEnded(it) }
        }
        fun model(): PersonalModel { engine.saveLearned(); return PersonalModel.parse(saved.lastOrNull() ?: "") }
    }

    // F26
    @Test fun aTappedWordThatAGlideEndsIsLearnedOnceWithItsPair() {
        val e = Env(); e.type("the zorblax"); e.glide("there")
        assertEquals("the zorblax there ", e.rig.text)
        val m = e.model(); assertEquals(1f, m.weightOf("zorblax"), 0.01f); assertTrue(m.pairProb("the", "zorblax") > 0f)
        e.type("hello "); assertEquals("no later key finishes it again", 1f, e.model().weightOf("zorblax"), 0.01f)
    }

    @Test fun nothingIsLearnedWhenTheGlideGaveNoWordOrTheWordIsNoLesson() {
        val none = Env(); none.type("zorblax"); none.glide(null); assertEquals(0f, none.model().weightOf("zorblax"), 0f)
        val pw = Env(kind = FieldKind.PASSWORD); pw.type("zorblax"); pw.glide("there"); assertTrue(pw.model().isEmpty)
        val inc = Env(noLearn = true); inc.type("zorblax"); inc.glide("there"); assertTrue(inc.model().isEmpty)
        val pasted = Env(); pasted.rig.act { paste("zorblax") }; pasted.glide("there"); assertEquals(0f, pasted.model().weightOf("zorblax"), 0f)
        val slip = Env(); slip.type("helo"); slip.glide("there", fixWaiting = true); assertEquals("the strip had a fix for it", 0f, slip.model().weightOf("helo"), 0f)
        val letter = Env(); letter.type("l"); letter.glide("there"); assertEquals("a thumb that slipped", 0f, letter.model().weightOf("l"), 0f)
    }

    // F27
    @Test fun theLastWordOfASentMessageIsLearned() {
        fun sent(e: Env, text: String): PersonalModel { e.type(text); e.rig.ed.replaceByApp("", 0); e.rig.sync(); e.rig.c.takeLostWord()?.let { e.learner.boxEmptied(it) }; e.learner.settle(); return e.model() }
        val m = sent(Env(), "see you soon"); assertEquals(1f, m.weightOf("soon"), 0.01f); assertTrue(m.pairProb("you", "soon") > 0f)
        assertEquals("a word nobody knows", 0f, sent(Env(), "see you sooon").weightOf("sooon"), 0f)
        assertEquals("a search box", 0f, sent(Env(kind = FieldKind.SEARCH), "see you soon").weightOf("soon"), 0f)
        assertTrue("a private tab", sent(Env(noLearn = true), "see you soon").isEmpty)
    }

    // F30
    @Test fun piecesOfAddressesAreNotLearned() {
        fun learned(text: String, kind: FieldKind = FieldKind.TEXT, set: (Env) -> Unit = {}): PersonalModel { val e = Env(kind); set(e); e.type(text); e.key(Key.Go); return e.model() }
        val mail = learned("mail me at bob.smith@example.com now")
        for (w in listOf("mail", "me", "at", "now")) assertEquals(w, 1f, mail.weightOf(w), 0.01f)
        for (w in listOf("bob", "smith", "example", "com")) assertEquals(w, 0f, mail.weightOf(w), 0f)
        val site = learned("see example.com/page"); assertEquals(1f, site.weightOf("see"), 0.01f); for (w in listOf("example", "com", "page")) assertEquals(w, 0f, site.weightOf(w), 0f)
        val url = learned("https://example.com", FieldKind.OMNIBOX); for (w in listOf("https", "example", "com")) assertEquals(w, 0f, url.weightOf(w), 0f)
        val search = learned("weather there", FieldKind.OMNIBOX); assertEquals("a typed search is learned", 1f, search.weightOf("weather"), 0.01f); assertEquals(1f, search.weightOf("there"), 0.01f)
        assertTrue("but an address box holds no sentences", search.startWords(null).isEmpty())
        val key = Env(FieldKind.OMNIBOX); key.type("example"); key.key(Key.Ch(".com")); assertEquals("the .com key", 0f, key.model().weightOf("example"), 0f)
        val end = learned("hello. there"); assertEquals("a full stop ends an ordinary word", 1f, end.weightOf("hello"), 0.01f); assertEquals(1f, end.weightOf("there"), 0.01f)
    }

    // F29
    @Test fun anOwnWordGrowsWithUseAndTheListIsRebuiltAtMostADozenTimes() {
        val e = Env(); repeat(15) { e.type("zorblax ") }
        assertEquals(15, e.own.count("zorblax")); assertTrue("saved ${e.owned.size} times", e.owned.size <= 12)
        repeat(15) { e.engine.unlearnWord(null, "zorblax", 1f, null, typed = true) }
        assertEquals("nothing it earned is left", 0, e.own.count("zorblax"))
    }

    @Test fun aGlideThatGotAnOwnWordWrongNeverTakesItOffTheList() {
        val own = UserWords(1400).also { it.add("zorblax") }; val e = Env(own = own)
        e.engine.unlearnWord(null, "zorblax", 2f); assertEquals(1, own.count("zorblax"))
    }

    @Test fun ownWordsSurviveAnExportWhole() {
        val own = UserWords(1400); fun name(i: Int) = "zor" + ('a' + i % 26) + "x" + ('a' + i / 26 % 26) + "q" + ('a' + i / 676)
        for (i in 0 until 1400) own.add(name(i), 1 + i % 20)
        assertEquals(1400, own.size)
        val file = LearnedExport.write(PersonalModel().also { it.add(null, "hello", 2f, null) }, null, own)
        val back = LearnedExport.read(file)!!; assertEquals(1400, back.ownWords.size); assertTrue("not cut off", back.summary.complete)
        val mine = UserWords(1400).also { it.add(name(5), 2); it.add(name(7), 500) }; val e = Env(own = mine)
        e.engine.importText(file, false, mine, { }) { assertNotNull(it) }
        assertEquals("the larger count wins", 6, mine.count(name(5))); assertEquals(500, mine.count(name(7))); assertEquals(1400, mine.size)
        val big = LearnedExport.read(LearnedExport.MAGIC + " 1\nown zorblax 99999\nown other 0\nend 1\n")!!; assertEquals(listOf("zorblax" to 1000), big.ownWords)
    }

    // F6
    @Test fun aSaveTheDiskRefusedIsTriedAgain() {
        val e = Env(); e.type("hello "); e.engine.saveLearned(); val n = e.saved.size
        e.engine.saveLearned(); assertEquals("nothing new: nothing written", n, e.saved.size)
        e.engine.personalSaveFailed(); e.engine.saveLearned(); assertEquals(n + 1, e.saved.size); assertTrue(e.saved.last().contains("hello"))
    }

    // F8
    @Test fun forgettingKeepsTheDictionary() {
        val own = UserWords(1400).also { it.add("borkman", 5) }; val e = Env(own = own, dict = null)
        e.engine.addDictionaryWord("zorblax")
        fun has(w: String): Boolean = e.engine.knows(w)
        assertTrue(has("zorblax")); assertTrue(has("borkman"))
        e.engine.forgetAll { own.clear() }
        assertTrue("My dictionary still glides", has("zorblax")); assertFalse("the own words are gone", has("borkman"))
    }

    // F13
    @Test fun theNewestGlideIsLearnedWhenTheKeyboardHidesAndOnlyOnce() {
        val e = Env(); e.glide("there"); e.session.finish(); e.engine.saveLearned()
        val w = e.model().weightOf("there"); assertTrue("known: $w", w > 0f)
        e.session.finish(); assertEquals(w, e.model().weightOf("there"), 0.0001f)
    }

    // F20
    @Test fun whileTypingTheTableIsWrittenOnceAMinuteAtMost() {
        val e = Env(); repeat(40) { e.type("hello there ") }
        assertEquals("the first lesson writes, the rest wait", 1, e.saved.size)
        e.engine.saveLearned(); assertEquals("hiding writes", 2, e.saved.size)
    }

    // F18
    @Test fun aShapeNetworkThatThrowsLeavesTheDecodersWords() {
        val g = GlideTyping({ list }, Executor { it.run() }, loadShape = { ByteArray(3) }, loadShapeDecoder = { ByteArray(3) })
        g.shapeModel = true; g.prepare(keys, null, null)
        val p = GestureSim(keys, java.util.Random(4)).path("hello", SimNoise.STEADY)!!
        var r: GlideResult? = null; g.decode(p.xs, p.ys, p.xs.size, null, null, FloatArray(p.xs.size) { it * 15f }) { r = it }
        assertEquals("hello", r!!.candidates.first().text)
    }
}
