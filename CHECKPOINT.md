# CHECKPOINT 1702 — read me first, then TASKS.md

**Written:** 2026-12-06T21:33:56Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `fdca708` (this checkpoint is the commit after it)

## Just done
R47: found and fixed a real gap: the thumb habit the decoder learns (his tablet x -30 dp, plane 17 dp) never reached the FUTO network (raw path); GlideDecoder.corrected()/hasHabit + GlideTyping.decode hands net.rescore the corrected path; R47AdaptLab on 34 real donor sessions: +1.4 points (95.38 vs 94.02, z 5.2) on a tablet-like thumb, neutral on natural hands; HabitPathTest 6 tests green; more candidates (100) no gain; research/R47 written; R47-1 and R47-2 ticked

## Do this next
full suites running (core, ime, lint; log scratchpad/full2.log): when green bump ime/build.gradle.kts to 0.7.0-alpha23 (code 34), bash ship.sh '<plain note>', dispatch android.yml with gh api (ref ccr-e100497e-hnrg50, full_build true), wait, bash tools/record-release.sh swoop-v0.7.0-alpha23, tick R47-3 and R47-4 with claim.sh, answer the owner's question in plain words (uploading to AI = attach files, no live upload; his longer glide-training file would be the first lab on his hand)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  ab76f2c ckpt 1691: R47 written into TASKS in the owner's words (21:06Z: can the new FUTO engine 
  d97fb76 ckpt 1687: R46 DONE AND RELEASED: swoop-v0.7.0-alpha22 (code 33), Actions run 4769729202
  b36442f ckpt 1683: dispatched .github/workflows/android.yml for swoop-v0.7.0-alpha22 (code 33): 
  368efce ckpt 1682: gated swoop-v0.7.0-alpha22 (ime code 33) and pushed it: handoff self-test, un
  a52f0e9 ckpt 1681: pre-ship: Glide reading now uses FUTO's official Swipe models (their path rea
  f27b48a ckpt 1680: R46 BUILT AND GATED: the official FUTO encoder+decoder (FutoNet, FutoDecoder,
  a2ee1c8 ckpt 1649: R46: FUTO paper read (decoder adds 0.76 in THEIR search); lab now caches rows
  fc62f7e ckpt 1635: R46 MEASURED on real swipes (3 slices incl. the TEST split): the official enc
  030cda2 ckpt 1629: R46-3 FutoNet (pure Kotlin) written and GOLDEN-TESTED against the real ExecuT
  9bbee60 ckpt 1620: R46-2 DONE: the official FUTO encoder is fully decoded and my numpy copy (too
```

(10 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
