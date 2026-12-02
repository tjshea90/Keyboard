# CHECKPOINT 1522 — read me first, then TASKS.md

**Written:** 2026-12-02T05:24:38Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `c5ef53c` (this checkpoint is the commit after it)

## Just done
R44-5 Swoop side: ship.sh syncs the Browser branch in every Swoop release and refuses when still behind; sync-browser.sh --status compares the model sha too (self-test 81 passed); status OK now; finding: MiniNav.openKeyboard uses the REAL Swoop whenever navSwoop(true) (Swoop chosen + link on), the panel's own keyboard only shows otherwise, and the panel's PageField cannot even read the page's text (insert/deleteBefore/enter/moveCursor only): an EditorBridge over it is a large job

## Do this next
next: wait for Browser run 46816525594 (background wait script, id bdx2i4v26 / scratchpad waitrun.sh); on success bash /home/user/Browser/tools/record-release.sh kestrel-g-v0.3.0-alpha121 'note'; tell the owner the Release link in plain words and ask the ONE plain question: when he taps the keyboard in the browser, is it exactly Swoop (same look) or a smaller different keyboard? (the answer decides R44-3/R44-4: if Swoop floats there is nothing to mirror, if the small one shows then Swoop is not chosen or the Kestrel Settings switch is off); R44-3 provider and R44-4 EditorBridge stay planned in docs/KESTREL-LINK.md section 7

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  91dd633 ckpt 1519: R44-2: Browser JVM suites green (core 2375 tests, 30 skipped; app 528; 0 fail
  62d6daa ckpt 1517: R44-1 done (Browser attached, own branch), R44-2 code pushed on the Browser b
  7a85845 ckpt 1515: owner (angry): Swoop and the browser keyboard must be IDENTICAL at all times,
  2150dea ckpt 1512: owner angry at task codes in my replies (R41 etc.): explained R41 and the oth
  d596787 ckpt 1509: found why no machine can fetch the large model: Cloudflare bot check (403, cf
  edd0405 ckpt 1506: owner asked how to upload from his phone while logged in to the VPS as root: 
  c07accc ckpt 1502: owner showed his server terminal (screenshot kept out of the repo): the large
  7dec940 ckpt 1499: owner asked if Termux can send the 400 MB file to his server: answered (ssh i
  ade561c ckpt 1496: owner asked how to get the 400 MB file onto his server (Vigilant Lite says to
  2540182 ckpt 1493: owner asked if his VPS can download the large model itself: answered (wget/cu
```

(2 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
