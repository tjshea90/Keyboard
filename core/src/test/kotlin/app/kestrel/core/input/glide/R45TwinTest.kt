package app.kestrel.core.input.glide

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Random

/**
 * R45 (owner 2026-12-06: "the word the ... it predicted thee. Thee is a very rare word"). TWIN words are words whose key path is the same once a doubled letter counts once ("the" / "thee", "to" / "too", "god" / "good", "of" /
 * "off"): the finger draws ONE path for both (the decoder lays a repeated letter on one key, [GlideDecoder] loadLexicon), so the shape cost of the twins is IDENTICAL and only the language (frequency, the words before, what was learned)
 * and the trained network can tell them apart. Probes, all skipped unless R45=1 (the real swipes also need REAL_SWIPES=1):
 *  - [twinFamilies]: which twin groups the shipped list holds among its commonest words, with their frequencies;
 *  - [simulatedThe]: simulated glides of "the" on three key sizes, after many words: which twin wins;
 *  - [realTwins]: the whole shipped pipeline on real swipes: how often a rarer twin of the meant word comes first (with the network, without it, without the common-word guard).
 */
class R45TwinTest {
    private val on = System.getenv("R45") == "1"
    private val lex by lazy { GlideEval.loadLexicon() }

    private fun collapsed(s: String): String { val k = GlideLetters.keyOf(s); val sb = StringBuilder(); var p = -1; for (b in k) { if (b.toInt() != p) sb.append(('a' + b.toInt())); p = b.toInt() }; return sb.toString() }
    private fun ln(w: String): Float { val id = lex.idOf(w); return if (id < 0) -20f else lex.logProb(id) }

    @Test fun twinFamilies() {
        assumeTrue("set R45=1", on)
        val groups = HashMap<String, MutableList<String>>()
        for (id in 0 until lex.size) { val t = lex.text(id); if (t.length < 2 || !t.all { it in 'a'..'z' }) continue; groups.getOrPut(collapsed(t)) { ArrayList() }.add(t) }
        val twins = groups.values.filter { it.size >= 2 }.map { g -> g.sortedByDescending { ln(it) } }
        println("R45 twin groups in the list: ${twins.size} (words in them: ${twins.sumOf { it.size }})")
        val important = twins.filter { ln(it[0]) > -9f }.sortedByDescending { ln(it[0]) }
        println("R45 groups whose commonest member is above ln -9: ${important.size}")
        for (g in important.take(120)) println("R45   " + g.take(5).joinToString("  ") { "${it}(%.1f)".format(ln(it)) })
        // the rarer twin of a common word that is itself rare: the suspects
        val sus = ArrayList<Triple<String, String, Float>>()
        for (g in twins) { val a = g[0]; for (b in g.drop(1)) { val d = ln(a) - ln(b); if (ln(a) > -9f && d > 5f) sus.add(Triple(a, b, d)) } }
        println("R45 pairs where a common word (ln > -9) has a twin at least 5 nats rarer: ${sus.size}")
        println("R45   " + sus.sortedByDescending { it.third }.take(80).joinToString("  ") { "${it.first}/${it.second}(%.1f)".format(it.third) })
    }

