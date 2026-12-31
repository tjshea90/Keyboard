package app.kestrel.core.input.glide

import app.kestrel.core.input.Key
import app.kestrel.core.input.editor.Rig
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.Random
import java.util.concurrent.Callable
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * R65 (owner 2026-12-24: "It also doesn't seem to learn very well from my daily typing"). The WHOLE keyboard as it ships ([GlideSession] on a real [app.kestrel.core.input.editor.InputController], the real [GlideTyping] with
 * the language model and the shape network, everything it learns) used by a person who behaves like one: sees a wrong word at once and picks from the strip or erases and glides again; or sees it a word or two later and erases
 * back to it; or never sees it. The words before a glide are what really stands in the text, mistakes included. Scored: the first guess of every word the first time it is glided, in the second half of the text.
 *  - [simulated]: everyday sentences ([EvalCorpus]), made-up strokes laid on the owner's tablet keys with his scatter (R65HandLab.Hand); R60=1, runs anywhere;
 *  - [real]: the FUTO swipes, session after session as one long stream (REAL_SWIPES=1 R60=1, on GitHub).
 */
class R65PersonLab {
    private val lexBytes by lazy { File("../ime/src/main/assets/glide/en.klx").readBytes() }
    private val enc by lazy { File("../ime/src/main/assets/glide/futo_encoder.bin").readBytes() }
    private val decW by lazy { File("../ime/src/main/assets/glide/futo_decoder.bin").readBytes() }
    private val lex = GlideEval.loadLexicon()

    /** [set]: what this arm changes on a fresh engine. */
    class Arm(val name: String, val learn: Boolean = true, val hold: Int = GlideSession.HOLD, val params: ((GlideKeys) -> GlideParams)? = null, val revise: Boolean = false,
        /** R69: the share of words that are typed key by key instead of glided (one typed word in ten with a neighbour's key in it); [scoreFrom]: only words that no arm of the same table types are scored, so the arms stay comparable. */
        val typed: Float = -1f, val scoreFrom: Float = 0f,
        /** R69: a typed word the list knows as rare counts half; a word the keyboard had fixed wrongly and that is written again takes the remembered correction with it. */
        val rareHalf: Boolean = false, val fixBack: Boolean = false, val set: (GlideTyping) -> Unit = {})

    class Task(val word: String, val before: List<String>, val follows: Boolean, val draw: (Random) -> Triple<FloatArray, FloatArray, FloatArray>)

    class Score { var n = 0; var ok = 0; var top3 = 0; var never = 0; var late = 0; var now = 0; var ms = 0L; var starts = 0; var startsOk = 0
        fun add(o: Score) { n += o.n; ok += o.ok; top3 += o.top3; never += o.never; late += o.late; now += o.now; starts += o.starts; startsOk += o.startsOk } }

    private fun ln(w: String): Float { val id = lex.idOf(w.lowercase()); return if (id < 0) -25f else lex.logProb(id) }
    private fun same(f: String, meant: String): Boolean { val a = f.lowercase(); return a == meant || (String(GlideLetters.keyOf(a)) == String(GlideLetters.keyOf(meant)) && ln(a) >= ln(meant) - 1f) }

