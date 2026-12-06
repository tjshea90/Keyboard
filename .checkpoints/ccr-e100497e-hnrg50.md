# CHECKPOINT 1585 — read me first, then TASKS.md

**Written:** 2026-12-06T18:29:10Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `84d8b74` (this checkpoint is the commit after it)

## Just done
R45-1 bounded learning DONE: GlideDecoder.prior caps what the person's own data adds to a SHIPPED-list word at 2+2.5*ln(1+uses) nats over the clean prior (one learned 'of thee' no longer turns every 'the' after 'of' into 'thee'; own words and an empty personal model unchanged), BoundedLearningTest 12 green incl. a table of rare look-alikes (gap >= 6 nats), whole :core:test 774 tests 0 failures 26 skipped; R45-2 research/R45-every-way-to-improve-glide.md written (18 ideas, models, datasets, studies, Claude-assisted review) + LearningReview/LearningReviewTest (reviews and cleans an attached learning export; lab needs LEARN_FILE)

## Do this next
next: (1) ./gradlew --no-daemon :ime:testDebugUnitTest (the ime suite has not run since the decoder change) and :ime:lintDebug; (2) bash tools/claim.sh R45-1 --done 'BoundedLearningTest 12 green, core 774 tests 0 fail' (then R45-2, R45-3, R45); R45-4 is a note: nothing to change, the switch stays off; (3) release alpha21: bump ime/build.gradle.kts to 0.7.0-alpha21 (32), bash ship.sh 'note', dispatch android.yml with gh api (REST), wait, bash tools/record-release.sh <tag> 'note', give the owner the Release link; (4) final plain-English reply, NO task codes, say nothing ran on the tablet/phone; (5) bash tools/sync-browser.sh --status (Browser not attached: no-op, note it)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  d596b56 ckpt 1569: R45-3 code: KeysView lead glide (a stroke that starts on a digit/comma/full s
  79d4365 ckpt 1549: R45 (owner 2026-12-06: ridiculous glide predictions the->thee, glide that typ
  4b3c7a4 ckpt 1540: owner pasted the tablet Diagnostics (alpha20): the language model loaded in 8
  abf91b4 ckpt 1537: R42-7h: the large model measured (research/R42 section 10.2): compiled 309 MB
  23f1753 ckpt 1531: owner: the 400 MB file is on his server, fetch and study; no link in his mess
  b0f4359 ckpt 1528: docs/KESTREL-LINK.md: one-keyboard decision on top (sections 4-7 are history)
  b70130d ckpt 1527: R44-6 stage 1: the browser always uses Swoop (navSwoop always true, switch + 
  69fa119 ckpt 1525: owner decided: the browser ALWAYS uses Swoop, no second keyboard at all (R44-
  de4fe03 ckpt 1522: R44-5 Swoop side: ship.sh syncs the Browser branch in every Swoop release and
  91dd633 ckpt 1519: R44-2: Browser JVM suites green (core 2375 tests, 30 skipped; app 528; 0 fail
```

(15 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
