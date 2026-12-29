# CHECKPOINT 1971 — read me first, then TASKS.md

**Written:** 2026-12-29T19:00:08Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/aihub-keyboard-review-05gnur` · **builds on:** `e51eef78` (this checkpoint is the commit after it)

## Just done
R66: F25 decided (sentence start at a quarter ships, judge change dropped), docs, version 0.7.0-alpha42 code 53; ime 484 tests + lint + build green, emulator Android 10 green; files: GlideDecoder, GlideSession, GlideSupport, KeyboardPresenter, HANDOFF.md, research/R66-*.md

## Do this next
when the core suite is green: git checkout claude/speed-profile, git merge --ff-only claude/aihub-keyboard-review-05gnur, bash ship.sh, dispatch android.yml on claude/speed-profile, tools/record-release.sh swoop-v0.7.0-alpha42

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  db057f90 ckpt 1970: R66: F1-F24 written with tests, F26 dead code removed; ime suite 484 tests g
  c38cf14f ckpt 1969: R66: F1,F2,F3,F5,F6,F7,F8,F9,F10,F14,F15,F16,F22,F24 written, not compiled
  c347e76c ckpt 1964: R63 released: swoop-v0.7.0-alpha39 (code 50), run 50368642782 green (unit te
  9c24b48e ckpt 1963: R63: Clear all in the clipboard panel also empties Android's clipboard (clea
  4e64f3c0 ckpt 1962: gated swoop-v0.7.0-alpha38 (ime code 49) and pushed it: handoff self-test, u
  99534ed1 ckpt 1961: pre-ship: Audit fixes: glide learning uses the right glide's shape and revis
  ec5e72e4 ckpt 282: owner's reversal done: the 123 key and symbols page are back (space bar 4.9 u
  4a31f702 ckpt 279: owner reversed N11 (wants the 123 key back: he needs the special symbols). Co
  56c0800e ckpt 275: suggester restores apostrophes (dont -> don't, im -> I'm, ill -> I'll only wh
  4eecb24f ckpt 272: N10-N14 done in code and tests: glide survives an address bar's inline comple
```

(8 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
