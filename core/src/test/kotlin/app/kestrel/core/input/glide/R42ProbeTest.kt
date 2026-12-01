package app.kestrel.core.input.glide

import org.junit.Test
import java.util.Random

/**
 * R42 probe (owner 2026-12-01: "i just typed the word in and it typed iv"). Prints what the SHIPPED list says about "iv" and its neighbours and how often a simulated glide of "in" turns into "iv".
 * Only runs with R42_PROBE=1 (so the normal suite stays fast):  R42_PROBE=1 ./gradlew --no-build-cache :core:cleanTest :core:test --tests '*R42ProbeTest*' -i
 */
class R42ProbeTest {
    private val on = System.getenv("R42_PROBE") == "1"
    private val lex by lazy { GlideEval.loadLexicon() }
    private fun ln(w: String): Float { val id = lex.idOf(w); return if (id < 0) Float.NaN else lex.logProb(id) }

    @Test fun whatTheListSaysAboutIv() {
        if (!on) return
        val words = listOf("in", "iv", "on", "is", "if", "it", "id", "ii", "vi", "ix", "xi", "um", "mm", "ck")
        println("R42 unigram ln: " + words.joinToString { "$it=%.2f".format(ln(it)) })
        val inId = lex.idOf("in"); val ivId = lex.idOf("iv")
        val rows = ArrayList<Triple<String, Float, Float>>()
        for (a in 0 until lex.size) {
            val pv = lex.bigramLogProb(a, ivId)
            if (!pv.isNaN()) rows.add(Triple(lex.text(a), pv, lex.bigramLogProb(a, inId)))
        }
        println("R42 words that list 'iv' as a follower: ${rows.size}")
        for (r in rows.sortedByDescending { it.second }.take(40)) println("R42   ${r.first.padEnd(14)} ln P(iv|w)=%.2f  ln P(in|w)=%.2f  ln w=%.2f  followers=${lex.successors(lex.idOf(r.first)).size}".format(r.second, r.third, ln(r.first)))
        // all two-letter words, by weight: the rare ones are the suspects
        val two = (0 until lex.size).filter { lex.length(it) == 2 && lex.text(it).all { c -> c in 'a'..'z' } }.sortedBy { lex.logProb(it) }
        println("R42 two-letter words in the list: ${two.size}; rarest 60: " + two.take(60).joinToString { "${lex.text(it)}(%.1f)".format(lex.logProb(it)) })
    }

    @Test fun inBecomesIvInSimulatedGlides() {
        if (!on) return
        val keys = GlideEval.keysFor(); val ivId = lex.idOf("iv")
        val prevs = ArrayList<String?>(); prevs.add(null)
        val withIv = (0 until lex.size).filter { !lex.bigramLogProb(it, ivId).isNaN() }.sortedByDescending { lex.logProb(it) }.take(12).map { lex.text(it) }
        prevs.addAll(withIv)
        prevs.addAll(listOf("part", "the", "to", "was", "back", "and", "i", "is"))
        for (noise in listOf(SimNoise.NORMAL, SimNoise.SLOPPY)) for (prev in prevs.distinct()) {
            val sim = GestureSim(keys, Random(7)); val dec = GlideDecoder(keys)
            var n = 0; var first = 0; var iv = 0; val others = HashMap<String, Int>()
            repeat(400) {
                val p = sim.path("in", noise) ?: return@repeat
                val c = dec.decode(p.xs, p.ys, p.xs.size, listOf(lex), prev, 3)
                n++; val t = c.firstOrNull()?.text
                if (t == "in") first++ else if (t != null) others.merge(t, 1) { a, b -> a + b }
                if (t == "iv") iv++
            }
            println("R42 glide 'in' after ${prev ?: "(nothing)"} ${noise.name}: n=$n right=$first iv=$iv others=" + others.entries.sortedByDescending { it.value }.take(6).joinToString { "${it.key}:${it.value}" })
        }
    }
}
