package app.kestrel.tools

import app.kestrel.core.input.glide.ContextModelFile
import app.kestrel.core.input.glide.LexiconFile
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream
import kotlin.system.exitProcess

/**
 * R42-5 (owner 2026-12-01: "File size doesn't matter. Make the apk big if it improves prediction"): turns an ARPA word language model into the keyboard's context model file.
 *
 *   gradlew :tools:glideContext --args="--arpa lm_mobile_word_3gram_small.arpa.gz --base ime/src/main/assets/glide/en.klx --out ime/src/main/assets/glide/en.klm"
 *
 * --arpa FILE   an ARPA text model, gzip or plain (the Vertanen and Kristensson 2019 "64k words, 3-gram" mobile-text models, CC BY 4.0, digitalcommons.mtu.edu/mobiletext/2)
 * --base FILE   the compiled word list (en.klx): the model is aligned to ITS word ids; model words that are not in it are dropped, words of the list the model lacks stay unknown to it
 * --frequency-unigram   where the model backs off to the unigram use the list's word frequency (renormalised over the words the model knows) instead of the model's own Kneser-Ney continuation unigram (R42-5)
 * --out FILE    the model file ("KLM1", read by ContextModelFile.read with the list's size as the check)
 * The ARPA file is read, never copied: it is not part of the repository (public repo, 40 MB); only the compact file made from it is (a word list asset like en.klx).
 */
fun main(args: Array<String>) {
    var arpa: String? = null; var base: String? = null; var out: String? = null; var shipped = false
    var i = 0
    while (i < args.size) {
        when (args[i]) { "--arpa" -> arpa = args[++i]; "--base" -> base = args[++i]; "--out" -> out = args[++i]; "--frequency-unigram" -> shipped = true; else -> { System.err.println("unknown argument ${args[i]}"); exitProcess(2) } }
        i++
    }
    if (arpa == null || base == null || out == null) { System.err.println("usage: --arpa FILE --base en.klx --out en.klm"); exitProcess(2) }
    val lex = LexiconFile.read(File(base).readBytes())
    val index = HashMap<String, Int>(lex.size * 2)
    for (id in 0 until lex.size) index.putIfAbsent(lex.text(id), id)          // (the model's words are lowercase letters and apostrophes, exactly the list's own text)
    val raw = FileInputStream(arpa).buffered(1 shl 16)
    val stream = if (arpa.endsWith(".gz")) GZIPInputStream(raw, 1 shl 16) else raw
    val t0 = System.nanoTime()
    val model = BufferedReader(InputStreamReader(stream, Charsets.UTF_8), 1 shl 16).use { r -> ContextModelFile.fromArpa(r, lex.size, { index[it] ?: -1 }, if (shipped) { id -> lex.logProb(id) } else null) }
    File(out).outputStream().use { ContextModelFile.write(model, it) }
    var known = 0; for (id in 0 until lex.size) if (model.known(id)) known++
    println("context model: ${lex.size} list words, ${known} known to the model, ${model.bigramCount} bigrams, ${model.trigramCount} trigrams -> $out (${File(out).length() / 1_000_000.0} MB, %.1f s)".format((System.nanoTime() - t0) / 1e9))
}
