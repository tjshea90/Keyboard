# CHECKPOINT 1486 — read me first, then TASKS.md

**Written:** 2026-12-02T02:22:42Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `7a671e5` (this checkpoint is the commit after it)

## Just done
owner asked: can the 400 MB large model run on the 2 GB tablet? Authors' Table 15: 64k 3-gram perplexity tiny 195.42, small 144.88 (ships), large 133.34 = only 8 % lower (0.083 nats/word vs the 0.92 small gave); measuring it on our own sentences first: tools/glide/everyday_sentences.txt + arpa_eval.py --sentences mode (small model -3.928) + dispatch-only .github/workflows/lm-eval.yml (runner downloads the ~400 MB file by size, scores the sentences)

## Do this next
next: dispatch lm-eval.yml (gh api -X POST repos/tjshea90/Keyboard/actions/workflows/lm-eval.yml/dispatches -f ref=claude/high-effort-task-c2iadv), read its log: if the runner is refused (403) ask the owner to upload the large file the same way as the small one; if it runs compare 'model trigram' with -3.928: a gain below about 0.1 nats = not worth a memory-mapped 350 MB side-loaded model (research/R42 section 10 to write), above 0.2 = design it (mmap of an uncompressed file, side-loaded into the app's files dir via a Settings file picker, repo cannot hold it: GitHub 100 MB limit)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    A  .github/workflows/lm-eval.yml

## Last ten checkpoints
```
  4b0943e ckpt 1481: R42-5 ALL DONE: swoop-v0.7.0-alpha20 RELEASED AND RECORDED (https://github.co
  e71de79 ckpt 1478: alpha20 DISPATCHED: android.yml run 46778466776 (run_number 34) on commit e5a
  e5a1d87 ckpt 1477: gated swoop-v0.7.0-alpha20 (ime code 31) and pushed it: handoff self-test, un
  03de865 ckpt 1475: R42-5 verified on real Android: emulator smoke API 29 (run 46775237987) and A
  35a1794 ckpt 1471: R42-5 ready to ship as alpha20: model asset committed once, memory guard (72 
  55b5a1a ckpt 1465: R42-5: model chosen = frequency-unigram variant (en_freq): real swipes A+B fi
  14c0469 ckpt 1456: R42-5 first measurement WITH the model (KN unigram): strip next word in 3 28.
  9ffdb51 ckpt 1448: R42-5c integration code DONE + 9 tests green: Lexicon.context (ContextModel o
  49e8918 ckpt 1443: R42-5a DONE: ContextModel (back-off trigram LM aligned to our word ids, KLM1 
  3709d0d ckpt 1436: R42-5 DECISION from data: Vertanen model as TRIGRAM predicts everyday sentenc
```

(4 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
