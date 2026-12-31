package app.kestrel.core.input.glide

/**
 * What the strip offers while the person TAPS (N4, owner: "include word suggestions even if i don't glide type"): [words] best first (completions of the letters typed so far, fixes of a typo, or,
 * when nothing is being typed, the likely next words), [typedKnown] (the letters typed are a word the keyboard or the person knows), and [autoCorrect], the one word that a space may put in the place of
 * the typed one (null almost always: only a typo nobody could mean otherwise, see [Suggester.AUTO_MARGIN]).
 */
class Suggestions(val words: List<String>, val typedKnown: Boolean, val autoCorrect: String?, val typed: String) {
    companion object { val NONE = Suggestions(emptyList(), true, null, "") }
}

/**
 * The language side of tap typing (plan 8): one pure function over the shipped word list and what this person has learned, so it is tested without a device and runs on the engine's thread.
 * The score of a word is the same blend the glide decoder uses (how common it is, plus the person's own use and recent use, mixed with how likely it is after the last one or two words), so what
 * the keyboard learns from typing makes glides better and the other way round. A typo fix pays a price in nats that depends on the kind of slip (swapped letters are cheapest, then a neighbouring
 * key, then a missing or extra letter) and that a correction the person made before lowers.
 */
object Suggester {
    /** How much of the probability comes from the word before (the decoder uses 0.4; a suggestion has no finger to lean on, so the context counts for more). */
    const val CONTEXT_MIX = 0.75
    const val SWAP = 1.8f
    const val NEIGHBOUR = 2.2f
    const val MISSING = 2.8f
    const val EXTRA = 2.8f
    /** A letter left out or put in that the word has next to it already (adress, realy, tomorow, occurrred): the slip people make most, so it costs less than other missing or extra letters. */
    const val MISSING_DOUBLE = 2.1f
    const val EXTRA_DOUBLE = 2.1f
    const val FAR = 4.2f
    /** A fix is applied by a space only when it beats the next best word by this many nats (about 2.7 times as likely). */
    const val AUTO_MARGIN = 1.0f
    /** A contraction replaces a real word spelled the same only when it is this many nats (about 20 times) more likely. */
    const val CONTRACTION_MARGIN = 3.0f
    /** Words the person used this many times are theirs: never "corrected". */
    const val OWN_WORD_USES = 2f
    private const val POOL = 48
    /** A rare word (see [Rarity]) loses this many nats per nat its probability is below the rarity floor, so a completion, a next word or a typo fix is never a rare word while a common one fits; a word the person uses has the mass of its own use added first and so is not rare. */
    const val RARE_W = 0.7f
    /** A typed word this improbable (ln) is not trusted as "known" on its own: a one-slip fix that is far more likely may replace it (still needs the usual margin; Backspace puts it back). Words the person typed twice or more are theirs. */
    const val DEEP_TAIL = -16f

    private class Cand(val text: String, val lower: String, var score: Float, var fix: Boolean, var bonus: Float)

