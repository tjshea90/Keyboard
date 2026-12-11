# CHECKPOINT 1823 — read me first, then TASKS.md

**Written:** 2026-12-10T06:43:52Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-1aea65d8-lrmn24` · **builds on:** `5ad1f8a` (this checkpoint is the commit after it)

## Just done
R51 done and shipped: gated swoop-v0.7.0-alpha26 (code 37), dispatched android.yml run 48489652998

## Do this next
wait until run 48489652998 conclusion=success (gh api repos/tjshea90/Keyboard/actions/runs/48489652998 --jq .conclusion), then bash tools/record-release.sh swoop-v0.7.0-alpha26 'Typing check keeps words and numbers in private tabs too (never passwords), up to 5000 entries; fixes a tapped word landing before a glided word when typing fast', then give owner https://github.com/tjshea90/Keyboard/releases/tag/swoop-v0.7.0-alpha26 in plain words

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  5ad1f8a ckpt 1822: gated swoop-v0.7.0-alpha26 (ime code 37) and pushed it: handoff self-test, un
  7457e0d ckpt 1821: pre-ship: Typing check keeps words and numbers in private tabs too (never pas
  45e25b6 ckpt 1819: R51-1/2/3 coded: diary in private tabs + numbers + 5000; KeyboardPresenter la
  dc7a9ba ckpt 1811: R51-1/2 coded+core tests green (diaryAllowed in FieldInfo, TypingLog digits+5
  e0e37ac ckpt 1805: R51 written into TASKS (owner: typing check keeps private-tab words+numbers, 
  e1a45e5 ckpt 1785: dispatched android.yml for swoop-v0.7.0-alpha25 (code 36): run id 48477760069
  e7184da ckpt 1784: gated swoop-v0.7.0-alpha25 (ime code 36) and pushed it: handoff self-test, un
  9849978 ckpt 1783: R50-1..6 DONE and green: :core 826 tests 0 failures, :ime 401 tests (1 real b
  0f8998b ckpt 1778: R50-6 coded (not yet compiled): TypingLog.blocks/context + 2 core tests, Typi
  3b68a12 ckpt 1774: R50-6 written into TASKS (owner: words in typed order with a time every ~20 w
```