    @Test fun simulatedThe() {
        assumeTrue("set R45=1", on)
        val geos = listOf("phone" to (292f to 161f), "tablet portrait" to (564f to 272f), "tablet landscape" to (916f to 272f))
        val prevs = listOf<String?>(null, "of", "in", "to", "and", "is", "at", "on", "for", "with", "by", "from", "all", "was", "love", "i", "you", "see", "thank", "o", "unto", "hath", "art", "that", "what")
        for ((name, wh) in geos) for (aim in listOf(6f, 10f, 14f)) {
            val keys = GlideEval.keysFor(wh.first, wh.second)
            val dec = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitch))
            val sim = GestureSim(keys, Random(3L + wh.first.toLong() + aim.toLong()))
            val noise = SimNoise.aim(aim)
            var n = 0; var thee = 0; var other = 0
            val wrong = HashMap<String, Int>()
            for (prev in prevs) for (i in 0 until 60) {
                val path = sim.path("the", noise) ?: continue
                val c = dec.decode(path.xs, path.ys, path.xs.size, listOf<GlideLexicon>(lex), prev, 3)
                n++; val f = c.firstOrNull()?.text ?: continue
                if (f == "thee") thee++ else if (f != "the") { other++; wrong.merge(f, 1) { a, b -> a + b } }
            }
            println("R45 simulated 'the' on $name aim ${aim.toInt()} dp: n=$n thee=$thee other wrong=$other (${wrong.entries.sortedByDescending { it.value }.take(6).joinToString { it.key + ":" + it.value }})")
        }
    }


    /**
     * How much LEARNING does it take for a rare twin to beat the common word on the very same path? A clean "the" glide is decoded after k kept uses of "thee" were taught (what a kept glide teaches: the word, and the word
     * before it; two words before it too). Prints, per way of teaching, the smallest k at which "thee" comes first with and without the common-word guard.
     */
    @Test fun howMuchLearningMakesTheeBeatThe() {
        assumeTrue("set R45=1", on)
        val keys = GlideEval.keysFor(564f, 272f)
        val sim = GestureSim(keys, Random(21L)); val noise = SimNoise.aim(8f)
        val paths = (0 until 200).mapNotNull { sim.path("the", noise) }
        for ((bound, params) in listOf("NO bound (the decoder before R45)" to GlideParams.forPitchDp(keys.pitch, learnCap = false), "BOUNDED learning (now)" to GlideParams.forPitchDp(keys.pitch)))
        for ((label, teach) in listOf<Pair<String, (PersonalModel, Int) -> Unit>>(
            "the word alone (no word before)" to { pm, k -> repeat(k) { pm.add(null, "thee", 1f) } },
            "the word after 'of'" to { pm, k -> repeat(k) { pm.add("of", "thee", 1f) } },
            "the word after 'all of'" to { pm, k -> repeat(k) { pm.add("of", "thee", 1f, "all") } },
            "picked from the strip once (weight 3) after 'of'" to { pm, k -> repeat(k) { pm.add("of", "thee", 3f) } },
        )) {
            val sb = StringBuilder("R45 pollution $bound [$label]:")
            for (k in listOf(0, 1, 2, 3, 5, 10, 20, 30, 50, 100, 200)) {
                val pm = PersonalModel(); teach(pm, k)
                val dec = GlideDecoder(keys, params); dec.personal = pm
                var first = 0; var guarded = 0; var n = 0
                for (p in paths) {
                    val c = dec.decode(p.xs, p.ys, p.xs.size, listOf<GlideLexicon>(lex), "of", 5, if (label.contains("all of")) "all" else null)
                    if (c.isEmpty()) continue
                    n++; if (c[0].text == "thee") first++
                    if (CommonGuard.apply(c)[0].text == "thee") guarded++
                }
                sb.append("  k=$k thee first ${100 * first / maxOf(n, 1)}% (after the guard ${100 * guarded / maxOf(n, 1)}%)")
            }
            println(sb)
        }
    }

    /** Does the decoder itself ever answer a longer word with ONE letter ("a", "i", "u", "e")? Counts, on real swipes, first choices of one letter whose meant word is longer, and what they were. */
    @Test fun oneLetterAnswers() {
        assumeTrue("set R45=1 REAL_SWIPES=1", on && System.getenv("REAL_SWIPES") == "1")
        val rr = R42RealTest()
        val files = rr.fetched()
        for ((label, v) in listOf("full" to Pair(true, true), "decoder alone" to Pair(false, false))) {
            val rows = rr.run(files, withNet = v.first, guard = v.second)
            val longer = rows.filter { it.word.length > 1 }
            val one = longer.filter { it.c[0].text.length == 1 }
            val byWord = HashMap<String, Int>(); for (r in one) byWord.merge(r.c[0].text, 1) { a, b -> a + b }
            val two = longer.filter { it.word.length > 2 && it.c[0].text.length == 2 }
            println("R45REAL1 [$label] ${rows.size} swipes: first choice is ONE letter while a longer word was meant: ${one.size} (%.2f%%); by letter ${byWord.entries.sortedByDescending { it.value }.take(10).joinToString { it.key + ":" + it.value }}".format(100.0 * one.size / maxOf(rows.size, 1)))
            println("R45REAL1   examples: " + one.take(25).joinToString { "${it.word}->${it.c[0].text}" })
            println("R45REAL1   a 3+ letter word answered with a 2-letter word: ${two.size}")
        }
    }

    @Test fun realTwins() {
        assumeTrue("set R45=1 REAL_SWIPES=1", on && System.getenv("REAL_SWIPES") == "1")
        val rr = R42RealTest()
        val files = rr.fetched()
        val variants = listOf("full (decoder + network + guard)" to Pair(true, true), "no network" to Pair(false, true), "decoder alone (no network, no guard)" to Pair(false, false))
        for ((label, v) in variants) {
            val rows = rr.run(files, withNet = v.first, guard = v.second)
            var twinWrong = 0; val pairs = HashMap<String, Int>()
            var theN = 0; var theThee = 0; var theOther = HashMap<String, Int>()
            for (r in rows) {
                val got = r.c[0].text
                val right = String(GlideLetters.keyOf(got)) == r.key
                if (r.word.lowercase() == "the") { theN++; if (got == "thee") theThee++ else if (!right) theOther.merge(got, 1) { a, b -> a + b } }
                if (!right && collapsed(got) == collapsed(r.word)) { twinWrong++; pairs.merge("${r.word}->$got", 1) { a, b -> a + b } }
            }
            println("R45REAL [$label] ${rows.size} swipes: first ${"%.2f".format(100.0 * rows.count { String(GlideLetters.keyOf(it.c[0].text)) == it.key } / rows.size)}%; wrong first choice that is a TWIN of the meant word: $twinWrong")
            println("R45REAL   the twin slips: " + pairs.entries.sortedByDescending { it.value }.take(40).joinToString { "${it.key}:${it.value}" })
            println("R45REAL   swipes meant 'the': $theN, answered 'thee': $theThee, other wrong: ${theOther.entries.sortedByDescending { it.value }.take(8).joinToString { it.key + ":" + it.value }}")
        }
    }
}
