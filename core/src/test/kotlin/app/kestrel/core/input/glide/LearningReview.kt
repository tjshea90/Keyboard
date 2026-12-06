package app.kestrel.core.input.glide

import java.io.File

/**
 * R45-2 (owner 2026-12-06: "smarter ai based keyboard learning with the help of claude"): the review of what the keyboard LEARNED, done by a cloud session on the export file the owner attaches to a chat
 * (Settings > Help > the learning export, magic line KESTREL-KEYBOARD-LEARNING; the format is in docs/KEYBOARD-EXPORT.md). It judges every entry with the numbers the decoder itself uses (the shipped list's ln share of a word,
 * shape twins = words with the same key path once a doubled letter counts once) and writes a CLEANED export for the owner to import. A tool for sessions, not part of the app. The file is the owner's private data:
 * it is read from a path outside the repo, the report goes to the chat, nothing from it is ever committed ([LearningReviewLab] explains the run).
 *
 * The rules are deliberately conservative: an entry is dropped only when the shipped list finds the word RARE (ln share below [RARE_LN], about rank 17 000 of 140 000) AND the person's own evidence is thin
 * (a weight of [THIN] or less), or when it points at a rare shape twin of a common word with thin evidence. A word the person really writes (weight above [THIN]) is never touched. Everything the rules drop is in the report
 * with its reason, so the owner (or Claude) can put any of it back by hand.
 */
object LearningReview {
    /** A word below this ln share in the shipped list is rare ("thee" is -11.0, "iv" -13.2, "ave" -11.2, "the" -3.0). */
    const val RARE_LN = -10.5f
    /** The person's own weight of a rare word up to which the evidence counts as thin (a kept glide of it counts 0.1-1, a pick from the strip 3). */
    const val THIN = 3f
    /** A twin this many nats rarer than another word with the same key path is a rare twin (the decoder's own twin gap). */
    const val TWIN_GAP = 4f

    class Flag(val line: String, val kind: String, val why: String)
    class Result(val flags: List<Flag>, val cleaned: String, val keptEntries: Int, val droppedEntries: Int) {
        fun report(): String {
            val sb = StringBuilder("review: kept $keptEntries entries, dropped $droppedEntries\n")
            val by = flags.groupBy { it.kind }
            for ((k, v) in by) { sb.append("  $k: ${v.size}\n"); for (f in v.take(60)) sb.append("    ${f.line}   <- ${f.why}\n"); if (v.size > 60) sb.append("    ... and ${v.size - 60} more\n") }
            return sb.toString()
        }
    }

    /** The key path of [word] with every doubled letter counted once ("thee" and "the" are both "the"). */
    fun collapsed(word: String): String {
        val k = GlideLetters.keyOf(word); val sb = StringBuilder(); var p = -1
        for (b in k) { if (b.toInt() != p) sb.append('a' + b.toInt()); p = b.toInt() }
        return sb.toString()
    }

    private class Ctx(val lex: BinaryLexicon) {
        val twinCache = HashMap<String, List<String>>()
        fun ln(w: String): Float { val id = lex.idOf(w); return if (id < 0) Float.NaN else lex.logProb(id) }
        /** The commonest word of the list that shares [word]'s collapsed key path and is at least [TWIN_GAP] nats commoner, or null. */
        fun commonerTwin(word: String): String? {
            val own = ln(word); if (own.isNaN()) return null
            val key = GlideLetters.keyOf(word); if (key.isEmpty()) return null
            val c = collapsed(word)
            var best: String? = null; var bestLn = own + TWIN_GAP
            for (id in lex.bucket(key[0].toInt(), key[key.size - 1].toInt())) {
                val t = lex.text(id); if (t == word || collapsed(t) != c) continue
                val l = lex.logProb(id); if (l >= bestLn) { bestLn = l; best = t }
            }
            return best
        }
        fun rare(w: String): Boolean { val l = ln(w); return !l.isNaN() && l < RARE_LN }
    }

