# CHECKPOINT 1475 — read me first, then TASKS.md

**Written:** 2026-12-02T00:17:54Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `bc524c9` (this checkpoint is the commit after it)

## Just done
R42-5 verified on real Android: emulator smoke API 29 (run 46775237987) and API 36 (rerun 46776842404) both 0 failures with 'the language model was read' (500 ms / 819 ms); ship gate fixed: GlideTyping queued a task on the preview executor even without a model loader (GlideSupportTest.onlyOneLivePreviewRunsAtATimeTheRestAreDropped) -> loadContext is now nullable and nothing is queued without it; ship.sh gates re-running

## Do this next
next: when /tmp/claude-0/ship4.log says 'ready for GitHub to build' (or re-run bash ship.sh 'note' if lost): dispatch android.yml on claude/high-effort-task-c2iadv with gh api -X POST repos/tjshea90/Keyboard/actions/workflows/android.yml/dispatches -f ref=... -f inputs[full_build]=true -f inputs[note]=...; wait; check the Release has the APK (about 21 MB) and the size gate (70000 KB) passed; bash tools/record-release.sh swoop-v0.7.0-alpha20 'note'; tick R42-5e; final plain-words answer incl. what is NOT proven (tablet/phone, real thumb, texting register; Browser needs en.klm + sync R42-6) and the optional 'large' 400 MB model

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  35a1794 ckpt 1471: R42-5 ready to ship as alpha20: model asset committed once, memory guard (72 
  55b5a1a ckpt 1465: R42-5: model chosen = frequency-unigram variant (en_freq): real swipes A+B fi
  14c0469 ckpt 1456: R42-5 first measurement WITH the model (KN unigram): strip next word in 3 28.
  9ffdb51 ckpt 1448: R42-5c integration code DONE + 9 tests green: Lexicon.context (ContextModel o
  49e8918 ckpt 1443: R42-5a DONE: ContextModel (back-off trigram LM aligned to our word ids, KLM1 
  3709d0d ckpt 1436: R42-5 DECISION from data: Vertanen model as TRIGRAM predicts everyday sentenc
  7f23d7a ckpt 1430: owner: file size does not matter, make the APK big if prediction improves (TA
  8a591ab ckpt 1425: Vertanen file RECEIVED and downloaded to /tmp/vertanen/lm_small.arpa.gz (outs
  a5f04bd ckpt 1422: owner said the Vertanen file is in the 'to claude' section of his VPS, but th
  a64b641 ckpt 1419: owner asked: can he upload the Vertanen file to his VPS and have me download 
```

(3 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
