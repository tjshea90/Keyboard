#!/usr/bin/env python3
"""arpa_eval.py - R42-5: how well does a word-level ARPA language model (Vertanen and Kristensson mobile-text model, CC BY 4.0) predict the everyday sentences of
core/src/test/.../EvalCorpus.kt, against the keyboard's own context score? Reads the files R42ProbeTest.dumpEvalLogProbs writes:

    python3 -I tools/glide/arpa_eval.py --arpa /tmp/x/lm_small.arpa.gz --prefix /tmp/x/eval_base [--prefix /tmp/x/eval_cand ...]

Prints the mean ln probability per word (higher is better) over the words at position 2 or later (the keyboard has no sentence-start model in this score) that BOTH the model's 64K
vocabulary and the keyboard's list know, for: the keyboard's score(s), the model as a bigram model, the model as a trigram model, and the two mixed. ARPA back-off is done as written in the
format: P(w|a b) = listed trigram, else bow(a b) * P(w|b); P(w|b) = listed bigram, else bow(b) * P(w).
"""
import argparse, gzip, math

LN10 = math.log(10.0)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--arpa", required=True)
    ap.add_argument("--prefix", action="append", default=[])
    ap.add_argument("--sentences", help="one sentence per line (tools/glide/everyday_sentences.txt): model-only mode, no keyboard score")
    a = ap.parse_args()
    if not a.prefix and not a.sentences: ap.error("give --prefix (with the keyboard's score) or --sentences (the model alone)")
    sents = [l.split() for l in open(a.sentences if a.sentences else a.prefix[0] + ".sentences", encoding="utf-8").read().splitlines() if l.strip()]
    need1, need2, need3 = set(["<s>", "<unk>"]), set(), set()
    for s in sents:
        t = ["<s>"] + s
        for w in s: need1.add(w)
        for i in range(1, len(t)):
            need2.add((t[i - 1], t[i]))
            if i >= 2: need2.add((t[i - 2], t[i - 1])); need3.add((t[i - 2], t[i - 1], t[i]))
    u, b, c = {}, {}, {}
    sec = 0
    with gzip.open(a.arpa, "rt", encoding="utf-8", errors="replace") as f:
        for line in f:
            line = line.rstrip("\n")
            if line.startswith("\\"):
                sec = 1 if line.startswith("\\1-") else 2 if line.startswith("\\2-") else 3 if line.startswith("\\3-") else 0
                continue
            p = line.split("\t")
            if sec == 0 or len(p) < 2: continue
            w = p[1].split(" ")
            try:
                lp = float(p[0]); bow = float(p[2]) if len(p) > 2 else 0.0
            except ValueError: continue
            if sec == 1 and w[0] in need1: u[w[0]] = (lp, bow)
            elif sec == 2 and (w[0], w[1]) in need2: b[(w[0], w[1])] = (lp, bow)
            elif sec == 3 and len(w) == 3 and (w[0], w[1], w[2]) in need3: c[(w[0], w[1], w[2])] = (lp, 0.0)
    def uni(w): return u.get(w, u["<unk>"])
    def p2(x, w):                         # log10 P(w | x)
        if (x, w) in b: return b[(x, w)][0]
        return uni(x)[1] + uni(w)[0]
    def p3(x, y, w):                      # log10 P(w | x y)
        if (x, y, w) in c: return c[(x, y, w)][0]
        return (b[(x, y)][1] if (x, y) in b else 0.0) + p2(y, w)
    rows = []                              # (sentence, position, word, ln bigram, ln trigram)
    for si, s in enumerate(sents):
        t = ["<s>"] + s
        for i in range(1, len(t)):
            if t[i] not in u: continue
            rows.append((si, i - 1, t[i], p2(t[i - 1], t[i]) * LN10, p3(t[i - 2], t[i - 1], t[i]) * LN10 if i >= 2 else p2(t[i - 1], t[i]) * LN10))
    if a.sentences:                        # the model alone: every word of position 2 or later that its vocabulary knows
        sel = [r for r in rows if r[1] >= 1]
        n = len(sel)
        print("%s: %d words known to the model; mean ln p per word: model bigram %.4f | model trigram %.4f" % (a.arpa.split("/")[-1], n, sum(r[3] for r in sel) / n, sum(r[4] for r in sel) / n))
    for pre in a.prefix:
        ours = {}
        for line in open(pre + ".ours.tsv", encoding="utf-8"):
            si, pos, w, lp = line.rstrip("\n").split("\t"); ours[(int(si), int(pos))] = (w, float(lp))
        sel = [r for r in rows if r[1] >= 1 and (r[0], r[1]) in ours and ours[(r[0], r[1])][1] > -29.0]
        n = len(sel)
        mo = sum(ours[(r[0], r[1])][1] for r in sel) / n
        mb = sum(r[3] for r in sel) / n
        mt = sum(r[4] for r in sel) / n
        # an even mixture of probabilities (not of logs)
        mx = sum(math.log(0.5 * math.exp(ours[(r[0], r[1])][1]) + 0.5 * math.exp(r[4])) for r in sel) / n
        for lam in (0.6, 0.7, 0.8, 0.9, 1.0):
            m = sum(math.log((1 - lam) * math.exp(ours[(r[0], r[1])][1]) + lam * math.exp(r[4])) for r in sel) / n
            print("    keyboard (1-w) + model trigram (w): w=%.1f -> %.3f" % (lam, m))
        print("%s: %d words known to both; mean ln p per word: keyboard %.3f | model bigram %.3f | model trigram %.3f | 50/50 keyboard + model trigram %.3f" % (pre.split("/")[-1], n, mo, mb, mt, mx))

if __name__ == "__main__":
    main()
