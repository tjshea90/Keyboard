package app.kestrel.core.input.glide

import java.util.concurrent.Executor

/** What glide typing did, counted on the tablet itself (no words are kept) so a Diagnostics paste says how accurate it was in real use (AT1g). */
class GlideStats {
    private var glides = 0; private var noMatch = 0; private var kept = 0; private var picked = 0; private var undone = 0; private var revised = 0
    private var commonFirst = 0; private var reviseRefused = 0
    private var rareFirst = 0; private var rareFirstLearned = 0; private var rescued = 0
    private var ctxMs = -1L; private var ctxBi = 0; private var ctxTri = 0; private var ctxSkippedMb = -1L
    private var rareKept = 0; private var stripReplaced = 0; private var stripFix = 0; private var stripRescued = 0; private var stripAdded = 0
    private var guarded = 0; private var shadowDiffer = 0; private var shadowLearnedKept = 0; private var shadowPlainPicked = 0; private var planeDp = -1f
    private var ms = 0L; private var msMax = 0L
    private var erasedLater = 0; private var keysDp = 0f; private var rowsDp = 0f
    private var loadMs = -1L; private var loadWords = 0; private var warmMs = -1L
    private var habitX = 0f; private var habitY = 0f
    private var trustPrior = 1f; private var trustNet = 1f; private var trustLessons = 0f; private var trustInUse = false
    private var own = 0
    private var learnedWords = 0; private var learnedPairs = 0; private var learnedTop = 0; private var learnedCorrections = 0; private var learnedTriples = 0
    private var shapes = 0; private var shapeWords = 0; private var shapeLifts = 0; private var shapeFlips = 0
    private var previews = 0; private var previewMs = 0L; private var shown = 0; private var shownMs = 0L; private var shownMax = 0L
    private var retries = 0
    private var taught = 0; private var taughtWild = 0
    private var shapeRuns = 0; private var shapeChanged = 0; private var shapeMs = 0L; private var shapeMsMax = 0L; private var shapeLoadMs = -1L; private var shapeRefines = false; private var shapeSkipped = 0; private var shapeOffMs = -1L
    private var others = 0; private var otherMs = 0L; private var otherMax = 0L; private var cores = 0
    private var suggested = 0; private var suggestMs = 0L; private var suggestMax = 0L; private var suggPicked = 0; private var typedLearned = 0; private var autoFixed = 0; private var autoUndone = 0; private var retyped = 0

    @Synchronized fun onDecoded(millis: Long, found: Boolean) { glides++; if (!found) noMatch++; ms += millis; if (millis > msMax) msMax = millis }
    /** Whatever the person did next that was not a correction: the word stays. */
    /** R30: the trained shape network was asked about a glide ([ran]) or skipped because the shipped answer was clearly ahead; [changedFirst]: it put another word first; [millis]: its time. */
    @Synchronized fun onShapeModel(ran: Boolean, changedFirst: Boolean, millis: Long) { if (!ran) { shapeSkipped++; return }; shapeRuns++; if (changedFirst) shapeChanged++; shapeMs += millis; if (millis > shapeMsMax) shapeMsMax = millis }
    @Synchronized fun onShapeLoaded(millis: Long, refines: Boolean = false) { shapeLoadMs = millis; shapeRefines = refines }
    @Synchronized fun onShapeAutoOff(millis: Long) { shapeOffMs = millis }
    private var shapeFailedWith: String? = null
    /** R53: the shape network threw on a glide (its kind of failure, never any text): off for the rest of the run. */
    @Synchronized fun onShapeFailed(kind: String) { shapeFailedWith = kind }
    /**
     * R65-1: how each glide ended, counted ONCE and when it is settled: the first guess stood ([onKept]), another word was picked for it ([onPicked]), Backspace took it right away ([onUndone]) or later, when the person looked
     * back ([onErasedLater]). Until R65 one shared "a glide is open" mark was cleared by the word BEFORE: in a run of glides every pick and every deletion was lost and the picked words were counted as right first guesses
     * (his tablet said "kept 97 %, deleted right away 12" for a real rate well below 90).
     */
    @Synchronized fun onKept() { kept++ }
    /** [wasKept]: the word had already been counted as kept (it was picked after its lesson was given). */
    @Synchronized fun onPicked(wasKept: Boolean = false) { picked++; if (wasKept && kept > 0) kept-- }
    @Synchronized fun onUndone() { undone++ }
    /** ... and it was put back from the strip: it was no mistake. */
    @Synchronized fun onUndoneBack() { if (undone > 0) undone-- }
    @Synchronized fun onErasedLater() { erasedLater++ }
    @Synchronized fun onErasedLaterBack() { if (erasedLater > 0) erasedLater-- }
    /** The keys the engine was set up for: how far apart they stand and how far apart the rows are, in dp (Diagnostics). */
    @Synchronized fun onKeys(pitchDp: Float, rowDp: Float) { keysDp = pitchDp; rowsDp = rowDp }
    /** R27a: a second decode WITHOUT any personal learning (no thumb habit, no touch plane, no own words, pairs or shapes) gave another first word than the real one. */
    @Synchronized fun onShadow(differ: Boolean) { if (differ) shadowDiffer++ }
    /** ... and the person then kept the word learning chose (a glide they did not change). */
    private var shadowSkipped = 0
    /** R66: the comparison was not worked out: the word is so common that it could not change anything. */
    @Synchronized fun onShadowSkipped() { shadowSkipped++ }
    @Synchronized fun onShadowLearnedKept() { shadowLearnedKept++ }
    /** R29: a kept glide whose word only learning had put in front of a much commoner one was learned lightly ([LearnGuard]). */
    @Synchronized fun onGuarded() { guarded++ }
    /** R33: a tap on the strip after a glide: it replaced the glided word ([fix]: the tapped word was taken as a correction because it is spelled like the glided one and far likelier; [rescued]: the keyboard had lost the glide), or added the next word. */
    @Synchronized fun onStripReplaced(fix: Boolean, rescued: Boolean) { stripReplaced++; if (fix) stripFix++; if (rescued) stripRescued++ }
    @Synchronized fun onStripAdded() { stripAdded++ }
    /** R33: a kept glide of a rare word was learned only lightly. */
    @Synchronized fun onRareKept() { rareKept++ }
    /** R42: the word a glide put in was rare in the shipped list ([learnedLifted]: the person's own use of it had lifted it out of the rare class). So "it typed a strange word" can be told apart: the decoder's path reading or what was learned. */
    @Synchronized fun onRareFirst(learnedLifted: Boolean) { rareFirst++; if (learnedLifted) rareFirstLearned++ }
    /** R42: the strict answer was a rare word and the second look ([GlideParams.rescueBelow]) found another, better-supported word. */
    @Synchronized fun onRescued() { rescued++ }
    /** R32e: the common-word guard put a much commoner guess in front of a rare first guess. */
    @Synchronized fun onCommonFirst() { commonFirst++ }
    /** ... and the person picked, in the strip, the word the plain decoder had given first. */
    @Synchronized fun onShadowPlainPicked() { shadowPlainPicked++ }
    /** How far the learned touch plane moves a touch somewhere on the keys, in dp (the largest of the four corners). */
    @Synchronized fun onPlane(maxDp: Float) { planeDp = maxDp }
    /** R26a: the word before was changed because the next glide showed it was probably another look-alike word. */
    @Synchronized fun onRevised() { revised++ }
    /** R40: the next word asked for a change of the word before that the weight rule ([CorrectionGuard]) refused: the other reading was far rarer. */
    @Synchronized fun onReviseRefused() { reviseRefused++ }
    @Synchronized fun onLoaded(millis: Long, words: Int) { loadMs = millis; loadWords = words }
    /** R42-5: the language model was read ([millis]) and hung on the list. */
    @Synchronized fun onContext(millis: Long, bigrams: Int, trigrams: Int) { ctxMs = millis; ctxBi = bigrams; ctxTri = trigrams }
    /** R42-5: the model was NOT read because only [freeMb] MB of the app's heap were free. */
    @Synchronized fun onContextSkipped(freeMb: Long) { ctxSkippedMb = freeMb }
    @Synchronized fun onWarm(millis: Long) { warmMs = millis }
    @Synchronized fun onHabit(xDp: Float, yDp: Float) { habitX = xDp; habitY = yDp }
    /** R60: what this person's glides have taught about the two judges ([JudgeTrust]). */
    @Synchronized fun onTrust(prior: Float, net: Float, lessons: Float, inUse: Boolean) { trustPrior = prior; trustNet = net; trustLessons = lessons; trustInUse = inUse }
    @Synchronized fun onOwnWords(n: Int) { own = n }
    @Synchronized fun onLearned(words: Int, pairs: Int, corrections: Int = 0, triples: Int = 0, shapes: Int = 0, shapeWords: Int = 0) { learnedWords = words; learnedPairs = pairs; learnedCorrections = corrections; learnedTriples = triples; this.shapes = shapes; this.shapeWords = shapeWords }
    /** A remembered glide shape lifted a word in this glide; [flipped]: it changed which word came first. */
    @Synchronized fun onShape(flipped: Boolean) { shapeLifts++; if (flipped) shapeFlips++ }
    /** A live preview was decoded while the finger was still moving. */
    @Synchronized fun onPreview(millis: Long) { previews++; previewMs += millis }
    /** The word appeared [millis] after the finger lifted (the decode plus the wait for its turn plus drawing). */
    @Synchronized fun onShown(millis: Long) { shown++; shownMs += millis; if (millis > shownMax) shownMax = millis }
    /** A word the person had used before was the keyboard's first guess for this glide. */
    @Synchronized fun onLearnedTop() { learnedTop++ }
    /** The glide was a retry of a deleted word that came up first again: the deleted word was moved to second place. */
    @Synchronized fun onRetryDemoted() { retries++ }
    /** The strip was filled for tapped letters (or for the next word) in [millis]. */
    @Synchronized fun onSuggested(millis: Long) { suggested++; suggestMs += millis; if (millis > suggestMax) suggestMax = millis }
    /** R56: the strip was filled with other words for a word already in the text (a tap on it) in [millis]: a whole glide search of that word's pattern, so counted apart from [onSuggested]. */
    @Synchronized fun onOtherWords(millis: Long) { others++; otherMs += millis; if (millis > otherMax) otherMax = millis }
    /** R56: how many threads the glide search and the shape model share (1: one core, as before). */
    @Synchronized fun onCores(n: Int) { cores = n }
    /** A word from the strip was tapped while typing with taps. */
    @Synchronized fun onSuggestionPicked() { suggPicked++ }
    /** A word typed with taps was learned. */
    @Synchronized fun onTypedLearned() { typedLearned++ }
    /** A space put in the keyboard's fix for a typo; [undone]: the person took it back with Backspace right away. */
    @Synchronized fun onAutoCorrected() { autoFixed++ }
    @Synchronized fun onAutoCorrectUndone() { autoUndone++ }
    /** A word was erased and another typed in its place (the new one was meant). */
    @Synchronized fun onRetyped() { retyped++ }
    /** R36: the Glide training screen taught the keyboard a glide of a known word ([GlideTeaching]); [GlideTeaching.Lesson.wild]: it was too far from the word's letters to be remembered as its shape. */
    @Synchronized fun onTaught(lesson: GlideTeaching.Lesson) { taught++; if (lesson.wild) taughtWild++ }

