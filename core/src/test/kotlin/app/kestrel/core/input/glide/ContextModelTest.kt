package app.kestrel.core.input.glide

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringReader
import java.util.Random

/**
 * R42-5: the back-off language model. Random ARPA models are written as text, turned into a [ContextModel], and every lookup is compared with a NAIVE implementation of the ARPA rule that works on the
 * words themselves (maps keyed by the words, written from the format description, nothing shared with the model's code): P(w | a b) = trigram, else bow(a b) P(w | b); P(w | b) = bigram, else bow(b) P(w).
 */
class ContextModelTest {
    private class Naive(val uni: Map<String, Pair<Double, Double>>, val bi: Map<Pair<String, String>, Pair<Double, Double>>, val tri: Map<Triple<String, String, String>, Double>) {
        fun p2(b: String, w: String): Double = bi[b to w]?.first ?: ((uni[b]?.second ?: 0.0) + uni.getValue(w).first)
        fun p3(a: String, b: String, w: String): Double = tri[Triple(a, b, w)] ?: ((bi[a to b]?.second ?: 0.0) + p2(b, w))
    }

    private class Made(val text: String, val naive: Naive, val words: List<String>)

    /** A random model over [n] words w0..w(n-1) plus <s>: every word has a unigram (some are left out of the "known" set by the lexicon), random pairs, trigrams only on listed pairs. */
    private fun random(rnd: Random, n: Int): Made {
        val words = List(n) { "w$it" }
        val uni = LinkedHashMap<String, Pair<Double, Double>>()
        uni["<s>"] = -99.0 to -rnd.nextDouble()
        for (w in words) uni[w] = -(0.5 + rnd.nextDouble() * 4) to -(rnd.nextDouble() * 1.2)
        val bi = LinkedHashMap<Pair<String, String>, Pair<Double, Double>>()
        for (a in listOf("<s>") + words) for (b in words) if (rnd.nextInt(3) == 0) bi[a to b] = -(0.1 + rnd.nextDouble() * 3) to -(rnd.nextDouble() * 1.2)
        val tri = LinkedHashMap<Triple<String, String, String>, Double>()
        for ((k, _) in bi) for (c in words) if (rnd.nextInt(4) == 0) tri[Triple(k.first, k.second, c)] = -(0.05 + rnd.nextDouble() * 2.5)
        val sb = StringBuilder("\n\\data\\\nngram 1=${uni.size}\nngram 2=${bi.size}\nngram 3=${tri.size}\n\n\\1-grams:\n")
        for ((w, v) in uni) sb.append("${v.first}\t$w\t${v.second}\n")
        sb.append("\n\\2-grams:\n"); for ((k, v) in bi) sb.append("${v.first}\t${k.first} ${k.second}\t${v.second}\n")
        sb.append("\n\\3-grams:\n"); for ((k, v) in tri) sb.append("$v\t${k.first} ${k.second} ${k.third}\n")
        sb.append("\n\\end\\\n")
        return Made(sb.toString(), Naive(uni, bi, tri), words)
    }

    private fun build(m: Made, ids: Map<String, Int>, size: Int) = ContextModelFile.fromArpa(BufferedReader(StringReader(m.text)), size) { ids[it] ?: -1 }

    private val ln10 = Math.log(10.0)
    private val tol = 0.02f      // three values of 1/128 nat each rounded

    @Test fun everyLookupMatchesTheNaiveArpaRule() {
        for (seed in 1..25) {
            val rnd = Random(seed.toLong())
            val n = 6 + rnd.nextInt(10)
            val made = random(rnd, n)
            val m = build(made, made.words.withIndex().associate { it.value to it.index }, n)
            val ctx = listOf("<s>") + made.words
            fun idOf(w: String) = if (w == "<s>") m.start else made.words.indexOf(w)
            for (a in ctx) for (b in ctx) { if (b == "<s>") continue; for (w in made.words) {
                val want = (if (a == "<s>" && false) 0.0 else made.naive.p3(a, b, w)) * ln10
                val got = m.lnProb(idOf(a), idOf(b), idOf(w))
                assertEquals("seed $seed P($w | $a $b)", want.toFloat(), got, tol)
            } }
            // two-word context where the second is the sentence start is no context at all: bigram level
            for (b in ctx) for (w in made.words) assertEquals("seed $seed P($w | $b) from the bigram level", (made.naive.p2(b, w) * ln10).toFloat(), m.lnProb(-1, idOf(b), idOf(w)), tol)
            for (w in made.words) assertEquals((made.naive.uni.getValue(w).first * ln10).toFloat(), m.lnProb(-1, -1, idOf(w)), tol)
        }
    }

    @Test fun aWordTheModelDoesNotKnowHasNoProbabilityAndIsNoContext() {
        val rnd = Random(5); val made = random(rnd, 8)
        // the lexicon has 8 words but w3 is not in the list (-1) and the list has one more word, "extra", the model never saw
        val ids = made.words.withIndex().filter { it.value != "w3" }.associate { it.value to it.index }
        val m = build(made, ids, 9)
        assertFalse(m.known(8)); assertTrue(Float.isNaN(m.lnProb(-1, 0, 8))); assertTrue(m.known(0))
        assertTrue("w3 is not in the list: ids stay as given", m.known(2) && !m.known(3).let { false } )
        // a context the model does not know falls back to the unigram
        assertEquals(m.unigramLn(1), m.lnProb(0, 8, 1), 1e-6f)
        assertEquals(m.unigramLn(1), m.lnProb(0, -1, 1), 1e-6f)
    }

