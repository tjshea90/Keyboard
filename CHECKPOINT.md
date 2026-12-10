# CHECKPOINT 1778 — read me first, then TASKS.md

**Written:** 2026-12-10T04:51:34Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-baedc48a-h2ccws` · **builds on:** `e0c661e` (this checkpoint is the commit after it)

## Just done
R50-6 coded (not yet compiled): TypingLog.blocks/context + 2 core tests, TypingCheckActivity 'In order' tab (FlowLayout chips, time marker every 20 words / 5 min pause, context in the press dialog), strings, TypingCheckScreenTest updated + new order test

## Do this next
wait for core test run (monitor brt0q9w13) to end; then ./gradlew :core:test --tests '*TypingLogTest*' and :ime:testDebugUnitTest --tests '*TypingCheck*' to compile+verify R50-6; then full :core:test (no timeout wrapper, run_in_background), :ime:testDebugUnitTest, :ime:lintDebug; version already bumped to alpha25 code 36; then ship.sh + android.yml + record-release

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  3b68a12 ckpt 1774: R50-6 written into TASKS (owner: words in typed order with a time every ~20 w
  e875420 ckpt 1769: R50-1..4 coded: core TypingLog + hooks (GlideSession, TypingLearner), host ty
  5c2896b ckpt 1755: R50 written into TASKS (typing check feature, owner 2026-12-10)
  4f27030 ckpt 1743: R49 DONE AND RELEASED: swoop-v0.7.0-alpha24 (code 35), Actions run 4801018406
  13450c3 ckpt 1739: dispatched android.yml for swoop-v0.7.0-alpha24 (code 35): run id 48010184065
  3aba01c ckpt 1738: gated swoop-v0.7.0-alpha24 (ime code 35) and pushed it: handoff self-test, un
  3f1e89d ckpt 1737: R49 written (owner: release R48 as alpha24, always release updates as new ver
  a3d28a4 ckpt 1734: R48 DONE (not released): back-to-back glide lesson + pick-once fix, :core 800
  518bf59 ckpt 1728: R48-2 coded and green on :core (800 tests): back-to-back glide lesson now mea
  0c00199 ckpt 1721: R48 written into TASKS (Gemini review claims checked: 1 real, 2 stale)
```

(3 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
