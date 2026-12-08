# CHECKPOINT 1738 — read me first, then TASKS.md

**Written:** 2026-12-08T07:23:08Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-edfbbd4d-09nb9k` · **builds on:** `3f1e89d` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha24 (ime code 35) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref ccr-edfbbd4d-09nb9k, inputs {"full_build":"true","note":"Learning from two glides in a row is fixed: the first word no longer learns the second word's finger path (thumb habit and remembered shape), and picking a word from the strip moves the thumb habit once instead of twice"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha24), then:  bash tools/record-release.sh swoop-v0.7.0-alpha24 "Learning from two glides in a row is fixed: the first word no longer learns the second word's finger path (thumb habit and remembered shape), and picking a word from the strip moves the thumb habit once instead of twice"
NEVER ship swoop-v0.7.0-alpha24 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  3f1e89d ckpt 1737: R49 written (owner: release R48 as alpha24, always release updates as new ver
  a3d28a4 ckpt 1734: R48 DONE (not released): back-to-back glide lesson + pick-once fix, :core 800
  518bf59 ckpt 1728: R48-2 coded and green on :core (800 tests): back-to-back glide lesson now mea
  0c00199 ckpt 1721: R48 written into TASKS (Gemini review claims checked: 1 real, 2 stale)
  0578f0a ckpt 1710: R47 DONE AND RELEASED: swoop-v0.7.0-alpha23 (code 34), Actions run 4770576391
  e893ca5 ckpt 1705: dispatched android.yml for swoop-v0.7.0-alpha23 (code 34): run id 47705763917
  8b4295e ckpt 1704: gated swoop-v0.7.0-alpha23 (ime code 34) and pushed it: handoff self-test, un
  a73740a ckpt 1702: R47: found and fixed a real gap: the thumb habit the decoder learns (his tabl
  ab76f2c ckpt 1691: R47 written into TASKS in the owner's words (21:06Z: can the new FUTO engine 
  d97fb76 ckpt 1687: R46 DONE AND RELEASED: swoop-v0.7.0-alpha22 (code 33), Actions run 4769729202
```
