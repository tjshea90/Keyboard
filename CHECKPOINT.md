# CHECKPOINT 1972 — read me first, then TASKS.md

**Written:** 2026-12-29T19:08:25Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/speed-profile` · **builds on:** `0aa148d8` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha42 (ime code 53) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref claude/speed-profile, inputs {"full_build":"true","note":"Hold Shift for capitals, shorter keyboard, steadier start and resizing, crash record, fewer lost keys, better first words"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha42), then:  bash tools/record-release.sh swoop-v0.7.0-alpha42 "Hold Shift for capitals, shorter keyboard, steadier start and resizing, crash record, fewer lost keys, better first words"
NEVER ship swoop-v0.7.0-alpha42 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  0aa148d8 ckpt 1971: R66: F25 decided (sentence start at a quarter ships, judge change dropped), 
  db057f90 ckpt 1970: R66: F1-F24 written with tests, F26 dead code removed; ime suite 484 tests g
  c38cf14f ckpt 1969: R66: F1,F2,F3,F5,F6,F7,F8,F9,F10,F14,F15,F16,F22,F24 written, not compiled
  c347e76c ckpt 1964: R63 released: swoop-v0.7.0-alpha39 (code 50), run 50368642782 green (unit te
  9c24b48e ckpt 1963: R63: Clear all in the clipboard panel also empties Android's clipboard (clea
  4e64f3c0 ckpt 1962: gated swoop-v0.7.0-alpha38 (ime code 49) and pushed it: handoff self-test, u
  99534ed1 ckpt 1961: pre-ship: Audit fixes: glide learning uses the right glide's shape and revis
  ec5e72e4 ckpt 282: owner's reversal done: the 123 key and symbols page are back (space bar 4.9 u
  4a31f702 ckpt 279: owner reversed N11 (wants the 123 key back: he needs the special symbols). Co
  56c0800e ckpt 275: suggester restores apostrophes (dont -> don't, im -> I'm, ill -> I'll only wh
```
