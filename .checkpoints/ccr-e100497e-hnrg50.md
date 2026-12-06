# CHECKPOINT 1683 — read me first, then TASKS.md

**Written:** 2026-12-06T20:23:35Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `368efce` (this checkpoint is the commit after it)

## Just done
dispatched .github/workflows/android.yml for swoop-v0.7.0-alpha22 (code 33): run id 47697292028 on branch ccr-e100497e-hnrg50, head 368efce, full_build true

## Do this next
WAIT for run 47697292028 (gh api repos/tjshea90/Keyboard/actions/runs/47697292028 --jq .conclusion); when success: confirm the Release swoop-v0.7.0-alpha22 shows the APK, then bash tools/record-release.sh swoop-v0.7.0-alpha22 "$(cat <scratchpad>/note.txt or the note in ckpt 1681)", claim.sh R46-5 --done, give the owner the Release link as plain text and the plain-English answer to his five FUTO messages; if the run fails read its annotations (gh api repos/tjshea90/Keyboard/actions/runs/47697292028/jobs) and fix, re-dispatch

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  368efce ckpt 1682: gated swoop-v0.7.0-alpha22 (ime code 33) and pushed it: handoff self-test, un
  a52f0e9 ckpt 1681: pre-ship: Glide reading now uses FUTO's official Swipe models (their path rea
  f27b48a ckpt 1680: R46 BUILT AND GATED: the official FUTO encoder+decoder (FutoNet, FutoDecoder,
  a2ee1c8 ckpt 1649: R46: FUTO paper read (decoder adds 0.76 in THEIR search); lab now caches rows
  fc62f7e ckpt 1635: R46 MEASURED on real swipes (3 slices incl. the TEST split): the official enc
  030cda2 ckpt 1629: R46-3 FutoNet (pure Kotlin) written and GOLDEN-TESTED against the real ExecuT
  9bbee60 ckpt 1620: R46-2 DONE: the official FUTO encoder is fully decoded and my numpy copy (too
  21a6b27 ckpt 1615: R46-7 written into TASKS (owner 19:14Z: use FUTO's models and library in Swoo
  0feee33 ckpt 1612: R46-2 progress: tools/futo/pte_xnn.py opens every XNNPACK delegate of the off
  9ecd8e2 ckpt 1605: R46-6 written into TASKS (owner sent the official FUTO swipe-library link); R
```
