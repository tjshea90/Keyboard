# CHECKPOINT 1406 — read me first, then TASKS.md

**Written:** 2026-12-01T18:23:53Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `bcae5fa` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha19 (ime code 30) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref claude/high-effort-task-c2iadv, inputs {"full_build":"true","note":"R42: a glide that lifts a key beside the word meant no longer turns 'in' into 'iv' (when the first answer is a rare word the keyboard also looks at the commoner words that fit a little worse); the word before is only changed when the next word is about twice as sure as before (wrong changes cut by 80 percent in a replay of 9506 real words); Diagnostics count rare first words; research in research/R42-glide-prediction-research.md. NOT run on the tablet or phone"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha19), then:  bash tools/record-release.sh swoop-v0.7.0-alpha19 "R42: a glide that lifts a key beside the word meant no longer turns 'in' into 'iv' (when the first answer is a rare word the keyboard also looks at the commoner words that fit a little worse); the word before is only changed when the next word is about twice as sure as before (wrong changes cut by 80 percent in a replay of 9506 real words); Diagnostics count rare first words; research in research/R42-glide-prediction-research.md. NOT run on the tablet or phone"
NEVER ship swoop-v0.7.0-alpha19 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  4b5779a ckpt 1397: R42 code + research DONE, verification running: (1) GlideParams.rescueBelow=-
  d2c3df4 ckpt 1376: R42 research file started (research/R42-glide-prediction-research.md sections
  70489ae ckpt 1364: R42 written into TASKS.md (owner's words, 4 boxes); starting research + audit
  16bef8b ckpt 1356: R40 ALL DONE and ticked (R40-1..7, R40-6 a-e, parent). Swoop alpha18 RELEASED
  70532b1 ckpt 1349: R40-7 run 1 (46162924215) was VACUOUS: one Backspace right after a glide take
  40dddef ckpt 1340: R40-7 daily-sim DISPATCHED on this repo: run 46162924215 (run_number 17, suit
  0cd4ae8 ckpt 1339: R40-6d DONE: Browser alpha117 released and recorded (https://github.com/tjshe
  084d839 ckpt 1329: STATE: Swoop alpha18 RELEASED AND RECORDED (https://github.com/tjshea90/Keybo
  f4f0a89 ckpt 1324: alpha19 prep (NOT released): core GlideLearning.confirm + KeptGlide = the sha
  2ff9b78 ckpt 1318: alpha18 DISPATCHED: android.yml run 46159028756 (run_number 32) on commit 93b
```

(8 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
