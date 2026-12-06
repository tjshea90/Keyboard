# CHECKPOINT 1620 — read me first, then TASKS.md

**Written:** 2026-12-06T19:23:37Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `97895aa` (this checkpoint is the commit after it)

## Just done
R46-2 DONE: the official FUTO encoder is fully decoded and my numpy copy (tools/futo/ref_numpy.py) matches the REAL ExecuTorch runtime (installed in scratch venv) on 7 swipes: max diff 1.3e-3 coefficients, 4.8e-4 log-emissions; card example decodes to 'computer'; weights converted bit for bit by tools/futo/pte_to_swen.py (633967 floats, 70 tensors, 2.54 MB); graph written in research/R46-futo-official-model.md section 3b; licence conditions in section 2

## Do this next
next: write core FutoNet.kt (pure Kotlin, same SWEN reader, official front end/stem hardswish/GLU first-half-gate/GRN rms/official 60Hz resample with round()), golden test vs the runtime (dump golden vectors with the scratch venv: LD_LIBRARY_PATH=<scratch>/futo/venv/lib/python3.13/site-packages/nvidia/cu13/lib <scratch>/futo/venv/bin/python <scratch>/futo/gold/compare.py is the pattern), then measure on the real swipes (R42RealTest) before touching the app

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M research/R46-futo-official-model.md

## Last ten checkpoints
```
  21a6b27 ckpt 1615: R46-7 written into TASKS (owner 19:14Z: use FUTO's models and library in Swoo
  0feee33 ckpt 1612: R46-2 progress: tools/futo/pte_xnn.py opens every XNNPACK delegate of the off
  9ecd8e2 ckpt 1605: R46-6 written into TASKS (owner sent the official FUTO swipe-library link); R
  f857e85 ckpt 1602: R46 written into TASKS (owner 2026-12-06 19:04Z: 'yes, add the FUTO credit an
  0b7a41a ckpt 1599: R45 DONE AND RELEASED: swoop-v0.7.0-alpha21 (code 32): Actions run 4768720150
  5beb2c8 ckpt 1597: R45 all four boxes ticked; alpha21 (code 32) gated green (core 783 tests 0 fa
  4ce47f1 ckpt 1596: gated swoop-v0.7.0-alpha21 (ime code 32) and pushed it: handoff self-test, un
  d5a8529 ckpt 1595: pre-ship: R45: learning can no longer turn a common word into a rare look-ali
  20b7713 ckpt 1585: R45-1 bounded learning DONE: GlideDecoder.prior caps what the person's own da
  d596b56 ckpt 1569: R45-3 code: KeysView lead glide (a stroke that starts on a digit/comma/full s
```

(4 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