    /** [fixesOnly]: only the typo fixes of the word, not the longer words that start with it (what [Alternatives] asks for a word that is already complete). */
    fun suggest(main: BinaryLexicon, personal: PersonalModel?, keys: GlideKeys?, typed: String, prev: String?, prev2: String?, limit: Int = 3, fixesOnly: Boolean = false): Suggestions {
        val t = typed.lowercase()
        if (t.isEmpty()) return nextWords(main, personal, prev, prev2, limit)
        if (!t.all { it in 'a'..'z' || it == '\'' } || t.startsWith("'")) return Suggestions(emptyList(), true, null, typed)
        val pm = personal?.takeIf { !it.isEmpty }
        val total = main.totalCount
        val prevId = if (prev.isNullOrEmpty()) -1 else main.idOf(prev)
        val cx = ctx(main, pm, prev, prev2)                                                     // R55: the words before, looked up once (not again for every candidate)
        val found = HashMap<String, Cand>()
        fun offer(text: String, score: Float, fix: Boolean, bonus: Float = 0f) {
            val l = text.lowercase()
            val old = found[l]
            if (old == null) found[l] = Cand(text, l, score, fix, bonus)
            else if (score > old.score) { old.score = score; old.fix = old.fix || fix; old.bonus = maxOf(old.bonus, bonus) }      // (R69: the marks go with the better score: a learned fix lost them to an earlier offer of the same word)
        }

        // 1. completions: the most common words that start with the letters typed (a short list is enough: the person's own words are added below)
        val range = if (fixesOnly) IntRange.EMPTY else main.prefixIds(t)
        val topIds = IntArray(POOL); val topLp = FloatArray(POOL) { -Float.MAX_VALUE }; var minAt = 0
        for (id in range) {
            val lp = main.logProb(id)
            if (lp > topLp[minAt]) {
                topLp[minAt] = lp; topIds[minAt] = id
                minAt = 0; for (i in 1 until POOL) if (topLp[i] < topLp[minAt]) minAt = i
            }
        }
        for (i in 0 until POOL) if (topLp[i] > -Float.MAX_VALUE) { val id = topIds[i]; offer(main.text(id), logP(main, pm, id, null, prevId, prev, prev2, total, cx), false) }
        // the words that follow the one before and start with these letters (a pair the shipped list knows can be rarer than the top of the list)
        if (prevId >= 0) for (id in main.successors(prevId)) if (id in range) offer(main.text(id), logP(main, pm, id, null, prevId, prev, prev2, total, cx), false)
        // R42-5: what the language model expects after the last two words and that starts with these letters (a word the top of the list lacks can be the likely one here)
        val cmx = main.context
        if (cmx != null && !prev.isNullOrEmpty() && !fixesOnly) {
            val ids = IntArray(FOLLOW_POOL); val lns = FloatArray(FOLLOW_POOL)
            val k = cmx.topFollowers(cx.c2, cx.c1, FOLLOW_POOL, ids, lns)
            for (j in 0 until k) if (ids[j] in range) offer(main.text(ids[j]), logP(main, pm, ids[j], null, prevId, prev, prev2, total, cx), false)
        }

        // 2. the person's own words with these letters (also those the shipped list lacks)
        if (pm != null && !fixesOnly) for (w in pm.completions(t, 12, 1f)) {
            val id = main.idOf(w).takeIf { it >= 0 && main.text(it).lowercase() == w } ?: -1
            val knownToMain = id >= 0
            if (!knownToMain && pm.weightOf(w) < OWN_WORD_USES) continue   // a word typed once that nobody knows may be a slip
            offer(if (knownToMain) main.text(id) else w, logP(main, pm, id, w, prevId, prev, prev2, total, cx), false)
        }

        // 3. typo fixes: one slip away (needs two letters; the keys' positions say which slips are likely)
        val letters = t.all { it in 'a'..'z' }
        if (t.length >= 2 && letters) for (v in variants(t, keys)) {
            val id = main.idOf(v.text)
            if (id < 0) continue
            val shown = main.text(id)
            if (shown.lowercase() == t) continue
            val conf = pm?.confusionWeight(t, shown.lowercase()) ?: 0f
            val bonus = if (conf > 0f) Math.min(2.5f, 1.2f * Math.log(1.0 + conf).toFloat()) else 0f
            offer(shown, logP(main, pm, id, null, prevId, prev, prev2, total, cx) - v.cost + bonus, true, bonus)
        }
        // what the person corrected this exact string to before, even when it is further away than one slip
        if (pm != null) for ((w, c) in pm.correctionsOf(t)) {
            val id = main.idOf(w).takeIf { it >= 0 && main.text(it).lowercase() == w } ?: -1
            val bonus = Math.min(2.5f, 1.2f * Math.log(1.0 + c).toFloat())
            offer(if (id >= 0) main.text(id) else w, logP(main, pm, id, w, prevId, prev, prev2, total, cx) - FAR + bonus, true, bonus)
        }

        val exactId = main.idOf(t)
        val mainKnows = exactId >= 0 && main.text(exactId).lowercase() == t && (main.logProb(exactId) >= DEEP_TAIL || (pm?.weightOf(t) ?: 0f) > 0f)
        val own = pm?.weightOf(t) ?: 0f
        val typedKnown = mainKnows || own >= OWN_WORD_USES
        val ranked = found.values.sortedByDescending { it.score }.let { r -> if (fixesOnly) r.filter { it.fix } else r }
        var auto: String? = null
        // the same letters WITH an apostrophe ("dont" -> "don't", "im" -> "I'm", "cant" -> "can't"): people mean the contraction. A real word that happens to be spelled the same ("ill", "were") is only changed when the
        // contraction is about twenty times as likely; one Backspace puts the typed word back and the keyboard never changes it again.
        if (letters) {
            val contraction = ranked.firstOrNull { it.lower != t && it.lower.replace("'", "") == t }
            if (contraction != null) {
                val own = ranked.firstOrNull { it.lower == t }?.score
                if (own == null || contraction.score >= own + CONTRACTION_MARGIN) auto = contraction.text
            }
        }
        if (auto == null && !typedKnown && t.length >= 3 && ranked.isNotEmpty()) {
            val best = ranked[0]
            val margin = best.score - (ranked.getOrNull(1)?.score ?: -1e9f)
            if (best.fix && (margin >= AUTO_MARGIN + (pm?.autoMarginShift() ?: 0f) || best.bonus >= 1.5f)) auto = best.text
        }
        return Suggestions(ranked.take(limit).map { dress(it.text, typed, pm, prev) }, typedKnown, auto?.let { dress(it, typed, pm, prev) }, typed)
    }