    fun review(text: String, lex: BinaryLexicon): Result {
        val cx = Ctx(lex)
        val flags = ArrayList<Flag>()
        val out = StringBuilder(); var kept = 0; var dropped = 0
        val dropWords = HashSet<String>()
        // pass 1: which words are dropped as words (rare, thin evidence): their recency, shape and sentence-start lines go with them
        val lines = text.lineSequence().map { it.trim() }.toList()
        for (line in lines) {
            val f = line.split(' ')
            if (f[0] == "w" && f.size == 3) { val wt = f[2].toFloatOrNull() ?: continue; if (wt <= THIN && cx.rare(f[1])) dropWords.add(f[1]) }
        }
        for (line in lines) {
            if (line.isEmpty()) continue
            if (line.startsWith("#") || line.startsWith("end ")) continue
            val f = line.split(' ')
            var why: String? = null; var kind = ""
            when (f[0]) {
                "w" -> if (f.size == 3 && f[1] in dropWords) { kind = "rare word"; why = "rank beyond 17 000 of 140 000 (ln ${"%.1f".format(cx.ln(f[1]))}) and used only ${f[2]} times" }
                "r", "b" -> if (f.size == 3 && f[1] in dropWords) { kind = "rare word"; why = "its word line is dropped" }
                "s" -> if (f.size > 1) {
                    val n = f.getOrNull(2)?.toFloatOrNull() ?: 0f
                    if (f[1] in dropWords) { kind = "rare word"; why = "its word line is dropped" }
                    else if (cx.rare(f[1]) && n <= 2f) { kind = "shape of a rare word"; why = "ln ${"%.1f".format(cx.ln(f[1]))}, confirmed $n times" }
                }
                "p" -> if (f.size == 4) pairWhy(cx, f[2], f[3].toFloatOrNull() ?: 0f)?.let { kind = "pair that points at a rare word"; why = it }
                "t" -> if (f.size == 5) pairWhy(cx, f[3], f[4].toFloatOrNull() ?: 0f)?.let { kind = "phrase that points at a rare word"; why = it }
                "c" -> if (f.size == 4) {
                    val g = cx.ln(f[1]); val m = cx.ln(f[2]); val wt = f[3].toFloatOrNull() ?: 0f
                    if (!g.isNaN() && !m.isNaN() && m < g - TWIN_GAP && wt <= THIN) { kind = "correction towards a much rarer word"; why = "${f[1]} (ln ${"%.1f".format(g)}) -> ${f[2]} (ln ${"%.1f".format(m)}), made $wt times" }
                }
            }
            if (why != null) { flags.add(Flag(line.take(120), kind, why)); dropped++ } else { out.append(line).append('\n'); kept++ }
        }
        val head = StringBuilder("${LearnedExport.MAGIC} ${LearnedExport.VERSION}\n# Cleaned by a review of the rare words learned from a few sightings; see research/R45-every-way-to-improve-glide.md section 5.2.\n")
        // the original first line is the magic: the entry lines never contain it
        val body = out.toString().lineSequence().filter { it.isNotEmpty() && !it.startsWith(LearnedExport.MAGIC) }.joinToString("\n")
        val entries = body.lineSequence().count { it.isNotEmpty() }
        return Result(flags, head.toString() + body + (if (body.isEmpty()) "" else "\n") + "end $entries\n", kept - 1.coerceAtLeast(0).let { 0 }, dropped)
    }

    private fun pairWhy(cx: Ctx, word: String, weight: Float): String? {
        if (weight > THIN) return null
        if (cx.rare(word)) return "${"%.1f".format(cx.ln(word))} in the list, seen ${"%.1f".format(weight)} times"
        val twin = cx.commonerTwin(word) ?: return null
        return "same key path as the much commoner \"$twin\" (${"%.1f".format(cx.ln(twin) - cx.ln(word))} nats), seen ${"%.1f".format(weight)} times"
    }

    /** Reads [path], reviews it and writes the cleaned export to [outPath]; returns the report. */
    fun run(path: String, outPath: String, lex: BinaryLexicon): String {
        val r = review(File(path).readText(), lex)
        File(outPath).writeText(r.cleaned)
        return r.report()
    }
}
