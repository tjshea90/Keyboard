package app.kestrel.core.input.glide

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * R42 (owner 2026-12-01: "it predicts rare strange words that make no sense, for example i just typed the word in and it typed iv"): REAL swipes through the whole shipped pipeline (decoder, trained shape network,
 * CommonGuard) and a count of which RARE words come out first, by length, and for which meant word. Skipped unless REAL_SWIPES=1 and R42_REAL=1. REAL_SWIPES_FILE picks the slice (default build/real-swipes-A.jsonl);
 * R42_FILES=a.jsonl,b.jsonl runs several slices. Never prints a swipe; the data stays in core/build.
 */
class R42RealTest {
    private val keys = GlideEval.keysFor()
    private val lex = GlideEval.loadLexicon()
    private val ev = RealSwipeEval()

    private class Ctx(val dec: GlideDecoder, val resc: ShapeRescorer)
    class Row(val word: String, val key: String, val c: List<GlideCandidate>, val prev: String?)

    private fun ln(text: String): Float { val id = lex.idOf(text); return if (id < 0) -20f else lex.logProb(id) }

    /** The shipped answer for every swipe of [files]: up to five guesses each. */
    fun run(files: List<File>, lexicon: BinaryLexicon = lex, params: GlideParams = GlideParams.forPitchDp(keys.pitchDp), withNet: Boolean = true, guard: Boolean = true): List<Row> {
        val weights = File("../ime/src/main/assets/glide/swipe_encoder.bin").readBytes()
        val threads = (System.getenv("REAL_THREADS")?.toIntOrNull() ?: Runtime.getRuntime().availableProcessors()).coerceAtLeast(1)
        val pool = Executors.newFixedThreadPool(threads)
        val local = ThreadLocal.withInitial { Ctx(GlideDecoder(keys, params), ShapeRescorer(ShapeNet.load(weights), keys)) }
        val rows = ArrayList<Row>()
        for (f in files) {
            val sw = RealSwipe.read(f, System.getenv("REAL_SWIPES_N")?.toIntOrNull() ?: Int.MAX_VALUE)
            val fit = ev.calibrate(sw); val its = ev.items(sw, fit)
            val jobs = its.map { item -> pool.submit(Callable<Row?> {
                val c = local.get()
                val cs = c.dec.decode(item.xs, item.ys, item.xs.size, listOf(lexicon), item.prev, 40)
                if (cs.isEmpty()) return@Callable null
                var out = if (withNet && item.ts.size >= item.xs.size) (c.resc.rescore(item.xs, item.ys, item.ts, item.xs.size, cs).candidates) else cs
                if (guard) out = CommonGuard.apply(out)
                Row(item.word, item.key, out.take(5), item.prev)
            }) }
            rows.addAll(jobs.mapNotNull { it.get() })
        }
        pool.shutdown()
        return rows
    }

    /** The slices to use: build/real-swipes-A.jsonl (offset 0) and -B (offset 150 MB, other donors), fetched when missing (40 MB each). R42_FILES=A,B picks them. */
    fun fetched(): List<File> {
        val want = (System.getenv("R42_FILES") ?: "A").split(',').map { it.trim() }
        return want.map { w ->
            val f = File("build/real-swipes-$w.jsonl")
            if (!f.exists()) println("R42REAL fetched ${RealSwipe.fetch(RealSwipe.DEV_URL, 40_000_000L, f, if (w == "B") 150_000_000L else if (w == "C") 300_000_000L else 0L)} bytes for slice $w")
            f
        }
    }

    private fun ok(c: GlideCandidate, r: Row) = String(GlideLetters.keyOf(c.text)) == r.key