    /** What may come next when nothing is being typed: the words the person wrote after the last one or two words, then what the shipped list says follows the last word. */
    fun nextWords(main: BinaryLexicon, personal: PersonalModel?, prev: String?, prev2: String?, limit: Int): Suggestions {
        val pm = personal?.takeIf { !it.isEmpty }
        val total = main.totalCount
        val out = HashMap<String, Float>()
        val shown = HashMap<String, String>()
        if (prev == null) {
            // the start of a sentence: what THIS person begins sentences with (R18d), then the words they use most, else the usual few
            if (pm != null) for ((w, share) in pm.startWords(6)) {
                val id = main.idOf(w).takeIf { it >= 0 && main.text(it).lowercase() == w } ?: -1
                if (id < 0 && pm.weightOf(w) < OWN_WORD_USES && w.length > 1) continue
                out[w] = Math.log(share.toDouble()).toFloat() + START_BONUS; shown[w] = if (id >= 0) main.text(id) else w
            }
            for (w in (pm?.topWords(6) ?: emptyList())) { if (w in out) continue; val id = main.idOf(w); out[w] = logP(main, pm, id.takeIf { it >= 0 && main.text(it).lowercase() == w } ?: -1, w, -1, null, null, total, Ctx.NONE); shown[w] = w }
            for (w in STARTERS) if (w.lowercase() !in out) { val id = main.idOf(w); if (id >= 0) { out[w.lowercase()] = main.logProb(id) - 1f; shown[w.lowercase()] = main.text(id) } }
            // R42-5: how sentences begin in chat, forums and tweets (the model's sentence-start context)
            main.context?.let { cm ->
                val ids = IntArray(FOLLOW_POOL); val lns = FloatArray(FOLLOW_POOL)
                val k = cm.topFollowers(-1, cm.start, FOLLOW_POOL, ids, lns)
                for (j in 0 until k) { val t = main.text(ids[j]); val l = t.lowercase(); if (l in VULGAR) continue; val old = out[l]; if (old == null || lns[j] > old) out[l] = lns[j]; if (l !in shown) shown[l] = t }
            }
        } else {
            val prevId = main.idOf(prev)
            val cx = ctx(main, pm, prev, prev2)
            if (pm != null) for (w in pm.nextWords(prev, prev2, 10)) {
                val id = main.idOf(w).takeIf { it >= 0 && main.text(it).lowercase() == w } ?: -1
                if (id < 0 && pm.weightOf(w) < OWN_WORD_USES) continue
                out[w] = logP(main, pm, id, w, prevId, prev, prev2, total, cx); shown[w] = if (id >= 0) main.text(id) else w
            }
            main.context?.let { cm ->                       // R42-5: the likely next words by the model (two words of context)
                val ids = IntArray(FOLLOW_POOL); val lns = FloatArray(FOLLOW_POOL)
                val k = if (cx.cm === cm) cm.topFollowers(cx.c2, cx.c1, FOLLOW_POOL, ids, lns)          // R57 (audit R3-02): the ids [ctx] already looked up (the same model; prev is not empty here)
                    else cm.topFollowers(contextId(main, cm, prev2, true), contextId(main, cm, prev, false), FOLLOW_POOL, ids, lns)
                for (j in 0 until k) { val t = main.text(ids[j]); val l = t.lowercase(); if (l in out || (l in VULGAR && (pm?.weightOf(l) ?: 0f) <= 0f)) continue; out[l] = logP(main, pm, ids[j], null, prevId, prev, prev2, total, cx); shown[l] = t }
            }
            if (prevId >= 0) {
                // R57 (audit R3-02): the best 12 straight from the pair table, not every follower sorted (the same 12 in the same order; this sort was most of a next-word lookup)
                val order = IntArray(12)
                val k = main.topSuccessors(prevId, 12, order) { val t = main.text(it).lowercase(); t !in VULGAR || (pm?.weightOf(t) ?: 0f) > 0f }
                for (q in 0 until k) { val id = order[q]; val w = main.text(id).lowercase(); if (w !in out) { out[w] = logP(main, pm, id, null, prevId, prev, prev2, total, cx); shown[w] = main.text(id) } }
            }
        }
        val words = out.entries.sortedByDescending { it.value }.take(limit).map { dress(shown[it.key] ?: it.key, "", pm, prev) }
        return Suggestions(words, true, null, "")
    }

