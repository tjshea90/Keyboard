# CHECKPOINT 1612 — read me first, then TASKS.md

**Written:** 2026-12-06T19:12:43Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `b0ee964` (this checkpoint is the commit after it)

## Just done
R46-2 progress: tools/futo/pte_xnn.py opens every XNNPACK delegate of the official fp32 encoder (schemas from the ExecuTorch 1.6 wheel read in the scratchpad, not installed); front end seen: savgol d1_x/d1_y depthwise convs (7 taps) on the x/y track, atan2 heading, diff, wrap by +-2pi, cumsum (unwrapped heading); blocks have GRN with parameters (program constants) like ours; owner pasted FUTO page text: a dictionary-constrained beam search is needed -> R46-3b written

## Do this next
next: python3 -I tools/futo/pte_xnn.py <scratch>/futo/hf/honorable_sturgeon/model_fp32.pte 5 6 7 8 9 10 11 ... for the rest (stem input_conv, block ops, adapter, coeff/lambda heads, the masked log_softmax in the portable ops), write the numbers into research/R46-futo-official-model.md section 'graph', then tools/futo/pte_to_swen.py (named weights + program constants -> a new weight file) and core FutoNet in Kotlin

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  9ecd8e2 ckpt 1605: R46-6 written into TASKS (owner sent the official FUTO swipe-library link); R
  f857e85 ckpt 1602: R46 written into TASKS (owner 2026-12-06 19:04Z: 'yes, add the FUTO credit an
  0b7a41a ckpt 1599: R45 DONE AND RELEASED: swoop-v0.7.0-alpha21 (code 32): Actions run 4768720150
  5beb2c8 ckpt 1597: R45 all four boxes ticked; alpha21 (code 32) gated green (core 783 tests 0 fa
  4ce47f1 ckpt 1596: gated swoop-v0.7.0-alpha21 (ime code 32) and pushed it: handoff self-test, un
  d5a8529 ckpt 1595: pre-ship: R45: learning can no longer turn a common word into a rare look-ali
  20b7713 ckpt 1585: R45-1 bounded learning DONE: GlideDecoder.prior caps what the person's own da
  d596b56 ckpt 1569: R45-3 code: KeysView lead glide (a stroke that starts on a digit/comma/full s
  79d4365 ckpt 1549: R45 (owner 2026-12-06: ridiculous glide predictions the->thee, glide that typ
  4b3c7a4 ckpt 1540: owner pasted the tablet Diagnostics (alpha20): the language model loaded in 8
```

(6 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
