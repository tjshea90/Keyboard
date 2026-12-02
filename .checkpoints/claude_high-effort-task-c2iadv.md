# CHECKPOINT 1537 — read me first, then TASKS.md

**Written:** 2026-12-02T06:07:35Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `cbcae91` (this checkpoint is the commit after it)

## Just done
R42-7h: the large model measured (research/R42 section 10.2): compiled 309 MB (11.4M bigrams, 28.4M trigrams), sentences -3.928 -> -3.820 nats/word, strip next word in 3 40.8 -> 41.8, keystrokes saved 58.5 -> 59.2, real glides first 93.46 -> 93.73; Browser alpha122 RELEASED + recorded (run 46818738027); hooks now redact duckdns and /drop/ links (the owner's link had leaked into INBOX.md; scrubbed, history keeps it); tools glideContext heap 6g, core TEST_HEAP env

## Do this next
next: WAIT for the owner: (1) build the large model or not (design in research/R42 section 10.2; middle option: prune to 80-120 MB and measure the curve first); (2) Diagnostics paste from the newest Swoop on the tablet. Meanwhile (no owner needed): Browser TASKS KBR44-2 delete the dead keyboard code from MiniNav (compile-driven; see docs/KESTREL-LINK.md top note); remove the scratch files nowhere in the repo (they are in the scratchpad only)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md
     M research/R42-glide-prediction-research.md

## Last ten checkpoints
```
  23f1753 ckpt 1531: owner: the 400 MB file is on his server, fetch and study; no link in his mess
  b0f4359 ckpt 1528: docs/KESTREL-LINK.md: one-keyboard decision on top (sections 4-7 are history)
  b70130d ckpt 1527: R44-6 stage 1: the browser always uses Swoop (navSwoop always true, switch + 
  69fa119 ckpt 1525: owner decided: the browser ALWAYS uses Swoop, no second keyboard at all (R44-
  de4fe03 ckpt 1522: R44-5 Swoop side: ship.sh syncs the Browser branch in every Swoop release and
  91dd633 ckpt 1519: R44-2: Browser JVM suites green (core 2375 tests, 30 skipped; app 528; 0 fail
  62d6daa ckpt 1517: R44-1 done (Browser attached, own branch), R44-2 code pushed on the Browser b
  7a85845 ckpt 1515: owner (angry): Swoop and the browser keyboard must be IDENTICAL at all times,
  2150dea ckpt 1512: owner angry at task codes in my replies (R41 etc.): explained R41 and the oth
  d596787 ckpt 1509: found why no machine can fetch the large model: Cloudflare bot check (403, cf
```

(5 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