    private val STARTERS = listOf("I", "The", "I'm", "It", "We")
    /** A start the person made often (a share of 5 % of their sentences) scores about -2.5: ahead of the usual few ([STARTERS], about -4) and the words they merely use a lot. */
    private const val START_BONUS = 0.5f

    /**
     * The vulgar words and slurs the strip never OFFERS on its own as the next word ("pink" -> "pussy" came from the book pairs). The person can still type them, glide them and pick them out of the letters
     * they typed, and a word they use themselves (the personal model has it) is theirs: this only keeps a family tablet from suggesting one out of nowhere.
     */
    val VULGAR: Set<String> = setOf(
        "fuck", "fucks", "fucked", "fucker", "fuckers", "fucking", "motherfucker", "shit", "shits", "shitty", "bullshit", "bitch", "bitches", "cunt", "cunts", "whore", "whores", "slut", "sluts",
        "nigger", "niggers", "nigga", "niggas", "faggot", "faggots", "fag", "fags", "retard", "retarded", "retards", "bastard", "bastards", "dick", "dicks", "cock", "cocks", "pussy", "pussies",
        "asshole", "assholes", "piss", "pissed", "tits", "titties", "boobs", "cum", "cumming", "blowjob", "handjob", "porn", "slutty",
    )

    /** ln P(word | the words before it) as the strip scores it: the word's share on the shipped list, the person's own and recent use, the pair and triple with the words before, minus the price of a rare word. [word] is lowercase. */
    fun contextLogP(main: BinaryLexicon, personal: PersonalModel?, word: String, prev: String?, prev2: String?): Float {
        val pm = personal?.takeIf { !it.isEmpty }
        val id = main.idOf(word).takeIf { it >= 0 && main.text(it).lowercase() == word } ?: -1
        val prevId = if (prev.isNullOrEmpty()) -1 else main.idOf(prev)
        return logP(main, pm, id, if (id < 0) word else null, prevId, prev, prev2, main.totalCount, ctx(main, pm, prev, prev2))
    }

