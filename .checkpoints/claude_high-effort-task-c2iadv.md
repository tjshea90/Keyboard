# CHECKPOINT 1465 — read me first, then TASKS.md

**Written:** 2026-12-01T23:50:17Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `9ee9729` (this checkpoint is the commit after it)

## Just done
R42-5: model chosen = frequency-unigram variant (en_freq): real swipes A+B first 93.14->93.66, top3 96.79->96.94 (with rare price on plain frequency, GlideParams.rareByUnigram default on via forPitchDp), strip next word in 3 28.7->40.8, after 1 letter first 43.0->56.4, after 3 letters in 3 91.8->95.6, keystrokes saved 51.7->58.5, revision at margin 2.0 over both slices 50/39/3 -> 94/79/1; asset ime/src/main/assets/glide/en.klm (37.6 MB, 16 MB deflated) COMMITTED ONCE + en.klm-LICENSE.txt (CC BY 4.0 credit); verify-apk size budget 6000->70000 KB; CLAUDE.md rule: size is no limit, RAM/start-up are; GlideEval attaches en.klm by default

## Do this next
next: run the full verification: ./gradlew --no-build-cache :core:cleanTest :core:test :ime:testDebugUnitTest :ime:lintDebug --continue (model is now attached in all tests that load the real list; adapt any accuracy floor that moved HONESTLY and write why); measure heap + load time (R42_PROBE=1 R42_KLM=ime/src/main/assets/glide/en.klm R42_KLX=.. loadCostOfACandidateList for the model needs a small probe: parse time + heap); research 9.2 section with the final numbers; docs/DICTIONARY.md section; Diagnostics line check; then bump versionCode 31 / 0.7.0-alpha20, bash ship.sh, dispatch android.yml with gh api, wait, record-release. NEVER commit another version of en.klm

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  14c0469 ckpt 1456: R42-5 first measurement WITH the model (KN unigram): strip next word in 3 28.
  9ffdb51 ckpt 1448: R42-5c integration code DONE + 9 tests green: Lexicon.context (ContextModel o
  49e8918 ckpt 1443: R42-5a DONE: ContextModel (back-off trigram LM aligned to our word ids, KLM1 
  3709d0d ckpt 1436: R42-5 DECISION from data: Vertanen model as TRIGRAM predicts everyday sentenc
  7f23d7a ckpt 1430: owner: file size does not matter, make the APK big if prediction improves (TA
  8a591ab ckpt 1425: Vertanen file RECEIVED and downloaded to /tmp/vertanen/lm_small.arpa.gz (outs
  a5f04bd ckpt 1422: owner said the Vertanen file is in the 'to claude' section of his VPS, but th
  a64b641 ckpt 1419: owner asked: can he upload the Vertanen file to his VPS and have me download 
  29a5a43 ckpt 1415: owner asked what to send from the Vertanen page (3 screenshots read, kept OUT
  c0fe561 ckpt 1410: R42 ALL DONE and ticked (R42-1..4; R42-5 and R42-6 open on purpose). Swoop al
```

(8 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
