# CHECKPOINT 1569 — read me first, then TASKS.md

**Written:** 2026-12-06T18:13:50Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `8430201` (this checkpoint is the commit after it)

## Just done
R45-3 code: KeysView lead glide (a stroke that starts on a digit/comma/full stop/space bar becomes a glide once it reaches the letters, cursor slide on the space bar kept; 12 StrokeStartTest + DiagnosticsTest green, whole ime suite 391 tests 0 failures) + numbers-only Diagnostics counters (lead glides, letter presses that moved, screen dropouts, cancels) in InputStats/KeyboardPresenter; R45TwinTest lab (the->thee never from a clean decoder: 0/456 real, 0/9000 simulated)

## Do this next
next: (1) run the pollution probe: R45=1 ./gradlew --no-daemon :core:cleanTest :core:test --tests '*R45TwinTest.howMuchLearningMakesTheeBeatThe*' -i (how many learned uses make thee beat the) and R45=1 REAL_SWIPES=1 --tests '*R45TwinTest.oneLetterAnswers*'; (2) bounded learning in GlideDecoder.prior(): personal lift capped at 2+2.5*ln(1+uses) nats over the clean prior for words of the shipped list, test in new core/src/test/.../BoundedLearningTest.kt and prove clean-state answers unchanged on real swipes (R45TwinTest.realTwins); (3) TwinGuard for identical-shape twins; (4) research/R45-every-way-to-improve-glide.md (two web-fetch readers were launched: FUTO swipe model card/paper arXiv 2606.25247 and Adhikary-Vertanen personal LM paper); (5) tick TASKS R45-3 with bash tools/claim.sh; (6) bash tools/sync-browser.sh after core/.../input changes (InputStats is under it)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  79d4365 ckpt 1549: R45 (owner 2026-12-06: ridiculous glide predictions the->thee, glide that typ
  4b3c7a4 ckpt 1540: owner pasted the tablet Diagnostics (alpha20): the language model loaded in 8
  abf91b4 ckpt 1537: R42-7h: the large model measured (research/R42 section 10.2): compiled 309 MB
  23f1753 ckpt 1531: owner: the 400 MB file is on his server, fetch and study; no link in his mess
  b0f4359 ckpt 1528: docs/KESTREL-LINK.md: one-keyboard decision on top (sections 4-7 are history)
  b70130d ckpt 1527: R44-6 stage 1: the browser always uses Swoop (navSwoop always true, switch + 
  69fa119 ckpt 1525: owner decided: the browser ALWAYS uses Swoop, no second keyboard at all (R44-
  de4fe03 ckpt 1522: R44-5 Swoop side: ship.sh syncs the Browser branch in every Swoop release and
  91dd633 ckpt 1519: R44-2: Browser JVM suites green (core 2375 tests, 30 skipped; app 528; 0 fail
  62d6daa ckpt 1517: R44-1 done (Browser attached, own branch), R44-2 code pushed on the Browser b
```

(12 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