    private inner class Person(val keys: GlideKeys, val arm: Arm, seed: Long) {
        private val seed = seed
        /** The person's luck with word [i]: the same in every arm (its first stroke, whether a mistake is seen and when), so two arms differ only by what they learned. */
        var rnd = Random(seed); private set
        fun luck(i: Int) { rnd = Random(seed * 1_000_003L + i) }
        val rig = Rig("", noLearn = !arm.learn)
        val engine = GlideTyping({ lexBytes }, Executor { it.run() }, loadShape = { enc }, loadShapeDecoder = { decW }, loadContext = { File("../ime/src/main/assets/glide/en.klm").inputStream().buffered(1 shl 16) }, contextMinFree = 0L, gangOf = { null })
        var clock = 1_000_000L; var strip: List<String> = emptyList()
        val s = GlideSession(rig.c, { engine }, { clock }, arm.hold)
        val learner = TypingLearner(rig.c, { engine }, { clock })
        init {
            engine.shapeModel = true; arm.set(engine)
            engine.prepare(keys, null, null); check(engine.ready)
            arm.params?.let { p -> val d = GlideDecoder(keys, p(keys)); d.personal = engine.personalForTest(); val f = GlideTyping::class.java.getDeclaredField("decoder"); f.isAccessible = true; f.set(engine, d) }
            s.reviseBefore = arm.revise                                                       // (the owner has this switch off)
            s.ui = object : GlideSession.Ui { override fun showCandidates(words: List<String>) { strip = words }; override fun clearCandidates() { strip = emptyList() }; override fun showNoWord() {} }
        }
        fun key(k: Key) { clock += 180; s.beforeKey(k); learner.beforeKey(k); when (k) { Key.Backspace -> rig.c.backspace(); is Key.Ch -> rig.c.type(k.text); else -> {} }; rig.sync(); s.afterKey(k); learner.afterKey() }
        fun type(t: String) { for (c in t) key(Key.Ch(c.toString())) }
        /** Whether the last glide began a sentence. */
        var atStart = false
        fun lastWord() = rig.text.trimEnd().substringAfterLast(' ').substringAfterLast('\n').lowercase()

        fun glide(t: Task): String? {
            clock += 900
            val (xs, ys, ts) = t.draw(rnd); val (p2, p1) = s.context()
            s.glideLifted(); var res: GlideResult? = null
            engine.decode(xs, ys, xs.size, p1, p2, ts, sentenceStart = STARTS && s.atSentenceStart(p1)) { res = it }
            if (STARTS && s.atSentenceStart(p1)) atStart = true
            s.onDecoded(res!!, p1, p2); rig.sync()
            return if (res!!.candidates.isEmpty()) null else lastWord()
        }

        /** R69: which share of the arms types word [i]: its own dice, so the luck of the glided words is the same in every arm. */
        fun dice(i: Int) = Random(seed * 31_000_003L + i).nextFloat()

        /** R69: [word] tapped key by key, with a slip now and then, the automatic fix of the space bar as in the app, and a wrong word that is seen written again. */
        fun tap(word: String, i: Int) {
            val r = Random(seed * 77_000_027L + i); r.nextFloat()
            val at = if (word.length > 2 && r.nextFloat() < 0.1f) r.nextInt(word.length) else -1
            val near = if (at < 0 || word[at] !in 'a'..'z') null else (0 until 26).filter { it != word[at] - 'a' && Math.hypot((keys.cx[it] - keys.cx[word[at] - 'a']).toDouble(), (keys.cy[it] - keys.cy[word[at] - 'a']).toDouble()) < keys.pitch * 1.3 }.let { ('a' + it[r.nextInt(it.size)]).toString() }
            type(if (near == null) word else word.substring(0, at) + near + word.substring(at + 1))
            val typed = rig.c.typedWord() ?: word; val (p2, p1) = rig.c.contextBefore(typed)
            var fix: String? = null; engine.suggest(typed, p1, p2, 3) { fix = it.autoCorrect }
            clock += 180; s.beforeKey(Key.Ch(" ")); learner.beforeKey(Key.Ch(" "), fix); if (fix != null) rig.c.typeCorrected(fix!!, " ") else rig.c.type(" "); rig.sync(); s.afterKey(Key.Ch(" ")); learner.afterKey()
            if (arm.rareHalf && fix == null && lex.idOf(typed.lowercase()) >= 0 && ln(typed) < Rarity.FLOOR) engine.unlearnWord(p1, typed.lowercase(), 0.5f, p2)
            if (lastWord() != word && r.nextFloat() < 0.7f) {
                var guard = 0; val n = rig.text.trimEnd().length - lastWord().length
                while (guard++ < 40 && rig.text.length > n) key(Key.Backspace)
                if (arm.fixBack && fix != null) { val f = PersonalModel::class.java.getDeclaredField("confusions"); f.isAccessible = true; @Suppress("UNCHECKED_CAST") (f.get(engine.personalForTest()) as MutableMap<String, Float>).remove("${typed.lowercase()} ${fix!!.lowercase()}") }
                type("$word ")
            }
        }

        /** Glides [t]'s word until it stands or the person gives up; false: a wrong word stands and nobody saw it. */
        fun write(t: Task, sc: Score?, careful: Boolean = false): Boolean {
            atStart = false; var f = glide(t)
            if (sc != null) { sc.n++; if (f != null && same(f, t.word)) sc.ok++; if (atStart) { sc.starts++; if (f != null && same(f, t.word)) sc.startsOk++ }; if (strip.take(3).any { same(it, t.word) } || (f != null && same(f, t.word))) sc.top3++ }
            var tries = 0
            while (f == null || !same(f, t.word)) {
                if (!careful && tries == 0 && f != null) {
                    val r = rnd.nextFloat()
                    if (r > NOW) return false
                    sc?.let { it.now++ }
                }
                if (f != null) {
                    val inStrip = strip.firstOrNull { same(it, t.word) }
                    if (inStrip != null && (tries > 0 || rnd.nextFloat() < 0.6f)) { s.pick(inStrip); rig.sync(); return true }
                    key(Key.Backspace)
                }
                if (++tries >= 3) { type(t.word + " "); return true }
                f = glide(t)
            }
            return true
        }

        fun run(tasks: List<Task>, from: Int): Score {
            val sc = Score(); var i = 0
            var wrongAt = -1; var lookBackAt = -1                                        // the word the person will notice later, and when
            while (i < tasks.size) {
                val t = tasks[i]; luck(i)
                if (!t.follows) { wrongAt = -1; lookBackAt = -1; s.settle(); learner.settle(); if (rig.c.before.isNotEmpty()) { key(Key.Ch("\n")) }; for (w in t.before) { rig.c.type(" "); for (c in w) rig.c.type(c.toString()); rig.c.type(" ") }; rig.sync() }
                val fine = if (dice(i) < arm.typed) { tap(t.word, i); true } else write(t, if (i >= from && dice(i) >= arm.scoreFrom) sc else null)
                if (!fine && wrongAt < 0) { if (rnd.nextFloat() < LATE) { wrongAt = i; lookBackAt = i + 1 + rnd.nextInt(2) } else if (i >= from) sc.never++ }
                i++
                if (wrongAt >= 0 && (i > lookBackAt || i >= tasks.size || !tasks[i].follows)) {      // looks up, erases back to the wrong word and writes it and what followed again
                    if (wrongAt >= from) sc.late++
                    val back = i - wrongAt
                    for (k in 0 until back) { var guard = 0; val n = rig.text.trimEnd().count { it == ' ' || it == '\n' }; while (guard++ < 30 && rig.text.isNotEmpty() && (rig.text.trimEnd().count { it == ' ' || it == '\n' } >= n && rig.text.trimEnd().isNotEmpty() && !(rig.text.endsWith("\n")))) key(Key.Backspace) }
                    for (k in wrongAt until i) write(tasks[k], null, careful = true)
                    wrongAt = -1; lookBackAt = -1
                }
            }
            s.finish(); engine.saveLearned()
            return sc
        }
    }

