# CHECKPOINT 1785 — read me first, then TASKS.md

**Written:** 2026-12-10T05:12:50Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-baedc48a-h2ccws` · **builds on:** `e7184da` (this checkpoint is the commit after it)

## Just done
dispatched android.yml for swoop-v0.7.0-alpha25 (code 36): run id 48477760069

## Do this next
wait until run 48477760069 is success (gh api repos/tjshea90/Keyboard/actions/runs/48477760069 --jq .conclusion), then bash tools/record-release.sh swoop-v0.7.0-alpha25 'Typing check: private list of typed words in order with ticks/crosses, press and hold removes a word', then give the owner https://github.com/tjshea90/Keyboard/releases/tag/swoop-v0.7.0-alpha25 in plain words

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  e7184da ckpt 1784: gated swoop-v0.7.0-alpha25 (ime code 36) and pushed it: handoff self-test, un
  9849978 ckpt 1783: R50-1..6 DONE and green: :core 826 tests 0 failures, :ime 401 tests (1 real b
  0f8998b ckpt 1778: R50-6 coded (not yet compiled): TypingLog.blocks/context + 2 core tests, Typi
  3b68a12 ckpt 1774: R50-6 written into TASKS (owner: words in typed order with a time every ~20 w
  e875420 ckpt 1769: R50-1..4 coded: core TypingLog + hooks (GlideSession, TypingLearner), host ty
  5c2896b ckpt 1755: R50 written into TASKS (typing check feature, owner 2026-12-10)
  4f27030 ckpt 1743: R49 DONE AND RELEASED: swoop-v0.7.0-alpha24 (code 35), Actions run 4801018406
  13450c3 ckpt 1739: dispatched android.yml for swoop-v0.7.0-alpha24 (code 35): run id 48010184065
  3aba01c ckpt 1738: gated swoop-v0.7.0-alpha24 (ime code 35) and pushed it: handoff self-test, un
  3f1e89d ckpt 1737: R49 written (owner: release R48 as alpha24, always release updates as new ver
```
