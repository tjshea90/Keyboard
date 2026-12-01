# CHECKPOINT 1443 — read me first, then TASKS.md

**Written:** 2026-12-01T23:16:25Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `31ce639` (this checkpoint is the commit after it)

## Just done
R42-5a DONE: ContextModel (back-off trigram LM aligned to our word ids, KLM1 file, streaming reader, topFollowers) + 5 tests (random ARPA vs naive) green; R42-5b: :tools:glideContext builds /tmp/vertanen/en.klm from the ARPA in 3 s (37.6 MB, 50 814 words known, 1.90 M bigrams, 2.27 M trigrams); the Kotlin model scores the everyday sentences -3.928 = Python reference (ours -4.845)

## Do this next
next: R42-5c integration: (1) GlideTyping gets an optional loader for the model (ime: assets 'glide/en.klm', optional: missing = old behaviour), loaded in prepare() after the list, stats line; (2) Suggester.logP / contextLogP / nextWords: where the model knows the word, the SHIPPED part (pu share and pb pair) becomes the model's P(word | prev2, prev); personal masses stay on top (nothing learned = exactly the model); START context for no word before; (3) GlideDecoder.prior(): same via decoder.context (@Volatile var) and prev2 id; also nextLnProb for the revision; (4) copy /tmp/vertanen/en.klm to ime/src/main/assets/glide/en.klm ONLY when the integration is tested (35+ MB committed once), LICENSE.txt credit (CC BY 4.0 Vertanen and Kristensson 2019), aaptOptions noCompress is NOT needed (streamed). If /tmp is lost: rebuild with the tools command from the ARPA the owner re-sends

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  3709d0d ckpt 1436: R42-5 DECISION from data: Vertanen model as TRIGRAM predicts everyday sentenc
  7f23d7a ckpt 1430: owner: file size does not matter, make the APK big if prediction improves (TA
  8a591ab ckpt 1425: Vertanen file RECEIVED and downloaded to /tmp/vertanen/lm_small.arpa.gz (outs
  a5f04bd ckpt 1422: owner said the Vertanen file is in the 'to claude' section of his VPS, but th
  a64b641 ckpt 1419: owner asked: can he upload the Vertanen file to his VPS and have me download 
  29a5a43 ckpt 1415: owner asked what to send from the Vertanen page (3 screenshots read, kept OUT
  c0fe561 ckpt 1410: R42 ALL DONE and ticked (R42-1..4; R42-5 and R42-6 open on purpose). Swoop al
  a8d43c2 ckpt 1407: alpha19 DISPATCHED: android.yml run 46714286786 (run_number 33) on commit cc8
  cc8e21e ckpt 1406: gated swoop-v0.7.0-alpha19 (ime code 30) and pushed it: handoff self-test, un
  4b5779a ckpt 1397: R42 code + research DONE, verification running: (1) GlideParams.rescueBelow=-
```

(6 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