    private fun tweak(p: GlideParams, vararg set: Pair<String, Float>): GlideParams { for ((n, v) in set) { val f = GlideParams::class.java.getDeclaredField(n); f.isAccessible = true; f.setFloat(p, v) }; return p }

    private fun arms(first: Int = 99, pick: List<Int>? = null): List<Arm> {
        val all = listOf(
            Arm("learns nothing", learn = false),
            Arm("learns late (R65), else as alpha40"),
            Arm("learns at once (alpha40)", hold = 0),
            // (three more arms ran while the switches were in the engine: the judges' learned weights never used, tallied otherwise, the thumb habit learned a third as fast; research/R65-lab-versus-hands.md 5)
            Arm("late, no corrections in the search", params = { tweak(GlideParams.forPitchDp(it.pitchDp), "confGain" to 0f) }),
            Arm("late, no shapes", params = { tweak(GlideParams.forPitchDp(it.pitchDp), "patGain" to 0f) }),
            Arm("late, no touch plane", params = { GlideParams.forPitchDp(it.pitchDp, touchField = false) }),
            Arm("late, the search as in alpha40", params = { GlideParams.forPitchDp(it.pitchDp, r65 = false) }),
            Arm("at once, the search as in alpha40", hold = 0, params = { GlideParams.forPitchDp(it.pitchDp, r65 = false) }),
            Arm("learns nothing, the search as in alpha40", learn = false, params = { GlideParams.forPitchDp(it.pitchDp, r65 = false) }))
        if (System.getenv("R65_ARMS") == "typed") return listOf(Arm("typed 0 %", scoreFrom = 0.6f), Arm("typed 30 %", typed = 0.3f, scoreFrom = 0.6f), Arm("typed 60 %", typed = 0.6f, scoreFrom = 0.6f), Arm("typed 60 %, rare ones count half", typed = 0.6f, scoreFrom = 0.6f, rareHalf = true), Arm("typed 60 %, a wrong fix goes whole", typed = 0.6f, scoreFrom = 0.6f, fixBack = true))
        if (System.getenv("R65_ARMS") == "fixback") return listOf(Arm("typed 60 %", typed = 0.6f, scoreFrom = 0.6f), Arm("typed 60 %, a wrong fix goes whole", typed = 0.6f, scoreFrom = 0.6f, fixBack = true))
        if (System.getenv("R65_ARMS") == "revise") return listOf(all[1], Arm("late, the word before is fixed by the next", revise = true))
        if (pick != null) return pick.map { all[it] }
        val want = System.getenv("R65_ARMS")?.split(',')?.map { it.trim().toInt() } ?: return all.take(first)
        return want.map { all[it] }
    }

