# CHECKPOINT 2455 — read me first, then TASKS.md

**Written:** 2026-12-31T23:47:20Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/aihub-keyboard-audit-j7e0ea` · **builds on:** `19604610` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha45 (ime code 56) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref claude/aihub-keyboard-audit-j7e0ea, inputs {"full_build":"true","note":"Better glide and learning from typed words, and 30 repairs"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha45), then:  bash tools/record-release.sh swoop-v0.7.0-alpha45 "Better glide and learning from typed words, and 30 repairs"
NEVER ship swoop-v0.7.0-alpha45 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  19604610 ckpt 2454: R69: ime tests for F4 F7 F9 F11 F12 F13 F26 F27 (KeyboardPresenterTest, Clip
  113c5c4f ckpt 2453: R69: F22 F23 F28 kept, F24 taken out, F25/F31 labs run (no arm passes); numb
  9b665f50 ckpt 2452: R69: code + tests written and compiling for F1-F21, F26, F27, F29, F30, F32-
  b971c00b ckpt 2451: R69 started: report saved in research/R69-audit.md, 35 boxes in TASKS.md; ba
  79099a3d ckpt 2450: R68 DONE: swoop-v0.7.0-alpha44 released and recorded, the published APK chec
  ec5a241c ckpt 2448: R68 release check against alpha43 written: nothing slower or heavier
  6c8ba018 ckpt 2447: R68-4 done: unit suites, lint and both emulator smoke runs green on 888b0927
  888b0927 ckpt 2446: R68-4: fresh review done (tjshea90/Optimizer branch claude/clipboard-review,
  c82b93fc ckpt 2445: R68-2 and R68-3 proven in the lab (run 30); notes
  54bddfaa ckpt 2444: R68: first unit run (run 53019873394): 517 of 519 green, 2 red were the test
```
