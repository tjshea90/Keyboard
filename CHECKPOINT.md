# CHECKPOINT R61 — read me first, then TASKS.md

**Written:** 2026-12-17 by hand (tools/ckpt.sh not run: its sync step would merge old remote branches) · **tests:** :core:test green (894, 37 lab tests skipped; run through a core-only Gradle build because dl.google.com is blocked in this sandbox); :ime tests + lint run on GitHub
**Branch:** `claude/keyboard-midsentence-caps` (from claude/glide-realtime-learning = alpha35 + record)

## Just done
R61-1..2: owner asked for ONE change only. InputController.autoCaps: when there is text after the cursor and the field asked only for sentence capitals, the text before the cursor decides (startsSentence), as Gboard/LatinIME does; the app's getCursorCapsMode answer is not taken there. Test AutoCapsTest.puttingTheCursorInTheMiddleOfASentenceNeverCapitalises. Version 0.7.0-alpha36 (code 47).

## Do this next
Dispatch android.yml on claude/keyboard-midsentence-caps (full_build true), wait, check the Release has swoop-0.7.0-alpha36.apk, then bash tools/record-release.sh swoop-v0.7.0-alpha36 "..." and tick R61-3.
Not done: tools/sync-browser.sh (Kestrel's built-in keyboard is swoop-only, no copy to sync).

---
(previous card below)

# CHECKPOINT R60 — read me first, then TASKS.md

**Written:** 2026-12-16 by hand (tools/ckpt.sh not run: its sync step would merge old remote branches) · **tests:** :core:test green (893, 37 lab tests skipped), :ime tests + lint green on run 49850492399 (lab-app)
**Branch:** `claude/glide-realtime-learning` (from claude/glide-learning-kb = alpha34 + record)

## Just done
R60-1..5: research/R60-realtime-glide-learning.md (also /mnt/project-files/keyboard/).
JudgeTrust (core/.../glide/JudgeTrust.kt): per-person weights of the word list and the shape network, one pairwise logistic step per settled word, USED only while a decaying tally says they beat the shipped weights (EDGE_ON 3 / EDGE_OFF 0).
ShapeRescorer.rescore(scale) + Outcome.terms; GlideTyping.decode judge/teach wiring (Past.judged, deletedJudged, teachTrust); PersonalModel line "j prior net lessons edge"; Diagnostics line.
Lab: core/src/test/.../glide/R60LearnLab.kt (R60=1 simulated; real through android.yml lab=true lab_test='*R60LearnLab.real', job lab-learning).
Results: simulated bad thumbs fixes 182 -> 119; real swipes identical to shipped (runs 49845648857, 49850492399).

## Do this next
R60 DONE: swoop-v0.7.0-alpha35 (code 46) released (run 49856916464; ship.sh's local suite cannot run here, GitHub ran the full suite) and recorded. Not tried on the phone or tablet yet: owner to glide as usual; Diagnostics shows the learned weights and whether they are in use.
Not done: tools/sync-browser.sh (Kestrel's built-in keyboard does not have R58-R60 core changes).

---
(previous card below)

# CHECKPOINT R59 — read me first, then TASKS.md

**Written:** 2026-12-16 by hand (tools/ckpt.sh not run: its sync step would merge old remote branches) · **tests:** :core:test green (883, 35 lab tests skipped), :ime tests + lint green on run 49729359786
**Branch:** `claude/glide-learning-kb` (from claude/keyboard-backspace-guard = alpha33 + record)

## Just done
R59-1..5: research/R59-glide-like-gboard.md (also /mnt/project-files/keyboard/), results in its section 4.
Glide: CommonGuard GAP 4 / MARGIN 3 / SLOPE 0.75 (real swipes: 94.40% first unchanged, rare-over-common 92 -> 84); GlideParams DEFAULT_CONF_GAIN 1.5 / CAP 3;
CorrectionLift (CommonGuard.kt) applied in GlideTyping.decode after the network, before the guard. Sim lab: core/src/test/.../glide/R59GlideLab.kt (R59=1).
Real lab sweep lines "R42REAL R59 ..." in R42RealTest.rareFirstChoices (android.yml lab=true; compare_ref to an older commit fails to compile the BEFORE side, read the AFTER lines).
Mid-word capital fix: InputController.autoCaps + insideWord. Undo an autocorrection: InputController.undoableFix/undoCorrection, TypingLearner.undoFix, KeyboardPresenter UNDO_MARK box.

## Do this next
R59 DONE: swoop-v0.7.0-alpha34 (code 45) released (run 49735061089, real-swipe check run 49733421802: 94.40% first / 97.12% top three, rare-over-common 84 from 92) and recorded. Not tried on the phone or tablet yet: owner to try glide of common words, typing inside a word, and the undo box after an autocorrection.
Not done: tools/sync-browser.sh (Kestrel's built-in keyboard does not have the R58/R59 core changes yet).

---
(previous card below)

# CHECKPOINT R58 — read me first, then TASKS.md

**Written:** 2026-12-14T08:46:07Z by hand (tools/ckpt.sh not run: its sync step would merge ~30 old remote branches into this one) · **tests:** :core:test green here (standalone core build; the Android plugin host is blocked in this sandbox)
**Branch:** `claude/keyboard-backspace-guard` (from claude/keyboard-ai-audit-fixes-lx7th3 = alpha32 + GlideKeysLayoutTest)

## Just done
R58-1..3 written: research/R58-erase-after-glide.md; KeysView erase reach after a glide (armEraseReach / inEraseReach / reachTap, setting Prefs.ERASE_REACH);
InputController stray-letter repair (strayOver / strayUndone); GlideSession holds the "kept" learning one key (strayHeld); tests StrayLetterTest, GlideSessionTest x2, EraseReachTest, SetupActivityTest, DiagnosticsTest.

## Do this next
R58 DONE: swoop-v0.7.0-alpha33 (code 44) released (run 49250966901) and recorded. Not tried on the tablet or phone yet: owner to try the erase reach after a glide.
Not done: tools/sync-browser.sh (the Kestrel browser's built-in keyboard does not have the R58 core change in InputController / GlideSession yet); only on the owner's word.

---
(previous card below)

# CHECKPOINT 1960 — read me first, then TASKS.md

**Written:** 2026-12-14T06:51:25Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/keyboard-ai-audit-fixes-lx7th3` · **builds on:** `b0716206` (this checkpoint is the commit after it)

## Just done
added GlideKeysLayoutTest (real KeysView letter keys stay QWERTY at 565/916/320 dp, number row on/off): passes; no app code changed, so no release; alpha32 build still to be triggered per earlier checkpoint

## Do this next
TRIGGER THE BUILD of swoop-v0.7.0-alpha32 if BUILDLOG.md/Releases lack it (see earlier Do-this-next), then record-release

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  20490d0c ckpt 1959: gated swoop-v0.7.0-alpha32 (ime code 43) and pushed it: handoff self-test, u
  35271378 ckpt 1958: released swoop-v0.7.0-alpha30 (code 41), recorded; R56 done (research/R56-sp
  d0ada34a ckpt 1949: lab run 48891652587: real-swipe AFTER 12703 swipes 94.40/97.11 (= alpha29; B
  a57e3575 ckpt 1946: ship.sh green for swoop-v0.7.0-alpha30 (code 41), pushed 0c4e8dfd; lab run 4
  0c4e8dfd ckpt 1945: gated swoop-v0.7.0-alpha30 (ime code 41) and pushed it: handoff self-test, u
  f07ca7f1 ckpt 1940: R56-1..4 done: quick scores shared too (JVM decode 3.28->1.13 ms, digests id
  2bee7223 ckpt 1933: R56 wired: GlideTyping gang param (Gang.shared) on decoder/plainDecoder/shap
  4ac032ac ckpt 1928: R56-2/3 core: Gang (3 parked helpers, exact row/word split); GlideDecoder pe
  c71c7284 ckpt 1844: released swoop-v0.7.0-alpha28 (code 39), recorded
  9f9bf9de ckpt 1843: gated swoop-v0.7.0-alpha28 (code 39) by hand: ship.sh's local suite step can
```

(4 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
