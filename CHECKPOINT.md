# CHECKPOINT 1471 — read me first, then TASKS.md

**Written:** 2026-12-02T00:02:39Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `56ffce5` (this checkpoint is the commit after it)

## Just done
R42-5 ready to ship as alpha20: model asset committed once, memory guard (72 MB free) + load on the preview thread, Diagnostics 'language model with ... ready after N ms' / 'NOT loaded', debug-only SwoopDiag note + emu smoke step 4b asserts the model loaded on Android; docs/DICTIONARY.md section; version 0.7.0-alpha20 code 31; full suites were green with the model (core 757, ime 377, lint 0 errors) before the guard/note edits; emu-smoke dispatched on this branch: run 46775237987 (run#47) and 46775241619 (run#48), one for API 29 and one for API 36

## Do this next
next: (1) read both smoke runs (gh api repos/tjshea90/Keyboard/actions/runs/<id> --jq .conclusion; jobs; the log line 'the language model was read' or 'was not loaded': gh api repos/tjshea90/Keyboard/actions/runs/<id>/jobs and the job log); if the model did NOT load on the emulator find out why (heap limit vs the 72 MB guard) BEFORE releasing; (2) bash ship.sh 'note' (gates run :core:test :ime:testDebugUnitTest); (3) dispatch android.yml full_build=true with gh api, wait, bash tools/record-release.sh swoop-v0.7.0-alpha20; (4) final plain-words answer. NEVER commit another en.klm

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M docs/DICTIONARY.md
     M ime/build.gradle.kts

## Last ten checkpoints
```
  55b5a1a ckpt 1465: R42-5: model chosen = frequency-unigram variant (en_freq): real swipes A+B fi
  14c0469 ckpt 1456: R42-5 first measurement WITH the model (KN unigram): strip next word in 3 28.
  9ffdb51 ckpt 1448: R42-5c integration code DONE + 9 tests green: Lexicon.context (ContextModel o
  49e8918 ckpt 1443: R42-5a DONE: ContextModel (back-off trigram LM aligned to our word ids, KLM1 
  3709d0d ckpt 1436: R42-5 DECISION from data: Vertanen model as TRIGRAM predicts everyday sentenc
  7f23d7a ckpt 1430: owner: file size does not matter, make the APK big if prediction improves (TA
  8a591ab ckpt 1425: Vertanen file RECEIVED and downloaded to /tmp/vertanen/lm_small.arpa.gz (outs
  a5f04bd ckpt 1422: owner said the Vertanen file is in the 'to claude' section of his VPS, but th
  a64b641 ckpt 1419: owner asked: can he upload the Vertanen file to his VPS and have me download 
  29a5a43 ckpt 1415: owner asked what to send from the Vertanen page (3 screenshots read, kept OUT
```

(5 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