    @Synchronized fun line(): String {
        if (loadMs < 0 && glides == 0 && typedLearned == 0 && suggested == 0) return "Glide typing: not used yet this run"
        val sb = StringBuilder("Glide typing: ")
        if (glides == 0) sb.append("no glide yet")
        else {
            val judged = kept + picked + undone + erasedLater
            sb.append("$glides glides")
            if (judged > 0) sb.append(": best word kept $kept (${100 * kept / judged} %), another candidate picked $picked, deleted right away $undone, erased later $erasedLater")
            if (revised > 0) sb.append(", word before fixed by the next word $revised times")
            if (reviseRefused > 0) sb.append(", word before kept because the other reading was far rarer $reviseRefused times")
            if (shadowSkipped > 0) sb.append("; comparison with the plain decoder saved for $shadowSkipped very common words")
            if (shadowDiffer > 0) sb.append("; learning changed the first guess $shadowDiffer times (you kept the learned word $shadowLearnedKept times, you picked the plain decoder's word $shadowPlainPicked times)")
            if (stripReplaced > 0 || stripAdded > 0) sb.append(", strip taps after a glide: replaced the glided word $stripReplaced times ($stripFix of them because the tapped word looked like it and was far likelier, $stripRescued after the keyboard lost the glide), added a next word $stripAdded times")
            if (rareKept > 0) sb.append(", kept glides of rare words learned only lightly $rareKept times")
            if (commonFirst > 0) sb.append(", a much commoner word put before a rare first guess $commonFirst times")
            if (rescued > 0) sb.append(", a rare answer replaced by a commoner word the first look had dropped $rescued times")
            if (rareFirst > 0) sb.append(", a rare word came first $rareFirst times (your own use had lifted $rareFirstLearned of them)")
            if (guarded > 0) sb.append(", kept glides learned lightly because only learning put a rarer word first $guarded times")
            if (noMatch > 0) sb.append(", no word fitted $noMatch")
            sb.append("; decode avg ${ms / glides} ms, worst $msMax ms")
        }
        if (shapeLoadMs >= 0) sb.append("; shape model loaded in $shapeLoadMs ms (FUTO Swipe: ${if (shapeRefines) "encoder + decoder" else "encoder only, decoder file missing or not for this layout"}), asked about $shapeRuns glides (avg ${if (shapeRuns > 0) shapeMs / shapeRuns else 0} ms, worst $shapeMsMax ms), skipped $shapeSkipped (shipped answer clearly ahead), changed the first word $shapeChanged times" + (if (shapeOffMs >= 0) "; SWITCHED ITSELF OFF for this run: three passes in a row were slower than 700 ms (the last took $shapeOffMs ms)" else "") + (if (shapeFailedWith != null) "; SWITCHED ITSELF OFF for this run: it failed ($shapeFailedWith), the decoder's own words were used" else ""))
        if (shown > 0) sb.append("; word shown ${shownMs / shown} ms after the lift (worst $shownMax ms)")
        if (cores > 0) sb.append("; the glide search ran on $cores ${if (cores == 1) "core" else "cores"} at once")
        if (previews > 0) sb.append("; live preview $previews times, avg ${previewMs / previews} ms")
        if (loadMs >= 0) sb.append("; word list $loadWords words ready after $loadMs ms")
        if (ctxSkippedMb >= 0) sb.append(", language model NOT loaded: only $ctxSkippedMb MB of memory were free")
        if (ctxMs >= 0) sb.append(", language model with ${ctxBi / 1000} thousand word pairs and ${ctxTri / 1000} thousand word triples ready after $ctxMs ms")
        if (warmMs >= 0) sb.append(", first decode (warm-up) $warmMs ms")
        sb.append("; thumb habit x %.1f y %.1f dp".format(habitX, habitY))
        if (keysDp > 0f) sb.append(", keys %.0f dp apart, rows %.0f dp".format(keysDp, rowsDp))
        if (planeDp >= 0f) sb.append(", touch plane up to %.1f dp".format(planeDp))
        if (trustLessons > 0f) sb.append("; learned weights (R60): word list x%.2f, shape model x%.2f after %.0f lessons, %s".format(trustPrior, trustNet, trustLessons, if (trustInUse) "in use" else "not in use yet (the shipped ones still do as well)"))
        if (own > 0) sb.append("; own words $own")
        if (learnedWords > 0 || learnedTop > 0) sb.append("; learned $learnedWords words and $learnedPairs word pairs from your typing, a learned word was the first guess $learnedTop times")
        if (learnedCorrections > 0 || learnedTriples > 0) sb.append("; $learnedCorrections corrections and $learnedTriples three-word phrases remembered")
        if (shapes > 0 || shapeLifts > 0) sb.append("; $shapes glide shapes of $shapeWords words remembered, a remembered shape helped $shapeLifts times and changed the first guess $shapeFlips times")
        if (taught > 0) sb.append("; Glide training taught $taught glides ($taughtWild too far off their word to keep as its shape)")
        if (typedLearned > 0 || suggested > 0 || others > 0) sb.append("; tap typing: $typedLearned words learned, suggestions made $suggested times (avg ${if (suggested > 0) suggestMs / suggested else 0} ms, worst $suggestMax ms)" + (if (others > 0) ", other words for a word you tapped $others times (avg ${otherMs / others} ms, worst $otherMax ms)" else "") + ", $suggPicked picked from the strip, $retyped erased and retyped")
        if (autoFixed > 0) sb.append("; automatic fixes $autoFixed, taken back $autoUndone")
        if (retries > 0) sb.append("; a deleted word came up first again and went to second place $retries times")
        return sb.toString()
    }
}

/** The words the person typed or whose sites they visit: they join the shipped list, weighed on its scale (a word seen once ranks like an ordinary one, a word used often like a common one). */
class UserWords(private val cap: Int = 800) {
    private val counts = LinkedHashMap<String, Int>()
    val size: Int get() = counts.size

    @Synchronized fun add(word: String, times: Int = 1) {
        val w = word.lowercase()
        if (!glideable(w) || times <= 0) return
        counts[w] = minOf((counts[w] ?: 0).toLong() + times, MAX_COUNT.toLong()).toInt()
        while (counts.size > cap) { // drop the least used (the oldest of those)
            var victim: String? = null; var low = Int.MAX_VALUE
            for ((k, v) in counts) if (v < low) { low = v; victim = k }
            counts.remove(victim)
        }
    }

    @Synchronized fun contains(word: String) = counts.containsKey(word.lowercase())
    /** R69: how often [word] was used, 0 when it is no own word. */
    @Synchronized fun count(word: String): Int = counts[word.lowercase()] ?: 0
    /** R69: [n] uses of [word] are taken back; at none it is gone. */
    @Synchronized fun sub(word: String, n: Int) { val w = word.lowercase(); val c = counts[w] ?: return; if (c <= n) counts.remove(w) else counts[w] = c - n }

    /** Forgets every word (Settings > Forget what the keyboard learned). */
    @Synchronized fun clear() { counts.clear() }

    /** The list to glide into: [total] is the shipped list's total count, so the probabilities are on the same scale. */
    @Synchronized fun lexicon(total: Double): ArrayLexicon = lexicon(total, emptyCollection())
    private fun emptyCollection(): Collection<String> = emptyList()

    /** As above, and the words of the person's dictionary join at the level of a word used a dozen times: they are meant to be found. */
    @Synchronized fun lexicon(total: Double, extra: Collection<String>): ArrayLexicon {
        val m = LinkedHashMap<String, Long>()
        for ((w, n) in counts) m[w] = 30_000_000L + 25_000_000L * minOf(n, FULL)
        for (w in extra) m[w] = maxOf(m[w] ?: 0L, DICTIONARY_COUNT)
        return ArrayLexicon(m.map { (w, c) -> w to c }, total)
    }

    @Synchronized fun serialize(): String = counts.entries.joinToString("\n") { "${it.key} ${it.value}" }

    companion object {
        /** What a word of the person's dictionary counts for (the level of a word used twelve times). */
        const val DICTIONARY_COUNT = 30_000_000L + 25_000_000L * 12
        /** A word used this often weighs all it can in the glide list. */
        const val FULL = 12
        /** No count grows beyond this. */
        const val MAX_COUNT = 1000
        /** A word a finger can draw: lowercase letters, three to 24, with at least two different letters in a row, none of them three times in a row ("awwww" is noise). */
        fun glideable(w: String): Boolean {
            if (w.length !in 3..24 || !w.all { it in 'a'..'z' } || PersonalModel.stretched(w)) return false
            for (i in 1 until w.length) if (w[i] != w[i - 1]) return true
            return false
        }

        fun parse(text: String, cap: Int = 800): UserWords {
            val u = UserWords(cap)
            for (line in text.lineSequence()) { val p = line.trim().split(' '); if (p.size == 2) u.add(p[0], p[1].toIntOrNull() ?: 1) }
            return u
        }

        /** The plain words of a page title that a finger can draw: "The Godfather (1972) - Watch online" -> godfather, watch, online (lowercase letters, four to 20 long: shorter words are in the list anyway). */
        fun wordsOfTitle(title: String): List<String> = title.lowercase().split(Regex("[^a-z]+")).filter { it.length in 4..20 && glideable(it) }

        /** The word a site name stands for: "www.doraby.com" -> "doraby", "news.bbc.co.uk" -> "bbc", "pelisjuanita.com" -> "pelisjuanita". Null when there is no plain word in it. */
        fun wordOfHost(host: String): String? {
            val labels = host.lowercase().removePrefix("www.").split('.').filter { it.isNotEmpty() }
            if (labels.size < 2) return null
            val tlds = setOf("com", "net", "org", "co", "uk", "gov", "edu", "io", "tv", "me", "info", "biz", "app", "dev", "xyz", "online", "site", "us", "ca", "au", "de", "fr", "es", "it", "nl", "ru", "br", "mx", "ar", "cl", "in", "jp", "cn")
            var i = labels.size - 1
            while (i > 0 && labels[i] in tlds) i--
            val w = labels[i]
            return if (glideable(w)) w else null
        }
    }
}

