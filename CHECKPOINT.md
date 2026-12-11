# CHECKPOINT 1843 — read me first, then TASKS.md

**Written:** 2026-12-11T19:37:17Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/swoop-audit-verdicts-r54` · **builds on:** `29115f3a` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha28 (code 39) by hand: ship.sh's local suite step cannot run here (Android build host blocked); :core:test :ime:testDebugUnitTest :ime:lintDebug passed on GitHub lab run 48857823063 at this code, real-swipe lab identical to alpha27 (94.40% / 97.11% on 12,703 swipes). NOT yet built.

## Do this next
TRIGGER THE BUILD: android.yml full_build=true ref claude/swoop-audit-verdicts-r54; when green: bash tools/record-release.sh swoop-v0.7.0-alpha28 "note". NEVER ship alpha28 twice.

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M ime/build.gradle.kts

## Last ten checkpoints
```
  29115f3a ckpt 1842: R54 fixes in: core tests green here, all three decode digests byte-identical
  f90e2a8a ckpt 1841: released swoop-v0.7.0-alpha27 (code 38), recorded
  28703295 ckpt 1840: gated swoop-v0.7.0-alpha27 (code 38) by hand: ship.sh's local suite step can
  d3516ec8 ckpt 1839: R53 note final + bump to alpha27 code 38
  7f0a6d7f ckpt 1838: lab grep fix
  9522b504 ckpt 1837: R53 verdict note drafted (lab result pending)
  2c527248 ckpt 1836: R53 C13b paste + cursor through the lane
  e267ab73 ckpt 1835: R53 C13 lane context read at the glide's turn (ime test added; CI lab checks
  af07778f ckpt 1834: lab switch moved into android.yml (lab=true, compare_ref)
  0a057201 ckpt 1833: R53 C4 capital letters in the shape network (lab pending) + lab.yml
```
