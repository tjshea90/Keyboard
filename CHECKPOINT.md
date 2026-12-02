# CHECKPOINT 1517 — read me first, then TASKS.md

**Written:** 2026-12-02T05:09:15Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `31edd14` (this checkpoint is the commit after it)

## Just done
R44-1 done (Browser attached, own branch), R44-2 code pushed on the Browser branch (engine + word list + shape net + en.klm pinned, MiniNav loads the model), JVM suites running; docs/KESTREL-LINK.md section 7: the panel does NOT use InputController/GlideSession/TypingLearner (grep), plan R44-3/4/5

## Do this next
next: when /tmp/claude-0/-home-user-Keyboard/fd5fe4bd-0e19-556c-abb1-76e4dc8fe148/scratchpad/browser-tests.log ends with EXIT 0 and no failures: release the Browser (cd is forbidden: use git -C /home/user/Browser; read its CLAUDE.md release order: bash /home/user/Browser/ship.sh gecko 'note' after bumping gecko versionCode, dispatch its android.yml on branch claude/high-effort-task-c2iadv, record) unless another session is shipping; if red: fix the red tests (systematic-debugging). Then R44-3 (provider) and R44-4 (EditorBridge over PageField) per docs/KESTREL-LINK.md section 7

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md
     M docs/KESTREL-LINK.md

## Last ten checkpoints
```
  7a85845 ckpt 1515: owner (angry): Swoop and the browser keyboard must be IDENTICAL at all times,
  2150dea ckpt 1512: owner angry at task codes in my replies (R41 etc.): explained R41 and the oth
  d596787 ckpt 1509: found why no machine can fetch the large model: Cloudflare bot check (403, cf
  edd0405 ckpt 1506: owner asked how to upload from his phone while logged in to the VPS as root: 
  c07accc ckpt 1502: owner showed his server terminal (screenshot kept out of the repo): the large
  7dec940 ckpt 1499: owner asked if Termux can send the 400 MB file to his server: answered (ssh i
  ade561c ckpt 1496: owner asked how to get the 400 MB file onto his server (Vigilant Lite says to
  2540182 ckpt 1493: owner asked if his VPS can download the large model itself: answered (wget/cu
  509a9c7 ckpt 1490: owner asked whether the 400 MB large model can run on the 2 GB tablet: answer
  e618ae7 ckpt 1489: lm-eval moved into count-pairs.yml (GitHub can only dispatch a workflow that 
```

(1 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
