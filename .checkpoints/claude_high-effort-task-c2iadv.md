# CHECKPOINT 1376 — read me first, then TASKS.md

**Written:** 2026-12-01T17:15:32Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `d9dd1d0` (this checkpoint is the commit after it)

## Just done
R42 research file started (research/R42-glide-prediction-research.md sections 1-3); measured on 12 703 real swipes: the shipped pipeline DOES give iv (in->iv, on->iv) because the strict fit gate (maxPerLetter 3.4) dropped 'in' and the relaxed pass only runs when strict is EMPTY; added GlideParams.rescueBelow (OFF by default, GlideDecoder.decode runs the relaxed pass too when strict[0].prior < rescueBelow); new test-side harness R42RealTest (rareFirstChoices, precisionOfRareFirsts, whyIv, compareVariants) + R42ProbeTest + R42FetchTest (scratch)

## Do this next
next: read the compareVariants result (REAL_SWIPES=1 R42_REAL=1 R42_FILES=A,B R42_VARIANTS='1,-12.5,-11,-9.5' ./gradlew --no-build-cache :core:cleanTest :core:test --tests '*R42RealTest.compareVariants' -i ; A/B = 40 MB real-swipe slices fetched into core/build); if net positive set GlideParams.DEFAULT_RESCUE_BELOW, add red test (R42RescueTest: in/on glide ending on v -> in), then R42-3 revise margin sweep (RealSwipeEval REAL_POST=1 REAL_POST_MARGINS=1,1.5,2,3 on A and B), then Diagnostics counter for rare first guesses, TASKS ticks, OUTBOX answer

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  70489ae ckpt 1364: R42 written into TASKS.md (owner's words, 4 boxes); starting research + audit
  16bef8b ckpt 1356: R40 ALL DONE and ticked (R40-1..7, R40-6 a-e, parent). Swoop alpha18 RELEASED
  70532b1 ckpt 1349: R40-7 run 1 (46162924215) was VACUOUS: one Backspace right after a glide take
  40dddef ckpt 1340: R40-7 daily-sim DISPATCHED on this repo: run 46162924215 (run_number 17, suit
  0cd4ae8 ckpt 1339: R40-6d DONE: Browser alpha117 released and recorded (https://github.com/tjshe
  084d839 ckpt 1329: STATE: Swoop alpha18 RELEASED AND RECORDED (https://github.com/tjshea90/Keybo
  f4f0a89 ckpt 1324: alpha19 prep (NOT released): core GlideLearning.confirm + KeptGlide = the sha
  2ff9b78 ckpt 1318: alpha18 DISPATCHED: android.yml run 46159028756 (run_number 32) on commit 93b
  93bb9c7 ckpt 1317: gated swoop-v0.7.0-alpha18 (ime code 29) and pushed it: handoff self-test, un
  10c0ce1 ckpt 1316: worker restarted mid-ship: state after ckpt 1304 is all committed+pushed: ime
```

(11 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
