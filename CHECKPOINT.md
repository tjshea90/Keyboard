# CHECKPOINT 1415 — read me first, then TASKS.md

**Written:** 2026-12-01T20:54:42Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `9614eff` (this checkpoint is the commit after it)

## Just done
owner asked what to send from the Vertanen page (3 screenshots read, kept OUT of the repo in /tmp/attachments); answered: the '64k words, 3-gram, small (39.9 MB)' file; found + fixed a LEAK: the capture hook had copied the private attachment link into INBOX.md and autosave pushed it (commit 33c44f3, public history, not rewritten): removed from INBOX.md, both capture hooks now redact sslip.io/drop links, self-test 80 passed; TASKS R42-5 updated with what to do when the file arrives, R43 recorded

## Do this next
next: (1) when the owner attaches the Vertanen 64k 3-gram file (it arrives as an attachment in /tmp/attachments, NEVER commit it, never repeat its address): inspect its first bytes, then follow TASKS R42-5 steps 1-4 (candidate list via LexiconFile.mergePairs, GLIDE_KLX=<candidate>, measure on real swipes with context + PredictionEval, credit CC BY 4.0 in LICENSE.txt); (2) R42-6 Browser sync needs a session with the Browser checkout; (3) older waiting tests R32f R33f R34f R36f R38f, R41 yes/no

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md
     M research/R42-glide-prediction-research.md

## Last ten checkpoints
```
  c0fe561 ckpt 1410: R42 ALL DONE and ticked (R42-1..4; R42-5 and R42-6 open on purpose). Swoop al
  a8d43c2 ckpt 1407: alpha19 DISPATCHED: android.yml run 46714286786 (run_number 33) on commit cc8
  cc8e21e ckpt 1406: gated swoop-v0.7.0-alpha19 (ime code 30) and pushed it: handoff self-test, un
  4b5779a ckpt 1397: R42 code + research DONE, verification running: (1) GlideParams.rescueBelow=-
  d2c3df4 ckpt 1376: R42 research file started (research/R42-glide-prediction-research.md sections
  70489ae ckpt 1364: R42 written into TASKS.md (owner's words, 4 boxes); starting research + audit
  16bef8b ckpt 1356: R40 ALL DONE and ticked (R40-1..7, R40-6 a-e, parent). Swoop alpha18 RELEASED
  70532b1 ckpt 1349: R40-7 run 1 (46162924215) was VACUOUS: one Backspace right after a glide take
  40dddef ckpt 1340: R40-7 daily-sim DISPATCHED on this repo: run 46162924215 (run_number 17, suit
  0cd4ae8 ckpt 1339: R40-6d DONE: Browser alpha117 released and recorded (https://github.com/tjshe
```

(4 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
