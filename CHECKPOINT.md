# CHECKPOINT 1966 — read me first, then TASKS.md

**Written:** 2026-12-24T21:34:01Z · **tests:** see "Just done" (this session has no Android SDK: the engine's tests run in a scratch build, the app's on GitHub)
**Branch:** `claude/swoop-glide-r65` (from `claude/speed-profile`) · **builds on:** `a5295b9a` (this checkpoint is the commit after it)

## Just done
R65-1..3 done: the loss sits in the decoder's FIRST look (research/R65-lab-versus-hands.md 4); a new first look is in GlideDecoder behind GlideParams.quickPool (0 = off). Erased-word offer and honest learning built; the app's tests passed on GitHub except two expectations, both brought in line since (GlideSupportTest, KeyboardPresenterTest.theHabitFileIsWrittenWhenAGlideIsKept).

## Do this next
Read lab run 51670342056 (*R65*Lab.round2), choose keep/pool/limits/endW/biasW, switch them on in GlideParams.forPitchDp, run the whole engine suite, remove the lab switches (JudgeTrust.lab, GlideSupport.labGate, thumbRate), then a fresh reviewer (R65-5), then release (R65-6).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*
