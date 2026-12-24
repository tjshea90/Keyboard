package app.kestrel.core.input.glide

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Random
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * R65: with a hand as loose as the owner's, a third of the words that never reach the list are lost in the decoder's FIRST look (it keeps the 400 words whose keys the path came nearest to; 800 gave back 1.4 points). Where does the word
 * the person meant stand in that first look, and which cheap score puts it higher? Every formula is worked out for every word of the list on the same real swipes, so one run answers for every size of the short list.
 * REAL_SWIPES=1 R60=1 (GitHub, learning-lab job).
 */
class R65QuickLab {
    private val base = GlideEval.keysFor()
    private val lex = GlideEval.loadLexicon()

    private fun <T> field(o: Any, name: String): T { val f = o.javaClass.getDeclaredField(name); f.isAccessible = true; @Suppress("UNCHECKED_CAST") return f.get(o) as T }

    /** What the first look can know about one word, cheaply: [cov3]/[cov5]/[cov9] summed over its letters with that ceiling, in any order; [ord5]/[ord9] the same with the letters met in order; [ends], [len] the length price, [lp] ln of its share. */
    private class F(var m: Int = 0, var cov5: Float = 0f, var cov9: Float = 0f, var ord5: Float = 0f, var ord9: Float = 0f, var ends: Float = 0f, var len: Float = 0f, var lp: Float = 0f)

    private class Rule(val name: String, val f: (F) -> Float)

    private val rules = listOf(
        Rule("shipped: near / letters + ends x.35 - share x.1") { it.cov5 / it.m + 0.35f * it.ends - 0.10f * it.lp },
        Rule("shipped, ceiling 9") { it.cov9 / it.m + 0.35f * it.ends - 0.10f * it.lp },
        Rule("shipped + length /m") { (it.cov5 + it.len) / it.m + 0.35f * it.ends - 0.10f * it.lp },
        Rule("shipped + length x.3") { it.cov5 / it.m + 0.35f * it.ends - 0.10f * it.lp + 0.3f * it.len },
        Rule("shipped, in order") { it.ord5 / it.m + 0.35f * it.ends - 0.10f * it.lp },
        Rule("in order + length /m") { (it.ord5 + it.len) / it.m + 0.35f * it.ends - 0.10f * it.lp },
        Rule("in order + length x.3") { it.ord5 / it.m + 0.35f * it.ends - 0.10f * it.lp + 0.3f * it.len },
        Rule("in order + length x.3, ends x.2") { it.ord5 / it.m + 0.20f * it.ends - 0.10f * it.lp + 0.3f * it.len },
        Rule("sum: near + ends x1 + length - share x.5") { it.cov5 + it.ends + it.len - 0.5f * it.lp },
        Rule("sum: in order + ends x1 + length - share x.5") { it.ord5 + it.ends + it.len - 0.5f * it.lp },
        Rule("sum: in order + ends x2 + length - share x.5") { it.ord5 + 2f * it.ends + it.len - 0.5f * it.lp },
        Rule("sum: in order + ends x.5 + length - share x.5") { it.ord5 + 0.5f * it.ends + it.len - 0.5f * it.lp },
        Rule("sum: in order + ends x1 + length - share x.35") { it.ord5 + it.ends + it.len - 0.35f * it.lp },
        Rule("sum: in order + ends x1 + length - share x.8") { it.ord5 + it.ends + it.len - 0.8f * it.lp },
        Rule("sum: in order + ends x1 + length x.5 - share x.5") { it.ord5 + it.ends + 0.5f * it.len - 0.5f * it.lp },
        Rule("sum: in order 9 + ends x1 + length - share x.5") { it.ord9 + it.ends + it.len - 0.5f * it.lp })

