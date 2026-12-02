# CHECKPOINT 1481 — read me first, then TASKS.md

**Written:** 2026-12-02T00:37:12Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `f276375` (this checkpoint is the commit after it)

## Just done
R42-5 ALL DONE: swoop-v0.7.0-alpha20 RELEASED AND RECORDED (https://github.com/tjshea90/Keyboard/releases/tag/swoop-v0.7.0-alpha20, run 46778466776 green, APK 20.6 MB): back-off trigram language model (Vertanen and Kristensson, CC BY 4.0) in the engine; strip next word in 3 28.7->40.8 %, keystrokes saved 51.7->58.5 %, real swipes first 93.14->93.66 %, revision at margin 2.0 mends 79 and spoils 1 of 9 506 words; emulator-verified loading on Android 10 and 16

## Do this next
next: nothing left on R42-5 except the owner's tests on tablet and phone (glide 'in', 'on', 'as'; type a message and watch the strip's next-word boxes; Settings > Diagnostics line 'language model with ... ready after N ms' or 'NOT loaded'); R42-6 Browser sync (needs a Browser checkout: copy en.klm next to en.klx, run tools/sync-browser.sh); OPTIONAL: the 'large' 400 MB model (digitalcommons mobiletext/2 'Download' on the 64k 3-gram large row) would need memory-mapping, RAM is the limit not APK size; older waiting tests R32f R33f R34f R36f R38f, R41 yes/no

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  e71de79 ckpt 1478: alpha20 DISPATCHED: android.yml run 46778466776 (run_number 34) on commit e5a
  e5a1d87 ckpt 1477: gated swoop-v0.7.0-alpha20 (ime code 31) and pushed it: handoff self-test, un
  03de865 ckpt 1475: R42-5 verified on real Android: emulator smoke API 29 (run 46775237987) and A
  35a1794 ckpt 1471: R42-5 ready to ship as alpha20: model asset committed once, memory guard (72 
  55b5a1a ckpt 1465: R42-5: model chosen = frequency-unigram variant (en_freq): real swipes A+B fi
  14c0469 ckpt 1456: R42-5 first measurement WITH the model (KN unigram): strip next word in 3 28.
  9ffdb51 ckpt 1448: R42-5c integration code DONE + 9 tests green: Lexicon.context (ContextModel o
  49e8918 ckpt 1443: R42-5a DONE: ContextModel (back-off trigram LM aligned to our word ids, KLM1 
  3709d0d ckpt 1436: R42-5 DECISION from data: Vertanen model as TRIGRAM predicts everyday sentenc
  7f23d7a ckpt 1430: owner: file size does not matter, make the APK big if prediction improves (TA
```

(1 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
