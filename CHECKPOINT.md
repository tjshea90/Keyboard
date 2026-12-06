# CHECKPOINT 1599 — read me first, then TASKS.md

**Written:** 2026-12-06T18:59:22Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `d68bece` (this checkpoint is the commit after it)

## Just done
R45 DONE AND RELEASED: swoop-v0.7.0-alpha21 (code 32): Actions run 47687201506 green (check, test-jvm, build), Release holds swoop-0.7.0-alpha21.apk (20.6 MB) + sha256, recorded in BUILDLOG.md; Browser link no-op (no Browser checkout, browser pin is swoop-only)

## Do this next
next: R45 needs nothing more from code. WAITING ON THE OWNER: (a) he pastes Diagnostics after a day on alpha21 -> read the touch: line (lead glides, letter presses that moved by distance band, screen dropouts, cancels, glides with no word) and decide whether the tap rule (stayedOnKey, 8 dp margin / 16 dp path in KeysView) leaks; (b) he attaches the learning export -> LEARN_FILE=<path outside the repo> LEARN_OUT=<path> ./gradlew --no-daemon :core:cleanTest :core:test --tests '*LearningReviewTest.labOnTheOwnersFile*' -i, report in plain words, never commit either file; (c) he attaches a longer Glide training file -> fit touch parameters (research/R45 section 5.1); (d) OK for the visible 'powered by FUTO Swipe' notice -> extract the official weights from the .pte (research/R45 section 3.2); (e) older open: his decision on the 400 MB large language model (R42-7), deleting the dead browser keyboard code (R44-6). If none of these arrived: stand by, do not invent work

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  5beb2c8 ckpt 1597: R45 all four boxes ticked; alpha21 (code 32) gated green (core 783 tests 0 fa
  4ce47f1 ckpt 1596: gated swoop-v0.7.0-alpha21 (ime code 32) and pushed it: handoff self-test, un
  d5a8529 ckpt 1595: pre-ship: R45: learning can no longer turn a common word into a rare look-ali
  20b7713 ckpt 1585: R45-1 bounded learning DONE: GlideDecoder.prior caps what the person's own da
  d596b56 ckpt 1569: R45-3 code: KeysView lead glide (a stroke that starts on a digit/comma/full s
  79d4365 ckpt 1549: R45 (owner 2026-12-06: ridiculous glide predictions the->thee, glide that typ
  4b3c7a4 ckpt 1540: owner pasted the tablet Diagnostics (alpha20): the language model loaded in 8
  abf91b4 ckpt 1537: R42-7h: the large model measured (research/R42 section 10.2): compiled 309 MB
  23f1753 ckpt 1531: owner: the 400 MB file is on his server, fetch and study; no link in his mess
  b0f4359 ckpt 1528: docs/KESTREL-LINK.md: one-keyboard decision on top (sections 4-7 are history)
```
