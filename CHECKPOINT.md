# CHECKPOINT 1977 — read me first, then TASKS.md

**Written:** 2026-12-31T00:54:57Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/speed-profile` · **builds on:** `4e716ce6` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha43 (ime code 54) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref claude/speed-profile, inputs {"full_build":"true","note":"Holding the space bar opens the keyboard list instead of switching keyboards; errors no longer take the keyboard down; Diagnostics records switches; smaller fixes"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha43), then:  bash tools/record-release.sh swoop-v0.7.0-alpha43 "Holding the space bar opens the keyboard list instead of switching keyboards; errors no longer take the keyboard down; Diagnostics records switches; smaller fixes"
NEVER ship swoop-v0.7.0-alpha43 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  4e716ce6 ckpt 1976: R67 checked: both emulator runs green, boxes ticked, release check written i
  2c1d2040 ckpt 1975: R67: all 18 fixes written with tests, core and app suites + lint green, vers
  b8755206 ckpt 1974: R67 started: work order recorded in research/R67-audit.md and TASKS.md R67, 
  56be7fd2 ckpt 1973: R66 done: swoop-v0.7.0-alpha42 released from claude/speed-profile (run 52593
  b4b569d4 ckpt 1972: gated swoop-v0.7.0-alpha42 (ime code 53) and pushed it: handoff self-test, u
  0aa148d8 ckpt 1971: R66: F25 decided (sentence start at a quarter ships, judge change dropped), 
  db057f90 ckpt 1970: R66: F1-F24 written with tests, F26 dead code removed; ime suite 484 tests g
  c38cf14f ckpt 1969: R66: F1,F2,F3,F5,F6,F7,F8,F9,F10,F14,F15,F16,F22,F24 written, not compiled
  ec5e72e4 ckpt 282: owner's reversal done: the 123 key and symbols page are back (space bar 4.9 u
  4a31f702 ckpt 279: owner reversed N11 (wants the 123 key back: he needs the special symbols). Co
```
