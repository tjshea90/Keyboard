# CHECKPOINT 1811 — read me first, then TASKS.md

**Written:** 2026-12-10T06:20:55Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-1aea65d8-lrmn24` · **builds on:** `48a1a7e` (this checkpoint is the commit after it)

## Just done
R51-1/2 coded+core tests green (diaryAllowed in FieldInfo, TypingLog digits+5000, TypingLearner number tracking, GlideSession diaryOn)

## Do this next
R51-3: investigate fast-typing word order glitch in KeyboardPresenter glide decode path (onDecoded async vs next glide/tap); then ime tests ./gradlew :ime:testDebugUnitTest --tests '*Typing*' ; update research/R50-typing-check.md text (2000->5000, digits); bump version alpha26 code 37 and release

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  e0e37ac ckpt 1805: R51 written into TASKS (owner: typing check keeps private-tab words+numbers, 
  e1a45e5 ckpt 1785: dispatched android.yml for swoop-v0.7.0-alpha25 (code 36): run id 48477760069
  e7184da ckpt 1784: gated swoop-v0.7.0-alpha25 (ime code 36) and pushed it: handoff self-test, un
  9849978 ckpt 1783: R50-1..6 DONE and green: :core 826 tests 0 failures, :ime 401 tests (1 real b
  0f8998b ckpt 1778: R50-6 coded (not yet compiled): TypingLog.blocks/context + 2 core tests, Typi
  3b68a12 ckpt 1774: R50-6 written into TASKS (owner: words in typed order with a time every ~20 w
  e875420 ckpt 1769: R50-1..4 coded: core TypingLog + hooks (GlideSession, TypingLearner), host ty
  5c2896b ckpt 1755: R50 written into TASKS (typing check feature, owner 2026-12-10)
  4f27030 ckpt 1743: R49 DONE AND RELEASED: swoop-v0.7.0-alpha24 (code 35), Actions run 4801018406
  13450c3 ckpt 1739: dispatched android.yml for swoop-v0.7.0-alpha24 (code 35): run id 48010184065
```

(5 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
