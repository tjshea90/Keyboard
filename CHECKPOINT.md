# CHECKPOINT 1965 — read me first, then TASKS.md

**Written:** 2026-12-24T20:31:54Z · **tests:** see "Just done" (this session has no Android SDK: the engine's tests run in a scratch build, the app's on GitHub)
**Branch:** `claude/swoop-glide-r65` (from `claude/speed-profile`) · **builds on:** `215c3cb4` (this checkpoint is the commit after it)

## Just done
R65 (owner request 2026-12-24, last block of TASKS.md). Written and tested in the engine: (1) the counters behind Diagnostics' "best word kept 97 %" (every pick and deletion in a run of glides was lost); (2) a glided word is learned only when 4 more stand behind it or the box is left (GlideSession.waiting, HOLD), a word erased later teaches nothing as kept and what replaces it is the correction; tapped words are taken back several deep (TypingLearner); (3) ErasedText + InputController.erasedOffer / putBackErased: the erased word as the strip's first box (KeyboardPresenter.showErased), putting it back undoes the lesson. Tests: ErasedTextTest, R65HonestLearningTest, KeyboardPresenterTest (three new ones, not run yet).

## Do this next
Run the app's tests on GitHub (android.yml, lab=true); read the result of the R65HandLab.hands run (51660088840: real swipes on his tablet's keys), write it into research/R65-lab-versus-hands.md; then R65PersonLab (the learned judge weights of R60 with a person who misses slips and erases late) and decide R65-4.

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*
