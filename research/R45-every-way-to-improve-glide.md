# R45 - "ridiculous predictions" (the -> thee), "it still types one letter", and every viable way to improve glide prediction (owner 2026-12-06)

Owner, his words (INBOX 2026-12-06 17:46Z): "The glide prediction still makes ridiculous predictions sometimes. Think of every viable way to improve glide prediction, including but not limited to models i can download online, studies, datasets, smarter ai based keyboard learning with the help of claude, etc. Also, it still frequently types one letter when I'm trying to glide type. I want the sensitivity to be extremely high so it always registers glide ... I turned off the correcting the word before feature because sometimes it corrected a good word into a wrong one. An example of a ridiculous prediction is the word "the". I typed it and it predicted "thee"."

Nothing here ran on the owner's tablet or phone (the sandbox has no KVM); every number is from the JVM labs on real FUTO swipes, simulated swipes on the tablet's key sizes, or Robolectric touch tests. Sources are listed in section 9.

## 1. What was found (the two complaints)

### 1.1 "the" came out as "thee": a learned pair, not the decoder

* The clean decoder does not do it: 0 of 456 real swipes meant "the" came out "thee" (1 came out "they"); 0 of 9 000 simulated glides of "the" on three key sizes with 6-14 dp of aim noise after 25 different words before (`R45TwinTest.realTwins`, `.simulatedThe`).
* "the" and "thee" are SHAPE TWINS: a repeated letter counts once on the key path, so both words draw the same line and have the identical shape cost. Only the language (and what was learned) can tell them apart. The shipped list has 140 494 words; "the" is at ln -3.0, "thee" at -11.0.
* `R45TwinTest.howMuchLearningMakesTheeBeatThe` teaches a fresh personal model "thee" k times and decodes simulated glides of "the" (tablet portrait keys):

| what was learned | before (no bound) | now (bounded) |
| :- | :- | :- |
| "thee" alone, with no word before it, 1..200 uses | never first | never first |
| "of thee", 1 use | **first for 100 % of the glides of "the" after "of"** | 0 % up to 10 uses, 100 % at 20 |
| "all of thee", 2 uses | **100 %** | 0 % up to 5 uses, 100 % at 10 |
| "thee" picked from the strip once (weight 3) after "of" | **100 %** | 0 % up to 3 picks, 100 % at 5 |

  The common-word guard (`CommonGuard`) did nothing in any row: it judges "rare" on the contextual prior, which the learned pair had just raised.
* Why: `GlideDecoder.prior` mixes the person's own pair counts with trust n/(n+4) and the maximum-likelihood share c/n. One sighting ("of" was followed by "thee" 1 time out of 1) is 20 % at once, a million times the word's share in the list, and on twins nothing else competes. It is exactly a Dirichlet estimate with 4 pseudo-observations: coherent maths, wrong assumption for rare words (one sighting of a 1-in-100 000 event is weak evidence of a changed habit, not a 1-in-5 one). The kept-rare loop (a wrong kept word teaches itself) then makes it stick.
* The fix (R45-1, `GlideParams.learnCapBase / learnCapPerLn`, `PersonalModel.evidenceFor`, `GlideDecoder.prior`): for a word of the SHIPPED list, what the person wrote may lift the word's contextual prior above the list's own (context-sharp) prior by at most `2 + 2.5 x ln(1 + evidence)` nats, the evidence being the largest of the word's uses, its uses after the word before and after the two words before, and its recent use. 1 use: 3.7 nats, 3: 5.5, 10: 8.0, 30: 10.6, 100: 13.5. A word the person really writes (dozens of uses) still overtakes a much commoner look-alike; a rare word seen once or twice cannot. Words that are not in the shipped list (the person's own names, slang) are not bounded. With nothing learned the decoder is bit-identical (`BoundedLearningTest.withNothingLearnedTheAnswersAreTheSame`).
* Precedent: Grammarly's on-device personal language model defers suggesting a new word until it has been typed enough times (their engineering blog, section 9); Adhikary and Vertanen (Interspeech 2023) mix the personal model with FIXED weights, never letting it run away from the background model.

