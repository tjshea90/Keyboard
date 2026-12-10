package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * R45-2: the review of a learning export ([LearningReview]) on a made-up export, and the lab that runs it on the owner's real file (LEARN_FILE=<path outside the repo>, LEARN_OUT=<path for the cleaned file>;
 * skipped without them). The owner's file is private: the report is read in the session only, neither file is ever committed.
 */
class LearningReviewTest {
    private val lex = GlideEval.loadLexicon()

    private fun export(build: PersonalModel.() -> Unit): String { val pm = PersonalModel(); pm.build(); return LearnedExport.write(pm, null, null) }

    @Test fun aRareTwinLearnedFromOneSightingIsDroppedAndEverythingTheWritesOftenIsKept() {
        val text = export {
            add("of", "thee", 1f); add("all", "thee", 1f, "of")
            repeat(40) { add("of", "the", 1f) }; repeat(30) { add("good", "morning", 1f) }
            add("a", "ave", 0.2f); addConfusion("and", "ave", 1f); addConfusion("form", "from", 2f)
        }
        val r = LearningReview.review(text, lex)
        val dropped = r.flags.joinToString("\n") { it.line }
        assertTrue(dropped, dropped.contains("w thee") && dropped.contains("p of thee"))
        assertTrue(dropped, dropped.contains("w ave") && dropped.contains("c and ave"))
        assertFalse(dropped, dropped.contains("w the ") || dropped.contains("p of the ") || dropped.contains("morning"))
        val back = LearnedExport.read(r.cleaned)
        assertNotNull(r.cleaned, back)
        assertEquals(0f, back!!.model.weightOf("thee"), 0f); assertEquals(0f, back.model.weightOf("ave"), 0f)
        assertTrue(back.model.weightOf("the") >= 40f); assertTrue(back.model.weightOf("morning") >= 30f)
        assertEquals(2f, back.model.confusionWeight("form", "from"), 0f)
        assertTrue("complete file: ${back.summary.complete}", back.summary.complete)
    }

    @Test fun aRareWordThatIsReallyUsedIsLeftAlone() {
        val text = export { repeat(25) { add("of", "thee", 1f) } }
        val r = LearningReview.review(text, lex)
        assertTrue(r.report(), r.flags.isEmpty())
    }

    @Test fun twinsAreFoundByTheirKeyPath() {
        assertEquals("the", LearningReview.collapsed("thee")); assertEquals("the", LearningReview.collapsed("the")); assertEquals("to", LearningReview.collapsed("too"))
    }

    @Test fun labOnTheOwnersFile() {
        val path = System.getenv("LEARN_FILE"); assumeTrue("set LEARN_FILE", !path.isNullOrEmpty())
        val out = System.getenv("LEARN_OUT") ?: (File(path!!).parent + "/learning-cleaned.txt")
        println(LearningReview.run(path!!, out, lex))
        println("LEARNREVIEW cleaned file written: $out")
    }
}