    private fun play(title: String, keys: GlideKeys, streams: List<List<Task>>, first: Int = 99, pick: List<Int>? = null) {
        val pool = Executors.newFixedThreadPool(System.getenv("R65_THREADS")?.toIntOrNull() ?: Runtime.getRuntime().availableProcessors())
        val jobs = arms(first, pick).map { a -> a to streams.mapIndexed { i, st -> pool.submit(Callable { val p = Person(keys, a, 100L + i); val sc = p.run(st, st.size / 2); sc to p.engine.stats.line() }) } }
        for ((a, fs) in jobs) {
            val sum = Score(); var line = ""; for (f in fs) { val (sc, l) = f.get(); sum.add(sc); line = l }
            println("R60 $title | %-46s first %.2f%%  in three %.2f%%  (n %d; seen at once %d, later %d, never %d)%s  %s".format(a.name, 100.0 * sum.ok / sum.n, 100.0 * sum.top3 / sum.n, sum.n, sum.now, sum.late, sum.never, if (sum.starts > 0) "  sentence starts %.2f%% of %d".format(100.0 * sum.startsOk / sum.starts, sum.starts) else "", Regex("learned weights[^;]*").find(line)?.value ?: ""))
        }
        pool.shutdown()
    }

    @Test fun simulated() {
        assumeTrue("set R60=1", System.getenv("R60") == "1")
        val passes = System.getenv("R65_PASSES")?.toIntOrNull() ?: 3; val people = System.getenv("R65_PEOPLE")?.toIntOrNull() ?: 4
        val base = GlideEval.keysFor()
        for (h in listOf(R65HandLab.Hand("simulated, his keys and scatter", 37.5f, 39.5f, 0.42f, 0.18f))) {
            val keys = R65HandLab.keysOf(base, h)
            val u0 = System.getenv("R65_FROM")?.toIntOrNull() ?: 0                         // (R69: other people than the first ones: what was tuned on some is tried on the rest)
            val streams = (u0 until u0 + people).map { u ->
                val sim = GestureSim(base, Random(31L * u + 5)); val mix = Random(77L + u)
                val sents = (0 until passes).flatMap { EvalCorpus.sentences.shuffled(java.util.Random(1000L * u + it)) }
                sents.flatMap { se ->
                    val ws = se.map { it.lowercase() }; val out = ArrayList<Task>(); var typed = ArrayList<String>()
                    for ((i, w) in ws.withIndex()) {
                        if (GlideLetters.keyOf(w).toSet().size < 2) { typed.add(w); continue }
                        val follows = out.isNotEmpty() && typed.isEmpty() && i > 0
                        val before = if (follows) emptyList() else ws.subList(maxOf(0, i - 2), i)
                        val speed = 0.35f + mix.nextFloat() * 0.4f
                        out.add(Task(w, before, follows) { r ->
                            val p = sim.path(w, SimNoise.aim(6f))!!
                            val (xs, ys) = R65HandLab.lay(p.xs, p.ys, base, h, r)
                            val ts = FloatArray(xs.size); for (k in 1 until ts.size) ts[k] = ts[k - 1] + (Math.hypot((xs[k] - xs[k - 1]).toDouble(), (ys[k] - ys[k - 1]).toDouble()).toFloat() / speed).coerceAtLeast(4f)
                            Triple(xs, ys, ts)
                        }); typed = ArrayList()
                    }
                    out
                }
            }
            println("R60 ${h.name}: ${streams.size} people, ${streams.sumOf { it.size }} words, scored on the second half")
            play(h.name, keys, streams)
        }
    }

