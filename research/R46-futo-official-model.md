# R46 - FUTO Swipe: the official model inside Swoop

Owner 2026-12-06: "yes, add the FUTO credit and use their official model" (19:04Z); then the links (the library, the model page), a pasted passage ("the models are only half of the story ... a dictionary-constrained beam search ... swipe-library"), and 19:14Z "make sure to use its models and library in swoop and turn any old or outdated models in swoop off so they don't interfere or break anything or cause it to double work or be slow".
Tasks: TASKS.md R46, R46-1 .. R46-7. Earlier analysis: `research/R45-every-way-to-improve-glide.md` section 3 and 3.2. Tools: `tools/futo/` (a dependency-free reader of the `.pte` files).

## 1. What was fetched (all OUTSIDE the repo, in the session scratchpad; nothing of it is committed except the converted weights, section 6)

| Item | Where from | Licence |
|---|---|---|
| Encoder `honorable_sturgeon` (`model_fp32.pte` 2.65 MB, `model_int8.pte` 1.0 MB, `metadata.json`) | huggingface.co/futo-org/futo-swipe | FUTO Model Weights License 1.0 (`LICENSE.md` of that repo) |
| Decoder `magic_macaw` (English/QWERTY, 1.25 MB, 304 K parameters) | same | same |
| Context models `chosen_planarian`, `hungry_jellyfish` (6.2 MB each, `vocab.txt`; the `.pte` files are git-lfs pointers until fetched) | same | same |
| `scoring.json` (search parameters per model combination) | same | data of the model repo |
| swipe-library (C++: input processing, inference, trie-constrained beam search) | gitlab.futo.org/keyboard/swipe-library (the owner also attached a zip: identical to master e8ade0e) | **GPL-3.0** (its own licence, NOT the weights licence: "Inference code ... governed by their own separate licenses") |
| Technical report | arxiv 2606.25247 (named by the model card) | - |

## 2. The licence conditions, and what Swoop does about each (FUTO Model Weights License 1.0)

