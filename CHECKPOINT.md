# CHECKPOINT 1635 — read me first, then TASKS.md

**Written:** 2026-12-06T19:36:26Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `2477200` (this checkpoint is the commit after it)

## Just done
R46 MEASURED on real swipes (3 slices incl. the TEST split): the official encoder as a second opinion on our decoder is about 0.6 points BEHIND the open one we ship (hybrid first choice test 94.56 vs 95.13, dev 92.41 vs 93.57, dev2 92.07 vs 92.97), top 3 equal; own-frame input is no better; it picks shorter words (soft emissions); a per-letter bonus b~1 on log P helps both (open 93.95->94.27 pooled, official 92.86->93.67) so the bonus is a free gain for the shipped network; forward 9.3 ms official vs 14.6 ms open on x86; findings in research/R46 section 3c; R46NetLab test added; RealSwipeEval.Item carries the raw corpus coordinates

## Do this next
next: read the FUTO paper (arXiv 2606.25247, via the web-fetch agent) for what the decoder magic_macaw and the beam search add; then decide: (1) trie beam search lab on official emissions (Kotlin, written from the algorithm, standalone top-1 on the same slices, with our lexicon frequencies), (2) convert magic_macaw (.pte DFSMN) with pte_xnn.py if the paper says it adds >= 3 points, (3) adopt the length bonus b for the shipped network in ShapeRescorer (measured +0.3); honest message to the owner if the official network does not beat the open one

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M research/R46-futo-official-model.md

## Last ten checkpoints
```
  030cda2 ckpt 1629: R46-3 FutoNet (pure Kotlin) written and GOLDEN-TESTED against the real ExecuT
  9bbee60 ckpt 1620: R46-2 DONE: the official FUTO encoder is fully decoded and my numpy copy (too
  21a6b27 ckpt 1615: R46-7 written into TASKS (owner 19:14Z: use FUTO's models and library in Swoo
  0feee33 ckpt 1612: R46-2 progress: tools/futo/pte_xnn.py opens every XNNPACK delegate of the off
  9ecd8e2 ckpt 1605: R46-6 written into TASKS (owner sent the official FUTO swipe-library link); R
  f857e85 ckpt 1602: R46 written into TASKS (owner 2026-12-06 19:04Z: 'yes, add the FUTO credit an
  0b7a41a ckpt 1599: R45 DONE AND RELEASED: swoop-v0.7.0-alpha21 (code 32): Actions run 4768720150
  5beb2c8 ckpt 1597: R45 all four boxes ticked; alpha21 (code 32) gated green (core 783 tests 0 fa
  4ce47f1 ckpt 1596: gated swoop-v0.7.0-alpha21 (ime code 32) and pushed it: handoff self-test, un
  d5a8529 ckpt 1595: pre-ship: R45: learning can no longer turn a common word into a rare look-ali
```

(5 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