    /** Round 3: the new search with learning on, against the one of alpha40, and which part of the learning costs anything on other people's sentences. */
    @Test fun round3() { everydayReal(listOf(0, 1, 6, 7, 8)); real(listOf(0, 1, 6, 7, 8)) }

    @Test fun real() = real(null)

    private fun real(pick: List<Int>?) {
        assumeTrue("set REAL_SWIPES=1 R60=1", System.getenv("REAL_SWIPES") == "1" && System.getenv("R60") == "1")
        val base = GlideEval.keysFor(); val ev = RealSwipeEval()
        val per = ArrayList<List<RealSwipeEval.Item>>()
        for ((slice, url, off) in listOf(Triple("dev", RealSwipe.DEV_URL, 0L), Triple("dev2", RealSwipe.DEV_URL, 100L), Triple("test", RealSwipe.DEV_URL.replace("dev.jsonl", "test.jsonl"), 0L), Triple("dev3", RealSwipe.DEV_URL, 200L))) {
            val f = File("build/r46-$slice.jsonl"); if (!f.exists()) println("R60 fetched " + RealSwipe.fetch(url, 12_000_000L, f, off * 1_000_000L) + " bytes for slice $slice")
            val sw = RealSwipe.read(f); per.add(ev.items(sw, ev.calibrate(sw)).filter { it.ts.size >= 4 }.groupBy { it.session }.values.flatMap { l -> l.sortedBy { it.time } })
        }
        for (h in listOf(R65HandLab.HANDS[2], R65HandLab.HANDS[0])) {
            val keys = R65HandLab.keysOf(base, h)
            val streams = per.map { items -> items.mapIndexed { i, it ->
                val b = items.getOrNull(i - 1)
                val follows = b != null && b.session == it.session && it.prev != null && b.word.lowercase() == it.prev && (it.prev2 == null || it.prev2 == b.prev)
                Task(it.word.lowercase(), if (follows) emptyList() else listOfNotNull(it.prev2, it.prev), follows) { r -> val (xs, ys) = R65HandLab.lay(it.xs, it.ys, base, h, r); Triple(xs, ys, it.ts) }
            } }
            println("R60 real, ${h.name}: ${streams.size} long streams, ${streams.sumOf { it.size }} swipes (${streams.sumOf { l -> l.count { it.follows } }} follow the one before in a sentence), scored on the second half")
            play("real, ${h.name}", keys, streams, 5, pick)
        }
    }

    /**
     * The closest this lab comes to the owner: EVERYDAY sentences ([EvalCorpus]) drawn with REAL strokes: for every word a real swipe of that very word (another donor's each time), laid on his keys with his scatter and the
     * lean his tablet reported (thumb habit and touch plane: about a tenth of a key left and up, more at the sides). A word nobody swiped is drawn by the simulator.
     */
    @Test fun everydayReal() = everydayReal(null)

