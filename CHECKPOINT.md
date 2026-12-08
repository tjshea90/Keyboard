# CHECKPOINT 1739 — read me first, then TASKS.md

**Written:** 2026-12-08T07:23:41Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-edfbbd4d-09nb9k` · **builds on:** `3aba01c` (this checkpoint is the commit after it)

## Just done
dispatched android.yml for swoop-v0.7.0-alpha24 (code 35): run id 48010184065

## Do this next
wait for run 48010184065 green (gh api repos/tjshea90/Keyboard/actions/runs/48010184065 --jq .conclusion), then bash tools/record-release.sh swoop-v0.7.0-alpha24 "<note from ship>", tick R49-1 with claim.sh, give owner https://github.com/tjshea90/Keyboard/releases/tag/swoop-v0.7.0-alpha24

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  3aba01c ckpt 1738: gated swoop-v0.7.0-alpha24 (ime code 35) and pushed it: handoff self-test, un
  3f1e89d ckpt 1737: R49 written (owner: release R48 as alpha24, always release updates as new ver
  a3d28a4 ckpt 1734: R48 DONE (not released): back-to-back glide lesson + pick-once fix, :core 800
  518bf59 ckpt 1728: R48-2 coded and green on :core (800 tests): back-to-back glide lesson now mea
  0c00199 ckpt 1721: R48 written into TASKS (Gemini review claims checked: 1 real, 2 stale)
  0578f0a ckpt 1710: R47 DONE AND RELEASED: swoop-v0.7.0-alpha23 (code 34), Actions run 4770576391
  e893ca5 ckpt 1705: dispatched android.yml for swoop-v0.7.0-alpha23 (code 34): run id 47705763917
  8b4295e ckpt 1704: gated swoop-v0.7.0-alpha23 (ime code 34) and pushed it: handoff self-test, un
  a73740a ckpt 1702: R47: found and fixed a real gap: the thumb habit the decoder learns (his tabl
  ab76f2c ckpt 1691: R47 written into TASKS in the owner's words (21:06Z: can the new FUTO engine 
```