/** The result of one glide as the keyboard gets it. */
/** [ready] is false when the engine had no word list / key positions yet (the glide could not be decoded at all: "still starting", not "no word fits"). */
class GlideResult(
    val candidates: List<GlideCandidate>, val millis: Long, val ready: Boolean = true,
    /** The language weight this decode used ([GlideDecoder.lastLm]) and the 4th and 5th candidates: what the next word needs to re-judge this one (R26a). */
    val lm: Float = 0f, val more: List<GlideCandidate> = emptyList(),
    /** Which decode this was (for the shadow comparison, R27a). */
    val serial: Int = 0
)

/**
 * The glide engine the keyboard talks to (AT1): it loads the word list, owns the decoder and the person's own words, and does every bit of that on [executor] (ONE thread, so nothing needs a lock
 * and the UI thread is never held): [prepare] first, then [decode] for each glide, in order. Results come back on the executor's thread; the caller moves them to the UI thread.
 */
class GlideTyping(
    private val loadMain: () -> ByteArray?,
    private val executor: Executor,
    val stats: GlideStats = GlideStats(),
    /** Reads what was learned (the text [PersonalModel.serialize] wrote), on the executor's thread; null = nothing saved. */
    private val loadPersonal: () -> String? = { null },
    /** Stores what was learned (on the executor's thread). */
    private val savePersonal: (String) -> Unit = {},
    /** Where the live previews are decoded (the finger is still moving): another thread than [executor], so a preview never holds up the real decode when the finger lifts. */
    private val previewExecutor: Executor = executor,
    /** Stores the person's own words (the words typed that the shipped list lacks), on the executor's thread. */
    private val saveOwn: (String) -> Unit = {},
    /** Reads / stores the person's dictionary (the text [UserDictionary.serialize] wrote). */
    private val loadDictionary: () -> String? = { null },
    private val saveDictionary: (String) -> Unit = {},
    /** R30 / R46: the bytes of the trained shape network's encoder (the official FUTO Swipe weights, [FutoNet] file), read on the executor's thread when first needed; null = not shipped. */
    private val loadShape: () -> ByteArray? = { null },
    /** R46: the bytes of the FUTO decoder ([FutoDecoder] file) that refines the encoder's answer; null = not shipped or damaged: the encoder alone is used. */
    private val loadShapeDecoder: () -> ByteArray? = { null },
    /** R42-5: the language model file ([ContextModelFile], "en.klm") as a stream, opened on the executor's thread right after the word list; null = not shipped (the Browser's copy, the tests): the earlier scoring. */
    private val loadContext: (() -> java.io.InputStream?)? = null,
    /** R42-5: the model is read only when at least this many bytes of heap are still free (it holds about 41 MB; the app must keep room to work). Tests pass [Long.MAX_VALUE] to see the refusal. */
    private val contextMinFree: Long = 72L * 1024 * 1024,
    /** R42-5: one short line when the model was read or why it was not (the app passes its debug-build-only trace for the emulator smoke test; numbers only). */
    private val note: (String) -> Unit = {},
    /** R56 (owner 2026-12-11: speed over battery): the helper threads the glide search and the shape model share their work with; null = one thread, as before. The same answers either way. Asked for on the executor's thread (it may read a small system file). */
    private val gangOf: () -> Gang? = { Gang.shared },
) {
    private val gang: Gang? by lazy(gangOf)
    /** R30: ask the trained shape network about glides (Settings > Typing). Read on the executor's thread; the network loads the first time it is needed, never on the UI thread. */
    @Volatile var shapeModel = false
    private var shapeRescorer: ShapeRescorer? = null
    private var shapeKeys: GlideKeys? = null
    private var shapeLoadFailed = false
    private var shapeWarmed = false
    private var shapeSlowStreak = 0
    /** R30: the network took too long on this device three glides in a row: it is left alone for the rest of the run (Diagnostics says so). */
    @Volatile var shapeAutoOff = false; private set

    /** The person's dictionary: words added (predicted when their pattern is glided) and words removed (never offered). Loaded on first use. */
    @Volatile var dictionary = UserDictionary(); private set
    @Volatile private var dictionaryLoaded = false
    private fun ensureDictionary() {
        if (dictionaryLoaded) return
        dictionaryLoaded = true
        try { dictionary = UserDictionary.parse(loadDictionary()) } catch (e: Exception) { /* a damaged file is just forgotten */ }
        catch (e: OutOfMemoryError) { dictionaryLoaded = false; throw e }              // (R66: as for the learned words)
    }

    /** Words the keyboard must not offer are taken out of an answer (the engine asked for a few more than it shows, so three remain). */
    private fun cleaned(r: List<GlideCandidate>, max: Int): List<GlideCandidate> { val d = dictionary; return if (d.blockedCount == 0) r.take(max) else r.filter { !d.isBlocked(it.text) }.take(max) }
    private fun cleaned(r: Suggestions, limit: Int): Suggestions {
        val d = dictionary
        if (d.blockedCount == 0) return if (r.words.size <= limit) r else Suggestions(r.words.take(limit), r.typedKnown, r.autoCorrect, r.typed)
        return Suggestions(r.words.filter { !d.isBlocked(it) }.take(limit), r.typedKnown, r.autoCorrect?.takeIf { !d.isBlocked(it) }, r.typed)
    }

    /** Never offer [word] again (a long press on a guess; Settings > My dictionary). [done] gets the result on the engine thread. */
    fun blockWord(word: String, done: (UserDictionary.Result) -> Unit = {}) { executor.execute { ensureDictionary(); val r = dictionary.block(word); if (r == UserDictionary.Result.OK) { rebuildUserLexicon(); persistDictionary() }; done(r) } }
    /** Offer [word] again after it was removed. */
    fun unblockWord(word: String, done: (Boolean) -> Unit = {}) { executor.execute { ensureDictionary(); val ok = dictionary.unblock(word); if (ok) persistDictionary(); done(ok) } }
    /** Adds [word] to the dictionary: it is predicted when its pattern is glided. */
    fun addDictionaryWord(word: String, done: (UserDictionary.Result) -> Unit = {}) { executor.execute { ensureDictionary(); val r = dictionary.add(word); if (r == UserDictionary.Result.OK) { rebuildUserLexicon(); persistDictionary() }; done(r) } }
    fun removeDictionaryWord(word: String, done: (Boolean) -> Unit = {}) { executor.execute { ensureDictionary(); val ok = dictionary.removeAdded(word); if (ok) { rebuildUserLexicon(); persistDictionary() }; done(ok) } }
    /** The two lists, for the settings screen. */
    fun dictionarySnapshot(done: (added: List<String>, blocked: List<String>) -> Unit) { executor.execute { ensureDictionary(); done(dictionary.addedWords(), dictionary.blockedWords()) } }
    private fun persistDictionary() { try { saveDictionary(dictionary.serialize()) } catch (e: Exception) { /* a full disk must never break typing */ } }
    private fun rebuildUserLexicon() { ownRef?.let { setOwn(it) } ?: run { userLex = if (dictionary.addedCount == 0) null else UserWords(1).lexicon(main?.totalCount ?: 5.4e11, dictionary.addedWords()) } }

    /** Loads the shipped word list if no keyboard has done it yet (the settings screen can search the dictionary before the keyboard was ever opened). [done] runs on the engine thread. */
    fun ensureListLoaded(done: () -> Unit = {}) {
        executor.execute {
            try { if (main == null && !loading) { loading = true; val t0 = System.nanoTime(); val b = loadMain(); if (b != null) { main = LexiconFile.read(b); stats.onLoaded((System.nanoTime() - t0) / 1_000_000, main!!.size); attachContext() }; loading = false } } catch (e: Exception) { loading = false } catch (e: OutOfMemoryError) { loading = false }
            ensureDictionary(); done()
        }
    }

    /** What the dictionary search of the settings screen shows: whether [word] is in the shipped list, and the most common words that start with [prefix]. Runs on the preview thread. */
    fun lookup(prefix: String, limit: Int, done: (known: Boolean, words: List<String>) -> Unit) {
        previewExecutor.execute {
            val m = main
            val p = prefix.trim().lowercase()
            if (m == null || p.isEmpty() || !p.all { it in 'a'..'z' }) { done(false, emptyList()); return@execute }
            val range = m.prefixIds(p)
            val top = range.sortedByDescending { m.logProb(it) }.take(limit * 2).map { m.text(it) }
            done(m.idOf(p) >= 0, top.take(limit))
        }
    }
    @Volatile private var main: BinaryLexicon? = null
    @Volatile private var userLex: ArrayLexicon? = null
    @Volatile private var decoder: GlideDecoder? = null
    @Volatile private var previewDecoder: GlideDecoder? = null // (R42: no second look for a rare answer here: a preview is a guess while the finger moves, and the second pass scans the whole list) its own scratch space: the real decoder's state (the path of the last glide) is never touched by a preview
    private val previewBusy = java.util.concurrent.atomic.AtomicBoolean(false)
    /** R56: counts the glides handed to [decode]: a live guess asked for before the latest one is stale (it is skipped, or stopped where it runs). */
    private val lifts = java.util.concurrent.atomic.AtomicInteger(0)
    @Volatile private var keys: GlideKeys? = null      // (R53: volatile: set on the engine's thread, read on the preview thread by the strip's suggestions and the alternatives)
    /**
     * R53: the thumb habit as the previews should use it: a copy made on the engine's thread each time the habit changes, handed over whole. The preview thread used to copy the engine decoder's touch
     * plane while the engine thread could be in the middle of changing it (half an old plane, half a new one).
     */
    private class HabitCopy(val bx: Float, val by: Float, val field: TouchField)
    @Volatile private var habitCopy: HabitCopy? = null
    private fun publishHabit(d: GlideDecoder) { habitCopy = HabitCopy(d.biasX, d.biasY, TouchField().also { it.copyFrom(d.field) }) }
    private var bx = 0f; private var by = 0f
    private var loading = false
    private var lastUserWords = 0
    @Volatile private var personal = PersonalModel()
    internal fun personalForTest() = personal
    private var personalLoaded = false
    private var ownRef: UserWords? = null
    private val suggestSeq = java.util.concurrent.atomic.AtomicInteger()

    /** What was saved is read once, before anything is learned, exported or imported (on the executor's thread): an import must add to what is on disk, not replace it with an empty table that was never loaded. */
    private fun ensurePersonal() {
        if (personalLoaded) return
        personalLoaded = true
        try { loadPersonal()?.let { personal = PersonalModel.parse(it) } } catch (e: Exception) { /* a damaged file is just forgotten */ }
        catch (e: OutOfMemoryError) { personalLoaded = false; throw e }                // R66: not read is not empty: the next save would write an empty table over everything that was learned. What asked for it fails, the next one reads again
        personal.trust.let { if (it.lessons > 0f) stats.onTrust(it.prior, it.net, it.lessons, it.inUse) }
        stats.onLearned(personal.wordCount, personal.pairCount, personal.confusionCount, personal.tripleCount, personal.patterns.patternCount, personal.patterns.wordCount)
    }
    private var personalDirty = false
    private var lastSaveAt = 0L
    /**
     * R48: the last few real glides (path and shape), newest last. Glide B is decoded on the engine's thread BEFORE the keyboard confirms glide A (nothing was typed between them), and the decoder's working state
     * and [lastPrint] are B's by then: what A teaches (thumb habit, touch plane, remembered shape) must be measured on A's own path. Executor thread.
     */
    private class Past(val serial: Int, val xs: FloatArray, val ys: FloatArray, val count: Int, val print: FloatArray?, val judged: JudgeTrust.Judged? = null)
    private val past = ArrayList<Past>()
    private fun remember(serial: Int, xs: FloatArray, ys: FloatArray, count: Int, print: FloatArray?, judged: JudgeTrust.Judged? = null) {
        past.add(Past(serial, xs, ys, count, print, judged)); if (past.size > PAST_KEPT) past.removeAt(0)
    }
    private fun pastOf(serial: Int): Past? = if (serial <= 0) null else past.firstOrNull { it.serial == serial }
    private var lastPrint: FloatArray? = null     // the shape of the last real glide (executor thread): what a kept, picked or corrected word is remembered with
    private var deletedPrint: FloatArray? = null  // the shape of the glide whose word was just deleted: what the word typed in its place may have been meant by
    private var deletedGuess: String? = null
    private var deletedJudged: JudgeTrust.Judged? = null  // R60: how the deleted glide's words were judged, for the lesson the word written instead teaches

    /** The best-known state of the thumb habit in pitches (read on the executor thread; copied out for saving). */
    @Volatile var habitX = 0f; private set
    @Volatile var habitY = 0f; private set

    /** True once a glide can be decoded. */
    @Volatile var ready = false; private set
    /** R53: the last set-up ended without a working engine (the list could not be read, or it threw): worth asking for again. */
    @Volatile var setupFailed = false; private set

    /** R27a: the same decoder with nothing learned (no habit, plane, own words, pairs or shapes): its first word is compared with the real one, after the real answer was handed out. */
    private var plainDecoder: GlideDecoder? = null
    private var serial = 0
    class Shadow(val serial: Int, val plain: String?, val learned: String?, val gap: Float = 0f)
    /** R53: the last few comparisons, newest last (one slot lost glide A's when glide B was decoded before A was kept). Replaced whole on the engine's thread, read anywhere. */
    @Volatile private var shadows: List<Shadow> = emptyList()
    /** R53: the decode whose comparison is being worked out right now (0: none). */
    @Volatile var shadowRunning = 0; private set
    /** The comparison for decode [serial], once it has run (null while it is still running, or when learning could not matter). */
    fun shadowFor(serial: Int): Shadow? = shadows.lastOrNull { it.serial == serial }

    /** R53: run [block] on the engine's thread, after everything already asked of it (so it sees the comparison of a glide that was still being worked out). */
    fun onEngine(block: () -> Unit) { executor.execute(block) }

    /** Load the list (once) and set the decoder up for [k] (again when the keyboard's size changed). [habit] is the saved thumb habit in pitches. */
    fun prepare(k: GlideKeys, habit: FloatArray?, own: UserWords?) = prepareFrom(k, { habit }, { own })

    /**
     * R53: [prepare] with the saved habit and the own words read by [habit] and [own] on the engine's thread (they are files: the keyboard used to read them on the UI thread as it opened).
     * [setupFailed] tells the caller afterwards whether the engine could not be set up, so it can try again.
     */
    fun prepareFrom(k: GlideKeys, habit: () -> FloatArray?, own: () -> UserWords?) {
        executor.execute {
            try {
                val habit = habit(); val own = own()
                if (decoder == null && habit != null && habit.size >= 2) { bx = habit[0]; by = habit[1]; if (habit.size > 2) touchSaved = habit.copyOfRange(2, habit.size) } // the saved habit (and the touch map after it) starts the engine; later it keeps what it learned itself
                if (main == null && !loading) {
                    loading = true
                    val t0 = System.nanoTime()
                    val bytes = loadMain()
                    if (bytes != null) { main = LexiconFile.read(bytes); stats.onLoaded((System.nanoTime() - t0) / 1_000_000, main!!.size); attachContext() }
                    loading = false
                } else attachContext()                                                  // (R53: a model skipped for want of memory is tried again when the keyboard is set up again, a few times)
                ensurePersonal()
                // R65-2: the keyboard changed its size while words still wait to be learned: a path drawn on the old keys says nothing about where the thumb lands on the new ones (the word, its pair and its shape are learned all the same)
                keys?.let { o -> if (!(o.cx.contentEquals(k.cx) && o.cy.contentEquals(k.cy))) for (i in past.indices) past[i] = Past(past[i].serial, FloatArray(0), FloatArray(0), 0, past[i].print, past[i].judged) }
                keys = k
                decoder = GlideDecoder(k, GlideParams.forPitchDp(k.pitchDp)).also { it.biasX = bx; it.biasY = by; it.personal = personal; touchSaved?.let { a -> it.field.fromArray(a) }; it.gang = gang }
                plainDecoder = GlideDecoder(k, GlideParams.forPitchDp(k.pitchDp, touchField = false)).also { it.gang = gang }
                stats.onCores(gang?.workers ?: 1)
                stats.onKeys(k.pitchDp, (k.cy['a' - 'a'] - k.cy['q' - 'a']) * k.pitchDp / k.pitch)
                // (R56: the live previews stay on their one thread: they run while the finger moves, when the screen needs the other cores to draw the trail)
                previewDecoder = GlideDecoder(k, GlideParams.forPitchDp(k.pitchDp, rescueBelow = -100f)).also { it.biasX = bx; it.biasY = by; it.personal = personal; touchSaved?.let { a -> it.field.fromArray(a) } }
                decoder?.let { publishHabit(it) }
                ensureDictionary()
                if (own != null) { ownRef = own; setOwn(own) } else rebuildUserLexicon()
                ready = main != null
                if (!warmed && ready) { warmed = true; warmUp(k) }
                if (shapeModel && ready) warmShapeNow(k)
                setupFailed = !ready
            } catch (e: Exception) { loading = false; ready = false; setupFailed = true } catch (e: OutOfMemoryError) { loading = false; ready = false; setupFailed = true }   // (R53: out of memory too: an engine that cannot start leaves typing by taps working, it must not take the keyboard down)
        }
    }

    private var warmed = false
    /** R20d: the learned touch map (see [TouchField.toArray]), kept here so a new decoder (the keyboard changed size) starts with it; null = nothing learned. */
    private var touchSaved: FloatArray? = null

    /**
     * One glide of "the" is decoded and thrown away while the keyboard opens: the runtime compiles the decoder's hot loops on the first run (and runs them slowly until then), so the person's first
     * real glide does not pay for that. How long it took goes into the Diagnostics line.
     */
    private fun warmUp(k: GlideKeys) {
        val d = decoder ?: return
        val m = main ?: return
        val t0 = System.nanoTime()
        val xs = ArrayList<Float>(); val ys = ArrayList<Float>()
        val seq = "the"
        for (i in 0 until seq.length - 1) {
            val a = seq[i] - 'a'; val b = seq[i + 1] - 'a'
            for (s in 0 until 12) { val t = s / 12f; xs.add(k.cx[a] + (k.cx[b] - k.cx[a]) * t); ys.add(k.cy[a] + (k.cy[b] - k.cy[a]) * t) }
        }
        xs.add(k.cx[seq.last() - 'a']); ys.add(k.cy[seq.last() - 'a'])
        try { repeat(2) { d.decode(xs.toFloatArray(), ys.toFloatArray(), xs.size, listOf(m), null, 3) } } catch (e: Exception) { /* a warm-up must never matter */ }
        d.biasX = bx; d.biasY = by
        stats.onWarm((System.nanoTime() - t0) / 2 / 1_000_000)
    }

    /** R42-5: read the language model (streamed straight into its arrays) and hang it on the list. A missing, damaged or foreign file is no model: nothing else changes. Executor thread. */
    private fun attachContext() {
        val m = main ?: return
        val loader = loadContext ?: return                  // no loader (the Browser's copy, most tests): nothing is queued anywhere
        if (m.context != null || contextRequested || contextTries >= CONTEXT_TRIES) return
        contextRequested = true; contextTries++
        // on the preview thread (idle at start-up): the first glides after the keyboard starts are not held up for the second or two the model takes to read
        previewExecutor.execute {
            try {
                val rt = Runtime.getRuntime()
                val free = rt.maxMemory() - (rt.totalMemory() - rt.freeMemory())
                if (free < contextMinFree) { stats.onContextSkipped(free / (1024 * 1024)); note("context model NOT loaded: only ${free / (1024 * 1024)} MB of heap free"); contextRequested = false; return@execute }   // (R53: not for good: memory is freed later)
                val t0 = System.nanoTime()
                val model = loader()?.use { ContextModelFile.read(it, m.size) }
                if (model != null) { m.context = model; val ms = (System.nanoTime() - t0) / 1_000_000; stats.onContext(ms, model.bigramCount, model.trigramCount); note("context model loaded in $ms ms: ${model.bigramCount} pairs, ${model.trigramCount} triples") }
                else { note("context model NOT loaded: file missing or damaged"); contextRequested = false }
            } catch (e: Throwable) { note("context model NOT loaded: ${e.javaClass.simpleName}"); contextRequested = false /* out of memory or a damaged file: the shipped scoring stays */ }
            // (R54: like a skip for memory, a failed read is tried again at the next set-up, up to the same few tries: it used to be given up for the whole run)
        }
    }
    @Volatile private var contextRequested = false
    @Volatile private var contextTries = 0

    /**
     * R55 (audit N4): the keyboard is shown again at the size it was set up for. The set-up (which tries a skipped or failed language model again) only runs when the size changes, so a model skipped
     * for want of memory at the first show was not tried again for the whole run on a keyboard that never changes size. Asks for one more try while tries are left (the same three); nothing is queued
     * when the model is loaded, a read is under way, the tries are used up or no list is loaded yet. Any thread.
     */
    fun retryContext() {
        if (loadContext == null || contextRequested || contextTries >= CONTEXT_TRIES) return
        val m = main ?: return
        if (m.context != null) return
        executor.execute { attachContext() }
    }

    /** The person's own words changed. */
    fun ownWords(own: UserWords) { executor.execute { setOwn(own) } }

    private fun setOwn(own: UserWords) {
        val m = main
        ensureDictionary()
        val dict = dictionary.addedWords()
        userLex = if (own.size == 0 && dict.isEmpty()) null else own.lexicon(m?.totalCount ?: 5.4e11, dict)
        lastUserWords = own.size
        stats.onOwnWords(own.size)
    }

    /** Decode the path of [count] touch points; [done] is called on the executor's thread. */
    fun decode(xs: FloatArray, ys: FloatArray, count: Int, prev: String?, prev2: String? = null, ts: FloatArray? = null, sentenceStart: Boolean = false, done: (GlideResult) -> Unit) {
        lifts.incrementAndGet(); previewDecoder?.stopped = true                                  // R56: the finger has lifted: a live guess still being worked out stops, so all four cores go to this glide
        val px = xs.copyOf(count); val py = ys.copyOf(count)
        val pt = if (ts != null && ts.size >= count) ts.copyOf(count) else null                  // R30: the touch times (ms), for the shape network
        executor.execute {
            val d = decoder; val m = main
            if (d == null || m == null) { done(GlideResult(emptyList(), 0, ready = false)); return@execute }
            val t0 = System.nanoTime()
            val lexicons = ArrayList<GlideLexicon>(2); lexicons.add(m); userLex?.let { lexicons.add(it) }
            val my = ++serial
            val net = if (shapeModel && !shapeAutoOff && pt != null) keys?.let { shapeFor(it) } else null
            val tr = personal.trust                                                                     // R60: how much this person's glides believe the word list and the network
            var judged: JudgeTrust.Judged? = null
            val five = try {
                if (net == null) { val (l, j) = tr.judge(d.decode(px, py, count, lexicons, prev, 5 + EXTRA_FOR_BLOCKED, prev2, sentenceStart = sentenceStart), null, 0f); judged = j; cleaned(l, 5) }
                else {
                    // R30: the shipped decoder's best words, asked about again by the trained network where the shipped answer is not clearly ahead (it only truncates the list: asking for 40 costs nothing)
                    val cands = d.decode(px, py, count, lexicons, prev, SHAPE_POOL + EXTRA_FOR_BLOCKED, prev2, sentenceStart = sentenceStart)
                    // R47: the network reads the thumb the way the decoder has learned it (the single shift and the touch plane taken off every point); with nothing learned yet the raw path goes in unchanged
                    // R53: the network failing (out of memory on a small device, a damaged state) costs its opinion, never the glide: the decoder's own words stand, and the network rests for the rest of the run
                    try {
                        var nx = px; var ny = py
                        if (d.hasHabit) { nx = FloatArray(count); ny = FloatArray(count); d.corrected(px, py, count, nx, ny) }
                        lastShapeInput = nx to ny
                        val o = net.rescore(nx, ny, pt!!, count, cands, scale = tr.useNet)
                        stats.onShapeModel(o.ran, o.changedFirst, o.millis)
                        if (o.ran) { if (o.millis > SHAPE_BUDGET_MS) shapeSlowStreak++ else shapeSlowStreak = 0; if (shapeSlowStreak >= 3) { shapeAutoOff = true; stats.onShapeAutoOff(o.millis) } }
                        val (l, j) = tr.judge(o.candidates, if (o.ran) o.terms else null, net.shippedWeight); judged = j
                        cleaned(l, 5)
                    } catch (e: Exception) { shapeFailed(e); val (l, j) = tr.judge(cands, null, 0f); judged = j; cleaned(l, 5) } catch (e: OutOfMemoryError) { shapeFailed(e); val (l, j) = tr.judge(cands, null, 0f); judged = j; cleaned(l, 5) }       // (R69: judged as a glide without the network is, above)
                }
            } catch (e: Exception) { emptyList() } catch (e: OutOfMemoryError) { emptyList() }
            val lifted = CorrectionLift.apply(personal, five)
            val ordered = CommonGuard.apply(lifted)                        // R59: this person's own corrections, after the network; R32e: a rare first guess gives way to a much commoner one that fits almost as well
            if (ordered !== lifted) stats.onCommonFirst()                                                // (R66: the guard alone: a word the person's own corrections lifted was counted here too)
            if (d.lastRescued) stats.onRescued()
            val r = ordered.take(3)
            if (r.isNotEmpty()) { val rid = m.idOf(r[0].text.lowercase()); if (rid >= 0 && m.logProb(rid) < Rarity.FLOOR) stats.onRareFirst(personal.weightOf(r[0].text) > 0f) }       // R42: counted for Diagnostics (a number, never the word)
            val lm = d.lastLm
            val ms = (System.nanoTime() - t0) / 1_000_000
            stats.onDecoded(ms, r.isNotEmpty())
            if (r.isNotEmpty() && personal.weightOf(r[0].text) > 0f) stats.onLearnedTop()
            lastPrint = d.lastPrint
            remember(my, px, py, count, d.lastPrint, judged)
            if (d.lastPatternLifted) stats.onShape(d.lastPatternFlipped)
            // R27a: AFTER the answer is out (no added delay), the same glide through a decoder that has learned nothing: how often does learning change the first word?
            val pd = plainDecoder
            val learnedAny = pd != null && r.isNotEmpty() && (!personal.isEmpty || d.biasX != 0f || d.biasY != 0f || !d.field.isEmpty)
            // R66: the comparison only ever holds a lesson back when the plain word is [LearnGuard.GAP_NATS] commoner than the one put in. Nothing can be that much commoner than a word this close to the commonest of the list, so
            // for those (the few dozen words people write most) the whole second decode is saved.
            val wantShadow = learnedAny && d.staticLn(m, r[0].text) <= m.maxLogProb - LearnGuard.GAP_NATS
            if (learnedAny && !wantShadow) stats.onShadowSkipped()
            if (wantShadow) shadowRunning = my                                                          // (R53: marked before the answer goes out, so a word kept at once knows to wait for it)
            done(GlideResult(r, ms, true, lm, ordered.drop(3), my))
            if (wantShadow) {
                try {
                    val plain = try { cleaned(pd!!.decode(px, py, count, lexicons, prev, 3 + EXTRA_FOR_BLOCKED, prev2, sentenceStart = sentenceStart), 3) } catch (e: Exception) { emptyList() } catch (e: OutOfMemoryError) { emptyList() }
                    val p0 = plain.firstOrNull()?.text
                    val gap = if (p0 != null && p0 != r[0].text) d.staticLn(m, p0) - d.staticLn(m, r[0].text) else 0f   // R29: how much commoner the plain word is in the shipped list
                    shadows = (shadows + Shadow(my, p0, r[0].text, gap)).takeLast(PAST_KEPT)
                    stats.onShadow(p0 != null && p0 != r[0].text)
                } finally { shadowRunning = 0 }
            }
        }
    }

    /**
     * R33: how much a glide that was only KEPT (not picked, not retyped) teaches about [word]: the rarer the shipped list finds it, the less ([KEEP_LOW] and below: [KEEP_MIN], [KEEP_HIGH] and above: all). A kept
     * glide is weak evidence (the decoder chose the word, not the person) and a rare look-alike that was kept used to feed itself; a word the list lacks is the person's own and counts in full.
     */
    fun keepTrust(word: String): Float {
        val m = main ?: return 1f
        val id = m.idOf(word.lowercase()); if (id < 0) return 1f
        return ((m.logProb(id) - KEEP_LOW) / (KEEP_HIGH - KEEP_LOW)).coerceIn(KEEP_MIN, 1f)
    }

    /**
     * R33: ln P([word] | the words before it) as the strip scores it (the person's own use and the price of a rare word included); null while the word list is not loaded. Plain table look-ups: cheap, and safe on the UI
     * thread (the shipped list never changes after it is loaded; the personal model's methods are synchronized).
     */
    fun contextLn(word: String, prev: String?, prev2: String?): Float? {
        val m = main ?: return null
        return try { Suggester.contextLogP(m, personal, word.lowercase(), prev, prev2) } catch (e: Exception) { null }
    }

    /**
     * R40: ln P([next] | [prev]) in the SHIPPED word list alone (the 243 000 commonest word pairs of printed English: real corpus support, which a pair the person made once or the class model guessed is not); NaN while the
     * list is not loaded, when either word is unknown or when the pair is not in the list. Plain table look-ups.
     */
    fun pairLn(prev: String, next: String): Float {
        val m = main ?: return Float.NaN
        val a = m.idOf(prev.lowercase()); val b = m.idOf(next.lowercase())
        return if (a < 0 || b < 0) Float.NaN else m.bigramLogProb(a, b)
    }

    /**
     * R26a: ln P([next] | each of [cands] as the word before it); null when the engine is not ready or [next] is unknown. Synchronous, cheap (a few table look-ups), called on the UI thread between decodes.
     */
    fun nextWordLnProbs(cands: List<String>, next: String, candPrev: String?): FloatArray? {
        val d = decoder; val m = main ?: return null
        if (d == null) return null
        val lexicons = ArrayList<GlideLexicon>(2); lexicons.add(m); userLex?.let { lexicons.add(it) }
        val out = FloatArray(cands.size) { d.nextLnProb(lexicons, cands[it], next, candPrev) }
        return if (out.any { it.isNaN() }) null else out
    }

    private var shapeNet: FutoStack? = null

    /** For the tests (R47): the touch points the shape network was last handed (the habit-corrected path once a thumb habit is learned, else the raw one). */
    @Volatile internal var lastShapeInput: Pair<FloatArray, FloatArray>? = null

    /** R30: the rescorer for [k] (built once per keyboard size; the weights are read and parsed on the first call: the executor's thread only). Null when the file is not shipped or damaged: glides then decode as before. */
    private fun shapeFor(k: GlideKeys): ShapeRescorer? {
        if (shapeLoadFailed) return null
        val r = shapeRescorer
        if (r != null && shapeKeys === k) return r
        return try {
            var net = shapeNet
            if (net == null) {
                val t0 = System.nanoTime()
                // R54: the encoder is parsed and its file bytes let go before the decoder's file is read, so the two raw files are never held together; a decoder that does not fit in memory
                // (or is missing or damaged) costs some accuracy, never the glide or the encoder
                val enc = FutoNet.load(loadShape() ?: run { shapeLoadFailed = true; return null })
                val d = try { loadShapeDecoder()?.let { FutoDecoder.load(it) } } catch (e: Exception) { null } catch (e: OutOfMemoryError) { null }
                net = FutoStack(enc, d).also { it.gang = gang }; shapeNet = net
                stats.onShapeLoaded((System.nanoTime() - t0) / 1_000_000, net.refines)
            }
            ShapeRescorer(net, k).also { shapeRescorer = it; shapeKeys = k }
        } catch (e: Exception) { shapeLoadFailed = true; null } catch (e: OutOfMemoryError) { shapeLoadFailed = true; null }   // (R53: a network too big for what is left of the heap is no network, not a crash)
    }

    /** R53: the shape network threw on a glide: it is left alone for the rest of the run (Diagnostics says so as for a slow one), and that glide keeps the decoder's own words. */
    private fun shapeFailed(e: Throwable) {
        shapeAutoOff = true; stats.onShapeFailed(e.javaClass.simpleName)
        note("shape network failed: ${e.javaClass.simpleName}; off for this run")
    }

    /** R30: load the shape network and run it twice on a made-up path, so the first real glide does not pay for the file or for the runtime's first (slow) passes. On the executor's thread; does nothing while the switch is off. */
    fun warmShape() {
        executor.execute { if (shapeModel) keys?.let { warmShapeNow(it) } }
    }

    private fun warmShapeNow(k: GlideKeys) {
        if (shapeWarmed || shapeAutoOff) return
        val r = shapeFor(k) ?: return
        try { r.warmUp(); shapeWarmed = true } catch (e: Exception) { /* a warm-up must never matter */ } catch (e: OutOfMemoryError) { }
    }

    /**
     * A live guess while the finger is still on the glass (AV3a): the path so far is decoded as if it ended here, on [previewExecutor], one at a time (a call while one is running is dropped: the finger
     * is faster than the decoder). [done] gets the guesses on that thread. Nothing is counted as a glide and nothing is learned.
     */
    fun preview(xs: FloatArray, ys: FloatArray, count: Int, prev: String?, prev2: String? = null, sentenceStart: Boolean = false, done: (GlideResult) -> Unit) {
        if (!ready || count < 3) return
        if (!previewBusy.compareAndSet(false, true)) return
        val px = xs.copyOf(count); val py = ys.copyOf(count)
        val asked = lifts.get()
        previewExecutor.execute {
            try {
                val d = previewDecoder; val m = main
                d?.stopped = false
                if (d != null && m != null && asked == lifts.get()) {                         // (R56: a guess for a glide that has already ended is not worked out at all; one that ends meanwhile stops)
                    habitCopy?.let { d.biasX = it.bx; d.biasY = it.by; d.field.copyFrom(it.field) }
                    val t0 = System.nanoTime()
                    val lexicons = ArrayList<GlideLexicon>(2); lexicons.add(m); userLex?.let { lexicons.add(it) }
                    // (R69: a rare first guess gives way to a common one here as in the final answer: the strip showed one word and the text got another)
                    val r = try { CommonGuard.apply(cleaned(d.decode(px, py, count, lexicons, prev, 5 + EXTRA_FOR_BLOCKED, prev2, sentenceStart = sentenceStart), 5)).take(3) } catch (e: Exception) { emptyList() } catch (e: OutOfMemoryError) { emptyList() }
                    if (asked != lifts.get()) return@execute                                     // stopped by the lift: nothing to show, nothing to count
                    val ms = (System.nanoTime() - t0) / 1_000_000
                    stats.onPreview(ms)
                    done(GlideResult(r, ms))
                }
            } finally { previewBusy.set(false) }
        }
    }

    /**
     * Tap typing (N4): the words to offer for the letters [typed] so far (completions and typo fixes), or the likely next words when [typed] is empty. [done] is called on a worker thread, unless a newer
     * request has been made by then (the latest letter always wins: an answer for an older word is dropped, never shown late).
     */
    fun suggest(typed: String, prev: String?, prev2: String?, limit: Int, done: (Suggestions) -> Unit) {
        val my = suggestSeq.incrementAndGet()
        previewExecutor.execute {
            if (my != suggestSeq.get()) return@execute
            val m = main
            if (m == null || !ready) return@execute
            val t0 = System.nanoTime()
            val r = try { cleaned(Suggester.suggest(m, personal, keys, typed, prev, prev2, limit + EXTRA_FOR_BLOCKED), limit) } catch (e: Exception) { Suggestions.NONE } catch (e: OutOfMemoryError) { Suggestions.NONE }
            stats.onSuggested((System.nanoTime() - t0) / 1_000_000)
            if (my == suggestSeq.get()) done(r)
        }
    }

    /**
     * R18a: the words to offer in place of [word], which is already in the text ([Alternatives]): the ones whose glide pattern is close to it, ranked with the words before it ([prev2], [prev]) and the word after it
     * ([next]). [done] is called on a worker thread, unless a newer request (of any kind) has been made by then.
     */
    fun alternatives(word: String, prev2: String?, prev: String?, next: String?, limit: Int, done: (List<String>) -> Unit) {
        val my = suggestSeq.incrementAndGet()
        previewExecutor.execute {
            if (my != suggestSeq.get()) return@execute
            val m = main; val k = keys
            if (m == null || k == null || !ready) return@execute
            val t0 = System.nanoTime()
            val d = dictionary
            // R56: a tap on a word is not a glide in progress: the search of its pattern may use the other cores (the preview thread is the only one that touches this decoder)
            val pd = previewDecoder
            pd?.gang = gang; pd?.stopped = false
            val r = try { Alternatives.find(m, userLex, personal, pd, k, word, prev2, prev, next, limit + EXTRA_FOR_BLOCKED) { d.isBlocked(it) }.take(limit) } catch (e: Exception) { emptyList() } catch (e: OutOfMemoryError) { emptyList() } finally { pd?.gang = null }
            stats.onOtherWords((System.nanoTime() - t0) / 1_000_000)
            if (my == suggestSeq.get()) done(r)
        }
    }

    /** What the strip shows is no longer wanted (a glide started, the field changed): an answer on its way is dropped. */
    fun cancelSuggest() { suggestSeq.incrementAndGet() }

    /**
     * A word the person TYPED was completed (space, punctuation, Enter) or chosen from the strip: it is learned like a glided one (the word, the pair, the triple). [weight] 1 for an ordinary word, more for a
     * chosen or retyped one; [guessed] is what the keyboard had (or the person had typed first) when they meant [word]. A word the shipped list lacks that was used twice joins the person's own words
     * (so glides can find it too).
     */
    fun learnWord(prev: String?, word: String, weight: Float, prev2: String? = null, guessed: String? = null, guessedWeight: Float = 1f) {
        executor.execute {
            ensurePersonal(); ensureDictionary()
            if (dictionary.isBlocked(word)) return@execute                        // a word the person removed is not learned again
            personal.add(prev, word, weight, prev2)
            if (guessed != null) personal.addConfusion(guessed, word, guessedWeight)
            val n = PersonalModel.norm(word)
            val m = main; val o = ownRef
            if (n != null && m != null && o != null) {
                val had = o.count(n)
                if (had > 0) { o.add(n); ownChanged(o, had, o.count(n)) }                       // R69: an own word grows with use (it stayed at one for ever)
                else if (personal.weightOf(n) >= Suggester.OWN_WORD_USES && m.idOf(n).let { it < 0 || m.text(it).lowercase() != n } && UserWords.glideable(n)) { o.add(n, personal.weightOf(n).toInt().coerceIn(1, UserWords.FULL)); ownChanged(o, 0, o.count(n)) }
            }
            stats.onTypedLearned()
            personalDirty = true
            stats.onLearned(personal.wordCount, personal.pairCount, personal.confusionCount, personal.tripleCount, personal.patterns.patternCount, personal.patterns.wordCount)
            if (System.nanoTime() / 1_000_000 - lastSaveAt > SAVE_EVERY_MS) saveNow()
        }
    }

    /** R69: the count of one own word went from [was] to [now]: the glide list is built again, and the words saved, only when that changes what a glide sees (a word that joined or left, or a count below [UserWords.FULL]). */
    private fun ownChanged(o: UserWords, was: Int, now: Int) {
        if (minOf(was, UserWords.FULL) == minOf(now, UserWords.FULL)) return
        setOwn(o); try { saveOwn(o.serialize()) } catch (e: Exception) { /* a full disk must never break typing */ }
    }

    /** R18d: [word] began a sentence (the first word of the box, or the first after . ! ? or a new line): the strip learns what this person starts with. */
    fun learnStart(word: String, weight: Float = 1f) {
        executor.execute {
            ensurePersonal(); ensureDictionary()
            if (dictionary.isBlocked(word.lowercase())) return@execute
            personal.addStart(word, weight); personalDirty = true
            if (System.nanoTime() / 1_000_000 - lastSaveAt > SAVE_EVERY_MS) saveNow()
        }
    }

    /** R18d: an automatic fix was made ([undone] false) or taken back with Backspace ([undone] true): the keyboard gets stricter for a person who undoes many, bolder for one who undoes none ([PersonalModel.autoMarginShift]). */
    fun learnFix(undone: Boolean) {
        executor.execute { ensurePersonal(); personal.addFix(undone); personalDirty = true }
    }

    /**
     * R18b: how [lower] is written inside a sentence (this person's own habit first, then the built-in names and date words after [prev]); null = as it was typed. Cheap and safe on any thread (the keyboard asks it on the UI thread).
     */
    fun caseFormOf(lower: String, prev: String? = null): String? = try { CaseBook.form(lower, personal, prev) } catch (e: Exception) { null }

    /**
     * R18b: [shown] is the way the person wrote a word inside a sentence (a capital at the start of a sentence says nothing and is never sent here). A capital form counts toward "this word is written with a capital";
     * a small one only counts for a word whose capital is in question (the keyboard's list has it, or the person wrote it with a capital before). [weight] 2 = the person took the keyboard's capital back.
     */
    fun learnCase(shown: String, weight: Float = 1f) {
        executor.execute {
            ensurePersonal(); ensureDictionary()
            val lower = shown.lowercase()
            if (dictionary.isBlocked(lower)) return@execute
            if (shown == lower && !(CaseBook.hasBuiltin(lower) || personal.hasCase(lower))) return@execute
            personal.addCase(shown, weight)
            personalDirty = true
            if (System.nanoTime() / 1_000_000 - lastSaveAt > SAVE_EVERY_MS) saveNow()
        }
    }

    /**
     * A word the person deleted after it was learned: what it earned is taken back (a slip that was typed once and erased must not become a favourite). R69: [typed]: it was a word typed by taps, so an own word's count goes
     * down by the one its typing added; the word leaves the own words only when nothing it earned is left (a word a glide got wrong never loses its place that way).
     */
    fun unlearnWord(prev: String?, word: String, weight: Float, prev2: String? = null, typed: Boolean = false) {
        executor.execute {
            ensurePersonal()
            personal.unlearn(prev, word, weight, prev2)
            val n = if (typed) PersonalModel.norm(word) else null; val o = ownRef
            if (n != null && o != null) { val had = o.count(n); if (had > 1 || (had == 1 && personal.weightOf(n) < Suggester.OWN_WORD_USES)) { o.sub(n, 1); ownChanged(o, had, o.count(n)) } }
            personalDirty = true
            stats.onLearned(personal.wordCount, personal.pairCount, personal.confusionCount, personal.tripleCount, personal.patterns.patternCount, personal.patterns.wordCount)
            if (System.nanoTime() / 1_000_000 - lastSaveAt > SAVE_EVERY_MS) saveNow()
        }
    }

    /** Words the person typed letter by letter that the shipped list does not know are remembered; [saved] gets the text to store (it runs on the executor's thread). */
    fun learnTyped(words: List<String>, own: UserWords, saved: (String) -> Unit) {
        executor.execute {
            val m = main
            var changed = false
            for (w in words) { if (m != null && m.idOf(w) >= 0) continue; own.add(w); changed = true }
            if (changed) { setOwn(own); saved(own.serialize()) }
        }
    }

    /**
     * The person's own choice: [word] was meant (after [prev] when known). [weight] 1 = it was kept or typed, 3 = the person CHOSE it over the keyboard's first guess (or replaced a deleted word by it). The next
     * glides lean towards it; the table is saved now and then, and at [saveLearned].
     */
    /** Tests: every lesson of a glide as it is given (its serial, the word, the word before it), on the executor's thread. */
    internal var onLesson: ((Int, String, String?) -> Unit)? = null
    fun learn(prev: String?, word: String, weight: Float, prev2: String? = null, guessed: String? = null, guessedWeight: Float = 1f, fromGlide: Boolean = false, afterUndo: Boolean = false, serial: Int = 0, deletedSerial: Int = 0) {
        executor.execute {
            onLesson?.invoke(serial, word, prev)
            ensurePersonal(); ensureDictionary()
            if (dictionary.isBlocked(word)) return@execute
            personal.add(prev, word, weight, prev2)
            // R65-2: the lesson comes a few words late: it asks the glide that was deleted for THIS word ([deletedSerial]), not the one deleted last (which may still wait for the word that goes in ITS place)
            val late = deletedSerial > 0; val d = if (afterUndo && late) pastOf(deletedSerial) else null
            val dPrint = if (late) d?.print else deletedPrint; val dJudged = if (late) d?.judged else deletedJudged
            // the keyboard guessed [guessed] and the person meant [word]: a correction. R65-2: a word written in the place of an ERASED one is only taken for what that glide meant when the glide could have been it
            // (people also erase a right word to say something else); [retyped] always asked this
            if (guessed != null && (!afterUndo || deletedFits(word, dPrint))) personal.addConfusion(guessed, word, guessedWeight)
            if (fromGlide) learnShape(word, weight, guessed != null, if (serial > 0) pastOf(serial)?.print else lastPrint)   // (a glide of its own with no shape, or one already dropped from [past], teaches none: [lastPrint] is a LATER glide's)
            // R60: which judge would have put [word] first: the deleted glide's words (it was written again), this glide's (a pick from the strip: a full lesson; only kept: a fifth)
            if (afterUndo) { if (fromGlide) shapeOfDeleted(word, dPrint); teachTrust(dJudged, word, 1f); if (!late) { deletedJudged = null; if (fromGlide) { deletedPrint = null; deletedGuess = null } } }
            pastOf(serial)?.judged?.let { j -> if (guessed != null && !afterUndo) teachTrust(j, word, 1f) else if (fromGlide) teachTrust(j, word, JudgeTrust.KEEP * Math.min(1f, weight)) }
            personalDirty = true
            stats.onLearned(personal.wordCount, personal.pairCount, personal.confusionCount, personal.tripleCount, personal.patterns.patternCount, personal.patterns.wordCount)
            val now = System.nanoTime() / 1_000_000
            if (now - lastSaveAt > SAVE_EVERY_MS) saveNow()
        }
    }

    /**
     * The shape of the glide that just put [word] in is remembered for it (AX1). A correction ([corrected]: a pick from the strip, or a glide that replaced a deleted one) makes the words that were
     * drawn like this before less sure; after a deletion the shape of the DELETED glide is remembered for [word] too when it could have been meant for it (the first try was just sloppier).
     * Runs on the executor's thread.
     */
    private fun learnShape(word: String, weight: Float, corrected: Boolean, pr: FloatArray?) {
        if (pr != null) { personal.patterns.add(word, pr, weight); personal.patterns.contradict(word, pr, if (corrected) 2f else 0.7f) }
    }

    /** True when the deleted glide (its shape: [dp]) could have been drawn for [word], or when its shape is not known. */
    private fun deletedFits(word: String, dp: FloatArray?): Boolean { if (dp == null) return true; val ideal = Fingerprint.ofWord(word, keys ?: return true) ?: return true; return Fingerprint.distance(ideal, dp) <= FIT_D }

    /** The deleted glide's shape is [word]'s too when the word could have been drawn like that (the straight line through its letters is not far from it). */
    private fun shapeOfDeleted(word: String, dp: FloatArray?): Boolean {
        if (dp == null || keys?.let { Fingerprint.ofWord(word, it) } == null || !deletedFits(word, dp)) return false
        personal.patterns.add(word, dp, 3f); personal.patterns.contradict(word, dp, 2f)
        return true
    }

    /** R60: one lesson for [JudgeTrust] from the glide [j] records: the person settled on [word]. True when the weights moved. Executor thread. */
    private fun teachTrust(j: JudgeTrust.Judged?, word: String, weight: Float): Boolean {
        if (j == null) return false
        val t = personal.trust; val before = t.lessons; val was = t.inUse
        t.teach(j, word, weight)
        if (t.lessons == before && t.inUse == was) return false
        stats.onTrust(t.prior, t.net, t.lessons, t.inUse); personalDirty = true
        return true
    }

    /** The glided word was deleted (Backspace right after the glide): its shape waits for the word that is typed instead ([retyped], or the next glide that is kept). */
    /** ... or, R65-2, a glided word further back was erased: [serial] is the decode that gave it (0: the last one). */
    fun glideDeleted(guess: String?, serial: Int = 0) { executor.execute { val p = if (serial > 0) pastOf(serial) else null; deletedPrint = if (serial > 0) p?.print else lastPrint; deletedGuess = guess; deletedJudged = if (serial > 0) p?.judged else past.lastOrNull()?.judged } }

    /** R65-3: the deleted word was put back: its glide waits for no other word. */
    fun glideRestored() { executor.execute { deletedPrint = null; deletedGuess = null; deletedJudged = null } }

    /** R65-3: the keyboard knows [word] (its list, the person's own words, or what they have written before). Table look-ups only, any thread. */
    fun knows(word: String): Boolean { val w = word.lowercase(); return (main?.idOf(w) ?: -1) >= 0 || (userLex?.idOf(w) ?: -1) >= 0 || personal.weightOf(w) > 0f }

    /** [word] was typed letter by letter after a glided word was deleted: if the deleted glide could have meant it, its shape is remembered for it (the person corrected the keyboard's guess). */
    fun retyped(word: String) {
        executor.execute {
            val taught = teachTrust(deletedJudged, word, 1f); deletedJudged = null
            val guess = deletedGuess
            val fits = shapeOfDeleted(word, deletedPrint); deletedPrint = null; deletedGuess = null
            if (fits && guess != null && !guess.equals(word, ignoreCase = true)) {
                // the keyboard guessed [guess], the glide fits [word] and the person typed it instead: the same correction a new glide after a deletion records (GlideLearning), at the same weight
                ensureDictionary()
                val known = (main?.idOf(word) ?: -1) >= 0 || (userLex?.idOf(word) ?: -1) >= 0
                if (known && !dictionary.isBlocked(word)) { ensurePersonal(); personal.addConfusion(guess, word, 0.5f) }
            }
            if (fits || taught) {
                personalDirty = true
                stats.onLearned(personal.wordCount, personal.pairCount, personal.confusionCount, personal.tripleCount, personal.patterns.patternCount, personal.patterns.wordCount)
                if (System.nanoTime() / 1_000_000 - lastSaveAt > SAVE_EVERY_MS) saveNow()
            }
        }
    }

    /** What the keyboard has learned, as the text of the export file (see [LearnedExport]), for the Settings export: it is built on the executor's thread and handed to [done] there. [habit] null = the thumb habit the engine holds now. */
    fun exportText(habit: FloatArray?, own: UserWords?, done: (String) -> Unit) {
        executor.execute { ensurePersonal(); done(LearnedExport.write(personal, habit ?: (floatArrayOf(bx, by) + (touchSaved ?: FloatArray(0))), own)) }
    }

    /**
     * An export file was picked (Settings > Import): its words, pairs, corrections and shapes are ADDED to what is learned ([replace] false) or replace it, and the thumb habit and own words come along. [done] gets
     * a one-line description of what was read, or null when the text is not an export of this keyboard. Runs on the executor's thread.
     */
    fun importText(text: String, replace: Boolean, own: UserWords, habit: (FloatArray) -> Unit, done: (LearnedExport.Summary?) -> Unit) {
        executor.execute {
            var failure: Throwable? = null
            val sum = try { importNow(text, replace, own, habit) } catch (e: Throwable) { failure = e; null }
            done(sum)                                          // (R69: always, once: the screen that asked waits for it)
            failure?.let { throw it }
        }
    }

    private fun importNow(text: String, replace: Boolean, own: UserWords, habit: (FloatArray) -> Unit): LearnedExport.Summary? {
        val parsed = LearnedExport.read(text) ?: return null
        ensurePersonal()
        if (replace) personal.clear()
        personal.mergeFrom(parsed.model)
        for ((w, n) in parsed.ownWords) { val had = own.count(w); if (n > had) own.add(w, n - had) }          // (R69: the larger count wins, as in the other tables)
        // the thumb habit of a file is taken only while this keyboard has not learned one of its own (what it learned here is newer than any file)
        if (parsed.touch != null && touchSaved == null) { touchSaved = parsed.touch; decoder?.field?.fromArray(parsed.touch); habit(floatArrayOf(bx, by) + parsed.touch) }
        if (parsed.habit != null && Math.abs(bx) + Math.abs(by) < 0.01f) { bx = parsed.habit[0]; by = parsed.habit[1]; habitX = bx; habitY = by; decoder?.let { it.biasX = bx; it.biasY = by }; habit(floatArrayOf(bx, by) + (touchSaved ?: FloatArray(0))); keys?.let { stats.onHabit(bx * it.pitchDp, by * it.pitchDp) } }
        decoder?.let { publishHabit(it) }
        setOwn(own)
        personalDirty = true
        stats.onLearned(personal.wordCount, personal.pairCount, personal.confusionCount, personal.tripleCount, personal.patterns.patternCount, personal.patterns.wordCount)
        saveNow()
        return parsed.summary
    }

    /** Writes the learned table if anything changed (the keyboard closing, the browser stopping). */
    fun saveLearned() { executor.execute { saveNow() } }

    private fun saveNow() {
        if (!personalDirty) return
        personalDirty = false
        lastSaveAt = System.nanoTime() / 1_000_000
        try { savePersonal(personal.serialize()) } catch (e: Throwable) { personalDirty = true; note("learned words not saved: ${e.javaClass.simpleName}") }       // (R66: out of memory too: the next lesson, or the keyboard closing, tries again)
    }

    /** R69: the file handed out by the last save could not be written (a full disk): the lessons count as unsaved again, so the next one, or the keyboard closing, tries again. Any thread. */
    fun personalSaveFailed() { executor.execute { personalDirty = true; note("learned words not written: tried again later") } }

    /** Settings > "Forget what the keyboard learned": the own words, the pairs and the thumb habit are gone. */
    fun forgetAll(done: () -> Unit = {}) {
        executor.execute {
            personalLoaded = true; personal.clear(); personalDirty = false; lastPrint = null; deletedPrint = null; deletedGuess = null; stats.onLearned(0, 0, 0, 0)
            deletedJudged = null; past.clear(); shadows = emptyList()                                  // (R69: a lesson that comes late has no glide of before to learn from)
            userLex = null; bx = 0f; by = 0f; habitX = 0f; habitY = 0f
            decoder?.let { it.biasX = 0f; it.biasY = 0f; it.field.clear(); publishHabit(it) }
            touchSaved = null
            stats.onHabit(0f, 0f)
            try { savePersonal("") } catch (e: Exception) { /* nothing left to save */ }
            done()
            ensureDictionary(); rebuildUserLexicon()                        // R69: the words of My dictionary stay glideable (the own words are gone by now: [done] cleared them)
        }
    }

    /** The largest move the learned touch plane makes at any corner of the letter keys, in dp (Diagnostics). */
    private fun reportPlane(d: GlideDecoder) {
        val k = keys ?: return
        val o = FloatArray(2); var m = 0f
        for (u in floatArrayOf(0f, 1f)) for (v in floatArrayOf(0f, 1f)) { d.field.at(u, v, o); m = Math.max(m, Math.hypot(o[0].toDouble(), o[1].toDouble()).toFloat()) }
        stats.onPlane(m * k.pitchDp)
    }

    /**
     * R27a: forget only WHERE THE THUMB LANDS (the single shift and the touch plane), keep every word, pair and correction. For a keyboard that misreads a clear glide in a systematic way: if that was learned
     * from words it got wrong, this takes it away. [habit] stores the cleared habit; [done] is called on the engine's thread.
     */
    fun forgetThumb(habit: (FloatArray) -> Unit, done: () -> Unit = {}) {
        executor.execute {
            bx = 0f; by = 0f; habitX = 0f; habitY = 0f
            decoder?.let { it.biasX = 0f; it.biasY = 0f; it.field.clear(); reportPlane(it); publishHabit(it) }
            touchSaved = null
            stats.onHabit(0f, 0f)
            habit(floatArrayOf(0f, 0f))
            done()
        }
    }

    /** The person kept [word] (the best candidate: the decoder learns where their finger lands. [habit] gets the new habit in pitches. */
    fun accepted(word: String, serial: Int = 0, habit: (FloatArray) -> Unit) {
        executor.execute {
            val d = decoder ?: return@execute
            val m = main ?: return@execute
            val u = userLex
            val lex: GlideLexicon; val id: Int
            val mi = m.idOf(word)
            if (mi >= 0) { lex = m; id = mi } else { val ui = u?.idOf(word) ?: -1; if (ui < 0 || u == null) return@execute; lex = u; id = ui }
            // R48: measured on the path of the glide that gave this word (a later glide may have been decoded since). The habit as it is NOW is taken off that path, so a second lesson from the same glide only adds what is left.
            val own = pastOf(serial)
            if (serial > 0 && own == null) return@execute      // that glide is no longer remembered: the decoder's path is a later glide's, the thumb must not learn from it
            if (own != null && !d.restorePath(own.xs, own.ys, own.count)) return@execute
            d.learnFrom(lex, id)
            if (own != null) past.lastOrNull()?.let { d.restorePath(it.xs, it.ys, it.count) }          // the working state is the newest glide's again (the glide training's teach() relies on that)
            thumbMoved(d, habit)
        }
    }

    /** The decoder's thumb habit (and touch plane) just changed: it is kept here, shown in Diagnostics and handed to [habit] to be saved. Executor thread. */
    private fun thumbMoved(d: GlideDecoder, habit: (FloatArray) -> Unit) {
        bx = d.biasX; by = d.biasY; habitX = bx; habitY = by
        val k = keys
        if (k != null) stats.onHabit(bx * k.pitchDp, by * k.pitchDp)
        val t = d.field.toArray(); touchSaved = t
        publishHabit(d)
        reportPlane(d)
        habit(floatArrayOf(bx, by) + t)
    }

    /**
     * R36 (the Glide training screen): the glide that was just decoded (decode number [serial]) was made for [word], a word the person was ASKED to glide, and the keyboard put [guessed] first (null: nothing). Everything
     * about the hand is learned from it at once ([GlideTeaching]): where the thumb lands, this word's shape, what it was mistaken for. The word counts, pairs and triples are NOT touched (a training text is not what
     * the person writes). Nothing happens when a later glide has been decoded since (the decoder's state would belong to that one), or the word is not in the list. [habit] gets the new thumb habit to be saved;
     * [done] says whether anything was learned. Runs on the engine's thread.
     */
    fun teach(word: String, guessed: String?, serial: Int, habit: (FloatArray) -> Unit, done: (GlideTeaching.Lesson?) -> Unit = {}) {
        executor.execute {
            val lesson = try { teachNow(word.lowercase(), guessed?.lowercase(), serial, habit) } catch (e: Exception) { null }
            done(lesson)
        }
    }

    private fun teachNow(word: String, guessed: String?, serialNo: Int, habit: (FloatArray) -> Unit): GlideTeaching.Lesson? {
        val d = decoder ?: return null
        val m = main ?: return null
        if (serialNo != serial) return null                                                     // a later glide was decoded since: the decoder's path is that one's
        ensurePersonal(); ensureDictionary()
        if (dictionary.isBlocked(word)) return null                                             // a word the person removed is not taught again
        val u = userLex
        var lex: GlideLexicon? = null; var id = -1
        val mi = m.idOf(word)
        if (mi >= 0) { lex = m; id = mi } else { val ui = u?.idOf(word) ?: -1; if (u != null && ui >= 0) { lex = u; id = ui } }
        if (lex == null) return null                                                            // a word the list lacks cannot be put among a glide's guesses: nothing to teach
        val lesson = GlideTeaching.teach(d, lex, id, personal, keys, word, guessed, lastPrint, keys?.let { GlideTeaching.Parts.forPitchDp(it.pitchDp) } ?: GlideTeaching.Parts())
        if (lesson.thumb) thumbMoved(d, habit)
        if (lesson.any) {
            personalDirty = true
            stats.onTaught(lesson)
            stats.onLearned(personal.wordCount, personal.pairCount, personal.confusionCount, personal.tripleCount, personal.patterns.patternCount, personal.patterns.wordCount)
            if (System.nanoTime() / 1_000_000 - lastSaveAt > SAVE_EVERY_MS) saveNow()
        } else if (lesson.wild) stats.onTaught(lesson)
        return lesson
    }

    companion object {
        /** R33: the list's own ln of a word at or below which a kept glide teaches only [KEEP_MIN] of a normal lesson, and at or above which all of it (linear in between): ave -11.2 and fur -11.3 get 0.1, access -8.9 about 0.87. */
        const val KEEP_LOW = -11.5f
        const val KEEP_HIGH = -8.5f
        const val KEEP_MIN = 0.1f
        /** While typing, the learned words are written at most this often (R69: was 10 s; the whole table is made into text each time, and the keyboard closing or a box being left saves at once). */
        private const val SAVE_EVERY_MS = 60_000L
        /** R48: how many recent glides keep their path and shape for a late lesson (R65-2: a word is learned [GlideSession.HOLD] glides later, and glides that gave no word or were deleted count here too). */
        private const val PAST_KEPT = 12
        /** R53: how many times the language model is tried when too little memory was free (each try is one look at the heap; the read itself only when there is room). */
        private const val CONTEXT_TRIES = 3
        /** The engine is asked for this many more guesses than are shown, so that removing the words the person blocked still leaves a full strip. */
        private const val EXTRA_FOR_BLOCKED = 4
        /** R30: how many of the shipped decoder's words the shape network may re-rank (measured with 40: the right word is among them in 97 % of real swipes). */
        private const val SHAPE_POOL = 40
        /** R30: a pass of the network slower than this (ms) three glides in a row switches it off for the run: a keyboard that is slow to answer is worse than one that is a little less exact. */
        private const val SHAPE_BUDGET_MS = 700L
        /** A deleted glide can have meant the word typed in its place when the straight line through that word's letters is within this many key units of it (a careful glide is about 0.3 away, a sloppy one 0.6 to 0.9, another word more than 1.3). */
        const val FIT_D = 1.15f
    }
}