    /**
     * R57 (audit R3-08): [contextLogP] for many words after the same [prev] / [prev2] (the other words for a tapped word): the words before are looked up once for all of them, not once per word.
     * The same number for each word as [contextLogP] while the person's model does not change in between.
     */
    fun contextScorer(main: BinaryLexicon, personal: PersonalModel?, prev: String?, prev2: String?): (String) -> Float {
        val pm = personal?.takeIf { !it.isEmpty }
        val prevId = if (prev.isNullOrEmpty()) -1 else main.idOf(prev)
        val cx = ctx(main, pm, prev, prev2)
        val total = main.totalCount
        return { word -> val id = main.idOf(word).takeIf { it >= 0 && main.text(it).lowercase() == word } ?: -1; logP(main, pm, id, if (id < 0) word else null, prevId, prev, prev2, total, cx) }
    }

    /** ln P(word | the words before): its own share (plus the person's use and recent use), mixed with how likely it is after them. [id] < 0 = not in the shipped list: only what the person wrote counts. */
    private fun logP(main: BinaryLexicon, pm: PersonalModel?, id: Int, own: String?, prevId: Int, prev: String?, prev2: String?, total: Double, cx: Ctx): Float {
        val text = (if (id >= 0) main.text(id) else own ?: return -30f).lowercase()
        var pu = if (id >= 0) Math.exp(main.logProb(id).toDouble()) else 0.0
        val puPersonal = if (pm != null) pm.unigramMass(text, total) + pm.recentMass(text, total) else 0.0
        var pb = 0.0
        var known = false
        if (prevId >= 0 && id >= 0) { known = true; val b = main.bigramLogProb(prevId, id); if (!b.isNaN()) pb = Math.exp(b.toDouble()) }
        // R42-5: where the language model knows the word and a word stands before it, ITS probability (two words of context, back-off) replaces what the shipped list said (the word's share and its pair); what the person
        // wrote stays on top as before, so with nothing learned the score is exactly the model's
        val cm = cx.cm
        if (cm != null && id >= 0 && !prev.isNullOrEmpty() && cm.known(id)) {
            val lmP = Math.exp(cm.lnProb(cx.c2, cx.c1, id).toDouble())
            pu = lmP; pb = lmP; known = true
        }
        pu += puPersonal
        if (pm != null && prev != null) {
            val lam = cx.lam
            if (lam > 0f) { pb = (1.0 - lam) * pb + lam * pm.pairProb(prev, text); known = true }
            if (prev2 != null) { val lt = cx.lt; if (lt > 0f) { pb = (1.0 - lt) * pb + lt * pm.tripleProb(prev2, prev, text); known = true } }
        }
        val p = if (known) (1.0 - CONTEXT_MIX) * pu + CONTEXT_MIX * pb else pu
        if (p <= 0.0) return -30f
        val lp = Math.log(p).toFloat()
        return lp - RARE_W * Rarity.below(lp)
    }

    /** How many next-word candidates the model is asked for. */
    private const val FOLLOW_POOL = 48

    /** The model's context id for the word before: the list's id when the model knows it, -1 when it does not; [second] = the word two back, where nothing there means "the sentence began at the word after it". */
    private fun contextId(main: BinaryLexicon, cm: ContextModel, word: String?, second: Boolean): Int {
        if (word.isNullOrEmpty()) return if (second) cm.start else -1
        val id = main.idOf(word)
        return if (id >= 0 && cm.known(id)) id else -1
    }

    /**
     * R55: what [logP] needs to know about the words before ([prev], [prev2]) that is the same for every candidate of one call: the language model's two context ids and the person's trust in their own pairs
     * after [prev] and triples after [prev2] [prev]. Looked up once per call (each id is a search of the word list, each trust a lock on the person's model and a joined string).
     */
    private class Ctx(val cm: ContextModel?, val c2: Int, val c1: Int, val lam: Float, val lt: Float) { companion object { val NONE = Ctx(null, -1, -1, 0f, 0f) } }

    private fun ctx(main: BinaryLexicon, pm: PersonalModel?, prev: String?, prev2: String?): Ctx {
        val cm = main.context
        val lmCtx = cm != null && !prev.isNullOrEmpty()
        return Ctx(
            cm,                                                                                     // (the model as it was at the start of the call: it is hung on the list once, from another thread)
            if (lmCtx) contextId(main, cm!!, prev2, true) else -1,
            if (lmCtx) contextId(main, cm!!, prev, false) else -1,
            if (pm != null && prev != null) pm.pairWeight(prev) else 0f,
            if (pm != null && prev != null && prev2 != null) pm.tripleWeight(prev2, prev) else 0f,
        )
    }

