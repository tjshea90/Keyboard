package app.kestrel.core.input.glide

import java.io.File
import java.util.Random
import org.junit.Test

/**
 * R55, a lab like [DecodeDigestLab] for tap typing: SUGGEST_DUMP=<file> writes what [Suggester] offers (the words in order, the autocorrection, whether the typed word is known) for every prefix of
 * 400 seeded words and a one-slip typo of each, with and without a learned memory, the next words after each word, and the exact bits of [Suggester.contextLogP]. Run it before and after a change
 * that must not change any result and compare the two files byte for byte. Without the variable it does nothing.
 */
class SuggestDigestLab {
    @Test fun dump() {
        val out = System.getenv("SUGGEST_DUMP") ?: return
        val lex = GlideEval.loadLexicon()
        val keys = GlideEval.keysFor()
        val pm = PersonalModel()
        val learn = GlideEval.contextPick(lex, 3000, Random(99L))
        var p1: String? = null; var p2: String? = null
        for ((i, pk) in learn.withIndex()) { val w = lex.text(pk.id); pm.add(p1, w, 1f + (i % 3), p2); if (i % 7 == 0) pm.addStart(w); p2 = p1; p1 = w }
        for ((i, pk) in learn.take(300).withIndex()) { val w = lex.text(pk.id).lowercase(); if (w.length >= 3) pm.addConfusion(w.substring(1) + w[0], w, 1f + (i % 2)) }   // corrections the person made
        val picks = GlideEval.contextPick(lex, 400, Random(31L))
        val rnd = Random(7L)
        val sb = StringBuilder()
        var prev2: String? = null
        fun line(tag: String, s: Suggestions) { sb.append(tag).append(" | ").append(s.words.joinToString(",")).append(" | ").append(s.autoCorrect).append(" | ").append(s.typedKnown).append('\n') }
        for (pk in picks) {
            val word = lex.text(pk.id)
            val prev = if (pk.prev >= 0) lex.text(pk.prev) else null
            val w = word.lowercase()
            val typos = ArrayList<String>()
            if (w.length >= 2 && w.all { it in 'a'..'z' }) {
                val i = rnd.nextInt(w.length)
                typos.add(w.substring(0, i) + ('a' + rnd.nextInt(26)) + w.substring(i + 1))               // a letter replaced
                if (w.length >= 3) { val j = rnd.nextInt(w.length - 1); typos.add(w.substring(0, j) + w[j + 1] + w[j] + w.substring(j + 2)) }   // two swapped
                typos.add(w.substring(0, i) + w.substring(i + 1))                                          // a letter left out
            }
            for (mem in listOf<PersonalModel?>(null, pm)) {
                val tag = if (mem == null) "-" else "P"
                for (k in 2..w.length) line("$tag $w ${w.substring(0, k)}", Suggester.suggest(lex, mem, keys, w.substring(0, k), prev, prev2, 5))
                for (t in typos) if (t.length >= 2) line("$tag $w ~$t", Suggester.suggest(lex, mem, keys, t, prev, prev2, 5))
                line("$tag $w >", Suggester.nextWords(lex, mem, w, prev, 5))
                sb.append(tag).append(' ').append(w).append(" lp ").append(java.lang.Float.floatToRawIntBits(Suggester.contextLogP(lex, mem, w, prev, prev2))).append('\n')
            }
            prev2 = prev
        }
        line("start -", Suggester.nextWords(lex, null, null, null, 5))
        line("start P", Suggester.nextWords(lex, pm, null, null, 5))
        File(out).writeText(sb.toString())
        println("SUGGEST_DUMP wrote ${sb.length} chars to $out")
    }
}
