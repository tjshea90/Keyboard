# CHECKPOINT 1478 — read me first, then TASKS.md

**Written:** 2026-12-02T00:23:51Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `e5a1d87` (this checkpoint is the commit after it)

## Just done
alpha20 DISPATCHED: android.yml run 46778466776 (run_number 34) on commit e5a1d87, branch claude/high-effort-task-c2iadv; gates green (handoff, :core:test, :ime:testDebugUnitTest); emulator smoke API 29 + 36 green with the model loaded; not yet built/published

## Do this next
next: wait for run 46778466776 (gh api repos/tjshea90/Keyboard/actions/runs/46778466776 --jq '.status,.conclusion'; jobs: .../jobs); the verify step has the new 70000 KB size budget; when green and the Release swoop-v0.7.0-alpha20 shows the APK (gh api repos/tjshea90/Keyboard/releases/tags/swoop-v0.7.0-alpha20): bash tools/record-release.sh swoop-v0.7.0-alpha20 '<the note in ckpt 1477>' ; tick R42-5e + R42 parent; final plain-words answer. NEVER ship alpha20 twice

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  e5a1d87 ckpt 1477: gated swoop-v0.7.0-alpha20 (ime code 31) and pushed it: handoff self-test, un
  03de865 ckpt 1475: R42-5 verified on real Android: emulator smoke API 29 (run 46775237987) and A
  35a1794 ckpt 1471: R42-5 ready to ship as alpha20: model asset committed once, memory guard (72 
  55b5a1a ckpt 1465: R42-5: model chosen = frequency-unigram variant (en_freq): real swipes A+B fi
  14c0469 ckpt 1456: R42-5 first measurement WITH the model (KN unigram): strip next word in 3 28.
  9ffdb51 ckpt 1448: R42-5c integration code DONE + 9 tests green: Lexicon.context (ContextModel o
  49e8918 ckpt 1443: R42-5a DONE: ContextModel (back-off trigram LM aligned to our word ids, KLM1 
  3709d0d ckpt 1436: R42-5 DECISION from data: Vertanen model as TRIGRAM predicts everyday sentenc
  7f23d7a ckpt 1430: owner: file size does not matter, make the APK big if prediction improves (TA
  8a591ab ckpt 1425: Vertanen file RECEIVED and downloaded to /tmp/vertanen/lm_small.arpa.gz (outs
```
