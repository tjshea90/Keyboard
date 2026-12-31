# CHECKPOINT 1975 — read me first, then TASKS.md

**Written:** 2026-12-31T00:43:46Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/aihub-keyboard-audit-piip0d` · **builds on:** `347657cc` (this checkpoint is the commit after it)

## Just done
R67: all 18 fixes written with tests, core and app suites + lint green, version 0.7.0-alpha43 code 54; files: KeysService, KeysView, KeyboardPresenter, ClipboardHost, CrashLog, GlideHost, InputController, Translation, UserDictionary, TypingLog, TypingLearner, HANDOFF.md, research/R67-audit.md

## Do this next
check emulator smoke runs 52872608203 (Android 10) and 52872610717 (Android 16); then fast-forward claude/speed-profile to this branch, bash ship.sh there, dispatch android.yml full_build on claude/speed-profile, record-release

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M HANDOFF.md
     M ime/build.gradle.kts
     M research/R67-audit.md

## Last ten checkpoints
```
  b8755206 ckpt 1974: R67 started: work order recorded in research/R67-audit.md and TASKS.md R67, 
  56be7fd2 ckpt 1973: R66 done: swoop-v0.7.0-alpha42 released from claude/speed-profile (run 52593
  b4b569d4 ckpt 1972: gated swoop-v0.7.0-alpha42 (ime code 53) and pushed it: handoff self-test, u
  0aa148d8 ckpt 1971: R66: F25 decided (sentence start at a quarter ships, judge change dropped), 
  db057f90 ckpt 1970: R66: F1-F24 written with tests, F26 dead code removed; ime suite 484 tests g
  c38cf14f ckpt 1969: R66: F1,F2,F3,F5,F6,F7,F8,F9,F10,F14,F15,F16,F22,F24 written, not compiled
  ec5e72e4 ckpt 282: owner's reversal done: the 123 key and symbols page are back (space bar 4.9 u
  4a31f702 ckpt 279: owner reversed N11 (wants the 123 key back: he needs the special symbols). Co
  56c0800e ckpt 275: suggester restores apostrophes (dont -> don't, im -> I'm, ill -> I'll only wh
```

(23 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
