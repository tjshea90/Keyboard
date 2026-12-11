# CHECKPOINT 1945 — read me first, then TASKS.md

**Written:** 2026-12-11T22:43:38Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-7b06ce39-wbxpzb` · **builds on:** `fb619322` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha30 (ime code 41) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref ccr-7b06ce39-wbxpzb, inputs {"full_build":"true","note":"Faster glides: the swipe search and the shape model now share their work over all four cores and give exactly the same words; a live guess still running when the finger lifts is stopped; Diagnostics shows how many cores the search used and times other words for a tapped word apart from suggestions"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha30), then:  bash tools/record-release.sh swoop-v0.7.0-alpha30 "Faster glides: the swipe search and the shape model now share their work over all four cores and give exactly the same words; a live guess still running when the finger lifts is stopped; Diagnostics shows how many cores the search used and times other words for a tapped word apart from suggestions"
NEVER ship swoop-v0.7.0-alpha30 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  f07ca7f1 ckpt 1940: R56-1..4 done: quick scores shared too (JVM decode 3.28->1.13 ms, digests id
  2bee7223 ckpt 1933: R56 wired: GlideTyping gang param (Gang.shared) on decoder/plainDecoder/shap
  4ac032ac ckpt 1928: R56-2/3 core: Gang (3 parked helpers, exact row/word split); GlideDecoder pe
  6399f62a ckpt 1920: R56 written into TASKS.md (owner: speed over battery + alpha29 tablet Diagno
  de113c9e ckpt 1917: released swoop-v0.7.0-alpha29 (code 40), recorded; R55 done (verdicts resear
  63694145 ckpt 1914: R55-3 shipped gates for swoop-v0.7.0-alpha29 (code 40); full build dispatche
  831d300f ckpt 1913: gated swoop-v0.7.0-alpha29 (ime code 40) and pushed it: handoff self-test, u
  1058df91 ckpt 1911: R55-2 all fixes in + tests: forget-done-after-io (UpdateSafetyTest), first-d
  dffb014a ckpt 1900: R55-2 core: decoder trust numbers pass-local (B-F1), per-path visit table + 
  2df8841d ckpt 1890: R55-1 verdict draft research/R55-alpha28-audit-verdicts.md; new labs Suggest
```

(4 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
