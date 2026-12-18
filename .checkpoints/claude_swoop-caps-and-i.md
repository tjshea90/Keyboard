# CHECKPOINT 1962 — read me first, then TASKS.md

**Written:** 2026-12-18T18:44:25Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/swoop-caps-and-i` · **builds on:** `99534ed1` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha38 (ime code 49) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref claude/swoop-caps-and-i, inputs {"full_build":"true","note":"Audit fixes: glide learning uses the right glide's shape and revised word, typed correction after a deleted glide learned, take-back learned once, caps-lock glides and small i respected, small guards"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha38), then:  bash tools/record-release.sh swoop-v0.7.0-alpha38 "Audit fixes: glide learning uses the right glide's shape and revised word, typed correction after a deleted glide learned, take-back learned once, caps-lock glides and small i respected, small guards"
NEVER ship swoop-v0.7.0-alpha38 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  99534ed1 ckpt 1961: pre-ship: Audit fixes: glide learning uses the right glide's shape and revis
  58da4d58 ckpt 1960: added GlideKeysLayoutTest (real KeysView letter keys stay QWERTY at 565/916/
  20490d0c ckpt 1959: gated swoop-v0.7.0-alpha32 (ime code 43) and pushed it: handoff self-test, u
```
