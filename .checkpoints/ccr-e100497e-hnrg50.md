# CHECKPOINT 1629 — read me first, then TASKS.md

**Written:** 2026-12-06T19:28:56Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `d86b1f3` (this checkpoint is the commit after it)

## Just done
R46-3 FutoNet (pure Kotlin) written and GOLDEN-TESTED against the real ExecuTorch runtime: 6 cases agree (probabilities within 1.4e-5, likely classes' log within 1.6e-4, coefficients 2.6e-4, gate 1e-5, resampling 1.2e-7; card swipe reads 'computer'); official weights converted bit for bit committed once as ime/src/main/assets/glide/futo_encoder.bin (sha256 2817fe12...faeb, from the .pte whose hash 725242ba...fbaf matches the card's metadata) + futo-swipe-LICENSE.md unchanged; Ctc.kt + EmissionNet interface added; core/src/test/resources/futo/golden.txt; NOT yet wired into the app, old network still active

## Do this next
next: refactor ShapeRescorer to take EmissionNet (FutoNet or ShapeNet) + Ctc.logP, R42RealTest/ShapeNetEvalTest lab: add a net choice (env FUTO=1) and measure old vs official on real swipes slices A B and C (test split) with R42_FILES=A,B,C REAL_SWIPES=1: first/top3, network alone, hybrid weight sweep, gate sweep; time per forward on this machine (x86) and decide; then trie beam search lab (R46-3b); then the speed work (tablet averaged 270 ms per glide with the old net)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  9bbee60 ckpt 1620: R46-2 DONE: the official FUTO encoder is fully decoded and my numpy copy (too
  21a6b27 ckpt 1615: R46-7 written into TASKS (owner 19:14Z: use FUTO's models and library in Swoo
  0feee33 ckpt 1612: R46-2 progress: tools/futo/pte_xnn.py opens every XNNPACK delegate of the off
  9ecd8e2 ckpt 1605: R46-6 written into TASKS (owner sent the official FUTO swipe-library link); R
  f857e85 ckpt 1602: R46 written into TASKS (owner 2026-12-06 19:04Z: 'yes, add the FUTO credit an
  0b7a41a ckpt 1599: R45 DONE AND RELEASED: swoop-v0.7.0-alpha21 (code 32): Actions run 4768720150
  5beb2c8 ckpt 1597: R45 all four boxes ticked; alpha21 (code 32) gated green (core 783 tests 0 fa
  4ce47f1 ckpt 1596: gated swoop-v0.7.0-alpha21 (ime code 32) and pushed it: handoff self-test, un
  d5a8529 ckpt 1595: pre-ship: R45: learning can no longer turn a common word into a rare look-ali
  20b7713 ckpt 1585: R45-1 bounded learning DONE: GlideDecoder.prior caps what the person's own da
```

(8 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
