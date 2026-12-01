# CHECKPOINT 1397 — read me first, then TASKS.md

**Written:** 2026-12-01T17:52:56Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `8577aa4` (this checkpoint is the commit after it)

## Just done
R42 code + research DONE, verification running: (1) GlideParams.rescueBelow=-11 default via forPitchDp (off in previews): strict answer rarer than ln -11 also runs the relaxed pass; real swipes A+B 12 703: first 92.99->93.14, top3 96.63->96.79, 58 changed 22 mended 3 spoiled; RescueRareTest 7 (mutation-checked); (2) GlideSession.REVISE_MARGIN 1.0->2.0: replay 9 506 words: 123 changed/86 mended/15 spoiled -> 50/39/3; PostCorrectionTest+CommonWordGuardTest lists made stronger, PostCorrectionTest.evidenceBelowTheMarginChangesNothing mutation-checked; (3) Diagnostics counters rare-first + rescues; Settings text updated; (4) tried+dropped: short-word rarity floor, sparse-pair reliability; research/R42-glide-prediction-research.md complete (sections 1-8); TASKS R42-1..4 ticked, R42-5 (Vertanen file, 403) and R42-6 (Browser sync, not attached) open

## Do this next
next: (1) read the full verification: grep FAILED /tmp/claude-0/full-verify.log is lost on a cut-off, so RE-RUN: ./gradlew --no-build-cache :core:cleanTest :core:test :ime:testDebugUnitTest :ime:lintDebug --continue (core ~10 min); all red -> fix before anything else; (2) green -> bump ime/build.gradle.kts versionCode 29->30 versionName 0.7.0-alpha19, bash ship.sh 'note', dispatch android.yml on this branch with gh api (no mcp__github), wait, bash tools/record-release.sh swoop-v0.7.0-alpha19 'note'; (3) final plain-words answer to the owner (research summary, iv cause+fix, word-before margin 2.0 and its price, what was NOT run on tablet/phone, open: R42-5 Vertanen file, R42-6 Browser sync) ending with the line [done 138f]

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  d2c3df4 ckpt 1376: R42 research file started (research/R42-glide-prediction-research.md sections
  70489ae ckpt 1364: R42 written into TASKS.md (owner's words, 4 boxes); starting research + audit
  16bef8b ckpt 1356: R40 ALL DONE and ticked (R40-1..7, R40-6 a-e, parent). Swoop alpha18 RELEASED
  70532b1 ckpt 1349: R40-7 run 1 (46162924215) was VACUOUS: one Backspace right after a glide take
  40dddef ckpt 1340: R40-7 daily-sim DISPATCHED on this repo: run 46162924215 (run_number 17, suit
  0cd4ae8 ckpt 1339: R40-6d DONE: Browser alpha117 released and recorded (https://github.com/tjshe
  084d839 ckpt 1329: STATE: Swoop alpha18 RELEASED AND RECORDED (https://github.com/tjshea90/Keybo
  f4f0a89 ckpt 1324: alpha19 prep (NOT released): core GlideLearning.confirm + KeptGlide = the sha
  2ff9b78 ckpt 1318: alpha18 DISPATCHED: android.yml run 46159028756 (run_number 32) on commit 93b
  93bb9c7 ckpt 1317: gated swoop-v0.7.0-alpha18 (ime code 29) and pushed it: handoff self-test, un
```

(20 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
