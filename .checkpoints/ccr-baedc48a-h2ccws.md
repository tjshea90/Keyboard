# CHECKPOINT 1783 — read me first, then TASKS.md

**Written:** 2026-12-10T05:09:16Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-baedc48a-h2ccws` · **builds on:** `91542a2` (this checkpoint is the commit after it)

## Just done
R50-1..6 DONE and green: :core 826 tests 0 failures, :ime 401 tests (1 real bug found in the context line, fixed, TypingCheckScreenTest 6/6), lint green; version alpha25 (code 36) bumped

## Do this next
bash ship.sh 'typing check (R50)', then dispatch android.yml (gh api repos/tjshea90/Keyboard/actions/workflows/android.yml/dispatches, ref=ccr-baedc48a-h2ccws, full_build=true), wait for the run, then bash tools/record-release.sh swoop-v0.7.0-alpha25 'note', then give the owner the Release link in plain words

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  0f8998b ckpt 1778: R50-6 coded (not yet compiled): TypingLog.blocks/context + 2 core tests, Typi
  3b68a12 ckpt 1774: R50-6 written into TASKS (owner: words in typed order with a time every ~20 w
  e875420 ckpt 1769: R50-1..4 coded: core TypingLog + hooks (GlideSession, TypingLearner), host ty
  5c2896b ckpt 1755: R50 written into TASKS (typing check feature, owner 2026-12-10)
  4f27030 ckpt 1743: R49 DONE AND RELEASED: swoop-v0.7.0-alpha24 (code 35), Actions run 4801018406
  13450c3 ckpt 1739: dispatched android.yml for swoop-v0.7.0-alpha24 (code 35): run id 48010184065
  3aba01c ckpt 1738: gated swoop-v0.7.0-alpha24 (ime code 35) and pushed it: handoff self-test, un
  3f1e89d ckpt 1737: R49 written (owner: release R48 as alpha24, always release updates as new ver
  a3d28a4 ckpt 1734: R48 DONE (not released): back-to-back glide lesson + pick-once fix, :core 800
  518bf59 ckpt 1728: R48-2 coded and green on :core (800 tests): back-to-back glide lesson now mea
```

(4 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
