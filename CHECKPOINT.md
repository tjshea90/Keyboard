# CHECKPOINT 1914 — read me first, then TASKS.md

**Written:** 2026-12-11T21:36:25Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-7b06ce39-wbxpzb` · **builds on:** `831d300f` (this checkpoint is the commit after it)

## Just done
R55-3 shipped gates for swoop-v0.7.0-alpha29 (code 40); full build dispatched: run 48880830143 at 831d300f; real-swipe lab AFTER 12703 swipes 94.40/97.11 = alpha28 (lab run 48879090406; its BEFORE side cannot compile the new tests against alpha28 main: retryContext/version)

## Do this next
wait until run 48880830143 conclusion=success (gh api repos/tjshea90/Keyboard/actions/runs/48880830143 --jq .conclusion), then bash tools/record-release.sh swoop-v0.7.0-alpha29 with the ship note; NEVER ship alpha29 twice; then plain-words report to owner

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  831d300f ckpt 1913: gated swoop-v0.7.0-alpha29 (ime code 40) and pushed it: handoff self-test, u
  1058df91 ckpt 1911: R55-2 all fixes in + tests: forget-done-after-io (UpdateSafetyTest), first-d
  dffb014a ckpt 1900: R55-2 core: decoder trust numbers pass-local (B-F1), per-path visit table + 
  2df8841d ckpt 1890: R55-1 verdict draft research/R55-alpha28-audit-verdicts.md; new labs Suggest
  118a34c8 ckpt 1886: R55 request written into TASKS.md (two alpha28 audits)
  c71c7284 ckpt 1844: released swoop-v0.7.0-alpha28 (code 39), recorded
  9f9bf9de ckpt 1843: gated swoop-v0.7.0-alpha28 (code 39) by hand: ship.sh's local suite step can
  29115f3a ckpt 1842: R54 fixes in: core tests green here, all three decode digests byte-identical
  f90e2a8a ckpt 1841: released swoop-v0.7.0-alpha27 (code 38), recorded
  28703295 ckpt 1840: gated swoop-v0.7.0-alpha27 (code 38) by hand: ship.sh's local suite step can
```
