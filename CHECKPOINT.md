# CHECKPOINT 1436 — read me first, then TASKS.md

**Written:** 2026-12-01T23:12:28Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `a7861c3` (this checkpoint is the commit after it)

## Just done
R42-5 DECISION from data: Vertanen model as TRIGRAM predicts everyday sentences 0.92 nats/word better than our pair score (-3.93 vs -4.85); merging its bigrams into our list does NOT help (8 lists, real swipes identical, strip within noise, likelihood worse); mixing our score into it only hurts => build a real back-off n-gram ContextModel (KLM1) aligned to our word ids and let it REPLACE the shipped context score where it knows the word; TASKS R42-5a..e written; research/R42 section 9 written; tools/glide/arpa_pairs.py + arpa_eval.py + R42ProbeTest.dumpEvalLogProbs/loadCostOfACandidateList committed

## Do this next
next: R42-5a: core/src/main/kotlin/app/kestrel/core/input/glide/ContextModel.kt (class ContextModel + object ContextModelFile.build/read: KLM1 big-endian: magic, n, nBi, nTri, uniLp[n+1] shorts (index n = <s>, MISSING = Short.MIN_VALUE), uniBow[n+1], biOff[n+2] ints, biId ints, biLp shorts, biBow shorts, triOff[nBi+1] ints, triId ints, triLp shorts; lnProb(prev2,prev,id) with ARPA back-off: trigram, else bow(prev2,prev)+P(id|prev) [bigram, else bow(prev)+unigram]; streaming reader via DataInputStream so the heap never holds the file twice) + core/src/test ContextModelTest (tiny hand-made ARPA vs naive computation, round trip); then R42-5b tool in tools/src/main/kotlin (new main like GlideLexiconCompiler.kt) and gradle task glideContext in tools/build.gradle.kts. The model file is in /tmp/vertanen/lm_small.arpa.gz; if /tmp is lost ask the owner to re-send the link

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md
     M research/R42-glide-prediction-research.md

## Last ten checkpoints
```
  7f23d7a ckpt 1430: owner: file size does not matter, make the APK big if prediction improves (TA
  8a591ab ckpt 1425: Vertanen file RECEIVED and downloaded to /tmp/vertanen/lm_small.arpa.gz (outs
  a5f04bd ckpt 1422: owner said the Vertanen file is in the 'to claude' section of his VPS, but th
  a64b641 ckpt 1419: owner asked: can he upload the Vertanen file to his VPS and have me download 
  29a5a43 ckpt 1415: owner asked what to send from the Vertanen page (3 screenshots read, kept OUT
  c0fe561 ckpt 1410: R42 ALL DONE and ticked (R42-1..4; R42-5 and R42-6 open on purpose). Swoop al
  a8d43c2 ckpt 1407: alpha19 DISPATCHED: android.yml run 46714286786 (run_number 33) on commit cc8
  cc8e21e ckpt 1406: gated swoop-v0.7.0-alpha19 (ime code 30) and pushed it: handoff self-test, un
  4b5779a ckpt 1397: R42 code + research DONE, verification running: (1) GlideParams.rescueBelow=-
  d2c3df4 ckpt 1376: R42 research file started (research/R42-glide-prediction-research.md sections
```

(5 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
