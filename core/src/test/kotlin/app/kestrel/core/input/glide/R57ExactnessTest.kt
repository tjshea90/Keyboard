package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * R57: the faster lookups give the same answers as the ones they replace, on the shipped word list.
 * - [BinaryLexicon.topSuccessors] = every follower sorted by its pair chance (stable), filtered, the first few (audit R3-02);
 * - [BinaryLexicon.prefixIds] = the old one-step-at-a-time end of the range (audit R3-03).
 */
class R57ExactnessTest {
    private val lex = GlideEval.loadLexicon()

    @Test fun followersInEachRowAreDistinct() {
        // topSuccessors reads the chance next to each follower; the old way searched for it: the same only when a word follows another at most once
        for (p in 0 until lex.size) { val s = lex.successors(p); for (i in 1 until s.size) assertTrue("row $p not strictly increasing at $i", s[i] > s[i - 1]) }
    }

    @Test fun topSuccessorsMatchesTheSortedList() {
        val keeps: List<(Int) -> Boolean> = listOf({ _ -> true }, { id -> id % 3 != 0 }, { id -> lex.text(id).length > 3 })
        val out = IntArray(40)
        var rows = 0
        for (p in 0 until lex.size) {
            if (lex.successors(p).isEmpty()) continue
            rows++
            for (keep in keeps) for (limit in intArrayOf(1, 12, 40)) {
                val old = lex.successors(p).sortedByDescending { lex.bigramLogProb(p, it) }.filter(keep).take(limit)
                val k = lex.topSuccessors(p, limit, out, keep)
                assertEquals("prev $p limit $limit", old, out.copyOf(k).toList())
            }
        }
        assertTrue("the list has pairs ($rows rows)", rows > 1000)
        assertEquals(0, lex.topSuccessors(-1, 12, out) { true })
    }

    @Test fun prefixIdsMatchesTheStepByStepEnd() {
        val prefixes = HashSet<String>()
        for (id in 0 until lex.size step 7) { val t = lex.text(id); for (k in 1..minOf(4, t.length)) prefixes.add(t.substring(0, k)) }
        prefixes.addAll(listOf("a", "z", "q", "x", "zz", "qu", "the", "zzzz", "aaaa"))
        for (pre in prefixes) {
            val key = GlideLetters.keyOf(pre)
            if (key.isEmpty()) continue
            val r = lex.prefixIds(pre)
            val first = r.first
            var hi = first
            while (hi < lex.size && lex.length(hi) >= key.size && key.indices.all { i -> lex.letter(hi, i) == key[i].toInt() }) hi++
            assertEquals("prefix '$pre'", hi, r.last + 1)
        }
    }

    @Test fun contextScorerMatchesContextLogP() {
        val pm = PersonalModel()
        val words = (0 until 400).map { lex.text(it * 37 % lex.size).lowercase() }
        var p1: String? = null; var p2: String? = null
        for (w in words) { pm.add(p1, w, 1f, p2); p2 = p1; p1 = w }
        pm.add("going", "home", 1f, "am"); pm.add("going", "homeward", 1f, null)
        val probe = words.take(60) + listOf("home", "homeward", "the", "zzqx", "don't")
        for (personal in listOf<PersonalModel?>(null, pm)) for ((prev2, prev) in listOf(null to null, null to "going", "am" to "going", "of" to "the", null to "")) {
            val score = Suggester.contextScorer(lex, personal, prev, prev2)
            for (w in probe) assertEquals("$prev2 $prev $w", Suggester.contextLogP(lex, personal, w, prev, prev2), score(w), 0f)
        }
    }
}
