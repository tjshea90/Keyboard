# CHECKPOINT 1710 — read me first, then TASKS.md

**Written:** 2026-12-06T21:57:11Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `d35053b` (this checkpoint is the commit after it)

## Just done
R47 DONE AND RELEASED: swoop-v0.7.0-alpha23 (code 34), Actions run 47705763917 green, recorded in BUILDLOG.md; the FUTO network now gets the thumb-corrected path (lab: +1.4 points on a tablet-like thumb, z 5.2; neutral on natural hands); R47-1..4 ticked; R47-5 written (waits on the owner); NOT run on the tablet or phone

## Do this next
Nothing in flight. Wait for the owner: (1) a longer glide-training file (500+ strokes) -> R47AdaptLab-style replay on HIS hand, (2) his yes/no on a 'Save my glide mistakes' button, (3) Diagnostics after a day on alpha23 (asked-about count, avg/worst ms on the tablet, thumb habit). If the tablet average is over ~300 ms: speed work in core/.../glide/NetOps.kt + FutoStack (second thread parallel to the decode). Still open from before: 400 MB language model (advice: leave it), his learning export (cleaner ready: LEARN_FILE, LEARN_OUT), delete the leftover browser keyboard code (no visible change)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  e893ca5 ckpt 1705: dispatched android.yml for swoop-v0.7.0-alpha23 (code 34): run id 47705763917
  8b4295e ckpt 1704: gated swoop-v0.7.0-alpha23 (ime code 34) and pushed it: handoff self-test, un
  a73740a ckpt 1702: R47: found and fixed a real gap: the thumb habit the decoder learns (his tabl
  ab76f2c ckpt 1691: R47 written into TASKS in the owner's words (21:06Z: can the new FUTO engine 
  d97fb76 ckpt 1687: R46 DONE AND RELEASED: swoop-v0.7.0-alpha22 (code 33), Actions run 4769729202
  b36442f ckpt 1683: dispatched .github/workflows/android.yml for swoop-v0.7.0-alpha22 (code 33): 
  368efce ckpt 1682: gated swoop-v0.7.0-alpha22 (ime code 33) and pushed it: handoff self-test, un
  a52f0e9 ckpt 1681: pre-ship: Glide reading now uses FUTO's official Swipe models (their path rea
  f27b48a ckpt 1680: R46 BUILT AND GATED: the official FUTO encoder+decoder (FutoNet, FutoDecoder,
  a2ee1c8 ckpt 1649: R46: FUTO paper read (decoder adds 0.76 in THEIR search); lab now caches rows
```

(3 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
