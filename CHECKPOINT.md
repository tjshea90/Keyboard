# CHECKPOINT 1490 — read me first, then TASKS.md

**Written:** 2026-12-02T02:26:47Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `e618ae7` (this checkpoint is the commit after it)

## Just done
owner asked whether the 400 MB large model can run on the 2 GB tablet: answered (research/R42 section 10, TASKS R42-7): possible only by memory-mapping a side-loaded file, but authors' Table 15 says just 8 % lower perplexity than the small model we ship (0.083 nats/word vs 0.92 gained), the site refuses BOTH the sandbox and a GitHub runner (run 46794853380, HTTP 403 for all six files), file cannot be committed (100 MB limit); lm-eval job lives in count-pairs.yml (input large_lm_eval), tools/glide/arpa_eval.py --sentences + everyday_sentences.txt measure it in one minute once the owner provides the file

## Do this next
next: WAIT for the owner: (a) his Diagnostics paste from alpha20 on the tablet (line 'language model with ... ready after N ms' or 'NOT loaded: only N MB were free'); (b) his decision on the large model: if yes he puts the large row on his server (link in a message, hooks redact it), then run the arpa_eval measurement (TASKS R42-7). Otherwise older waiting tests R32f R33f R34f R36f R38f, R41 yes/no, R42-6 Browser sync (needs a Browser checkout + en.klm)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md
     M research/R42-glide-prediction-research.md

## Last ten checkpoints
```
  e618ae7 ckpt 1489: lm-eval moved into count-pairs.yml (GitHub can only dispatch a workflow that 
  170807c ckpt 1486: owner asked: can the 400 MB large model run on the 2 GB tablet? Authors' Tabl
  4b0943e ckpt 1481: R42-5 ALL DONE: swoop-v0.7.0-alpha20 RELEASED AND RECORDED (https://github.co
  e71de79 ckpt 1478: alpha20 DISPATCHED: android.yml run 46778466776 (run_number 34) on commit e5a
  e5a1d87 ckpt 1477: gated swoop-v0.7.0-alpha20 (ime code 31) and pushed it: handoff self-test, un
  03de865 ckpt 1475: R42-5 verified on real Android: emulator smoke API 29 (run 46775237987) and A
  35a1794 ckpt 1471: R42-5 ready to ship as alpha20: model asset committed once, memory guard (72 
  55b5a1a ckpt 1465: R42-5: model chosen = frequency-unigram variant (en_freq): real swipes A+B fi
  14c0469 ckpt 1456: R42-5 first measurement WITH the model (KN unigram): strip next word in 3 28.
  9ffdb51 ckpt 1448: R42-5c integration code DONE + 9 tests green: Lexicon.context (ContextModel o
```