    private class Variant(val text: String, val cost: Float)

    /** Every string one slip away from [t] with the price of that slip: two letters swapped, a letter beside the right one, a letter left out, a letter too many. */
    private fun variants(t: String, keys: GlideKeys?): List<Variant> {
        // R55: each variant is written into one buffer and made a string once (it used to be two or three substrings joined), and a substitution too unlikely to offer is never built at all (it used to be built
        // and then filtered out). The same variants in the same order (SuggestDigestLab).
        val out = ArrayList<Variant>(t.length * 40)
        val n = t.length
        val src = t.toCharArray(); val buf = CharArray(n + 1)
        for (i in 0 until n - 1) if (src[i] != src[i + 1]) {                                                       // two letters swapped
            System.arraycopy(src, 0, buf, 0, n); buf[i] = src[i + 1]; buf[i + 1] = src[i]
            out.add(Variant(String(buf, 0, n), SWAP))
        }
        for (i in 0 until n) {                                                                                     // one letter too many
            System.arraycopy(src, 0, buf, 0, i); System.arraycopy(src, i + 1, buf, i, n - i - 1)
            out.add(Variant(String(buf, 0, n - 1), if ((i > 0 && src[i - 1] == src[i]) || (i + 1 < n && src[i + 1] == src[i])) EXTRA_DOUBLE else EXTRA))
        }
        for (i in 0..n) {                                                                                          // a letter left out
            System.arraycopy(src, 0, buf, 0, i); System.arraycopy(src, i, buf, i + 1, n - i)
            for (c in 'a'..'z') { buf[i] = c; out.add(Variant(String(buf, 0, n + 1), if ((i > 0 && src[i - 1] == c) || (i < n && src[i] == c)) MISSING_DOUBLE else MISSING)) }
        }
        System.arraycopy(src, 0, buf, 0, n)
        for (i in 0 until n) {                                                                                     // a letter beside the right one (or, in a longer word, any other letter after the first)
            val a = src[i]
            for (c in 'a'..'z') {
                if (c == a) continue
                val cost = if (near(keys, a, c)) NEIGHBOUR else if (n >= 4 && i > 0) FAR else continue
                buf[i] = c; out.add(Variant(String(buf, 0, n), cost))
            }
            buf[i] = a
        }
        return out
    }

    /** True when the keys of [a] and [b] touch (or nearly): the thumb may have meant one and hit the other. */
    private fun near(keys: GlideKeys?, a: Char, b: Char): Boolean {
        if (keys == null || a !in 'a'..'z' || b !in 'a'..'z') return false
        val dx = keys.cx[a - 'a'] - keys.cx[b - 'a']; val dy = keys.cy[a - 'a'] - keys.cy[b - 'a']
        return dx * dx + dy * dy <= 2.25f * keys.pitch * keys.pitch
    }

    /** [shape], and a word that is written with a capital wherever it stands (Monday, Sarah: [CaseBook]) shows with it, unless what was typed already asked for its own capitals. */
    private fun dress(word0: String, typed: String, pm: PersonalModel?, prev: String?): String {
        val s = shape(word0, typed)
        if (s != word0) return s
        val f = CaseBook.form(word0.lowercase(), pm, prev) ?: return s
        return if (f.lowercase() == word0.lowercase()) f else s
    }

    /** The word dressed like what was typed: Capital first letter after a capital, all capitals after capitals. */
    private fun shape(word0: String, typed: String): String {
        val word = if (word0 == "i" || word0.startsWith("i'")) "I" + word0.substring(1) else word0        // "i'm" is always "I'm"
        if (typed.length > 1 && typed.all { it.isUpperCase() || !it.isLetter() } && typed.any { it.isUpperCase() }) return word.uppercase()
        if (typed.firstOrNull()?.isUpperCase() == true) return word.replaceFirstChar { it.uppercase() }
        return word
    }
}