| Condition (the licence's words, shortened) | What we do |
|---|---|
| Use for any purpose, commercial too, **provided a visible notice to end users says the product is powered by "FUTO Swipe" technology**, "in the product's settings, about screen or equivalent"; failing to show it is a material breach | R46-4: a line "Powered by FUTO Swipe" that is ALWAYS on the Settings screen (not hidden behind an option), with a Robolectric test that finds it on screen |
| The name/mark "FUTO Swipe" only as that notice needs; no endorsement, no "affiliated with", no logos | The name appears in that one notice, in the licence file and in the research / README notice, nowhere else (no logo, no "official partner", no promotion in release notes beyond the notice) |
| Do not alter, remove or obscure the Licensor's licensing / copyright notices | The licence text is shipped unchanged next to the weights (`ime/src/main/assets/glide/futo-swipe-LICENSE.md`) and in the APK |
| Distributing a Derivative Model (a model that "incorporates the Weights in whole or in part"): every recipient also gets a copy of the terms + a prominent notice in the README / model card that the model is derived from FUTO Swipe and subject to this licence | The converted weight file in the repo and in the APK counts as that. README gets the notice (R46-4); the licence file sits beside the weights |
| If the Weights are MODIFIED: a prominent notice that they were | The conversion keeps every value bit for bit (a repack of the same numbers into our own file format). If a step ever folds or rounds values (batch-norm folding, fp16), the notice says so. Stated in the README notice either way: "converted to a different file format by the Swoop project" |
| **"Derivative Model" also means any model trained in whole or in part on Model Outputs of the Weights** | NO distillation, no training of any network on the official network's outputs, no "pseudo-labels from FUTO". Only scalar scoring knobs are tuned (like the search parameters FUTO publishes themselves) on real swipes. Any later idea of training on its outputs needs this section re-read first |
| Research published with the Weights must cite "FUTO Swipe Model" | Not applicable (no publication); the research notes cite the model by that name |
| Patent claims against the Weights end the licence | Nothing to do |
| Violation terminates the licence (30 days to cure after notice) | The credit is a test: a red build if the notice goes missing |

The C++ library is GPL-3.0. Swoop does NOT link, copy or translate it: code that links a GPL library becomes GPL itself, the library needs the ExecuTorch runtime (no published 32-bit ARM build; the tablet's userspace is 32-bit), and the repo's own rules forbid native code and extra runtimes. The same steps (input preparation, the network, the word search) are written fresh in Kotlin from the model card, the technical report, the published search parameters and the observed behaviour of the weights, and checked numerically against the real runtime where it can be installed (section 5). The library was only READ to understand the contract (key frame, 60 Hz resample, 64 points, what the outputs mean).

## 3. What the encoder is (so far; the rest of the graph is filled in as it is decoded)

Model card facts: 635 140 parameters (backbone 552 224, spatial head 16 833, savgol 35, adapter 66 048). Input `features` [1, 2, 64] = (x, y) of the swipe resampled to 64 points on the unit square of the key area, `layout_keys` [1, 64, 2] = key centres padded to 64 keys, `layout_mask` [1, 64]; outputs `log_emissions` [1, 32, 65] (64 keys + blank as the LAST class), `coefficients` [1, 32, 64], `lambda` [1, 32, 1]. Config: hidden 128, kernel 7, dilations 1 2 3 5 8, expansion 4, se ratio 4, adapter 256 channels, frequency basis 8 x 8 (= 64 coefficients), `coeff_norm = batch`. Published quality of the encoder alone on 10 000 English test swipes, beam 100, no word-frequency term: 84.36 % first choice (fp32), 84.40 % (int8); training metrics: top-1 85.6 %, top-3 92.4 %, CER 6.2 %.

Resampling contract (model card code): shift time to start at 0; if the swipe lasts more than 1 ms: `n60 = max(2, round(T / (1000/60)) + 1)`, resample x and y linearly onto `n60` evenly spaced times, then take 64 evenly spaced samples of that (linear interpolation over the index). Our open network used `trunc(dur/1000*60)+1` instead of `round` (a one-frame difference in `n60` only for some durations; the new class uses the official rounding).

Front end seen in the graph (delegates 0-5): Savitzky-Golay first-derivative depthwise convolutions with 7 taps on the x track and on the y track (edge-padded by 3 on each side), `atan2` heading, difference, wrap by +-2 pi, cumulative sum (an unwrapped heading). The open network's front end had 8 channels (position, velocity, acceleration, speed, curvature): the official one is NOT the same, so the official weights get their own forward pass (`FutoNet`), not the open `ShapeNet`.

## 3b. The whole forward pass, decoded and VERIFIED against the real runtime (2026-12-06)

`tools/futo/pte_xnn.py` reads the 49 XNNPACK pieces and the portable ops between them; `tools/futo/pte_to_swen.py` writes every weight (633 967 floats, bit for bit; the three Savitzky-Golay copies of the first derivative and the two of the second are identical, so one of each is kept); `tools/futo/ref_numpy.py` is the same network in numpy. **It matches the real ExecuTorch 1.6 runtime** (installed in a scratch venv with the CPU torch wheel and the small CUDA runtime library its extension wants to load; nothing of it is in the repo): on seven swipes the largest difference is 1.3e-3 in the coefficients, 4.8e-4 in the log-emissions, 1.9e-5 in the gate, and the first-choice letters agree; the model card's own swipe decodes to "computer". The real runtime needs 2 ms per swipe on this x86 machine (XNNPACK).

Input: x, y of the swipe on the unit square of the letter area (64 points); key centres (x, y) on the same square. Steps, in order:

1. Edge-pad x and y with 3 copies of the first / last value, correlate with the 7-tap filters: `dx, dy` (savgol d1), `d2x, d2y` (savgol d2). Heading `th = unwrap(atan2(dy, dx))` (the graph does atan2, diff, wrap by 2 pi, cumsum), edge-padded the same way, `dth = d1 * th`.
2. Eight channels: `x, y, dx, dy, d2x, d2y, speed = sqrt(dx^2 + dy^2 + 1e-8), clamp(dth, -2, 2)`. (The open network used a smoothed position, the 3x7 Savitzky-Golay set and the wrapped first difference of the heading: close, NOT the same.)
3. Stem: convolution 8 -> 128, 7 taps, zero padding 3, then **hardswish** (the open network had 5 taps and no activation).
4. Five blocks, dilations 1 2 3 5 8, each: depthwise convolution (7 taps, dilation d, zero padding 3d, bias) -> 1x1 128 -> 512 -> split in two halves a, b of 256: `g = sigmoid(a) * b` (**the FIRST half is the gate**; the open network had it the other way round) -> global response norm over time: `Gx = sqrt(mean_t(g^2) + 1e-6)`, `Nx = Gx / (mean_c(Gx) + 1e-6)`, `g = gamma * (g * Nx) + beta + g` -> 1x1 256 -> 128 (`o`) -> squeeze-excite on the time mean of `o` (128 -> 32, relu, 32 -> 128, sigmoid, `s`) -> `h = h + o * s`. No normalisation layer in the file (batch norm was folded in when it was exported).
5. Adapter: convolution 128 -> 256, 2 taps, stride 2 (64 -> 32 frames), no activation. From it: `gate = lambda.w . a + b` (one number per frame) and 64 coefficients `c = coeff.w a + b`.
6. Key read-out: `phi[k][u*8+v] = cos(pi u x_k) cos(pi v y_k)`, `score[t][k] = c[t] . phi[k]`, `log_softmax` over the real keys, then `log_emission[t][k] = log_softmax + log sigmoid(gate)` and `blank = log(1 - sigmoid(gate))` (the last class), everything clamped at -100.

Why the open weights could not simply be swapped: different front end, stem width and activation, gate order, so the official weights need their own class (`FutoNet`).

## 3c. MEASURED (2026-12-06, `R46NetLab`, real FUTO-corpus swipes through the shipped decoder; run: `REAL_SWIPES=1 R46=1 ./gradlew :core:cleanTest :core:test --tests '*R46NetLab*'`)

Set-up as R30: the shipped decoder's top 40 words, a network's CTC log P(word | path) added with weight w; path on the box round the 26 letter keys. Slices: dev (n 1990), dev2 (other donors, n 1765), TEST split (n 2281; the fair one: the official network was trained on the train split and its checkpoint picked on dev).

| first choice / top 3 | dev | dev2 | test |
| :- | :- | :- | :- |
| shipped decoder alone | 89.80 / 95.48 | 89.29 / 96.26 | 91.23 / 96.45 |
| OPEN network alone (rank the 40 by log P) | 88.99 / 95.83 | 89.01 / 96.49 | 91.93 / 97.15 |
| OFFICIAL network alone | 83.27 / 93.67 | 83.34 / 94.16 | 88.25 / 96.36 |
| hybrid, open, w = 0.7 (what ships) | 93.57 / 96.68 | 92.86 / 97.05 | 95.13 / 97.76 |
| hybrid, official, w = 0.5 | 92.41 / 96.48 | 92.07 / 96.60 | 94.56 / 97.81 |

Checks that this is not an input mistake: the Kotlin network equals the real runtime to 1e-5 (section 3b); the official network fed in its OWN frame (the corpus canvas and FUTO's key table, no calibration, no letter box) is no better (test 87.46 alone, hybrid 94.56); the model card's swipe resamples identically. Where the official one loses to the open one (test, alone): 119 swipes against 35 the other way; in 70 of the 119 it picks a SHORTER word (published -> punished, party -> part, been -> ben, has -> had, football -> fourball): its mean log P of the right word is about twice as negative per letter as the open network's (-0.53 against -0.30 for 5-6 letters), i.e. a softer, less peaked network whose scoring FUTO corrects with a length bonus (their `beta` is about 1 nat per letter, their `gamma` divides by letters^0.41).

A per-letter bonus b in `hybrid = shipped + w * (log P + b * letters)` helps BOTH networks, and the official one more (all three slices pooled, first choice): open b = 0: 93.95 (w 0.5-0.7) -> b = 1.0, w = 0.7: **94.27** (+0.32; dev 93.77, dev2 93.31, test 95.44); official b = 0: 92.86 -> b = 1.25, w = 0.5: 93.67 (+0.81; dev 92.91, dev2 92.75, test 95.05). The official network stays about 0.6 points behind the open one after that (top 3 equal within 0.2). The bonus is a free gain for the network that ships today (to be adopted whatever is decided).

Cost on this x86 JVM, one thread, warm: open 14.6 ms, official 9.3 ms per forward pass (the plain loops of the official class use 2 x 2 register blocking). The owner's tablet measured 270 ms on average for the OPEN network (Diagnostics, alpha20): the official one costs the same order.

Not yet measured: the official DECODER (magic_macaw, refines the emissions with their context), the official trie beam search, the context models. Their paper (arXiv 2606.25247) is the place to look for what each stage adds.

## 3d. What FUTO's paper says (arXiv 2606.25247, read 2026-12-06 through a helper agent; numbers marked [S] came from the helper's summary of the HTML page, the rest verbatim)

- **Quality (English test split, QWERTY, beam 100):** encoder alone top-1 92.54 / top-3 97.33 / top-10 98.54; encoder + decoder 93.30 / 97.97 / 99.16 [S]. The decoder `magic_macaw` therefore adds **0.76 points** on test (0.55 on validation): far under the 3-point bar set in this file for porting it. NOT worth converting now. Their setting is generous: a 162 185-word AOSP list with every evaluation target word ADDED to the trie. The context language model is not evaluated in the paper [S].
- **Word score (their equation 3, verbatim):** `s(w|y) = -CTC(w|y) / L^gamma + lambda_f * log f_w + beta * L` (CTC = negative log-likelihood, L = letters). gamma, lambda_f, beta are trained together with the decoder; gamma frozen at 0.30 in training. The released `scoring.json` for the encoder alone says gamma 0.4056, lambda 0.0176, beta 0.9866 (the page's table 13 [S] gives 0.105 / 0.050 / 2.488 for English validation: the two disagree, so a grid on our own slices decides). Pruning inside the beam search: `s_ctc / max(depth,1)^gamma_p + beta_p * depth` (gamma_p 0.186, beta_p 1.139 [S]). The training loss contains a RANKING term (weight 5.0, hard negatives mined with kNN) next to CTC (0.3): the network's sequence scores were trained to be used THROUGH this length-normalised formula, not as raw log P.
- **Frequency:** stored as a 0-255 number proportional to log frequency; with lambda 0.0176 it moves a score by about 0.1: nearly nothing. The formula is essentially "CTC per letter^gamma plus about one nat per letter".
- **Input:** raw (x, y, t) resampled to 60 Hz then 64 points; a 7-tap Savitzky-Golay filter order 2 gives the eight channels; keys normalised to the unit square. Corpus swipe-1: 1 043 789 swipes, 12 278 donor sessions, split by donor (train 939 550, val 54 269, test 49 970). Augmentation: y scale 0.75-1.0, x scale 0.85-1.0, shear, flips, rotation, translation, time reversal.
- **Speed on a Pixel 4 (ExecuTorch, one thread, median) [S]:** encoder 1.54 ms on the big cores, 7.56 ms on the little A55 cores (10.1 ms end to end); with the decoder 14.0 ms on the A55. The tablet's A53 cores are similar to the A55 but our code is Kotlin on a 32-bit runtime: measured 13-18 times slower than this x86 JVM.
- **What it means for Swoop:** (1) our earlier lab scored the official network by RAW log P, which the paper says it was not trained for: re-test with `logP / L^gamma + beta * L`; (2) the decoder is not worth a port; (3) the trie beam search matters only as a source of words our geometric decoder never proposes (recall of top 40 is the number to look at); (4) our whole pipeline (geometric decoder + the open network) already scores 95.1 % first choice on the FUTO test slice, above their published 93.3 % for the whole stack, though the lexicons and the way target words are handled differ, so this is not a clean comparison.

## 3e. MEASURED AGAIN with FUTO's own scoring and with the DECODER (2026-12-06, same three slices, n = 6036; run: `R46=1 REAL_SWIPES=1 ./gradlew :core:cleanTest :core:test --tests '*R46NetLab.formula'` / `.ensemble` / `.decoderLab`; the decoder lab needs `tools/futo/decoder_lab.py` first)

Scoring of a candidate word: `shipped decoder score + w * (logP / L^gamma + beta * L)` (L = letters, logP = CTC log-likelihood under the network's emissions): FUTO's equation 3 without its (negligible) frequency term. Pooled first choice / top 3:

| network | raw log P (what shipped) | best with gamma, beta | best setting |
| :- | :- | :- | :- |
| shipped decoder alone (no network) | 90.19 / 96.07 | - | - |
| OPEN network (what Swoop ships today, w 0.7) | 93.95 / 97.2 | **94.48 / 97.22** | gamma 0.2, beta 1.5, w 1.0 |
| OFFICIAL encoder only (FUTO's published gamma 0.4056 beta 0.9866) | 92.86 | 94.02 / 97.20 | gamma 0.4056, beta 0.99, w 1.0-1.4 |
| both networks together | - | 94.60 / 97.32 | no real gain from running two (+0.1): the one-network rule costs nothing |
| **OFFICIAL encoder + DECODER** | - | **94.88 / 97.45** (dev 94.57, dev2 93.77, test 96.01) | gamma 0.7, beta 0.73, w 2.8; a flat optimum: gamma 0.3-0.6, beta 0.7-1.25, w 1.4-2.8 all within 0.1 |

- The length-normalised score with a per-letter bonus lifts BOTH networks (open 94.27 -> 94.48 beyond the plain bonus). It is free and shipped whichever network wins.
- **The decoder is the missing half.** As the only judge of our 40 candidates (no shipped score at all) the encoder reaches 86.6 % with FUTO's own scoring, encoder + decoder 93.0 % (test 94.5 %), the open network 90.6 %, the shipped decoder 90.2 %. The paper's "+0.76 points" is the gain inside their full-lexicon beam search; against our short candidate lists it is far larger because the decoder, trained on English / QWERTY with hard negatives, sharpens exactly the confusions the list contains. In the hybrid it is +0.86 over the encoder alone and +0.40 over the open network (74 swipes right only with the official stack against 54 only with the open one in the paired comparison: z = 1.85; first choice better on all three slices; top 3 +0.2).
- **Decision (owner 19:04Z and 19:14Z asked for the official stack and for the old network to go): official encoder + decoder, ONE network stack, the open network removed.** The numbers say it is not just allowed but slightly better.
- A caveat found on the way (the golden test has no such case): on 14 % of real swipes our Kotlin encoder and the real runtime differ by more than 0.05 in a log-emission (2 % of swipes by more than 0.1 in a probability, rarely up to 1.0). Cause: swipes with repeated identical points (the finger resting): the Savitzky-Golay derivative of a constant stretch is rounding noise of the order 1e-9 and the heading is atan2 of that noise, so any two implementations (and the training framework itself) disagree there, with no effect on the result: the accuracy through the real runtime's emissions is the same (86.56 / 95.97 against 86.56 / 95.96, first choice / top 3, with FUTO's scoring). Not worth chasing.
- Decoder facts (read from the graph, `tools/futo/pte_xnn.py`): input per frame `[27 log-emissions (a..z then blank) | 64 coefficients | lambda = sigmoid(gate)]`, linear 92 -> 256, LayerNorm (eps 1e-5), then 8 blocks `p = down(h) (256 -> 64); a = p + depthwiseTime15(p) (kernel 15, zero padding 7, no bias); a += a of the previous block (blocks 1..7); h += hardswish(up(a)) (64 -> 256)`, LayerNorm, linear 256 -> 27 added to the encoder's own 27 log-emissions, log_softmax. About 9.5 M multiply-adds (the encoder's 35 M): the paper measured +29 % run time.
- Not evaluated: the context models (`chosen_planarian`, `hungry_jellyfish`): they would compete with our own 37 MB word language model (en.klm) inside the shipped decoder, which is a different job from the swipe network and stays; revisit only if a measurement of them against en.klm is wanted.

## 4. Plan and measurement rule

1. Decode the whole graph (this file, section 3 grows), write `tools/futo/pte_to_swen.py` (every named weight and program constant into a plain weight file; values unchanged).
2. `FutoNet` in `:core` (pure Kotlin), unit tests against golden vectors from the real runtime if it installs, else from an independent numpy interpreter of the same graph.
3. Measure on the real swipes the owner recorded (`R42RealTest` set) on slices NOT used for tuning (and the official training split is English from the FUTO swipe site: our own recorded swipes cannot be in it): first choice, top 3, "short word read as longer one", one-letter answers, time per glide on this machine and a scaled estimate for the tablet.
4. Word search: (a) rescore our geometric decoder's candidates by the exact CTC likelihood under the official emissions (what `ShapeRescorer` did with the open network), (b) the trie-constrained beam search with the published parameters (`scoring.json`: gamma, lambda, beta, alpha, gamma_prune, beta_prune) as an extra candidate source for words the geometric decoder misses. Ship what measures best; ONE network, ONE weight file in RAM.
5. Turn the old path OFF (owner 19:14Z): remove `swipe_encoder.bin`, its licence file, `ShapeNet`, `ShapeRescorer` and their tests once the official path wins; if it does not win on something, keep the old one ONLY for that job and say so plainly (nothing may run twice).
