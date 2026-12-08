# CHECKPOINT 1728 — read me first, then TASKS.md

**Written:** 2026-12-08T07:02:44Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-edfbbd4d-09nb9k` · **builds on:** `a7f537d` (this checkpoint is the commit after it)

## Just done
R48-2 coded and green on :core (800 tests): back-to-back glide lesson now measured on its own path (GlideTyping keeps last 4 decodes; accepted/learn take serial; GlideDecoder.restorePath), strip pick moves thumb habit once (KeptGlide.habitDone); new BackToBackGlideTest + 2 GlideSessionTest cases, mutation-checked

## Do this next
run ./gradlew :ime:testDebugUnitTest (background, ~10 min) to prove ime still compiles/passes; then tick R48-2 with claim.sh --done, write research/R48 note, answer owner in plain words; NOT shipped (no release unless owner asks)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  0c00199 ckpt 1721: R48 written into TASKS (Gemini review claims checked: 1 real, 2 stale)
  0578f0a ckpt 1710: R47 DONE AND RELEASED: swoop-v0.7.0-alpha23 (code 34), Actions run 4770576391
  e893ca5 ckpt 1705: dispatched android.yml for swoop-v0.7.0-alpha23 (code 34): run id 47705763917
  8b4295e ckpt 1704: gated swoop-v0.7.0-alpha23 (ime code 34) and pushed it: handoff self-test, un
  a73740a ckpt 1702: R47: found and fixed a real gap: the thumb habit the decoder learns (his tabl
  ab76f2c ckpt 1691: R47 written into TASKS in the owner's words (21:06Z: can the new FUTO engine 
  d97fb76 ckpt 1687: R46 DONE AND RELEASED: swoop-v0.7.0-alpha22 (code 33), Actions run 4769729202
  b36442f ckpt 1683: dispatched .github/workflows/android.yml for swoop-v0.7.0-alpha22 (code 33): 
  368efce ckpt 1682: gated swoop-v0.7.0-alpha22 (ime code 33) and pushed it: handoff self-test, un
  a52f0e9 ckpt 1681: pre-ship: Glide reading now uses FUTO's official Swipe models (their path rea
```

(6 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
