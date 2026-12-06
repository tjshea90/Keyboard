# CHECKPOINT 1687 — read me first, then TASKS.md

**Written:** 2026-12-06T20:39:19Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `7b41c21` (this checkpoint is the commit after it)

## Just done
R46 DONE AND RELEASED: swoop-v0.7.0-alpha22 (code 33), Actions run 47697292028 green, recorded in BUILDLOG.md, all R46 boxes ticked; official FUTO encoder+decoder are the only glide network, credit in Settings + README, old open network deleted; NOT run on the tablet or phone, tablet speed of the new network not measured

## Do this next
Nothing in flight. Wait for the owner's reply (tablet Diagnostics after a day: look at 'shape model loaded ... avg X ms, worst Y ms'; if avg is over ~300 ms on the tablet do speed work in core/.../glide/NetOps.kt / FutoStack: run the net on a second thread parallel to the decode, or ask only when the top two are close). Optional, only if wanted: delete the leftover browser keyboard code (no visible change); evaluate FUTO context LMs chosen_planarian / hungry_jellyfish against en.klm in R46NetLab; owner decisions still open: 400 MB language model (advice: leave it), his learning export (cleaner ready: LEARN_FILE, LEARN_OUT), a longer glide-training file (500+ strokes)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  b36442f ckpt 1683: dispatched .github/workflows/android.yml for swoop-v0.7.0-alpha22 (code 33): 
  368efce ckpt 1682: gated swoop-v0.7.0-alpha22 (ime code 33) and pushed it: handoff self-test, un
  a52f0e9 ckpt 1681: pre-ship: Glide reading now uses FUTO's official Swipe models (their path rea
  f27b48a ckpt 1680: R46 BUILT AND GATED: the official FUTO encoder+decoder (FutoNet, FutoDecoder,
  a2ee1c8 ckpt 1649: R46: FUTO paper read (decoder adds 0.76 in THEIR search); lab now caches rows
  fc62f7e ckpt 1635: R46 MEASURED on real swipes (3 slices incl. the TEST split): the official enc
  030cda2 ckpt 1629: R46-3 FutoNet (pure Kotlin) written and GOLDEN-TESTED against the real ExecuT
  9bbee60 ckpt 1620: R46-2 DONE: the official FUTO encoder is fully decoded and my numpy copy (too
  21a6b27 ckpt 1615: R46-7 written into TASKS (owner 19:14Z: use FUTO's models and library in Swoo
  0feee33 ckpt 1612: R46-2 progress: tools/futo/pte_xnn.py opens every XNNPACK delegate of the off
```

(2 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
