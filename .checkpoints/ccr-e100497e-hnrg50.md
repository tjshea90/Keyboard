# CHECKPOINT 1615 — read me first, then TASKS.md

**Written:** 2026-12-06T19:16:00Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `e11de8a` (this checkpoint is the commit after it)

## Just done
R46-7 written into TASKS (owner 19:14Z: use FUTO's models and library in Swoop, switch every old/outdated model off so nothing runs twice or slows down); still on R46-2 (decoding the official encoder graph)

## Do this next
next: read hf/LICENSE.md (conditions -> research/R46-futo-official-model.md), python3 -I tools/futo/pte_xnn.py <scratch>/futo/hf/honorable_sturgeon/model_fp32.pte 5 6 7 8 ... (stem input_conv, block ops, adapter, coeff/lambda heads, masked log_softmax), try pip install executorch+torch CPU into a scratch venv for golden vectors, then tools/futo/pte_to_swen.py and core FutoNet

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  0feee33 ckpt 1612: R46-2 progress: tools/futo/pte_xnn.py opens every XNNPACK delegate of the off
  9ecd8e2 ckpt 1605: R46-6 written into TASKS (owner sent the official FUTO swipe-library link); R
  f857e85 ckpt 1602: R46 written into TASKS (owner 2026-12-06 19:04Z: 'yes, add the FUTO credit an
  0b7a41a ckpt 1599: R45 DONE AND RELEASED: swoop-v0.7.0-alpha21 (code 32): Actions run 4768720150
  5beb2c8 ckpt 1597: R45 all four boxes ticked; alpha21 (code 32) gated green (core 783 tests 0 fa
  4ce47f1 ckpt 1596: gated swoop-v0.7.0-alpha21 (ime code 32) and pushed it: handoff self-test, un
  d5a8529 ckpt 1595: pre-ship: R45: learning can no longer turn a common word into a rare look-ali
  20b7713 ckpt 1585: R45-1 bounded learning DONE: GlideDecoder.prior caps what the person's own da
  d596b56 ckpt 1569: R45-3 code: KeysView lead glide (a stroke that starts on a digit/comma/full s
  79d4365 ckpt 1549: R45 (owner 2026-12-06: ridiculous glide predictions the->thee, glide that typ
```

(2 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
