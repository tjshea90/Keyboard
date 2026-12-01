# CHECKPOINT 1419 — read me first, then TASKS.md

**Written:** 2026-12-01T21:25:45Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `7988187` (this checkpoint is the commit after it)

## Just done
owner asked: can he upload the Vertanen file to his VPS and have me download it there: answered yes (the sandbox already fetched his screenshots from that server); widened both capture hooks to redact ANY link on his sslip.io server (a link he sends for the file would otherwise be copied into the PUBLIC INBOX.md); self-test 81 passed; TASKS R42-5 updated

## Do this next
next: when the owner sends the https link to the Vertanen 64k 3-gram small file: curl it into /tmp (NEVER the repo, never repeat the link in chat or files), check size (expect about 39.9 MB) and the first bytes (format unknown), then TASKS R42-5 steps 1-4. If the sandbox refuses that host (network policy), tell the owner and use mcp update_environment to add the exact host only with his approval. Otherwise: R42-6 Browser sync needs a Browser checkout; waiting tests R32f R33f R34f R36f R38f; R41 yes/no

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  29a5a43 ckpt 1415: owner asked what to send from the Vertanen page (3 screenshots read, kept OUT
  c0fe561 ckpt 1410: R42 ALL DONE and ticked (R42-1..4; R42-5 and R42-6 open on purpose). Swoop al
  a8d43c2 ckpt 1407: alpha19 DISPATCHED: android.yml run 46714286786 (run_number 33) on commit cc8
  cc8e21e ckpt 1406: gated swoop-v0.7.0-alpha19 (ime code 30) and pushed it: handoff self-test, un
  4b5779a ckpt 1397: R42 code + research DONE, verification running: (1) GlideParams.rescueBelow=-
  d2c3df4 ckpt 1376: R42 research file started (research/R42-glide-prediction-research.md sections
  70489ae ckpt 1364: R42 written into TASKS.md (owner's words, 4 boxes); starting research + audit
  16bef8b ckpt 1356: R40 ALL DONE and ticked (R40-1..7, R40-6 a-e, parent). Swoop alpha18 RELEASED
  70532b1 ckpt 1349: R40-7 run 1 (46162924215) was VACUOUS: one Backspace right after a glide take
  40dddef ckpt 1340: R40-7 daily-sim DISPATCHED on this repo: run 46162924215 (run_number 17, suit
```

(3 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