    /** Round 2: around the best of round 1 (letters in order, averaged; the length price; the ends for less): which weights, for the first cut (any order) and for the second (in order). */
    private val rules2 = ArrayList<Rule>().apply {
        for (e in listOf(.1f, .2f)) for (l in listOf(.3f, .5f)) for (w in listOf(.07f, .1f, .14f)) add(Rule("any order, ends x$e length x$l share x$w") { it.cov5 / it.m + e * it.ends + l * it.len - w * it.lp })
        for (e in listOf(.1f, .15f, .2f)) for (l in listOf(.2f, .3f, .45f)) for (w in listOf(.07f, .1f, .14f)) add(Rule("in order, ends x$e length x$l share x$w") { it.ord5 / it.m + e * it.ends + l * it.len - w * it.lp })
        add(Rule("in order 9, ends x.2 length x.3 share x.1") { it.ord9 / it.m + .2f * it.ends + .3f * it.len - .1f * it.lp })
    }

    private val sizes = intArrayOf(60, 100, 150, 200, 300, 400, 600, 800, 1200, 1600, 2400)

    @Test fun ranks() = ranks(rules)
    @Test fun round2() = ranks(rules2)

    private fun ranks(rules: List<Rule>) {
        assumeTrue("set REAL_SWIPES=1 R60=1", System.getenv("REAL_SWIPES") == "1" && System.getenv("R60") == "1")
        val its = R65HandLab().items(); val nT = Runtime.getRuntime().availableProcessors(); val pool = Executors.newFixedThreadPool(nT)
        for (hi in listOf(2, 0, 3)) {
            val h = R65HandLab.HANDS[hi]; val keys = R65HandLab.keysOf(base, h)
            // per swipe: the rank of the meant word under every rule; -1 unknown word, -2 an end out of reach, -3 a letter never visited
            val res = its.indices.chunked(64).map { chunk -> pool.submit(Callable {
                val d = GlideDecoder(keys, GlideParams.forPitchDp(keys.pitchDp)); val f = F(); val cut = FloatArray(26 * SEG); val row = FloatArray(SEG)
                chunk.map { i ->
                    val it = its[i]; val (xs, ys) = R65HandLab.lay(it.xs, it.ys, base, h, Random(7919L * hi + i))
                    d.decode(xs, ys, xs.size, listOf<GlideLexicon>(lex), it.prev, 5, it.prev2)
                    val qx: FloatArray = field(d, "qx"); val qy: FloatArray = field(d, "qy"); val dKey: FloatArray = field(d, "dKey"); val sD: FloatArray = field(d, "startD"); val eD: FloatArray = field(d, "endD")
                    val gl: Float = field(d, "gestureLen"); val kd: FloatArray = field(d, "keyDist"); val n = qx.size
                    for (k in 0 until 26) for (s in 0 until SEG) { var b = Float.MAX_VALUE; for (q in s * n / SEG until (s + 1) * n / SEG) { val dx = qx[q] - keys.cx[k] / keys.pitch; val dy = qy[q] - keys.cy[k] / keys.pitch; b = Math.min(b, dx * dx + dy * dy) }; cut[k * SEG + s] = b }
                    fun fill(id: Int): Boolean {
                        val len = lex.length(id); if (len < 2 || len > 24) return false
                        var m = 0; var p = -1; var c5 = 0f; var c9 = 0f; var ideal = 0f; val first = lex.letter(id, 0); var last = first
                        for (j in 0 until len) { val l = lex.letter(id, j); if (l == p) continue; if (dKey[l] > MISS) return false; if (p >= 0) ideal += kd[p * 26 + l]; p = l; last = l; c5 += Math.min(dKey[l], 5f); c9 += Math.min(dKey[l], 9f); m++ }
                        if (m < 2) return false
                        f.m = m; f.cov5 = c5; f.cov9 = c9; f.ends = sD[first] + eD[last]; f.lp = lex.logProb(id)
                        val z0 = Math.log((gl / (Math.max(ideal, .5f) * .92f)).toDouble()).toFloat(); val z = if (z0 < 0) z0 / .16f else z0 / .30f; f.len = Math.min(4f, .5f * z * z)
                        for (cap in 0..1) { val ceil = if (cap == 0) 5f else 9f
                            java.util.Arrays.fill(row, 0f); p = -1
                            for (j in 0 until len) { val l = lex.letter(id, j); if (l == p) continue; p = l; var best = Float.MAX_VALUE; for (s in 0 until SEG) { if (row[s] < best) best = row[s]; row[s] = best + Math.min(cut[l * SEG + s], ceil) } }
                            var b = Float.MAX_VALUE; for (v in row) if (v < b) b = v
                            if (cap == 0) f.ord5 = b else f.ord9 = b }
                        return true
                    }
                    val out = IntArray(rules.size + 2); val me = it.lexId
                    val a = lex.letter(me, 0); val z = lex.letter(me, lex.length(me) - 1)
                    if (sD[a] > REACH || eD[z] > REACH) java.util.Arrays.fill(out, -2)
                    else if (!fill(me)) java.util.Arrays.fill(out, -3)
                    else {
                        val mine = FloatArray(rules.size) { r -> rules[r].f(f) }; var words = 0
                        for (x in 0 until 26) { if (sD[x] > REACH) continue; for (y in 0 until 26) { if (eD[y] > REACH) continue; for (id in lex.bucket(x, y)) if (fill(id)) { words++; for (r in rules.indices) if (rules[r].f(f) < mine[r]) out[r]++ } } }
                        out[rules.size] = words
                    }
                    out[rules.size + 1] = if (sD[a] > 3.2f || eD[z] > 3.2f) 1 else if (dKey.let { k -> (0 until lex.length(me)).any { j -> k[lex.letter(me, j)] > 6f } }) 2 else 0
                    out
                }
            }) }.flatMap { it.get() }
            val n = res.size
            println("R60 quick, ${h.name}: $n swipes; an end more than $REACH off ${res.count { it[0] == -2 }}, a letter more than $MISS off ${res.count { it[0] == -3 }}; the shipped limits (3.2, 6) lose ${res.count { it[rules.size + 1] == 1 }} by an end and ${res.count { it[rules.size + 1] == 2 }} by a letter; words looked at ${res.filter { it[0] >= 0 }.map { it[rules.size] }.average().toInt()}")
            for (r in rules.indices) println("R60 quick, %-28s | %-52s".format(h.name, rules[r].name) + sizes.joinToString("  ") { s -> "$s: %.2f".format(100.0 * res.count { it[r] in 0 until s } / n) })
        }
        pool.shutdown()
    }

