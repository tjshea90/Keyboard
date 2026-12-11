package app.kestrel.core.input.glide

import java.util.Random
import org.junit.Test

/**
 * R57, a timing lab for tap typing (like [DecodeTimeLab] for glides): SUGGEST_TIME=1 times [Suggester.suggest] for every prefix of 300 seeded words and [Suggester.nextWords] after each word, with the
 * language model and a learned memory about the size of the owner's (alpha29 tablet Diagnostics: about 1,400 words, 4,400 pairs, 5,000 three-word phrases, 440 corrections), best of 5 rounds,
 * and prints mean and worst ms per call kind and the share of a few parts. Build-machine JVM numbers: they rank the parts, the tablet decides the size. Without the variable it does nothing.
 */
class SuggestTimeLab {
    @Test fun time() {
        if (System.getenv("SUGGEST_TIME") == null) return
        val lex = GlideEval.loadLexicon()
        val keys = GlideEval.keysFor()
        val pm = PersonalModel()
        val learn = GlideEval.contextPick(lex, 9000, Random(5L))
        var p1: String? = null; var p2: String? = null
        for ((i, pk) in learn.withIndex()) {
            val w = lex.text(pk.id)
            if (pm.wordCount >= 1400 && i % 3 != 0) { p2 = p1; p1 = w; continue }
            pm.add(p1, w, 1f, p2); if (i % 9 == 0) pm.addStart(w); p2 = p1; p1 = w
        }
        for ((i, pk) in learn.take(900).withIndex()) { val w = lex.text(pk.id).lowercase(); if (w.length >= 3 && i % 2 == 0) pm.addConfusion(w.substring(1) + w[0], w) }
        println("SUGGEST_TIME memory: ${pm.wordCount} words, ${pm.pairCount} pairs, ${pm.confusionCount} corrections; model ${if (lex.context != null) "on" else "OFF"}")
        val picks = GlideEval.contextPick(lex, 300, Random(17L))
        val kinds = arrayOf("next word", "1 letter", "2 letters", "3+ letters", "typo")
        val best = DoubleArray(kinds.size) { Double.MAX_VALUE }; val worst = DoubleArray(kinds.size); val calls = IntArray(kinds.size)
        val rnd = Random(3L)
        repeat(5) { round ->
            val sum = DoubleArray(kinds.size); val n = IntArray(kinds.size); val wr = DoubleArray(kinds.size)
            fun rec(k: Int, t0: Long) { val ms = (System.nanoTime() - t0) / 1e6; sum[k] += ms; n[k]++; if (ms > wr[k]) wr[k] = ms }
            var prev2: String? = null
            for (pk in picks) {
                val w = lex.text(pk.id).lowercase()
                val prev = if (pk.prev >= 0) lex.text(pk.prev) else null
                var t0 = System.nanoTime(); Suggester.nextWords(lex, pm, w, prev, 3); rec(0, t0)
                for (k in 1..w.length) { t0 = System.nanoTime(); Suggester.suggest(lex, pm, keys, w.substring(0, k), prev, prev2, 3); rec(if (k == 1) 1 else if (k == 2) 2 else 3, t0) }
                if (w.length >= 3 && w.all { it in 'a'..'z' }) { val i = rnd.nextInt(w.length); val ty = w.substring(0, i) + ('a' + rnd.nextInt(26)) + w.substring(i + 1); t0 = System.nanoTime(); Suggester.suggest(lex, pm, keys, ty, prev, prev2, 3); rec(4, t0) }
                prev2 = prev
            }
            for (k in kinds.indices) { val mean = sum[k] / maxOf(1, n[k]); if (mean < best[k]) { best[k] = mean; worst[k] = wr[k]; calls[k] = n[k] } }
            if (round == 4) for (k in kinds.indices) println("SUGGEST_TIME %-11s %6.3f ms mean  %7.3f ms worst  (%d calls, best of 5 rounds)".format(kinds[k], best[k], worst[k], calls[k]))
        }
        // the parts the audits name, timed on their own (mean us per call over the same words)
        val cm = lex.context
        val ids = IntArray(48); val lns = FloatArray(48)
        fun part(name: String, body: (String, String?) -> Unit) {
            var bestUs = Double.MAX_VALUE
            repeat(5) { var prev: String? = null; val t0 = System.nanoTime(); for (pk in picks) { val w = lex.text(pk.id).lowercase(); body(w, prev); prev = w }; bestUs = minOf(bestUs, (System.nanoTime() - t0) / 1e3 / picks.size) }
            println("SUGGEST_TIME part %-34s %8.1f us per call".format(name, bestUs))
        }
        if (cm != null) part("model topFollowers(prev2, prev)") { w, p -> val c1 = lex.idOf(w); val c2 = if (p == null) cm.start else lex.idOf(p); if (c1 >= 0 && cm.known(c1)) cm.topFollowers(if (c2 >= 0 && cm.known(c2)) c2 else -1, c1, 48, ids, lns) }
        part("list successors sorted (alpha30 nextWords)") { w, _ -> val id = lex.idOf(w); if (id >= 0) lex.successors(id).sortedByDescending { lex.bigramLogProb(id, it) }.take(12) }
        val top = IntArray(12)
        part("list topSuccessors (R57 nextWords)") { w, _ -> val id = lex.idOf(w); if (id >= 0) lex.topSuccessors(id, 12, top) { true } }
        part("prefixIds(first letter)") { w, _ -> lex.prefixIds(w.substring(0, 1)) }
        part("prefixIds(two letters)") { w, _ -> if (w.length >= 2) lex.prefixIds(w.substring(0, 2)) }
        part("idOf(word)") { w, _ -> lex.idOf(w) }
        part("personal nextWords(prev)") { w, p -> pm.nextWords(w, p, 10) }
        part("personal completions(first letter)") { w, _ -> pm.completions(w.substring(0, 1), 12, 1f) }
        part("personal correctionsOf(word)") { w, _ -> pm.correctionsOf(w) }
    }
}
