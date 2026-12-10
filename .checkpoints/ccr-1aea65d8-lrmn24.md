# CHECKPOINT 1822 — read me first, then TASKS.md

**Written:** 2026-12-10T06:43:14Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-1aea65d8-lrmn24` · **builds on:** `7457e0d` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha26 (ime code 37) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref ccr-1aea65d8-lrmn24, inputs {"full_build":"true","note":"Typing check keeps words and numbers in private tabs too (never passwords), up to 5000 entries; fixes a tapped word landing before a glided word when typing fast"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha26), then:  bash tools/record-release.sh swoop-v0.7.0-alpha26 "Typing check keeps words and numbers in private tabs too (never passwords), up to 5000 entries; fixes a tapped word landing before a glided word when typing fast"
NEVER ship swoop-v0.7.0-alpha26 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  7457e0d ckpt 1821: pre-ship: Typing check keeps words and numbers in private tabs too (never pas
  45e25b6 ckpt 1819: R51-1/2/3 coded: diary in private tabs + numbers + 5000; KeyboardPresenter la
  dc7a9ba ckpt 1811: R51-1/2 coded+core tests green (diaryAllowed in FieldInfo, TypingLog digits+5
  e0e37ac ckpt 1805: R51 written into TASKS (owner: typing check keeps private-tab words+numbers, 
  e1a45e5 ckpt 1785: dispatched android.yml for swoop-v0.7.0-alpha25 (code 36): run id 48477760069
  e7184da ckpt 1784: gated swoop-v0.7.0-alpha25 (ime code 36) and pushed it: handoff self-test, un
  9849978 ckpt 1783: R50-1..6 DONE and green: :core 826 tests 0 failures, :ime 401 tests (1 real b
  0f8998b ckpt 1778: R50-6 coded (not yet compiled): TypingLog.blocks/context + 2 core tests, Typi
  3b68a12 ckpt 1774: R50-6 written into TASKS (owner: words in typed order with a time every ~20 w
  e875420 ckpt 1769: R50-1..4 coded: core TypingLog + hooks (GlideSession, TypingLearner), host ty
```
