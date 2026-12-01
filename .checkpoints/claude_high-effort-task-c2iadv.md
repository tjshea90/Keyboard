# CHECKPOINT 1456 — read me first, then TASKS.md

**Written:** 2026-12-01T23:34:21Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `92a95b5` (this checkpoint is the commit after it)

## Just done
R42-5 first measurement WITH the model (KN unigram): strip next word in 3 28.7->40.8 %, after 2 letters first 56.5->69.1, keystrokes saved 51.7->58.6 %; real swipes first 93.14->93.34; revision at margin 2.0: 50/39/3 -> 103/81/4; side effect: wrong RARE firsts 56->109 (model's KN-continuation unigram makes rare tokens look likely) -> built en_freq.klm (--frequency-unigram: shipped frequency at the unigram back-off, sentences -3.932 vs -3.928); evaluating it

## Do this next
next: read /tmp/vertanen/f_real.log (R42VAR), f_pred.log, f_post_A/B.log and wrong_freq.tsv vs wrong_off.tsv (python diff like before); if the rare-wrong count is back near 56 and gains stay, that is the model to ship: copy /tmp/vertanen/en_freq.klm to ime/src/main/assets/glide/en.klm (committed ONCE), GlideEval attaches en.klm by default, then run the whole core+ime suites (existing accuracy tests may move: adapt floors honestly), LICENSE credit, lint, ship alpha20. If the rare-wrong count stays high: price rarity from the shipped unigram (decoder param) and test

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M research/R42-glide-prediction-research.md

## Last ten checkpoints
```
  9ffdb51 ckpt 1448: R42-5c integration code DONE + 9 tests green: Lexicon.context (ContextModel o
  49e8918 ckpt 1443: R42-5a DONE: ContextModel (back-off trigram LM aligned to our word ids, KLM1 
  3709d0d ckpt 1436: R42-5 DECISION from data: Vertanen model as TRIGRAM predicts everyday sentenc
  7f23d7a ckpt 1430: owner: file size does not matter, make the APK big if prediction improves (TA
  8a591ab ckpt 1425: Vertanen file RECEIVED and downloaded to /tmp/vertanen/lm_small.arpa.gz (outs
  a5f04bd ckpt 1422: owner said the Vertanen file is in the 'to claude' section of his VPS, but th
  a64b641 ckpt 1419: owner asked: can he upload the Vertanen file to his VPS and have me download 
  29a5a43 ckpt 1415: owner asked what to send from the Vertanen page (3 screenshots read, kept OUT
  c0fe561 ckpt 1410: R42 ALL DONE and ticked (R42-1..4; R42-5 and R42-6 open on purpose). Swoop al
  a8d43c2 ckpt 1407: alpha19 DISPATCHED: android.yml run 46714286786 (run_number 33) on commit cc8
```

(7 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
