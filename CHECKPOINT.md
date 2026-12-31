# CHECKPOINT 2444 — read me first, then TASKS.md

**Written:** 2026-12-31T18:59:12Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/swoop-copies-erase` · **builds on:** `dd2b950e` (this checkpoint is the commit after it)

## Just done
R68: first unit run (run 53019873394): 517 of 519 green, 2 red were the test's own clock and a leftover keyboard of an earlier test; fixed in CopiesReceiverTest. Lab run 30 (Optimizer) part swoop: all passed (list, pinned, hidden, last copy, new start, strangers)

## Do this next
read unit run again, then the emulator smoke test on Android 10 and 16, then the review

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M ime/src/main/kotlin/app/swoop/keyboard/KeysService.kt
     M ime/src/test/kotlin/app/swoop/keyboard/CopiesReceiverTest.kt

## Last ten checkpoints
```
  dd2b950e ckpt 2443: R68 tests written (CopiesReceiverTest, ClipboardHostTest, KeysServiceTest, K
  c8c34a51 ckpt 2442: R68-1 done (lab run 29 in tjshea90/Optimizer); R68-2/3 written, not compiled
  09930d9e ckpt 2441: R68 started: branch claude/swoop-copies-erase from claude/speed-profile b77a
  377cd82a ckpt 1978: swoop-v0.7.0-alpha43 (code 54) released from claude/speed-profile, run 52874
  838fc247 ckpt 1977: gated swoop-v0.7.0-alpha43 (ime code 54) and pushed it: handoff self-test, u
  4e716ce6 ckpt 1976: R67 checked: both emulator runs green, boxes ticked, release check written i
  2c1d2040 ckpt 1975: R67: all 18 fixes written with tests, core and app suites + lint green, vers
  b8755206 ckpt 1974: R67 started: work order recorded in research/R67-audit.md and TASKS.md R67, 
  56be7fd2 ckpt 1973: R66 done: swoop-v0.7.0-alpha42 released from claude/speed-profile (run 52593
  b4b569d4 ckpt 1972: gated swoop-v0.7.0-alpha42 (ime code 53) and pushed it: handoff self-test, u
```