### 1.2 "it still frequently types one letter": the touch code, not the decoder

* The decoder never answers a longer word with one letter: 0 of 6 053 real swipes (full pipeline) and 0 of 6 053 (decoder alone) had a one-letter first choice while a longer word was meant (`R45TwinTest.oneLetterAnswers`). So the one letter is typed BEFORE any decoding: the touch was classified as a tap.
* `KeysView` made a touch a glide only when it went down on a LETTER key. A touch that went down on a digit of the number row, the comma, the full stop or the space bar followed the finger from key to key and typed the key under the finger at the lift: for a word's glide that is its LAST letter. His thumb lands high on average (about 9 dp above the key centre, up to 17 dp at a corner, from his Diagnostics), so a glide meant for a top-row letter can start on the number row, and a glide meant for m/n/b can start on the comma, full stop or space bar.
* Fixed (R45-3): the touch is followed from the first moment (`lead` state in `KeysView`); when the finger is over a letter and has travelled 8 dp (Android's tap slop) from where it landed, it becomes a glide that begins at its first point on the letters (what came before is the landing). A cursor slide along the space bar is kept (it must be mostly sideways: more than twice as far sideways as up), a press that never reaches the letters, a held key (its popup) and the erase, shift and enter keys behave as before. 13 touch tests (`StrokeStartTest`, Robolectric) cover glides from the number row, the comma, the full stop and the space bar (diagonal and straight up), taps and rolls on digits, the cursor slide, and the erase key.
* What is NOT visible from the code and is therefore now COUNTED (numbers only, Diagnostics "touch:" line): strokes turned into glides by the new rule; letter presses that moved but were typed as that one letter, in five distance bands (a band full of 8-12 dp moves would say the tap rule is too strict); times the touch screen dropped a finger and found it again within 80 ms and 40 dp (a screen that splits one glide into a one-letter tap plus a glide, with a count of those right after a glide); touches the system cancelled. His last paste (alpha20, before this change) showed 524 glide strokes, 0 padding starts, 0 margin touches and 0 second-thumb events, so none of those were the cause.
* A second gap, found while reading the code for this: the touch layer calls a stroke a glide once it left its key by 8 dp and went 16 dp, but the decoder answered only strokes of 0.45 key widths or more. On phone keys (29-35 dp) that is 13-16 dp, the same; on his tablet keys (55 dp portrait, about 90 dp landscape) it is 25-41 dp, so a short flick between two neighbouring keys ("as", "we", "re") that began near the border was a glide to the touch layer and "no word" to the decoder: nothing typed. `GlideParams.forPitchDp` now sets the shortest answered stroke to 16 dp (never more than 0.45 key widths), `ShortFlickTest`: the old decoder gave no answer for flicks of 18-28 dp on both tablet key sizes, the new one answers every one with a word of two letters or more; phone keys are unchanged. The Diagnostics "touch:" line now also counts glides that got no word at all.
* Limits: a hardware dropout cannot be repaired from software without guessing; the counters will say whether it happens. The thresholds for a real tap (8 dp of roll, 16 dp of path) are unchanged because the counters have not yet shown they leak.

### 1.3 Other measurements taken on the way (real FUTO swipes, 6 053 swipes, the shipped pipeline)

* first choice 93.46 % with the trained shape network and guard, 89.69 % without the network; wrong first choices that are a SHAPE TWIN of the word meant: 25 (0.41 %), the largest "off" for "of" (4) and "boone" for "bone" (3). Twin slips are rare; the loud failure is learned pollution (1.1).
* A 3+ letter word answered with a 2-letter word: 20 swipes (0.33 %).

## 2. "Think of every viable way": the map

Gain = my estimate of first-choice points on his tablet unless a number is quoted; "measured" = measured here on real swipes; "paper" = the source's own number, not re-measured. Cost = what it costs on the 2 GB Android 10 Go tablet (RAM, start, UI thread).

| # | way | gain | cost / risk | status and decision |
| :- | :- | :- | :- | :- |
| 1 | Bound what learning can add (section 1.1) | removes the loud failure (rare look-alike first after one sighting) | none (a few table look-ups) | DONE, measured |
| 2 | Glides that start on a non-letter key are glides (1.2) | removes a class of one-letter slips | none | DONE, tests; counters added |
| 3 | Counters for the one-letter suspects and a second Diagnostics paste after a day of use | tells which cause is left | none | DONE (ask him to paste after a day) |
| 4 | The OFFICIAL FUTO Swipe weights (encoder 635 K params, 1.0 MB int8 / 2.65 MB fp32; optional fixed-layout decoder 304 K; optional context LM 1.5 M) instead of the open re-implementation we run (section 3) | paper: encoder + lexicon beam search with their frequency and length terms 92.94 / 97.46 top-1 / top-3 (QWERTY, 162 k list, their test split) against 89.07 / 93.98 for the re-implementation on ITS test set (150 k list): maybe +1 to +2 points on top of what our network adds now (estimate: the two test sets and scorers differ; the card's own "encoder alone, no word-frequency term" figure is 84.4 % on 10 000 test swipes) | a visible "powered by FUTO Swipe" notice in the app and the licence text next to the weights in the public repo; the files are ExecuTorch `.pte` only (no ONNX, no safetensors), so the weights must be extracted from the flatbuffer and checked (not yet done) | MEASURE FIRST (section 3.2); needs his OK for the notice |
| 5 | Retrain / fine-tune our own network on the full FUTO corpus (1.04 M swipes, MIT) with the paper's augmentations (scale, shear, flip, rotation, time reversal applied to the trajectory AND the key coordinates) at the TABLET's key geometry (bigger keys, 56-90 dp pitch; the open networks saw phone keys of 32-45 dp) | the tablet geometry is the one thing nobody has validated; potentially the largest remaining shape gain for him | needs a GPU or a long CPU job in a cloud session (not the sandbox), then a new `swipe_encoder.bin` | LATER, after 4 and after his own training file |
| 6 | Fine-tune on HIS strokes: Settings > Help > Glide training writes a file of his own glides of known words; a cloud session fits the network's last layers and the touch parameters to it and ships a personal model file | his thumb is already on target in isolation (97.5 % on 40 words), so the gain is for running text and speed; needs hundreds of strokes | file is the owner's data: attached to a cloud chat, never committed (`tools/secretscan.sh`) | WAITING ON HIM (attach a longer training file, see 5.1) |
| 7 | Claude-assisted review of what the keyboard learned (section 5.2) | removes old pollution (the words already learned wrongly) in one pass | none on the device; the export file goes to a cloud chat only | READY: he attaches the learning export, I review it |
| 8 | A small neural next-word model to rescore the 3-5 best words (Gboard did this in 2024: one-layer LSTM, 6.4 M parameters, vocabulary 30 k, trained federated; their A/B: words modified ratio down 0.26 to 1.19 %, decode time up 17 to 28 %) | 0.3 to 1 point (their en-US gain was the smallest because the baseline is strong) | ~6 MB int8 and ~6 M multiply-adds per word and candidate: affordable; needs training data and a training run; plain-Kotlin inference | LATER (R31 idea) |
| 9 | Character-level PPM as the personal language model (Adhikary and Vertanen 2023: PPM-12 was the best single adaptive model, +8.6 to 9.9 % relative keystroke savings and 36 % lower word error with a priming text; a unigram cache added nothing once PPM was in) | helps rare names and new words; our word-pair table is the same family | PPM counts in memory (kilobytes to a few MB), pure Kotlin | LATER; the bound in 1 is the cheap part of the same lesson |
| 10 | The 400 MB "large" language model (measured: R42-7h) | small; risk: memory pressure from the browser | read from storage | WAITING ON HIS DECISION (my advice: leave it) |
| 11 | A word list review made with Claude: demote archaic and look-alike twins ("thee", "ave", "iv") and add current words | tiny after 1 (25 twin slips in 6 053) | one data file, committed once | ONLY with numbers; skipped for now |
| 12 | Strip behaviour: when the first word is wrong the right word is one tap away (3 shown, 2 more behind the "more" gesture); a tap teaches with weight 3; backspace right after a glide takes the lesson back | every error costs one tap instead of three | exists | KEEP |
| 13 | "Fix the word before" (revision after the next word) | measured earlier +1 fixed per 0.1 spoiled on clean data | he turned it OFF, and it STAYS OFF for him (the stored switch is not touched by any update). The learned-pollution source of wrong revisions is closed by 1; the rule's own guard (`CorrectionGuard`) is unchanged | NO CHANGE; his to try again |
| 14 | Dwell / speed cues for double letters | none: AUC 0.42-0.45 on real data (no signal) | - | DROPPED (R42) |
| 15 | A bigger word-pair model from web text | none measured (R34 experiment 1) | - | DROPPED |
| 16 | Cloud calls to an AI from the keyboard | - | breaks the rule "one network package, two hosts, no AI", and the tablet's connection is a flaky hotspot | NO |
| 17 | Google's own models (Gboard, ML Kit, GMS) | - | closed and proprietary; GMS is forbidden here | NO |
| 18 | A transformer LLM on the tablet (SmolLM / Qwen sizes, 100 MB+) | maybe a point on context | 2 GB RAM, 4 Cortex-A53 cores, 32-bit userspace: seconds per word | NO |

## 3. Models you can download (what exists, licence, fit)

| model | licence | size | what it is | verdict |
| :- | :- | :- | :- | :- |
| FUTO Swipe encoder `honorable_sturgeon` (+ optional decoder `magic_macaw`, context LM `chosen_planarian` / `hungry_jellyfish`), HF `futo-org/futo-swipe` (6 245 downloads, updated 2026-11-12), paper arXiv 2606.25247 (24 Jun 2026) | "FUTO Model Weights License 1.0": use, copy, redistribute and make derivative models for any purpose including commercial, ON CONDITION that the product shows end users a visible notice that it is powered by "FUTO Swipe" technology (settings or an about screen); derivative models carry the licence; termination if you sue FUTO over patents; weights only (code and data have their own licences) | encoder 635 K params: 2.65 MB fp32, 1.0 MB int8 (`.pte`, ExecuTorch 1.5); decoder 304 K params, 1.25 MB fp32; context LM 1.5 M params, 6.25 MB fp32 | 1-D temporal conv net with a spectral head: the key logits are a cosine basis sampled AT THE RUNTIME KEY COORDINATES, so one network serves any layout (our tablet's); CTC; trie-constrained beam search with `score = -CTC/L^0.3 + lambda_f ln f + beta L` (their Eq. 3); on a Pixel 4: 1.5 ms per swipe on a performance core, 7.6 ms on an efficiency core | the best candidate (idea 4); needs the file format worked out (section 3.2) |
| `swipe_encoder.bin`, `xxparthparekhxx/keyboard` (MIT) | MIT | 634 K params, 2.5 MB fp32 | an open re-implementation of the same encoder design; THIS IS WHAT SWOOP SHIPS (pure Kotlin in `:core`, `ShapeNet`) | in use; 89.07 / 93.98 top-1 / top-3 on 47 552 FUTO test swipes with a 150 k list (R30) |
| `youcoded/swipe-typing` (MIT), `giofolf/omniglide` (MIT) | MIT | 2 MB | other open CTC encoders | no reason to switch |
| Vertanen mobile-text language models (CC) | per the dataset page | 37.6 MB model shipped (`en.klm`) | trigram model mined from text written on mobile devices | in use |
| Gesture2Text (arXiv 2410.18099) | paper | 4 MB quantized | a small neural gesture decoder for XR | idea only; the authors report a plain transformer overfitting on limited data |
| CleverKeys | GPL-3.0 | 2.9 MB | copyleft | do not copy |

### 3.1 Datasets

| data | licence | use |
| :- | :- | :- |
| FUTO swipe corpus `futo-org/swipe.futo.org` | MIT | 1 043 789 swipes (the filtered set), 108 759 words, 12 278 sessions, 106 546 sentences from Common Voice; four more runs add about 175 000. We evaluate on a slice (`RealSwipe`); idea 5 trains on all of it |
| `futo-org/swipe-negatives` | licence not read | the hard-negative pool the FUTO decoder was ranked against (up to 128 per word): useful for a word-reranking loss, not for plain evaluation |
| Enron personalization set (Fowler et al.; Google Research) used by Adhikary and Vertanen | public (see the paper) | a time-ordered text set to test personal language models; useful for idea 9 |
| Vertanen and Kristensson mobile text | per page | the text behind `en.klm` |
| The owner's own training file | his | the only tablet-geometry data that exists |

### 3.2 Getting the official weights into pure Kotlin (not started)

What the repo holds (read 2026-12-06, all ExecuTorch `.pte`, no ONNX / safetensors / PyTorch checkpoint): `honorable_sturgeon/model_fp32.pte` 2 649 856 bytes and `model_int8.pte` 1 020 932 bytes (the encoder; int8 = the 1x1 convolutions and the adapter, XNNPACK, ExecuTorch 1.5: 84.40 % against 84.36 % fp32 on 10 000 English test swipes, encoder alone, beam 100, no word-frequency term), `magic_macaw/model_fp32.pte` 1 247 468 (fixed-layout English decoder), `chosen_planarian/` and `hungry_jellyfish/` `context_lm.pte` 6 247 616 each with a 284 965-byte `vocab.txt` (two context-LM variants), `scoring.json`, per-model `metadata.json`, `LICENSE.md` (5 826 bytes).
The encoder's interface: `features` [1, 2, 64] = the (x, y) trajectory resampled to 64 points (first onto a uniform 60 Hz grid, then 64 evenly spaced indices; NO velocity or time feature reaches the model), coordinates and key centres in a normalised [0, 1] frame (y grows downward: the QWERTY top row is y = 0.167, the bottom row 0.833), `layout_keys` [1, 64, 2] (letter keys sorted alphabetically, padded to 64), `layout_mask` [1, 64]; outputs `log_emissions` [1, 32, 65] (26 letters ... 64 slots + CTC blank as the LAST class, index 64), `coefficients` [1, 32, 64], `lambda` [1, 32, 1]. Greedy decoding is "fairly inaccurate": it must be constrained by a lexicon (trie beam search).
The card ships a C++ runtime (`swipe-library`, gitlab.futo.org) and an ExecuTorch Python example. Both are native or heavy: the rules forbid native code, so the plan is to read the weights out of the `.pte` flatbuffers, put them in our own `ShapeNet` file format and run them in pure Kotlin as for the open encoder (the architecture is the one in R30 section 5: five ConvNeXt-style blocks, dilations 1, 2, 3, 5, 8, width 128, 2x stride adapter, spectral head). Risk: with the XNNPACK backend the weights sit in the delegate's own payload, possibly fused or re-laid out, so extraction is real work (hours, not minutes). Steps: (a) parse the flatbuffer (a minimal reader, no new dependency in the app; the parser lives in a test tool) and list every constant with its shape; (b) match them to the architecture; (c) check: the first test is simply that our Kotlin forward pass on the extracted weights gives first-choice accuracy in the same range as the open encoder (garbage would be obvious), then a golden-vector check against the ExecuTorch Python runtime if it can be installed in the sandbox; (d) run both encoders through `R42RealTest` on the same 6 053 swipes; (e) ship only if first choice and top-3 improve on a DIFFERENT slice, with the licence text in the repo and the "powered by FUTO Swipe" notice in Settings > About. Until (c) passes nothing is committed.

## 4. Studies worth knowing

| study | what it says | what we do with it |
| :- | :- | :- |
| Kristensson and Zhai, SHARK2 (2004) | shape + language: the template/Gaussian word-gesture decoder every later system compares to | baseline in the FUTO paper (80.05 / 90.47) |
| Ouyang et al., "Mobile Keyboard Input Decoding with Finite-State Transducers" (Google, 2017) | Gboard's decoder is an FST over a context-aware n-gram LM; dynamic n-gram models personalize a small on-device lexicon | our `PersonalModel` is the same family; the bound in 1.1 is the safety it lacks |
| Zhang et al., "Neural Search Space in Gboard Decoder" (Google, 2024) | a one-layer LSTM LM (30 k vocabulary, 6.4 M parameters) replaces the n-gram LM inside the search; gesture decode time fell 9 % with pruning; words-modified ratio down 0.26-1.19 % | idea 8 |
| Miller and Kostarevas, "FUTO Swipe" (2026) | layout-agnostic CNN encoder beats SHARK2 by 12 points top-1; fixed-layout decoder adds 0.4 | idea 4 |
| Adhikary and Vertanen, "Language Model Personalization for Improved Touchscreen Typing" (Interspeech 2023) | simulated noisy typing, 44 users: the best personalized model (PPM-12 + RNN) raises keystroke savings 9.9 % relative and lowers word error 36 % relative; PPM beats a unigram cache; fixed interpolation weights (background 0.75) | idea 9, and the argument for a bounded personal weight |
| Vertanen and Kristensson, "Mining, analyzing and modeling text written on mobile devices" (2021) | text mined from mobile devices predicts mobile text better than blog/forum text | the source of our language model |
| Henze et al., Azenkot and Zhai (touch offsets) | a thumb lands off-centre in a way that depends on posture and position | `TouchField` (a plane of offsets) already learns his |
| Grammarly engineering blog on its personal language model | new words are suggested only after enough uses; n-grams in a memory-mapped store | the same idea as the bound, at a different layer |

## 5. Claude-assisted learning (what is possible within the rules)

The keyboard never calls an AI (no network code outside `translate`, no telemetry). What a cloud Claude session CAN do is work on files the owner attaches to a chat. Never commit them, never paste them: the repo is public.

### 5.1 Glide training (his own strokes)
`Settings > Help > Glide training` records his glides of known words and writes a file. R36 measured that a 40-word file shows his thumb is on target (97.5 %). A longer file of FULL SENTENCES at his everyday speed (500 or more strokes, running text with the common look-alike pairs: the/there/three, and/access, for/fur, or/our) is what a cloud session can use to (a) measure his accuracy on the tablet honestly for the first time, (b) fit the touch parameters and the network's last layers to him, (c) find which of his habits (speed, short flicks, starts) the decoder misreads.

### 5.2 Review of the learned data
`Settings > Help > Export what the keyboard learned` writes a file (the magic line `KESTREL-KEYBOARD-LEARNING`). With that file attached, a cloud session lists: words learned that are rare in the shipped list and used once or twice (candidates to remove), pairs whose follower is a rare look-alike of a common word ("of thee"), confusions that point the wrong way, and writes the cleaned file back to be imported. The list is judged with the same numbers the decoder uses (`cleanPrior`, `evidenceFor`), so nothing is left to feeling. The bound in 1.1 already stops new damage; this removes the old.

The tool is `LearningReview` (core test sources, `app.kestrel.core.input.glide`); the lab that runs it on a real file is `LearningReviewTest.labOnTheOwnersFile`, skipped unless `LEARN_FILE=<path outside the repo>` is set (`LEARN_OUT=<path>` for the cleaned file, default next to the input). Rules, deliberately conservative: an entry is dropped only when the shipped list finds the word RARE (ln share below -10.5, about rank 17 000 of 140 000) AND the person's own weight is thin (3 or less), or when a pair/phrase points at such a word, or at a rare shape twin of a much commoner word (4 or more nats rarer, same key path) with thin evidence, or when a correction points towards a word 4 or more nats rarer than the one it replaces and was made 3 times or less. A word the person really writes (weight above 3) is never touched; names, own words, habit, touch field, recency, sentence starts and glide shapes of kept words stay. Every dropped line is in the report with its reason (so it can be put back by hand). The report goes to the chat; neither file is ever committed (public repo). The unit tests build a made-up export (a thee learned from two sightings next to a the learned 40 times) and prove the cleaned file is re-readable by `LearnedExport.read` and complete.

### 5.3 What Claude does in the repo
Every idea that has a number goes through the real-swipe lab first (`R42RealTest`, `R45TwinTest`), then the pollution labs (`KeptRareLoopLabTest`, `BoundedLearningTest`), then the Robolectric touch tests; the Diagnostics screen gives the field numbers back. The next field measurement is his Diagnostics paste after a day of use with the new version.

## 6. What changed in the app

* `GlideDecoder.prior` / `GlideParams.learnCapBase, learnCapPerLn` / `PersonalModel.evidenceFor` / `GlideLexicon.isShipped` (core, `input/glide`): bounded learning; `GlideDecoder.cleanPrior(...)` returns the list-only prior (for tools and tests).
* `KeysView`: `lead` state, `leadMove`, constants `LEAD_GLIDE_DP`, `RETOUCH_MS/DP`, notes 8-11; `KeyboardPresenter.onTouchNote`, `showNoWord` counts; `InputStats` fields (`noWordGlides` too) and the Diagnostics "touch:" line.
* `GlideParams.forPitchDp`: `minLength = min(0.45, 16 dp / pitch)` (`DEFAULT_MIN_LENGTH`, `MIN_GLIDE_DP`): a stroke the touch layer calls a glide is always answered with a word.
* No change under `translate/`, none to the manifest (permissions stay exactly `tools/expected-permissions.txt`), no new dependency.
* The Browser's copy of `core/.../input` must be synced (`bash tools/sync-browser.sh`; the browser always uses Swoop, so this only matters if its pin is ever lifted).

## 7. How to repeat

```
R45=1 ./gradlew --no-daemon :core:cleanTest :core:test --tests '*R45TwinTest.howMuchLearningMakesTheeBeatThe*' -i
R45=1 REAL_SWIPES=1 ./gradlew --no-daemon :core:cleanTest :core:test --tests '*R45TwinTest.realTwins*' --tests '*R45TwinTest.oneLetterAnswers*' -i
./gradlew --no-daemon :core:test --tests '*BoundedLearningTest*' --tests '*LearningReviewTest*' --tests '*ShortFlickTest*'
LEARN_FILE=/path/outside/repo/learning.txt LEARN_OUT=/path/outside/repo/cleaned.txt ./gradlew --no-daemon :core:cleanTest :core:test --tests '*LearningReviewTest.labOnTheOwnersFile*' -i
./gradlew --no-daemon :ime:testDebugUnitTest --tests '*StrokeStartTest*' --tests '*DiagnosticsTest*'
```

## 8. Limits, honestly

* Nothing ran on the tablet or the phone. The touch change is proved by Robolectric events, not by his thumb.
* The learning bound is tuned on one pair family (the/thee) and the labs around it; its constants (2 and 2.5) are a judgment, not a fit. The labs show the shape of the trade (10-20 learned uses to overtake a common look-alike).
* Idea 4's gain is an estimate until both encoders run on the same swipes.
* A touch screen that drops a finger mid-glide is only counted, not repaired.

## 9. Sources

* FUTO Swipe model card https://huggingface.co/futo-org/futo-swipe and licence file (LICENSE.md in that repo); paper https://arxiv.org/abs/2606.25247 (CC BY 4.0); dataset https://huggingface.co/datasets/futo-org/swipe.futo.org (MIT).
* Zhang et al., Neural Search Space in Gboard Decoder, https://arxiv.org/html/2410.15575v1 ; Ouyang et al., Mobile Keyboard Input Decoding with Finite-State Transducers, https://arxiv.org/pdf/1704.03987 ; Google Research blog, The Machine Intelligence Behind Gboard, https://research.google/blog/the-machine-intelligence-behind-gboard/
* Adhikary and Vertanen, Language Model Personalization for Improved Touchscreen Typing, Interspeech 2023, DOI 10.21437/Interspeech.2023-276 (read in full), https://par.nsf.gov/servlets/purl/10521366
* Vertanen and Kristensson, Mining, analyzing, and modeling text written on mobile devices, Natural Language Engineering 2021, https://keithv.com/pub/mobiletext/
* Gesture2Text, https://arxiv.org/abs/2410.18099 ; PhraseSwipe (Dartmouth), https://cs.dartmouth.edu/~zheer/files/PhraseSwipe.pdf
* Grammarly, on-device personal language model, https://www.grammarly.com/blog/engineering/personal-language-model/ (as summarized by a search result; not read in full)
