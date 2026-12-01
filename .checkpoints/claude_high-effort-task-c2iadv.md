# CHECKPOINT 1448 — read me first, then TASKS.md

**Written:** 2026-12-01T23:20:02Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `fd5e469` (this checkpoint is the commit after it)

## Just done
R42-5c integration code DONE + 9 tests green: Lexicon.context (ContextModel on the list), Suggester.logP/contextLogP/nextWords/suggest use the model where it knows the word and a word stands before it (personal stays on top, no word before = shipped score), GlideDecoder.prior + nextLnProb use it (prev2 id), GlideTyping.loadContext + stats line, ime GlideHost opens assets glide/en.klm; the asset is NOT yet in the repo (model file in /tmp/vertanen/en.klm)

## Do this next
next: R42-5d measure with the REAL model: (1) GlideEval.loadLexicon attaches the model from env GLIDE_KLM (or ime/src/main/assets/glide/en.klm when present; 'off' disables; a size mismatch is ignored); RealSwipeEval.Item gets prev2; R42RealTest.run passes prev2; the post-correction replay uses decoder.nextLnProb (with candPrev) so it matches production; (2) run R42RealTest.compareVariants (base: GLIDE_KLM=off vs GLIDE_KLM=/tmp/vertanen/en.klm) on real swipes A+B first/top3 (everyday too); PredictionYardstickTest report; the revision replay margins 1/2/3; (3) tune lmMin/lmA/lmMax/rareFloor/bigramMix? for the sharper prior only if the numbers show a gain on BOTH real-swipe slices; (4) copy en.klm into ime/src/main/assets/glide/ only when it wins; LICENSE credit; full :core:test :ime:testDebugUnitTest lint; ship alpha20

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  49e8918 ckpt 1443: R42-5a DONE: ContextModel (back-off trigram LM aligned to our word ids, KLM1 
  3709d0d ckpt 1436: R42-5 DECISION from data: Vertanen model as TRIGRAM predicts everyday sentenc
  7f23d7a ckpt 1430: owner: file size does not matter, make the APK big if prediction improves (TA
  8a591ab ckpt 1425: Vertanen file RECEIVED and downloaded to /tmp/vertanen/lm_small.arpa.gz (outs
  a5f04bd ckpt 1422: owner said the Vertanen file is in the 'to claude' section of his VPS, but th
  a64b641 ckpt 1419: owner asked: can he upload the Vertanen file to his VPS and have me download 
  29a5a43 ckpt 1415: owner asked what to send from the Vertanen page (3 screenshots read, kept OUT
  c0fe561 ckpt 1410: R42 ALL DONE and ticked (R42-1..4; R42-5 and R42-6 open on purpose). Swoop al
  a8d43c2 ckpt 1407: alpha19 DISPATCHED: android.yml run 46714286786 (run_number 33) on commit cc8
  cc8e21e ckpt 1406: gated swoop-v0.7.0-alpha19 (ime code 30) and pushed it: handoff self-test, un
```

(4 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
