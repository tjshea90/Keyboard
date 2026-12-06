# CHECKPOINT 1705 — read me first, then TASKS.md

**Written:** 2026-12-06T21:45:02Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `8b4295e` (this checkpoint is the commit after it)

## Just done
dispatched android.yml for swoop-v0.7.0-alpha23 (code 34): run id 47705763917, head 8b4295e, full_build true

## Do this next
WAIT for run 47705763917 (gh api repos/tjshea90/Keyboard/actions/runs/47705763917 --jq .conclusion); when success confirm the Release swoop-v0.7.0-alpha23 shows the APK, then bash tools/record-release.sh swoop-v0.7.0-alpha23 "$(cat /tmp/claude-0/s/174882950595/scratchpad/note2.txt)" (the note is also the Release text), bash tools/claim.sh R47-3 --done and R47 R47-4 --done, then answer the owner in plain words; his decisions: a longer glide-training file (first lab on his own hand), optional 'save my glide mistakes' button (breaks the never-log-typed-text rule so it is HIS call)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  8b4295e ckpt 1704: gated swoop-v0.7.0-alpha23 (ime code 34) and pushed it: handoff self-test, un
  a73740a ckpt 1702: R47: found and fixed a real gap: the thumb habit the decoder learns (his tabl
  ab76f2c ckpt 1691: R47 written into TASKS in the owner's words (21:06Z: can the new FUTO engine 
  d97fb76 ckpt 1687: R46 DONE AND RELEASED: swoop-v0.7.0-alpha22 (code 33), Actions run 4769729202
  b36442f ckpt 1683: dispatched .github/workflows/android.yml for swoop-v0.7.0-alpha22 (code 33): 
  368efce ckpt 1682: gated swoop-v0.7.0-alpha22 (ime code 33) and pushed it: handoff self-test, un
  a52f0e9 ckpt 1681: pre-ship: Glide reading now uses FUTO's official Swipe models (their path rea
  f27b48a ckpt 1680: R46 BUILT AND GATED: the official FUTO encoder+decoder (FutoNet, FutoDecoder,
  a2ee1c8 ckpt 1649: R46: FUTO paper read (decoder adds 0.76 in THEIR search); lab now caches rows
  fc62f7e ckpt 1635: R46 MEASURED on real swipes (3 slices incl. the TEST split): the official enc
```
