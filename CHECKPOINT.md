# CHECKPOINT 1509 — read me first, then TASKS.md

**Written:** 2026-12-02T04:54:16Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `2a6c054` (this checkpoint is the commit after it)

## Just done
found why no machine can fetch the large model: Cloudflare bot check (403, cf-mitigated: challenge) on digitalcommons.mtu.edu, only a real browser passes; link filename=5 article=1001 was right (401 MB); told the owner my server-download advice could not work, recommended skipping the large model; research R42 section 10.1, TASKS R42-7f

## Do this next
next: WAIT for the owner: either he skips the large model (then close R42-7) or he gets the file via phone browser + Termux scp and sends a link; then python3 -I tools/glide/arpa_eval.py --arpa <file> --sentences tools/glide/everyday_sentences.txt (small = -3.9280); also his Diagnostics paste from alpha20, older waiting tests R32f R33f R34f R36f R38f, R41 yes/no, R42-6 Browser sync

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md
     M research/R42-glide-prediction-research.md

## Last ten checkpoints
```
  edd0405 ckpt 1506: owner asked how to upload from his phone while logged in to the VPS as root: 
  c07accc ckpt 1502: owner showed his server terminal (screenshot kept out of the repo): the large
  7dec940 ckpt 1499: owner asked if Termux can send the 400 MB file to his server: answered (ssh i
  ade561c ckpt 1496: owner asked how to get the 400 MB file onto his server (Vigilant Lite says to
  2540182 ckpt 1493: owner asked if his VPS can download the large model itself: answered (wget/cu
  509a9c7 ckpt 1490: owner asked whether the 400 MB large model can run on the 2 GB tablet: answer
  e618ae7 ckpt 1489: lm-eval moved into count-pairs.yml (GitHub can only dispatch a workflow that 
  170807c ckpt 1486: owner asked: can the 400 MB large model run on the 2 GB tablet? Authors' Tabl
  4b0943e ckpt 1481: R42-5 ALL DONE: swoop-v0.7.0-alpha20 RELEASED AND RECORDED (https://github.co
  e71de79 ckpt 1478: alpha20 DISPATCHED: android.yml run 46778466776 (run_number 34) on commit e5a
```

(2 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
