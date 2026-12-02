# CHECKPOINT 1528 — read me first, then TASKS.md

**Written:** 2026-12-02T05:41:35Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `b70130d` (this checkpoint is the commit after it)

## Just done
docs/KESTREL-LINK.md: one-keyboard decision on top (sections 4-7 are history); dead MiniNav keyboard code deletion recorded as still open (entangled with the panel's geometry/drag zones: KeysView ~425 lines, glide block, typing block, keyboard size)

## Do this next
next: wait for Browser run 46818738027 (background waiter bhctm691l prints the conclusion); then record-release alpha122 and answer the owner; then Browser TASKS KBR44-2 deletion of the dead keyboard code (compile-driven: remove KeysView, glide members/functions, typed/syncField/sendEdit/fieldGo/learnFromText, then fix the Listener, BrowserActivity (setGlideEnabled, glideLine, fieldLine, exportLearned/importLearned/forgetLearned, PageFieldInput held), SettingsView export/import buttons, tests in MiniNavTest)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M docs/KESTREL-LINK.md

## Last ten checkpoints
```
  b70130d ckpt 1527: R44-6 stage 1: the browser always uses Swoop (navSwoop always true, switch + 
  69fa119 ckpt 1525: owner decided: the browser ALWAYS uses Swoop, no second keyboard at all (R44-
  de4fe03 ckpt 1522: R44-5 Swoop side: ship.sh syncs the Browser branch in every Swoop release and
  91dd633 ckpt 1519: R44-2: Browser JVM suites green (core 2375 tests, 30 skipped; app 528; 0 fail
  62d6daa ckpt 1517: R44-1 done (Browser attached, own branch), R44-2 code pushed on the Browser b
  7a85845 ckpt 1515: owner (angry): Swoop and the browser keyboard must be IDENTICAL at all times,
  2150dea ckpt 1512: owner angry at task codes in my replies (R41 etc.): explained R41 and the oth
  d596787 ckpt 1509: found why no machine can fetch the large model: Cloudflare bot check (403, cf
  edd0405 ckpt 1506: owner asked how to upload from his phone while logged in to the VPS as root: 
  c07accc ckpt 1502: owner showed his server terminal (screenshot kept out of the repo): the large
```
