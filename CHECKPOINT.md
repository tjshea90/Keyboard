# CHECKPOINT 1737 — read me first, then TASKS.md

**Written:** 2026-12-08T07:13:19Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-edfbbd4d-09nb9k` · **builds on:** `d02b116` (this checkpoint is the commit after it)

## Just done
R49 written (owner: release R48 as alpha24, always release updates as new versions); bumped ime to 0.7.0-alpha24 code 35; rule added to CLAUDE.md

## Do this next
bash ship.sh "note" (gates + push), then dispatch .github/workflows/android.yml with ref=ccr-edfbbd4d-09nb9k via gh api repos/tjshea90/Keyboard/actions/workflows/android.yml/dispatches, wait for green, bash tools/record-release.sh swoop-v0.7.0-alpha24 "note", tick R49-1

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M CLAUDE.md
     M TASKS.md
     M ime/build.gradle.kts

## Last ten checkpoints
```
  a3d28a4 ckpt 1734: R48 DONE (not released): back-to-back glide lesson + pick-once fix, :core 800
  518bf59 ckpt 1728: R48-2 coded and green on :core (800 tests): back-to-back glide lesson now mea
  0c00199 ckpt 1721: R48 written into TASKS (Gemini review claims checked: 1 real, 2 stale)
  0578f0a ckpt 1710: R47 DONE AND RELEASED: swoop-v0.7.0-alpha23 (code 34), Actions run 4770576391
  e893ca5 ckpt 1705: dispatched android.yml for swoop-v0.7.0-alpha23 (code 34): run id 47705763917
  8b4295e ckpt 1704: gated swoop-v0.7.0-alpha23 (ime code 34) and pushed it: handoff self-test, un
  a73740a ckpt 1702: R47: found and fixed a real gap: the thumb habit the decoder learns (his tabl
  ab76f2c ckpt 1691: R47 written into TASKS in the owner's words (21:06Z: can the new FUTO engine 
  d97fb76 ckpt 1687: R46 DONE AND RELEASED: swoop-v0.7.0-alpha22 (code 33), Actions run 4769729202
  b36442f ckpt 1683: dispatched .github/workflows/android.yml for swoop-v0.7.0-alpha22 (code 33): 
```

(2 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
