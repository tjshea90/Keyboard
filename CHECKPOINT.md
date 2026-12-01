# CHECKPOINT 1407 — read me first, then TASKS.md

**Written:** 2026-12-01T18:24:30Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `cc8e21e` (this checkpoint is the commit after it)

## Just done
alpha19 DISPATCHED: android.yml run 46714286786 (run_number 33) on commit cc8e21e, branch claude/high-effort-task-c2iadv; gates were green (handoff self-test, :core:test 738+ and :ime:testDebugUnitTest, lint 0 errors earlier); not yet built/published

## Do this next
next: wait for run 46714286786 (gh api repos/tjshea90/Keyboard/actions/runs/46714286786 --jq '.status,.conclusion'; jobs: gh api repos/tjshea90/Keyboard/actions/runs/46714286786/jobs); when green and the Release swoop-v0.7.0-alpha19 shows the APK (gh api repos/tjshea90/Keyboard/releases/tags/swoop-v0.7.0-alpha19), run: bash tools/record-release.sh swoop-v0.7.0-alpha19 "R42: a glide that lifts a key beside the word meant no longer turns in into iv (when the first answer is a rare word the keyboard also looks at commoner words that fit a little worse); the word before is only changed when the next word is about twice as sure as before (wrong changes cut by 80 percent in a replay of 9506 real words); Diagnostics count rare first words. Not run on the tablet or phone" ; then tick R42 parent in TASKS.md, final plain-words answer ending with [done 138f]. NEVER ship alpha19 twice. Browser sync (R42-6) stays open: Browser repo not attached

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  cc8e21e ckpt 1406: gated swoop-v0.7.0-alpha19 (ime code 30) and pushed it: handoff self-test, un
  4b5779a ckpt 1397: R42 code + research DONE, verification running: (1) GlideParams.rescueBelow=-
  d2c3df4 ckpt 1376: R42 research file started (research/R42-glide-prediction-research.md sections
  70489ae ckpt 1364: R42 written into TASKS.md (owner's words, 4 boxes); starting research + audit
  16bef8b ckpt 1356: R40 ALL DONE and ticked (R40-1..7, R40-6 a-e, parent). Swoop alpha18 RELEASED
  70532b1 ckpt 1349: R40-7 run 1 (46162924215) was VACUOUS: one Backspace right after a glide take
  40dddef ckpt 1340: R40-7 daily-sim DISPATCHED on this repo: run 46162924215 (run_number 17, suit
  0cd4ae8 ckpt 1339: R40-6d DONE: Browser alpha117 released and recorded (https://github.com/tjshe
  084d839 ckpt 1329: STATE: Swoop alpha18 RELEASED AND RECORDED (https://github.com/tjshea90/Keybo
  f4f0a89 ckpt 1324: alpha19 prep (NOT released): core GlideLearning.confirm + KeptGlide = the sha
```
