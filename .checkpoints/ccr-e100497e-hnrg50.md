# CHECKPOINT 1649 — read me first, then TASKS.md

**Written:** 2026-12-06T19:52:23Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `34a1381` (this checkpoint is the commit after it)

## Just done
R46: FUTO paper read (decoder adds 0.76 in THEIR search); lab now caches rows, runs FUTO's own length-normalised score, both networks together (no gain), and the REAL runtime's decoder on 6036 real swipes: official encoder+DECODER = 94.88 vs open 94.48 (first choice, pooled; z 1.85, all 3 slices better), alone 93.0 vs 90.6; decision: ship the official stack, drop the open network; findings in research/R46 sections 3d, 3e

## Do this next
port the decoder: write tools/futo/pte_to_swen_decoder.py (named weights p_decoder_*, program constants const#1..#4 = LayerNorm gamma/beta, 8 blocks, graph in research/R46 section 3e), make_golden_decoder.py (real runtime, venv in scratchpad futo/venv), FutoDecoder.kt in :core with a golden test; THEN ShapeRescorer on EmissionNet + Ctc with score w*(logP/L^gamma + beta*L) (gamma 0.5, beta 1.0, w 2.0 as start; re-grid), remove ShapeNet + swipe_encoder.bin + its tests, Settings credit + README notice, release

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M research/R46-futo-official-model.md

## Last ten checkpoints
```
  fc62f7e ckpt 1635: R46 MEASURED on real swipes (3 slices incl. the TEST split): the official enc
  030cda2 ckpt 1629: R46-3 FutoNet (pure Kotlin) written and GOLDEN-TESTED against the real ExecuT
  9bbee60 ckpt 1620: R46-2 DONE: the official FUTO encoder is fully decoded and my numpy copy (too
  21a6b27 ckpt 1615: R46-7 written into TASKS (owner 19:14Z: use FUTO's models and library in Swoo
  0feee33 ckpt 1612: R46-2 progress: tools/futo/pte_xnn.py opens every XNNPACK delegate of the off
  9ecd8e2 ckpt 1605: R46-6 written into TASKS (owner sent the official FUTO swipe-library link); R
  f857e85 ckpt 1602: R46 written into TASKS (owner 2026-12-06 19:04Z: 'yes, add the FUTO credit an
  0b7a41a ckpt 1599: R45 DONE AND RELEASED: swoop-v0.7.0-alpha21 (code 32): Actions run 4768720150
  5beb2c8 ckpt 1597: R45 all four boxes ticked; alpha21 (code 32) gated green (core 783 tests 0 fa
  4ce47f1 ckpt 1596: gated swoop-v0.7.0-alpha21 (ime code 32) and pushed it: handoff self-test, un
```

(13 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
