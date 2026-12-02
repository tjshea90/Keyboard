# CHECKPOINT 1525 — read me first, then TASKS.md

**Written:** 2026-12-02T05:35:33Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `b452aaf` (this checkpoint is the commit after it)

## Just done
owner decided: the browser ALWAYS uses Swoop, no second keyboard at all (R44-6 replaces R44-3/R44-4); plan: stage 1 behaviour (never open the panel keyboard; no-Swoop = message + download page; drop the Settings switch), stage 2 delete the panel keyboard code + tests, stage 3 remove the model asset and mark the pin swoop-only, docs, release

## Do this next
next: Browser repo, branch claude/high-effort-task-c2iadv, via git -C /home/user/Browser and absolute paths only: read app/src/main/kotlin/app/kestrel/browser/SwoopLink.kt, ui/KeyboardFlow.kt, MiniNav.openKeyboard (line ~302) and the Listener navSwoop/navPageField, find every test of the panel keyboard (MiniNavTest, MiniNavLookTest), then stage 1; alpha121 run 46816525594 still building: record-release when green

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  de4fe03 ckpt 1522: R44-5 Swoop side: ship.sh syncs the Browser branch in every Swoop release and
  91dd633 ckpt 1519: R44-2: Browser JVM suites green (core 2375 tests, 30 skipped; app 528; 0 fail
  62d6daa ckpt 1517: R44-1 done (Browser attached, own branch), R44-2 code pushed on the Browser b
  7a85845 ckpt 1515: owner (angry): Swoop and the browser keyboard must be IDENTICAL at all times,
  2150dea ckpt 1512: owner angry at task codes in my replies (R41 etc.): explained R41 and the oth
  d596787 ckpt 1509: found why no machine can fetch the large model: Cloudflare bot check (403, cf
  edd0405 ckpt 1506: owner asked how to upload from his phone while logged in to the VPS as root: 
  c07accc ckpt 1502: owner showed his server terminal (screenshot kept out of the repo): the large
  7dec940 ckpt 1499: owner asked if Termux can send the 400 MB file to his server: answered (ssh i
  ade561c ckpt 1496: owner asked how to get the 400 MB file onto his server (Vigilant Lite says to
```

(2 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
