# CHECKPOINT 1527 — read me first, then TASKS.md

**Written:** 2026-12-02T05:40:25Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `b73a722` (this checkpoint is the commit after it)

## Just done
R44-6 stage 1: the browser always uses Swoop (navSwoop always true, switch + mini-keyboard settings gone, not installed = message + download page), model asset removed, KEYBOARD_PIN mode=swoop-only, Swoop tooling (sync-browser.sh, CLAUDE.md) knows; Browser unit suites green; alpha122 (code 223) DISPATCHED: Browser android.yml run 46818738027 on branch claude/high-effort-task-c2iadv

## Do this next
next: wait for Browser run 46818738027 (gh api repos/tjshea90/Browser/actions/runs/46818738027 --jq .conclusion; background until loop in scratchpad waitrun.sh with R changed); when success: bash /home/user/Browser/tools/record-release.sh kestrel-g-v0.3.0-alpha122 'The browser always uses the Swoop keyboard now: ...' then tell the owner the Release link https://github.com/tjshea90/Browser/releases/tag/kestrel-g-v0.3.0-alpha122 in plain words (what is NOT tested on a device: Swoop floating from the panel on the tablet, the not-installed message). Then stage 2: delete the dead keyboard code in MiniNav (KeysView ~line 1462, model, glide engine ~396-611, typed/syncField ~682-830, keyboard geometry) and its MiniNavTest tests; docs/KESTREL-LINK.md rewrite (one keyboard); remove Prefs glide keys after the hand-over window

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  69fa119 ckpt 1525: owner decided: the browser ALWAYS uses Swoop, no second keyboard at all (R44-
  de4fe03 ckpt 1522: R44-5 Swoop side: ship.sh syncs the Browser branch in every Swoop release and
  91dd633 ckpt 1519: R44-2: Browser JVM suites green (core 2375 tests, 30 skipped; app 528; 0 fail
  62d6daa ckpt 1517: R44-1 done (Browser attached, own branch), R44-2 code pushed on the Browser b
  7a85845 ckpt 1515: owner (angry): Swoop and the browser keyboard must be IDENTICAL at all times,
  2150dea ckpt 1512: owner angry at task codes in my replies (R41 etc.): explained R41 and the oth
  d596787 ckpt 1509: found why no machine can fetch the large model: Cloudflare bot check (403, cf
  edd0405 ckpt 1506: owner asked how to upload from his phone while logged in to the VPS as root: 
  c07accc ckpt 1502: owner showed his server terminal (screenshot kept out of the repo): the large
  7dec940 ckpt 1499: owner asked if Termux can send the 400 MB file to his server: answered (ssh i
```

(1 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
