#!/usr/bin/env python3
"""arpa_pairs.py - turns the bigrams of a word-level ARPA language model into "first second count" lines for
`gradlew :tools:glideLexicon --args="--base en.klx --merge-pairs <this output> ..."` (R42-5).

Made for the Vertanen and Kristensson mobile-text language models (Mining, analyzing, and modeling text written on mobile devices, 2019; CC BY 4.0;
digitalcommons.mtu.edu/mobiletext/2): the "64k words, 3-gram" models are ARPA text files (gzip) of lowercase words trained on 504 M words of forum, Twitter and blog text.
The model file itself is NEVER committed (public repo, 40 MB); this script only reads it. Run:

    python3 -I tools/glide/arpa_pairs.py --arpa /tmp/x/lm_mobile_word_3gram_small.arpa.gz --vocab /tmp/x/vocab.txt --out /tmp/x/pairs.txt --tokens 504e6 --min-count 6

--vocab is the one-word-per-line list of OUR word list (`--dump-vocab` of the compiler): only pairs whose two words are both in it are kept.
An ARPA file has no counts, so a pseudo count is made: count(w1) = 10^logp(w1) * tokens, count(w1 w2) = 10^logp(w1 w2 | w1) * count(w1). --tokens is the size of the training text.
Pairs with a pseudo count below --min-count are dropped (the existing casual pairs use 6). Sentence marks (<s> </s> <unk>) are skipped.
"""
import argparse
import gzip
import sys


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--arpa", required=True)
    ap.add_argument("--vocab", required=True)
    ap.add_argument("--out", required=True)
    ap.add_argument("--tokens", type=float, default=504e6)
    ap.add_argument("--min-count", type=float, default=6.0)
    a = ap.parse_args()

    vocab = set(w.strip() for w in open(a.vocab, encoding="utf-8") if w.strip())
    marks = {"<s>", "</s>", "<unk>"}
    uni = {}            # word -> log10 probability
    section = 0
    n_bi = n_in = n_kept = 0
    out = open(a.out, "w", encoding="utf-8")
    opener = gzip.open if a.arpa.endswith(".gz") else open
    with opener(a.arpa, "rt", encoding="utf-8", errors="replace") as f:
        for line in f:
            line = line.rstrip("\n")
            if line.startswith("\\"):
                if line.startswith("\\1-grams"):
                    section = 1
                elif line.startswith("\\2-grams"):
                    section = 2
                elif line.startswith("\\3-grams") or line.startswith("\\end"):
                    break
                continue
            if not line or section == 0:
                continue
            parts = line.split("\t")
            if section == 1 and len(parts) >= 2:
                try:
                    uni[parts[1]] = float(parts[0])
                except ValueError:
                    pass
            elif section == 2 and len(parts) >= 2:
                n_bi += 1
                words = parts[1].split(" ")
                if len(words) != 2:
                    continue
                w1, w2 = words
                if w1 in marks or w2 in marks or w1 not in vocab or w2 not in vocab or w1 not in uni:
                    continue
                n_in += 1
                try:
                    lp = float(parts[0])
                except ValueError:
                    continue
                c1 = (10.0 ** uni[w1]) * a.tokens
                c12 = (10.0 ** lp) * c1
                if c12 >= a.min_count:
                    out.write("%s %s %d\n" % (w1, w2, round(c12)))
                    n_kept += 1
    out.close()
    sys.stderr.write("unigrams %d (in our list: %d of %d); bigrams read %d, both words in our list %d, kept (pseudo count >= %g) %d\n" % (
        len(uni), sum(1 for w in uni if w in vocab), len(vocab), n_bi, n_in, a.min_count, n_kept))


if __name__ == "__main__":
    main()
