# CHECKPOINT 1959 — read me first, then TASKS.md

**Written:** 2026-12-14T05:00:07Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/keyboard-ai-audit-fixes-1w64tp` · **builds on:** `d69ca785` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha32 (ime code 43) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref claude/keyboard-ai-audit-fixes-1w64tp, inputs {"full_build":"true","note":"audit fixes: out-of-memory guards, safer import and translate, Forget clears typing log"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha32), then:  bash tools/record-release.sh swoop-v0.7.0-alpha32 "audit fixes: out-of-memory guards, safer import and translate, Forget clears typing log"
NEVER ship swoop-v0.7.0-alpha32 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  35271378 ckpt 1958: released swoop-v0.7.0-alpha30 (code 41), recorded; R56 done (research/R56-sp
  d0ada34a ckpt 1949: lab run 48891652587: real-swipe AFTER 12703 swipes 94.40/97.11 (= alpha29; B
  a57e3575 ckpt 1946: ship.sh green for swoop-v0.7.0-alpha30 (code 41), pushed 0c4e8dfd; lab run 4
  0c4e8dfd ckpt 1945: gated swoop-v0.7.0-alpha30 (ime code 41) and pushed it: handoff self-test, u
  f07ca7f1 ckpt 1940: R56-1..4 done: quick scores shared too (JVM decode 3.28->1.13 ms, digests id
  2bee7223 ckpt 1933: R56 wired: GlideTyping gang param (Gang.shared) on decoder/plainDecoder/shap
  4ac032ac ckpt 1928: R56-2/3 core: Gang (3 parked helpers, exact row/word split); GlideDecoder pe
  6399f62a ckpt 1920: R56 written into TASKS.md (owner: speed over battery + alpha29 tablet Diagno
  de113c9e ckpt 1917: released swoop-v0.7.0-alpha29 (code 40), recorded; R55 done (verdicts resear
  c71c7284 ckpt 1844: released swoop-v0.7.0-alpha28 (code 39), recorded
```

(256 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
