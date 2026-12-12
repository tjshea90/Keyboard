# R48 - an outside review of the glide code, checked claim by claim (2026-12-08)

The owner pasted a review written by another AI (Gemini) from a copy of the repo dated 2026-11-17 and asked which claims have merit. The code has moved a lot since (R30 shape network, R42 language model, R46 FUTO stack, R47 thumb-corrected path), so each claim was read against the CURRENT code.

| # | Claim | Verdict | Evidence |
|---|---|---|---|
| 1a | Two glides in a row decode the new word before the old one is confirmed, so the old word learns the new word's path (thumb offset, touch plane, remembered shape) | **REAL, fixed** | `GlideTyping.decode` runs on the engine thread and overwrites the decoder's working path and `lastPrint`; `GlideSession.onDecoded` confirms the previous glide afterwards. The JVM test harness hid it (its `glide()` helper sends a key before every decode). Red test `BackToBackGlideTest`: habit after confirming A late = -0.423 pitch, in order = -0.004; remembered-shape evidence 0 instead of 1. |
| 1b | A strip pick moves the thumb offset twice | **REAL, fixed** | `GlideSession.pick` calls `accepted()` at pick time and `GlideLearning.confirm` called it again when the word stayed. `KeptGlide.habitDone` skips the second one. Test `aWordPickedFromTheStripMovesTheThumbHabitOnceNotAgainWhenItStays` (mutation-checked: fails without the fix). |
| 2 | Language floor is 0.12, so rare neighbours beat common words | **STALE** | 0.12 is only the data-class default. The shipped decoder is built by `GlideParams.forPitchDp` with `lmMin = 0.45` (R24/R42: +0.1/+0.2 points), and `CommonGuard` (R32e), the `Rarity` penalty and the R45-1 "thee" fix sit on top. |
| 3 | Decoder uses key width for vertical distance | **TRUE but not shown to be a bug** | `GlideKeys.pitch` is the top-row key spacing and both axes are divided by it. That is an isotropic (physical) distance, which is what thumb scatter is. Changing it needs a lab number on real swipes with a resized keyboard; none exists. Left alone. |
| 4a | Pair odds divided by the listed pairs only | **TRUE** (`LexiconFile.build`, `sumFor`), **superseded** | When the language model file (`en.klm`, R42-5) is loaded, the pair/triple scoring comes from it. Rebuilding the shipped list for this would mean committing a new big asset for a guess. Not done. |
| 4b | New personal words weighted too high (30M + 25M x uses) | **UNPROVEN** | R33/R40 guards (`keepTrust`, `CorrectionGuard`, `LearnGuard`) already limit how fast a kept word grows. Needs a lab run on the owner's own words. |
| 4c | Touch times, double letters, quick-pass letter order, end-point tolerance | **Mostly done or unproven** | Times already feed the FUTO network (R30/R46); to/too and the/thee are handled by the frequency guards (R45-1). End-point tolerance and quick-pass order: no measurement behind the claim. |
| 5 | Tune on the FUTO dataset, casual word list + 3-word phrases, small trained swipe model | **ALREADY DONE** | R30 (shape network), R42 (casual pairs + trigram model), R46 (official FUTO encoder/decoder), R47 (per-user adaptation). |

## What was changed (R48-2)
- `GlideTyping` keeps the path and shape of the last 4 decodes; `accepted(word, serial, habit)` and `learn(..., serial)` measure the lesson on THAT glide's own path (`GlideDecoder.restorePath`), then put the newest glide's path back (the glide-training `teach()` relies on it). Serial 0 = the old behaviour.
- `GlideLearning.confirm` and `GlideSession` pass the serial of the decode that gave the word.
- `KeptGlide.habitDone`: a strip pick already moved the habit; staying in the text does not do it again.

## What it does NOT do
- It does not repair what was already learned wrongly. The old mixed-up shapes stay until they fade or the owner taps "Forget what the keyboard learned" (this also erases everything good he taught it, so it is his choice).
- Not run on the tablet or the phone; JVM tests only. No release was cut.
