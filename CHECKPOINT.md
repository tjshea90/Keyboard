# CHECKPOINT 1913 — read me first, then TASKS.md

**Written:** 2026-12-11T21:35:43Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-7b06ce39-wbxpzb` · **builds on:** `a56d5c7d` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha29 (ime code 40) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref ccr-7b06ce39-wbxpzb, inputs {"full_build":"true","note":"Faster and steadier: the swipe engine and the typed-word suggestions repeat less work and give exactly the same answers; Forget now finishes before it says so and Settings shows the new count; closing the keyboard as it opens no longer counts as a crash; a live guess from the swipe before no longer flashes in the word strip; the language model gets another try when memory was short; saving a practice or training file no longer pauses the screen"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha29), then:  bash tools/record-release.sh swoop-v0.7.0-alpha29 "Faster and steadier: the swipe engine and the typed-word suggestions repeat less work and give exactly the same answers; Forget now finishes before it says so and Settings shows the new count; closing the keyboard as it opens no longer counts as a crash; a live guess from the swipe before no longer flashes in the word strip; the language model gets another try when memory was short; saving a practice or training file no longer pauses the screen"
NEVER ship swoop-v0.7.0-alpha29 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  1058df91 ckpt 1911: R55-2 all fixes in + tests: forget-done-after-io (UpdateSafetyTest), first-d
  dffb014a ckpt 1900: R55-2 core: decoder trust numbers pass-local (B-F1), per-path visit table + 
  2df8841d ckpt 1890: R55-1 verdict draft research/R55-alpha28-audit-verdicts.md; new labs Suggest
  118a34c8 ckpt 1886: R55 request written into TASKS.md (two alpha28 audits)
  c71c7284 ckpt 1844: released swoop-v0.7.0-alpha28 (code 39), recorded
  9f9bf9de ckpt 1843: gated swoop-v0.7.0-alpha28 (code 39) by hand: ship.sh's local suite step can
  29115f3a ckpt 1842: R54 fixes in: core tests green here, all three decode digests byte-identical
  f90e2a8a ckpt 1841: released swoop-v0.7.0-alpha27 (code 38), recorded
  28703295 ckpt 1840: gated swoop-v0.7.0-alpha27 (code 38) by hand: ship.sh's local suite step can
  d3516ec8 ckpt 1839: R53 note final + bump to alpha27 code 38
```

(1 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
