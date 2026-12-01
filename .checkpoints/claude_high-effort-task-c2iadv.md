# CHECKPOINT 1425 — read me first, then TASKS.md

**Written:** 2026-12-01T23:00:23Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `3677015` (this checkpoint is the commit after it)

## Just done
Vertanen file RECEIVED and downloaded to /tmp/vertanen/lm_small.arpa.gz (outside the repo, never commit, link never repeated): 41.8 MB, valid gzip, ARPA text: 64 000 words, 2 120 233 bigrams, 2 585 445 trigrams, log10 probs with backoff weights, lowercase, <s> </s> <unk>; trained on 504 M words (CC BY 4.0)

## Do this next
next: R42-5 steps: (1) python3 -I reader for en.klx (KGL1, see core/.../Lexicon.kt) + ARPA 1/2-grams -> /tmp/vertanen/pairs_vertanen.txt (first second pseudo-count = P(w2|w1) * P(w1) * 504e6, both words in our list); (2) candidate lists: ./gradlew :tools:glideLexicon --args="--base ime/src/main/assets/glide/en.klx --merge-pairs <pairs> --merge-max-weight W --merge-k K --out <cand.klx>" for W in 0.3/0.5/0.7; (3) evaluate with GLIDE_KLX=<cand> on real swipes A+B with context (R42RealTest) and on everyday sentences (PredictionEval / EvalCorpus); adopt only if no regression on real swipes and a gain on everyday text; (4) CC BY 4.0 credit in ime/src/main/assets/glide/LICENSE.txt + docs/DICTIONARY.md. /tmp may be lost on a cut-off: the file then has to be fetched again from the owner's server (he must re-send the link)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  a5f04bd ckpt 1422: owner said the Vertanen file is in the 'to claude' section of his VPS, but th
  a64b641 ckpt 1419: owner asked: can he upload the Vertanen file to his VPS and have me download 
  29a5a43 ckpt 1415: owner asked what to send from the Vertanen page (3 screenshots read, kept OUT
  c0fe561 ckpt 1410: R42 ALL DONE and ticked (R42-1..4; R42-5 and R42-6 open on purpose). Swoop al
  a8d43c2 ckpt 1407: alpha19 DISPATCHED: android.yml run 46714286786 (run_number 33) on commit cc8
  cc8e21e ckpt 1406: gated swoop-v0.7.0-alpha19 (ime code 30) and pushed it: handoff self-test, un
  4b5779a ckpt 1397: R42 code + research DONE, verification running: (1) GlideParams.rescueBelow=-
  d2c3df4 ckpt 1376: R42 research file started (research/R42-glide-prediction-research.md sections
  70489ae ckpt 1364: R42 written into TASKS.md (owner's words, 4 boxes); starting research + audit
  16bef8b ckpt 1356: R40 ALL DONE and ticked (R40-1..7, R40-6 a-e, parent). Swoop alpha18 RELEASED
```

(2 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
