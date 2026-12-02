# CHECKPOINT 1477 — read me first, then TASKS.md

**Written:** 2026-12-02T00:23:18Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/high-effort-task-c2iadv` · **builds on:** `485f16e` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha20 (ime code 31) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref claude/high-effort-task-c2iadv, inputs {"full_build":"true","note":"R42-5: a real language model in the keyboard (trained on 504 million words of chat, forum and Twitter text, two words of context): the strip suggests the right next word far more often (in the top three 29 to 41 percent), a glide is read with the words before it as context, the word before is fixed by the next word twice as often and almost never wrongly; a glide that lifts beside the word meant no longer turns in into iv; the APK is bigger (about 21 MB). NOT run on the tablet or phone"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha20), then:  bash tools/record-release.sh swoop-v0.7.0-alpha20 "R42-5: a real language model in the keyboard (trained on 504 million words of chat, forum and Twitter text, two words of context): the strip suggests the right next word far more often (in the top three 29 to 41 percent), a glide is read with the words before it as context, the word before is fixed by the next word twice as often and almost never wrongly; a glide that lifts beside the word meant no longer turns in into iv; the APK is bigger (about 21 MB). NOT run on the tablet or phone"
NEVER ship swoop-v0.7.0-alpha20 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  03de865 ckpt 1475: R42-5 verified on real Android: emulator smoke API 29 (run 46775237987) and A
  35a1794 ckpt 1471: R42-5 ready to ship as alpha20: model asset committed once, memory guard (72 
  55b5a1a ckpt 1465: R42-5: model chosen = frequency-unigram variant (en_freq): real swipes A+B fi
  14c0469 ckpt 1456: R42-5 first measurement WITH the model (KN unigram): strip next word in 3 28.
  9ffdb51 ckpt 1448: R42-5c integration code DONE + 9 tests green: Lexicon.context (ContextModel o
  49e8918 ckpt 1443: R42-5a DONE: ContextModel (back-off trigram LM aligned to our word ids, KLM1 
  3709d0d ckpt 1436: R42-5 DECISION from data: Vertanen model as TRIGRAM predicts everyday sentenc
  7f23d7a ckpt 1430: owner: file size does not matter, make the APK big if prediction improves (TA
  8a591ab ckpt 1425: Vertanen file RECEIVED and downloaded to /tmp/vertanen/lm_small.arpa.gz (outs
  a5f04bd ckpt 1422: owner said the Vertanen file is in the 'to claude' section of his VPS, but th
```

(1 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
