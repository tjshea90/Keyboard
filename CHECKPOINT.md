# CHECKPOINT 1430 — read me first, then TASKS.md

**Written:** 2026-12-01T23:03:39Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `1c359cf` (this checkpoint is the commit after it)

## Just done
owner: file size does not matter, make the APK big if prediction improves (TASKS R42-5 updated); tools/glide/arpa_pairs.py written (ARPA bigrams -> pair counts); two background batches evaluating candidate lists built by merging Vertanen pairs (batch 1: >=500/>=200 x weights .3/.5; batch 2: ALL pairs, >=20, >=50) against the shipped list on real swipes A+B with context and on the everyday-sentence strip test

## Do this next
next: read /tmp/vertanen/real_*.log (grep R42VAR) and pred_*.log (the PredictionEval report: next word in the 3 places, keystrokes saved) for base and each candidate; pick the best; if it beats base on both (real swipes no worse than noise, strip better), copy cand to ime/src/main/assets/glide/en.klx via the compiler (never hand-edit), add CC BY 4.0 credit (Vertanen and Kristensson 2019) to ime/src/main/assets/glide/LICENSE.txt and docs/DICTIONARY.md, measure heap + load time, run :core:test :ime:testDebugUnitTest, ship alpha20. Then consider trigrams (KGL2). If /tmp was lost: ask the owner to re-send the link to the model file

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  8a591ab ckpt 1425: Vertanen file RECEIVED and downloaded to /tmp/vertanen/lm_small.arpa.gz (outs
  a5f04bd ckpt 1422: owner said the Vertanen file is in the 'to claude' section of his VPS, but th
  a64b641 ckpt 1419: owner asked: can he upload the Vertanen file to his VPS and have me download 
  29a5a43 ckpt 1415: owner asked what to send from the Vertanen page (3 screenshots read, kept OUT
  c0fe561 ckpt 1410: R42 ALL DONE and ticked (R42-1..4; R42-5 and R42-6 open on purpose). Swoop al
  a8d43c2 ckpt 1407: alpha19 DISPATCHED: android.yml run 46714286786 (run_number 33) on commit cc8
  cc8e21e ckpt 1406: gated swoop-v0.7.0-alpha19 (ime code 30) and pushed it: handoff self-test, un
  4b5779a ckpt 1397: R42 code + research DONE, verification running: (1) GlideParams.rescueBelow=-
  d2c3df4 ckpt 1376: R42 research file started (research/R42-glide-prediction-research.md sections
  70489ae ckpt 1364: R42 written into TASKS.md (owner's words, 4 boxes); starting research + audit
```

(4 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
