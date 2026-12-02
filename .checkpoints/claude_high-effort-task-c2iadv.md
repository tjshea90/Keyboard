# CHECKPOINT 1502 — read me first, then TASKS.md

**Written:** 2026-12-02T04:48:08Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `de27d32` (this checkpoint is the commit after it)

## Just done
owner showed his server terminal (screenshot kept out of the repo): the large file name exists in his home folder but wget ended Exit 8 and the link was unquoted, so it is empty or an error page; gave him the quoted retry, size check, find command and the Termux-phone route (TASKS R42-7d)

## Do this next
next: WAIT for the owner: link to the large file (about 400 MB, gzip -t OK) on his server; then python3 -I tools/glide/arpa_eval.py --arpa <file> --sentences tools/glide/everyday_sentences.txt (small = -3.9280), per TASKS R42-7; also his Diagnostics paste from alpha20, older waiting tests R32f R33f R34f R36f R38f, R41 yes/no, R42-6 Browser sync

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  7dec940 ckpt 1499: owner asked if Termux can send the 400 MB file to his server: answered (ssh i
  ade561c ckpt 1496: owner asked how to get the 400 MB file onto his server (Vigilant Lite says to
  2540182 ckpt 1493: owner asked if his VPS can download the large model itself: answered (wget/cu
  509a9c7 ckpt 1490: owner asked whether the 400 MB large model can run on the 2 GB tablet: answer
  e618ae7 ckpt 1489: lm-eval moved into count-pairs.yml (GitHub can only dispatch a workflow that 
  170807c ckpt 1486: owner asked: can the 400 MB large model run on the 2 GB tablet? Authors' Tabl
  4b0943e ckpt 1481: R42-5 ALL DONE: swoop-v0.7.0-alpha20 RELEASED AND RECORDED (https://github.co
  e71de79 ckpt 1478: alpha20 DISPATCHED: android.yml run 46778466776 (run_number 34) on commit e5a
  e5a1d87 ckpt 1477: gated swoop-v0.7.0-alpha20 (ime code 31) and pushed it: handoff self-test, un
  03de865 ckpt 1475: R42-5 verified on real Android: emulator smoke API 29 (run 46775237987) and A
```

(2 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