    private fun everydayReal(pick: List<Int>?) {
        assumeTrue("set REAL_SWIPES=1 R60=1", System.getenv("REAL_SWIPES") == "1" && System.getenv("R60") == "1")
        val base = GlideEval.keysFor(); val ev = RealSwipeEval(); val by = HashMap<String, MutableList<RealSwipeEval.Item>>()
        for ((slice, url, off) in listOf(Triple("dev", RealSwipe.DEV_URL, 0L), Triple("dev2", RealSwipe.DEV_URL, 100L), Triple("test", RealSwipe.DEV_URL.replace("dev.jsonl", "test.jsonl"), 0L), Triple("dev3", RealSwipe.DEV_URL, 200L), Triple("dev4", RealSwipe.DEV_URL, 300L))) {
            val f = File("build/r46-$slice.jsonl"); if (!f.exists()) println("R60 fetched " + RealSwipe.fetch(url, 12_000_000L, f, off * 1_000_000L) + " bytes for slice $slice")
            val sw = RealSwipe.read(f); for (it in ev.items(sw, ev.calibrate(sw))) if (it.ts.size >= 4) by.getOrPut(it.word.lowercase()) { ArrayList() }.add(it)
        }
        val h = R65HandLab.HANDS[2]; val keys = R65HandLab.keysOf(base, h); var real = 0; var made = 0
        val x0 = keys.cx.min(); val x1 = keys.cx.max(); val y0 = keys.cy.min(); val y1 = keys.cy.max()
        val streams = (0 until 4).map { u ->
            val sim = GestureSim(base, Random(31L * u + 5)); val mix = Random(77L + u); val out = ArrayList<Task>()
            for (se in (0 until 3).flatMap { EvalCorpus.sentences.shuffled(java.util.Random(1000L * u + it)) }) {
                val ws = se.map { it.lowercase() }; var gap = true
                for ((i, w) in ws.withIndex()) {
                    if (GlideLetters.keyOf(w).toSet().size < 2) { gap = true; continue }
                    val follows = !gap; gap = false
                    val pool = by[w]; if (pool != null) real++ else made++
                    val it = pool?.get(mix.nextInt(pool.size)); val speed = 0.35f + mix.nextFloat() * 0.4f
                    out.add(Task(w, if (follows) emptyList() else ws.subList(maxOf(0, i - 2), i), follows) { r ->
                        val (xs, ys) = if (it != null) R65HandLab.lay(it.xs, it.ys, base, h, r) else { val p = sim.path(w, SimNoise.aim(6f))!!; R65HandLab.lay(p.xs, p.ys, base, h, r) }
                        for (k in xs.indices) { val a = (xs[k] - x0) / (x1 - x0) - 0.5f; val b = (ys[k] - y0) / (y1 - y0) - 0.5f; xs[k] += (-0.10f + 0.20f * a) * keys.pitch; ys[k] += (-0.10f + 0.10f * b) * keys.pitch }
                        val ts = it?.ts ?: FloatArray(xs.size).also { t -> for (k in 1 until t.size) t[k] = t[k - 1] + (Math.hypot((xs[k] - xs[k - 1]).toDouble(), (ys[k] - ys[k - 1]).toDouble()).toFloat() / speed).coerceAtLeast(4f) }
                        Triple(xs, ys, ts)
                    })
                }
            }
            out
        }
        println("R60 everyday sentences, real strokes: ${streams.size} people, ${streams.sumOf { it.size }} words ($real with a real stroke of that word, $made simulated), scored on the second half")
        play("everyday, real strokes, his hand", keys, streams, 99, pick)
    }

    private companion object {
        /** Of 100 wrong words: seen at once; of the rest: seen a word or two later (the others stay in the text). */
        /** R69: the first word of a sentence is decoded as one, as in the app (R69_STARTS=0: as this lab did until R69). */ val STARTS = System.getenv("R69_STARTS") != "0"; const val NOW = 0.5f; const val LATE = 0.6f
    }
}