    @Test fun rareFirstChoices() {
        assumeTrue("set REAL_SWIPES=1 R42_REAL=1", System.getenv("REAL_SWIPES") == "1" && System.getenv("R42_REAL") == "1")
        val files = fetched()
        val rows = run(files)
        println("R42REAL ${rows.size} swipes, first ${"%.2f".format(100.0 * rows.count { ok(it.c[0], it) } / rows.size)}% top3 ${"%.2f".format(100.0 * rows.count { r -> r.c.take(3).any { ok(it, r) } } / rows.size)}%")
        // first choices that are rare in the shipped list while the meant word is not
        for (floor in listOf(-11f, -12.5f)) {
            val wrongRare = rows.filter { r -> !ok(r.c[0], r) && ln(r.c[0].text) < floor && ln(r.word) >= floor }
            println("R42REAL wrong first choices rarer than ln $floor with a commoner word meant: ${wrongRare.size} of ${rows.size} (%.2f%%)".format(100.0 * wrongRare.size / rows.size))
            for (len in listOf(2, 3, 4)) { val l = wrongRare.filter { GlideLetters.keyOf(it.c[0].text).size == len }; println("R42REAL   of them ${len}-letter words: ${l.size}: " + l.take(12).joinToString { "${it.word}->${it.c[0].text}(%.1f)".format(ln(it.c[0].text)) }) }
            val bigger = wrongRare.filter { GlideLetters.keyOf(it.c[0].text).size >= 5 }
            println("R42REAL   of them 5+ letters: ${bigger.size}: " + bigger.take(12).joinToString { "${it.word}->${it.c[0].text}(%.1f)".format(ln(it.c[0].text)) })
        }
        // two-letter targets: what do they become
        val short = rows.filter { GlideLetters.keyOf(it.word).size == 2 }
        println("R42REAL two-letter targets: ${short.size}, first right ${"%.1f".format(100.0 * short.count { ok(it.c[0], it) } / short.size)}%")
        val conf = HashMap<String, Int>()
        for (r in short) if (!ok(r.c[0], r)) conf.merge("${r.word}->${r.c[0].text}", 1) { a, b -> a + b }
        println("R42REAL   wrong: " + conf.entries.sortedByDescending { it.value }.take(40).joinToString { "${it.key}:${it.value}" })
        // every first choice of 2 letters that is below ln -11 (whatever was meant)
        val tiny = rows.filter { GlideLetters.keyOf(it.c[0].text).size == 2 && ln(it.c[0].text) < -11f }
        println("R42REAL first choices that are 2-letter words below ln -11: ${tiny.size}: " + tiny.joinToString { "${it.word}->${it.c[0].text}" })
        // how rare is rare among all first choices: histogram
        val bins = intArrayOf(0, 0, 0, 0, 0, 0)
        for (r in rows) { val x = ln(r.c[0].text); bins[if (x >= -6) 0 else if (x >= -8) 1 else if (x >= -10) 2 else if (x >= -12) 3 else if (x >= -14) 4 else 5]++ }
        println("R42REAL first choice by ln: >=-6 ${bins[0]} | -6..-8 ${bins[1]} | -8..-10 ${bins[2]} | -10..-12 ${bins[3]} | -12..-14 ${bins[4]} | < -14 ${bins[5]}")
    }

    /** R42: how often is a RARE first choice right, by word length and by how rare; and the full candidate lines of the wrong rare ones (scores, prior, fit) so the cause can be read. */
    @Test fun precisionOfRareFirsts() {
        assumeTrue("set REAL_SWIPES=1 R42_REAL=1", System.getenv("REAL_SWIPES") == "1" && System.getenv("R42_REAL") == "1")
        val rows = run(fetched())
        val bands = listOf(-9f to -10.5f, -10.5f to -12f, -12f to -13.5f, -13.5f to -30f)
        for ((name, lens) in listOf("2 letters" to 2..2, "3 letters" to 3..3, "4 letters" to 4..4, "5+ letters" to 5..30)) {
            val sb = StringBuilder("R42PREC $name:")
            for ((hi, lo) in bands) {
                val rs = rows.filter { r -> GlideLetters.keyOf(r.c[0].text).size in lens && ln(r.c[0].text) <= hi && ln(r.c[0].text) > lo }
                val right = rs.count { ok(it.c[0], it) }
                sb.append("  ln ${hi}..${lo}: n=${rs.size} right=${right} (${if (rs.isEmpty()) "-" else "%.0f".format(100.0 * right / rs.size)}%%)")
            }
            println(sb)
        }
        // the candidate lines of the wrong first choices below -11 whose meant word is everyday (> -9) and 2-3 letters long
        var shown = 0
        for (r in rows) {
            val f = r.c[0]
            if (ok(f, r) || ln(f.text) >= -11f || ln(r.word) < -9f || GlideLetters.keyOf(f.text).size > 3) continue
            if (shown++ >= 40) break
            println("R42DUMP meant=${r.word}(%.1f) prev=${r.prev}  ".format(ln(r.word)) + r.c.joinToString(" | ") { "${it.text} sc=%.2f pri=%.1f fit=%.2f".format(it.score, it.prior, it.perLetter) })
        }
    }
}
