# CHECKPOINT 1605 — read me first, then TASKS.md

**Written:** 2026-12-06T19:09:04Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `2c20358` (this checkpoint is the commit after it)

## Just done
R46-6 written into TASKS (owner sent the official FUTO swipe-library link); R46-2 started: tools/futo/fbread.py + pte_dump.py (minimal flatbuffer reader; official fp32 .pte opened: 1 plan, 379 values, 16 portable operators, 49 XNNPACK delegate calls, 63 named weights in 110 segments; scratch copy of futo-org/futo-swipe in the session scratchpad outside the repo)

## Do this next
next: git clone https://gitlab.futo.org/keyboard/swipe-library into the scratchpad futo folder (outside the repo), read LICENSE + README + input processing + beam search + scoring; then python3 -I tools/futo/pte_dump.py <model_fp32.pte> chain|ops|delegates to recover the op graph; research/R46-futo-official-model.md gets the licence conditions (visible 'powered by FUTO Swipe' notice, licence text with the weights, notice that the weights were converted, no other use of the FUTO name)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  f857e85 ckpt 1602: R46 written into TASKS (owner 2026-12-06 19:04Z: 'yes, add the FUTO credit an
  0b7a41a ckpt 1599: R45 DONE AND RELEASED: swoop-v0.7.0-alpha21 (code 32): Actions run 4768720150
  5beb2c8 ckpt 1597: R45 all four boxes ticked; alpha21 (code 32) gated green (core 783 tests 0 fa
  4ce47f1 ckpt 1596: gated swoop-v0.7.0-alpha21 (ime code 32) and pushed it: handoff self-test, un
  d5a8529 ckpt 1595: pre-ship: R45: learning can no longer turn a common word into a rare look-ali
  20b7713 ckpt 1585: R45-1 bounded learning DONE: GlideDecoder.prior caps what the person's own da
  d596b56 ckpt 1569: R45-3 code: KeysView lead glide (a stroke that starts on a digit/comma/full s
  79d4365 ckpt 1549: R45 (owner 2026-12-06: ridiculous glide predictions the->thee, glide that typ
  4b3c7a4 ckpt 1540: owner pasted the tablet Diagnostics (alpha20): the language model loaded in 8
  abf91b4 ckpt 1537: R42-7h: the large model measured (research/R42 section 10.2): compiled 309 MB
```

(2 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
