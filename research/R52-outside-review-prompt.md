# R52 - the prompt for an outside code review of Swoop (Muse and Gemini), 2026-12-11

Owner 2026-12-11 (his words): "Write a prompt for muse and gemini to review my swoop keyboard app code and repo newest version and find ways to improve the code, speed, efficiency, and glide typing prediction accuracy then send its findings in a report file for claude to review".

How to use it: copy everything between the two `=====` lines into Muse and into Gemini (one chat each). When each answers with its report file, attach that file to a Claude session on this repo; the session checks every claim against the code the way R48 did (research/R48-second-opinion-check.md) before anything changes.

Why the prompt is written this way:
- The repo's DEFAULT branch (`ccr-c57dc9d3-149psl`) is still the copy of 2026-11-17. The last outside review (R48) read that old copy, so half of its claims were already stale. The prompt pins the exact release tag and commit and says not to use the default branch.
- It lists what was already measured, tried or ruled out (R30, R42, R45, R46, R47, R48), so the reviewers do not spend their answer re-proposing done work.
- It states the hard rules (kotlin-stdlib only, no native code without a measurement, the FUTO weights licence forbids training on the network's outputs, a 2 GB Android 10 Go tablet first), so proposals fit the project.
- It asks for evidence (file, line, quoted code, why) and a confidence label on every finding, and forbids invented findings, because every claim gets checked against the code afterwards.
- It fixes the report's file name and structure so two reports can be compared side by side and read by a fresh Claude session.

=====

You are reviewing the source code of **Swoop**, a small Android system keyboard (an input method) with glide (swipe) typing, written in Kotlin by one owner with AI help. I want concrete, checkable ways to improve four things: **(1) code quality and bugs, (2) speed / latency, (3) efficiency (CPU, RAM, battery, start-up), and (4) glide-typing prediction accuracy** (the right word first after a swipe, and the right words on the suggestion strip). Your findings will be checked line by line against the code by another AI (Claude) before anything is changed, so precision matters far more than volume.

## 1. Get the right version of the code (important)

- Repository: https://github.com/tjshea90/Keyboard (public).
- Review **release `swoop-v0.7.0-alpha26`** (versionCode 37, published 2026-12-10). Tag commit `5ad1f8a86d2d9d23e978f9957b3557bfe91fb25c`; the newest branch tip with the same code plus notes is branch `ccr-1aea65d8-lrmn24` at commit `bcbc5bdd3baa3d9d8793274a383195cf526ecf7d`.
- Source zip of that release: https://github.com/tjshea90/Keyboard/archive/refs/tags/swoop-v0.7.0-alpha26.zip
- Browse a file at that version with links of this form: `https://github.com/tjshea90/Keyboard/blob/swoop-v0.7.0-alpha26/<path>` (raw text: `https://raw.githubusercontent.com/tjshea90/Keyboard/swoop-v0.7.0-alpha26/<path>`).
- **Do NOT review the repository's default branch** (`ccr-c57dc9d3-149psl`): it is an old copy from 2026-11-17 and much of it has since been rewritten. A previous outside review read that old copy and many of its claims turned out to be stale. If the code you can see does not contain `ime/src/main/assets/glide/futo_encoder.bin` and `core/src/main/kotlin/app/kestrel/core/input/glide/FutoStack.kt`, you are on the wrong version: say so at the top of your report.
- If you cannot open GitHub links, say so and ask me to attach the zip. Never guess what a file contains. The large binary files (`ime/src/main/assets/glide/en.klm` 37 MB language model, `en.klx` 4 MB word list, `futo_encoder.bin`, `futo_decoder.bin`) do not need to be read; their format is described in the Kotlin readers named below.
- In every finding, cite paths and line numbers **at this tag**.

## 2. What Swoop is, and the rules any proposal must fit

- Two devices, in this order of priority:
  1. **Tablet (the main target):** MediaTek MT8168B, quad Cortex-A53 (slow, in-order), Mali-G52, **Android 10 Go (API 29), 2 GB RAM, low_ram device with a 128 MB heap class, 32-bit userspace (armeabi-v7a)**, 600x973 px at 170 dpi, **no Google Play and no Google services**, internet only through a phone hotspot.
  2. **Phone:** Samsung Galaxy A15 5G on **Android 16**.
  - The build: `minSdk 29`, `targetSdk 36`, `compileSdk 36`, Kotlin 2.3, AGP 8.13, JDK 21; anything newer than API 29 must be guarded with `Build.VERSION.SDK_INT`.
- Hard rules of the project (proposals that break them are not usable; if you think a rule is costing real accuracy or speed, say so separately in "Open questions" with your evidence):
  - **Dependencies: kotlin-stdlib only.** No AndroidX, AppCompat, Compose, Material, coroutines, Room, WorkManager, DI frameworks, and never Google Play services. Framework Views only.
  - `:core` is pure Kotlin/JVM on the **Java 8 API surface** (`-Xjdk-release=8`), no Android imports.
  - **No native code (NDK/C++) unless a measurement on the tablet proves it is needed.** The neural network runs in plain Kotlin loops (`FutoNet.kt`, `FutoDecoder.kt`).
  - **Never block the UI thread; allocate nothing on the tap path**; the keyboard does nothing while idle (no timers, no background services). No `largeHeap`.
  - APK size is NOT a limit (the owner said so); RAM, start-up time and the UI thread ARE limits. Big assets are streamed into primitive arrays on the engine thread.
  - Privacy: no network except the optional translate feature (package `app.swoop.keyboard.translate`, two hosts, off by default; the manifest has exactly one permission, INTERNET). Nothing is learned in password fields or when an app sets `IME_FLAG_NO_PERSONALIZED_LEARNING`. Typed text is never logged.
  - **FUTO Model Weights License 1.0** covers `futo_encoder.bin` / `futo_decoder.bin` (derived bit for bit from FUTO Swipe; see `ime/src/main/assets/glide/futo-swipe-LICENSE.md`). It forbids training any model on the network's outputs (distillation / pseudo-labels count as a "Derivative Model"). Do not propose that. Swoop contains no code from FUTO's GPL-3.0 swipe-library and must not; do not propose copying it.

## 3. How glide prediction works today (verify against the code; tell me where this summary is wrong)

Module map: `core/` (pure Kotlin: decoder, language model, learning, input state machine), `ime/` (the Android app, package `app.swoop.keyboard`), `tools/` (word-list compiler), `eval/` (lab). Core glide code: `core/src/main/kotlin/app/kestrel/core/input/glide/`. Tests and labs: `core/src/test/kotlin/app/kestrel/core/input/glide/`.

1. **Touch capture** - `ime/.../KeysView.kt` (touch, drawing, the trail) hands the finger path (x, y in view pixels, plus timestamps) to `ime/.../GlideHost.kt` and `ime/.../KeyboardPresenter.kt`. While the finger moves, a live preview decode runs on a separate preview thread (`GlideTyping.preview`, at most one in flight).
2. **Engine thread** - `GlideSupport.kt`, class `GlideTyping`: one executor thread owns the decoder and the personal model (no locks). `decode()` is the entry point for a finished glide.
3. **Geometric + language decoder** - `GlideDecoder.kt`:
   - `GlideKeys` (key centres, `pitch` = top-row key spacing; distances are measured in pitches on both axes) and `GlideParams` (every tuning constant, built for the real key size by `GlideParams.forPitchDp`).
   - `decodePass`: resample the path to 48 points; subtract the learned thumb offset (`biasX/biasY`) and the learned touch plane (`TouchField.kt`); **quick pass** over words bucketed by first and last letter (`Lexicon.kt`, `bucket(first, last)`) within `endReach2` of where the finger went down and lifted, keeping the best 400 in a heap; **careful pass**: a DP alignment of the word's letters to the path (`careful`, `dp`, `visit`) with shape, end, length (`lengthCost`, the "the" vs "there" fix) and letter-count terms; the best 40 are refined with a per-word offset (`refine`).
   - Score = `-pathCost + lm * prior - rarityPenalty`, where `lm` adapts to how clean the glide was (`lmA * bestCostPerLetter`, clamped to `lmMin..lmMax`), `prior` comes from `priorCore` (unigram + the word before + the word two back + the person's own use), and rare words pay a price (`Rarity`, `rareFloor`).
   - Then remembered glide shapes (`applyPatterns`, `PatternMemory.kt`) and past corrections (`applyCorrections`, `CorrectionGuard.kt`).
   - Strict pass first; if nothing fits, or the strict answer is a rare word (`rescueBelow`), a relaxed pass (`alwaysAnswer`: the owner wants a word for every glide).
4. **Language model** - `Lexicon.kt` (`BinaryLexicon`, file `en.klx`, magic `KGL1`: word list with unigram and listed pair log-probabilities) and `ContextModel.kt` (`en.klm`, a quantised trigram model read from an ARPA source; loaded only when 72 MB of heap is free, else the older pair scoring is used). `ClassModel.kt`, `Suggester.kt` and `SpellingNear.kt` serve tap typing.
5. **Neural second opinion** - `ShapeRescorer.kt` + `FutoStack.kt` + `FutoNet.kt` (encoder) + `FutoDecoder.kt` + `Ctc.kt`. When the decoder's first and second scores are close (`gate`; about half of glides), the FUTO Swipe network reads the same path (thumb-corrected, with timestamps) and a CTC log-likelihood per candidate is added: `score + weight * (logP / letters^gamma + bonus * letters)` over the decoder's top 40 (`SHAPE_POOL`). If it takes more than 700 ms three glides in a row it switches itself off (`SHAPE_BUDGET_MS`).
6. **After the decode** - `CommonGuard.kt` (a rare first guess gives way to a much commoner one that fits almost as well), blocked words removed (`UserDictionary.kt`), the top 3 go to the strip, the 4th and 5th are kept so the NEXT word can re-judge this one. A "shadow" decode through an unlearned decoder runs after the answer, for diagnostics.
7. **Learning** (all on the device) - `PersonalModel.kt` (the person's words, pairs, triples), `PatternMemory.kt` (remembered glide shapes), `TouchField.kt` + thumb habit (where this thumb lands), `GlideLearning.kt`, `GlideSession.kt`, `GlideTeaching.kt`, `TypingLearner.kt`, `LearnGuard.kt`, `CorrectionGuard.kt`. Kept glides teach less when the word is rare (`keepTrust`).
8. **Editor side** - `core/.../input/editor/InputController.kt` (commits, replacements, capitals, spaces), `ime/.../KeysService.kt` (the `InputMethodService`), `ime/.../InputConnectionBridge.kt`.

## 4. What is already known (do not re-propose these without new evidence)

- **Measured accuracy** (research/R46-futo-official-model.md): on 6 036 real swipes from the public FUTO swipe dataset, first choice right **90.2 % with the decoder alone, 94.7 % with the network's second opinion**; the right word is in the decoder's top 40 in about 97 % of swipes. The real-swipe lab: `core/src/test/.../RealSwipeEval.kt` (command in `research/R24-glide-next.md`, run with `REAL_SWIPES=1`), `R46NetLab.kt`, `R47AdaptLab.kt`; simulated hands in `GestureSim.kt`, `GlideEval.kt`, `GlideHabitEval.kt`.
- **Measured speed**: on an x86 JVM the network costs about 12 ms per glide (encoder 9.3 + decoder 2.6 + CTC 0.3); on the **tablet the open network measured about 270 ms on average** (the official one is the same order). The project's budget is glide-lift-to-word p95 under 100 ms on the tablet. Speeding up the network and the decoder on in-order A53 cores in plain Kotlin (no NDK) is the most useful speed work.
- **Already done**: a trained shape network as a rescorer (R30), a casual word-pair list and trigram model (R42), the official FUTO encoder and decoder (R46), feeding the network the thumb-corrected path (R47), the "the" vs "there" gesture-length cost (R23c), rare-word price and rescue, CommonGuard, a touch plane per thumb, remembered shapes, corrections.
- **Already checked from a previous outside review** (research/R48-second-opinion-check.md): back-to-back glides teaching the wrong path (fixed), a strip pick moving the thumb offset twice (fixed), "language floor 0.12" (stale: the shipped value is 0.45), "isotropic distance in pitches" (true, deliberate), "pair odds normalised over listed pairs only" (true, superseded by the trigram model when loaded), "personal words weighted too high" (unproven). Only raise these again with new, specific evidence.
- Ideas the project lists but has not built: a neural next-word model (R31), texting-register word pairs (R42-5). Proposals here are welcome.

## 5. What I want you to look for

**A. Glide prediction accuracy** (most important):
- Weak points in the scoring formula and how the four judges are combined (path cost, language prior, rarity, network term): scale mismatches, double counting, constants that look untuned, terms that fight each other.
- Where the right word is lost: the first/last-letter bucketing and `endReach2`, the 400-word heap, the 40-word refine, the 40-word network pool, the strict/relaxed pass logic, the 48-point resampling (fast short glides, long words, double letters like "ll", words where a letter is only passed through).
- Short common words confused with each other or with longer words (the/they/there, to/too, of/or, in/on, and/ave, for/fir).
- The language side: how unigram, pair, trigram and personal use are mixed (`priorCore`, `bigramMix`), back-off when context is missing, sentence starts, words after punctuation.
- The network side: the gate, `weight`, `gamma`, `bonus`; anything in `FutoNet.trajectory` / resampling / normalisation that differs from the model card's contract (described in research/R46-futo-official-model.md sections 3 and 3b); whether the network could do more than re-rank (for example add candidates the decoder dropped) within the rules.
- Learning that could make accuracy WORSE over time (feedback loops: a wrong kept word teaching itself, offsets drifting, patterns that never fade).
- For each idea: how it could be measured with the existing labs before shipping.

**B. Speed / latency**: the glide hot path (resample, quick pass over every bucket, DP, refine, network forward pass, CTC), allocations per glide (`FloatArray`, `ArrayList`, `sortedByDescending`, `HashSet`, lambdas, boxing) on the engine thread and ANY allocation or heavy work on the UI thread (`KeysView` touch and draw, `KeyboardPresenter`). Loop and memory-layout changes that suit in-order Cortex-A53 cores in plain Kotlin/JVM (ART on Android 10): blocking, fewer bounds checks, primitive arrays, avoiding `Math.pow`/`exp` in inner loops, early exits, caching per keyboard size. Cold start: first show of the keyboard, asset loading, warm-up.

**C. Efficiency (RAM, CPU, battery)**: heap use with the 37 MB language model and the network weights on a 128 MB heap class; anything that keeps working while the keyboard is idle or hidden; repeated work that could be cached; file writes (the personal model, the typing diary) and how often they happen.

**D. Code quality and bugs**: threading bugs (state shared between the UI thread, the engine thread and the preview thread, `@Volatile` fields read twice, races between decode and learning), editor-state bugs in `InputController` (wrong text replaced, lost or doubled spaces, a word landing in the wrong place), error handling that silently swallows real failures, dead code, very long functions that hide bugs, Android 10 vs Android 16 differences (insets, IME window size), anything that could crash the keyboard (a crashed keyboard locks the owner out of typing on a tablet with no other keyboard).

## 6. Rules for your findings

- **Every finding must point to real code at this tag**: file path, line number(s), and a short quote of the code. If you cannot point to the code, it is not a finding; put it under "Open questions".
- **Do not invent.** No made-up functions, files, constants, numbers or test results. If you did not read a file, do not describe it. If a number is your estimate, call it an estimate and say how you got it.
- Label each finding's confidence: **Verified** (you read the code and the problem is certain), **Likely** (strong reading of the code, not proven), or **Idea** (worth trying, needs a measurement).
- Give a **concrete change** (a code sketch or diff is best) that fits the rules in section 2, the **expected effect** (what gets better and roughly by how much, and whether that is measured or estimated), the **risk** (what could get worse), and **how to test it** (an existing test or lab in the repo, or a new test you describe).
- Prefer fewer, deeper findings over many shallow ones. No generic advice ("add more tests", "use coroutines", "consider caching") without the exact place and change.
- Rank by expected benefit to the owner (accuracy and speed on the tablet first) divided by effort and risk.

## 7. Deliver ONE downloadable Markdown file

Name it `swoop-review-alpha26-<your name>.md` (for example `swoop-review-alpha26-gemini.md`) and give it to me as a file I can download. If you cannot create files, put the whole report in one fenced code block marked `markdown` so I can save it as that file. Use exactly this structure:

```
# Swoop code review - swoop-v0.7.0-alpha26 (commit 5ad1f8a) - <reviewer name> - <date>

## 0. Scope
- Version and commit you actually read (and how: GitHub links, the zip, or attached files)
- Files read in full / files skimmed / files not read

## 1. Summary
5 to 10 lines: the most important things, in plain words.

## 2. Ranked findings (all areas, best first)
| # | Title | Area (Accuracy / Speed / Efficiency / Bug / Quality) | Confidence | Expected effect | Effort (S/M/L) | Risk |

Then one section per finding, in the same order:
### F<n>. <title>
- Where: `path/to/File.kt:123-140`
- Evidence: <quoted code and why it is a problem>
- Proposed change: <sketch or diff>
- Expected effect: <what improves, how much, measured or estimated>
- Risk: <what could get worse>
- How to test: <existing test/lab or a new one>

## 3. Glide prediction accuracy ideas
(ideas that need a measurement before they can become findings; each with where it would go and how to measure it with the repo's labs)

## 4. Speed and efficiency ideas
(same format: where, what, expected effect, how to measure on the tablet or the JVM)

## 5. Bugs
(every Verified or Likely bug in one list, cross-referenced to its F-number)

## 6. Open questions
(things you could not settle from the code, rules you think cost accuracy or speed, and what you would need to know)
```

Take your time and read the code before you write. Thank you.

=====
