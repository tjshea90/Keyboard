# CHECKPOINT 1489 — read me first, then TASKS.md

**Written:** 2026-12-02T02:24:54Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `4f60907` (this checkpoint is the commit after it)

## Just done
lm-eval moved into count-pairs.yml (GitHub can only dispatch a workflow that exists on the default branch): input large_lm_eval, job lm-eval; YAML valid, self-test 81 passed

## Do this next
next: dispatch count-pairs.yml on claude/high-effort-task-c2iadv with inputs[large_lm_eval]=true (gh api -X POST repos/tjshea90/Keyboard/actions/workflows/count-pairs.yml/dispatches -f ref=claude/high-effort-task-c2iadv -f inputs[large_lm_eval]=true), read the job log for 'model trigram' (small = -3.9280); decide per ckpt 1486

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  170807c ckpt 1486: owner asked: can the 400 MB large model run on the 2 GB tablet? Authors' Tabl
  4b0943e ckpt 1481: R42-5 ALL DONE: swoop-v0.7.0-alpha20 RELEASED AND RECORDED (https://github.co
  e71de79 ckpt 1478: alpha20 DISPATCHED: android.yml run 46778466776 (run_number 34) on commit e5a
  e5a1d87 ckpt 1477: gated swoop-v0.7.0-alpha20 (ime code 31) and pushed it: handoff self-test, un
  03de865 ckpt 1475: R42-5 verified on real Android: emulator smoke API 29 (run 46775237987) and A
  35a1794 ckpt 1471: R42-5 ready to ship as alpha20: model asset committed once, memory guard (72 
  55b5a1a ckpt 1465: R42-5: model chosen = frequency-unigram variant (en_freq): real swipes A+B fi
  14c0469 ckpt 1456: R42-5 first measurement WITH the model (KN unigram): strip next word in 3 28.
  9ffdb51 ckpt 1448: R42-5c integration code DONE + 9 tests green: Lexicon.context (ContextModel o
  49e8918 ckpt 1443: R42-5a DONE: ContextModel (back-off trigram LM aligned to our word ids, KLM1 
```

(2 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
