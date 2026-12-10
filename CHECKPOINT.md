# CHECKPOINT 1784 — read me first, then TASKS.md

**Written:** 2026-12-10T05:12:20Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-baedc48a-h2ccws` · **builds on:** `9849978` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha25 (ime code 36) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref ccr-baedc48a-h2ccws, inputs {"full_build":"true","note":"Typing check: a private list of the words you type, in order, with ticks and crosses for the keyboard's guesses; press and hold a word to remove it"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha25), then:  bash tools/record-release.sh swoop-v0.7.0-alpha25 "Typing check: a private list of the words you type, in order, with ticks and crosses for the keyboard's guesses; press and hold a word to remove it"
NEVER ship swoop-v0.7.0-alpha25 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  9849978 ckpt 1783: R50-1..6 DONE and green: :core 826 tests 0 failures, :ime 401 tests (1 real b
  0f8998b ckpt 1778: R50-6 coded (not yet compiled): TypingLog.blocks/context + 2 core tests, Typi
  3b68a12 ckpt 1774: R50-6 written into TASKS (owner: words in typed order with a time every ~20 w
  e875420 ckpt 1769: R50-1..4 coded: core TypingLog + hooks (GlideSession, TypingLearner), host ty
  5c2896b ckpt 1755: R50 written into TASKS (typing check feature, owner 2026-12-10)
  4f27030 ckpt 1743: R49 DONE AND RELEASED: swoop-v0.7.0-alpha24 (code 35), Actions run 4801018406
  13450c3 ckpt 1739: dispatched android.yml for swoop-v0.7.0-alpha24 (code 35): run id 48010184065
  3aba01c ckpt 1738: gated swoop-v0.7.0-alpha24 (ime code 35) and pushed it: handoff self-test, un
  3f1e89d ckpt 1737: R49 written (owner: release R48 as alpha24, always release updates as new ver
  a3d28a4 ckpt 1734: R48 DONE (not released): back-to-back glide lesson + pick-once fix, :core 800
```