    /** R65_TIME=1: what the size of the short list costs (JVM, one thread, best of 5 rounds over 300 made-up glides); only the direction counts, the tablet's own numbers are in Diagnostics. */
    @Test fun time() {
        assumeTrue("set R65_TIME=1", System.getenv("R65_TIME") == "1")
        val h = R65HandLab.HANDS[2]; val keys = R65HandLab.keysOf(base, h); val sim = GestureSim(keys, Random(78L)); val picks = GlideEval.contextPick(lex, 300, Random(4242L))
        val paths = picks.mapNotNull { pk -> sim.path(lex.text(pk.id), SimNoise.NORMAL)?.let { q -> q to (if (pk.prev >= 0) lex.text(pk.prev) else null) } }
        fun set(p: GlideParams, name: String, v: Int) { val f = GlideParams::class.java.getDeclaredField(name); f.isAccessible = true; f.setInt(p, v) }
        for ((keep, look) in listOf(400 to 0, 1 to 0, 1 to 1200, 100 to 1200, 150 to 1200, 200 to 1200, 400 to 1200, 200 to 1600)) {
            val prm = GlideParams.forPitchDp(keys.pitchDp); set(prm, "keep", keep); set(prm, "quickPool", look)
            val dec = GlideDecoder(keys, prm); var best = Long.MAX_VALUE
            repeat(5) { val t0 = System.nanoTime(); for ((path, prev) in paths) dec.decode(path.xs, path.ys, path.xs.size, listOf<GlideLexicon>(lex), prev, 40); best = Math.min(best, System.nanoTime() - t0) }
            println("R65_TIME keep $keep of $look: ${"%.3f".format(best / 1e6 / paths.size)} ms a glide")
        }
    }

    private companion object { const val SEG = 12; const val REACH = 5f; const val MISS = 9f }
}