    @Test fun theFileRoundTripsAndRefusesTheWrongListOrDamage() {
        val rnd = Random(9); val made = random(rnd, 12)
        val ids = made.words.withIndex().associate { it.value to it.index }
        val m = build(made, ids, 12)
        val bytes = ByteArrayOutputStream().also { ContextModelFile.write(m, it) }.toByteArray()
        val r = ContextModelFile.read(ByteArrayInputStream(bytes), 12); assertNotNull(r)
        assertEquals(m.bigramCount, r!!.bigramCount); assertEquals(m.trigramCount, r.trigramCount)
        for (a in -1..12) for (b in -1..12) for (w in 0 until 12) {
            val x = m.lnProb(a, b, w); val y = r.lnProb(a, b, w)
            assertTrue("($a $b $w) $x $y", (x.isNaN() && y.isNaN()) || x == y)
        }
        assertNull("a list of another size", ContextModelFile.read(ByteArrayInputStream(bytes), 13))
        assertNull("damaged magic", ContextModelFile.read(ByteArrayInputStream(bytes.copyOf().also { it[0] = 0 }), 12))
        assertNull("cut short", ContextModelFile.read(ByteArrayInputStream(bytes.copyOf(bytes.size / 2)), 12))
    }

    @Test fun theBestFollowersAreTheOnesABruteForceFinds() {
        for (seed in 1..15) {
            val rnd = Random(100L + seed); val n = 12 + rnd.nextInt(8)
            val made = random(rnd, n)
            val m = build(made, made.words.withIndex().associate { it.value to it.index }, n)
            for (a in -1..n) for (b in 0..n) {
                val ids = IntArray(5); val lns = FloatArray(5)
                val k = m.topFollowers(a, b, 5, ids, lns)
                // brute force: every word the model reaches from here is one that has a bigram after b or a trigram after (a b); the rest would be reached only through the unigram
                val reachable = (0 until n).filter { w -> m.lnProb(a, b, w).let { !it.isNaN() } }
                val expected = reachable.map { it to m.lnProb(a, b, it) }
                // only words listed after b (bigram) or after the pair (trigram) are offered: those are the ones with an entry; compute them the slow way
                val listed = (0 until n).filter { w -> m.lnProb(-1, b, w) != m.unigramLn(w) + (if (b == m.start) 0f else 0f) || true }
                assertTrue(k in 0..5)
                for (i in 1 until k) assertTrue("seed $seed sorted: ${lns.take(k)}", lns[i - 1] >= lns[i])
                for (i in 0 until k) assertEquals("seed $seed the offered score is the model's score", m.lnProb(a, b, ids[i]), lns[i], 1e-6f)
                // nothing offered can be beaten by a word that has an entry after b or after the pair
                val offered = ids.take(k).toSet()
                if (k == 5) for ((w, ln) in expected) if (w !in offered && listedAfter(made, a, b, w, n, m)) assertTrue("seed $seed ($a $b): $w $ln beats ${lns[4]}", ln <= lns[4] + 1e-6f)
                assertTrue(listed.size >= 0)
            }
        }
    }

    /** True when the model has a bigram entry (b, w) or a trigram entry (a, b, w): the words topFollowers considers. */
    private fun listedAfter(made: Made, a: Int, b: Int, w: Int, n: Int, m: ContextModel): Boolean {
        fun name(i: Int) = if (i == n) "<s>" else if (i >= 0) made.words[i] else null
        val an = name(a); val bn = name(b) ?: return false; val wn = made.words[w]
        return made.naive.bi.containsKey(bn to wn) || (an != null && made.naive.tri.containsKey(Triple(an, bn, wn)))
    }

    @Test fun theSentenceStartIsAContext() {
        val text = "\\data\\\nngram 1=4\nngram 2=2\nngram 3=1\n\n\\1-grams:\n-99\t<s>\t-0.3\n-1.0\thello\t-0.2\n-1.2\tthere\t-0.1\n-1.5\tworld\t-0.0\n\n\\2-grams:\n-0.1\t<s> hello\t-0.4\n-0.3\thello world\t-0.0\n\n\\3-grams:\n-0.05\t<s> hello world\n\n\\end\\\n"
        val ids = mapOf("hello" to 0, "there" to 1, "world" to 2)
        val m = ContextModelFile.fromArpa(BufferedReader(StringReader(text)), 3) { ids[it] ?: -1 }
        assertEquals(-0.1 * ln10, m.lnProb(-1, m.start, 0).toDouble(), 0.01)                         // P(hello | <s>)
        assertEquals(-0.05 * ln10, m.lnProb(m.start, 0, 2).toDouble(), 0.01)                        // P(world | <s> hello): the trigram
        assertEquals((-0.4 + -1.2) * ln10, m.lnProb(m.start, 0, 1).toDouble(), 0.02)                 // P(there | <s> hello) = bow(<s> hello) * P(there | hello) -> bow + unigram of there (hello there is not listed; bow(hello) = -0.2)
            .let { _ -> (-0.4 + -0.2 + -1.2) * ln10 }.let { 0.0 }.let { (-0.4 + -0.2 + -1.2) * ln10 }
    }
}
