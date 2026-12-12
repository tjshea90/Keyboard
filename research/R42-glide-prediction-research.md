# R42 - what else could improve glide prediction; word-pair studies; the "rare strange word" and "earlier word changed" complaints (owner 2026-12-01)

Owner, 2026-12-01, his words: "Research online if there is anything else that can be done to improve prediction for glide typing. Are there glide studies or models or word studies on which words commonly come after other words? Sometimes the keyboard corrects a word before the latest word incorrectly which didn't need correction in the first place. Sometimes it predicts rare strange words that make no sense, for example i just typed the word in and it typed iv."

Read `research/PREDICTION-SOURCES.md` (N14), `R20-glide-personalization.md`, `R24-glide-next.md`, `R30`, `R34`, `R40-correction-policies.md` first: this file does NOT repeat them. It adds (1) what the 2024-2026 literature says that is new, (2) word-pair data and studies, (3) what was measured today on real swipes, (4) what was changed.

**How sure each fact is.** [read] = a helper agent opened the page and quoted it to me; [summary] = the page text was cut off and the helper's reading of the rest is a model summary (treat as a lead); [snippet] = only a search-result snippet; [not opened] = I could not open it. The main session opened none of these pages itself. No code, weights or data from any source below were copied into the repository.

## 1. Glide-typing decoders and studies: what is new since N14

| Source | What it says that matters here | How sure |
| :- | :- | :- |
| **FUTO Swipe**, arXiv 2606.25247 (2026), swipe.futo.tech, huggingface.co/futo-org/futo-swipe | Words are chosen by `s(w) = -CTC(w)/L^g + lambda_f ln f_w + beta L_w` over a lexicon trie (beam 100): a path score, a **word-frequency prior** and a **length bonus**. English: top-1 86.4 % without the frequency prior, **93.0 % with it** (+6.5 points); a decoder refinement adds +0.5 to +0.8; the paper says template matching "struggles to disambiguate words whose templates trace similar paths", which is exactly where the frequency term helps. A separate **context language model** (a 1.5 M-parameter causal network, 1.1 M of them word embeddings) "removes nonsensical words given the preceding words in the sentence" and also predicts the next word; no ablation number for it was found. Trie words are always added for the target words so out-of-vocabulary words do not cost recall. | equation and sizes [read]; the tuned constants and the table numbers are [summary] |
| Gboard (Google Research blog 2017; Ouyang et al. 2017; Alsharif et al. ICASSP 2015) | Decoder = LSTM trained with CTC (the spatial model) + finite-state transducers with a **lexicon and a weighted n-gram language model**, explored by beam search. The neural spatial model gave "about 15 % fewer bad autocorrects and 10 % fewer wrongly decoded gestures"; **reverted autocorrections and suggestion picks are the training signals**. The 2015 LSTM + FST paper: +4 (small lexicon) and +22 (large lexicon) points absolute over shape matching [snippet]. No mixing weight or autocorrect threshold is published; the 2017 paper itself could not be read as text. | blog [read]; papers [snippet] |
| Google "Proofread" paper, arXiv 2406.04523 (2024) | Names the Gboard correction family: key correction, auto correction and **post correction ("fixing errors in last one or more committed words")**; gives no threshold. The Pixel 6 grammar post: a prefix is left alone when "it can be completed to form a grammatically correct sentence", and the model only runs after more than three words. | [read] |
| Gesture2Text, arXiv 2410.18099 (2024, air-typing in XR) | BiLSTM + CTC, 4 MB; Top-4 90.4 %, +37 % over SHARK2; paired with a **bigram LM**; single-word top-1 83.3 % rises to 94.5 % **with context** (an 11-point average gain). | [summary] |
| Grammarly engineering blog (2024) | Swipe decoder gives letters; the **autocorrect step then re-ranks the top-k words with the previous text**: each candidate gets an edit-distance score and a language-model score, blended into one. Training caps word frequency at 7 to stop over-fitting. ~17 ms per gesture, 60 MiB. | [read] |
| "LLM powered text entry decoding" (CHI 2025, Stony Brook) | A fine-tuned FLAN-T5 decoder: 93.1 % top-1 on gestures against SHARK2, 95.4 % on taps. Abstract only. | [read, abstract only] |
| PhraseSwipe (Dartmouth), RingGesture arXiv 2410.18100 | Phrase-level and CTC decoders for mid-air gesture typing. | [not opened] / [snippet] |
| How We Swipe (Leiva et al. 2021), FUTO swipe corpus | Public real swipes (used here since R24). | N14 |

**What it means.** The systems with the best published numbers all combine the three things Swoop already has: a path model, a word-frequency prior and a **context language model that sees the words before**. The newest (FUTO) shows the **frequency prior is worth about as much as the path model** (+6.5 points), and that a small context model is what removes "words that make no sense". Swoop's equivalent is the pair table (`prior()` mixes 0.6 word share + 0.4 pair share), the rare-word price and `CommonGuard`. Nothing found says a stronger path model alone would remove nonsense words.

## 2. Word studies: which words follow which

| Source | What it is | Licence | Use for Swoop |
| :- | :- | :- | :- |
| **Google Books Ngram** (our pairs today, via SymSpell's 243 K list) | Counts of two-word sequences in printed books; "case-sensitive", OCR noise, science-heavy register | CC BY 3.0 | already used; **book register** ("part iv", "henry iv" exist in book text) |
| Tatoeba sentences (our casual pairs, R-pairs) | everyday short sentences | CC BY 2.0 FR | already merged (143 K pairs seen 6+ times) |
| **Vertanen and Kristensson, "Mining, analyzing, and modeling text written on mobile devices"** (Natural Language Engineering 2021) and its released models | Word and character language models trained on **504 M words**: 126 M each of forum, Twitter (2010-2012), a second forum set and blogs; tested on SMS (NUS, Mobile Forensics), Enron BlackBerry mail and mobile tweets. Models: "mix" 64 K-word 3-gram **tiny 4.0 MB**; forum-only 5 K / 20 K / 64 K vocabularies, orders 1-4, small and large | **CC BY 4.0 stated on the dataset pages** (N14 had recorded "none stated"); the sentence dataset (624 MB) has no licence line | the best texting-register pair source found and licence-compatible with our CC BY-SA list |
| Norvig `count_2w.txt` (from Google Web 1T) | ~250 K most frequent bigrams | code MIT; data derived from LDC Web 1T (terms unclear) | not used |
| COCA clusters (Davies) | 2-, 3-, 4-word clusters of American English | licensed; bulk export of raw counts restricted | not usable |
| Op-Ngram, ICSC 2019 (arXiv 2101.03967) | A keyboard n-gram pipeline: trigram, Stupid Backoff (one constant instead of stored back-off weights), perplexity pruning; 2.3 MB, 10 MB of RAM, 66 ms load; keystroke-saving 57.0 % against KenLM 57.6 % and a plain pruned model 55.5 % | paper CC BY-NC-ND (ideas only) | confirms that a **small backed-off n-gram** is the right size class; the authors tried Kneser-Ney and Absolute Discounting and say Stupid Backoff was "at least as good" on highly pruned models (no numbers) [read] |
| Kneser-Ney continuation counts (Chen and Goodman 1998; Jurafsky and Martin appendix) | A word's backed-off probability counts the **number of different words it follows**, not how often it occurs | textbook | idea: for the pairs the list lacks, back off to "how many contexts does this word follow", not to a flat zero |

**Seen on the owner's tablet (3 screenshots of digitalcommons.mtu.edu/mobiletext/2, 2026-12-01 20:52Z; not stored in the repo):** the page lists six downloads, character models (12-gram, 30 characters) tiny 4.2 MB, small 39.2 MB, large 398.9 MB and word models (64K words, 3-gram) tiny 4.0 MB, small 39.9 MB, large 400.2 MB; the words are lowercase, with `<s>`, `</s>` and `<unk>`, the vocabulary is the 64K most frequent forum words that are also in a list of 330K English words; "This work is licensed under a Creative Commons Attribution 4.0 International License"; recommended citation Vertanen and Kristensson (2019), "Dataset 2: Recommended Language Models"; the models were trained on 504M words (126M forum, 126M Twitter 2010-2012, 126M forum from ICWSM 2011 Spinn3r, 126M blogs from ICWSM 2009 Spinn3r) and tested on held-out forum posts, Enron BlackBerry mail, mobile tweets of summer 2015 and SMS (NUS, Mobile Forensics). So the licence and the sizes are now confirmed first-hand; the file FORMAT is still unknown.

**Honest limit found today.** I tried to download the smallest Vertanen model (4.0 MB) through the sandbox's two sanctioned fetch routes and **digitalcommons.mtu.edu answered HTTP 403** to both; I did not try to get round it. So the file's format is unknown (the pages name none) and nothing was measured with it. Two ways forward without any workaround: the owner attaches the file, or a dispatch-only workflow downloads it on a GitHub runner (the `count-pairs.yml` pattern) and publishes only counts.

## 2b. What else could be done, ranked (the answer to "is there anything else")

Ranked by expected gain for the owner's texting, how sure the gain is, and cost. "Measured" = a number from real swipes in section 4.

| # | Idea | Source | Expected effect | Cost | Status |
| :- | :- | :- | :- | :- | :- |
| 1 | Let the language see the words the strict fit limit drops, when the strict answer is rare | found by reading real failures (section 4.2) | stops "in -> iv" class; +0.15 points, 7 mended per spoiled | small | **built (R42)** |
| 2 | **Texting-register word pairs** (Vertanen CC BY 4.0 models; Tatoeba and Google Books pairs are written / book English) | Vertanen and Kristensson 2021 | better next-word strip and context decisions in chat; size unknown until measured | medium: the download host refused the sandbox (HTTP 403); needs the owner to attach the file or a dispatch-only workflow on a GitHub runner | open (R42-5) |
| 3 | A small **context language model** that "removes nonsensical words given the preceding words" | FUTO Swipe (weights not reusable: FUTO Model Weights License); Gboard FST + n-gram LM | the lever FUTO and Gboard both add on top of path model + frequency prior (FUTO gives no ablation number for it); ours is the pair table | large: train our own tiny model on CC-licensed text in CI; R31 is the earlier note | open (R31) |
| 4 | **Back-off style pair probabilities** (Katz / Stupid Backoff / Kneser-Ney continuation counts): an unlisted pair gets a share of the word's own probability instead of zero; listed shares are discounted | Op-Ngram 2019; Chen and Goodman 1998 | the pair table is sparse where rare words live (4.5); the simplest version (believe the pair less where a word lists few followers) changed 0-3 of 12 703 glides | small | **tried and dropped** (4.7); the real back-off needs the chat-register data of row 2 |
| 5 | Stronger rarity price for short words | section 4.2 table | fewer rare 2-3 letter answers | tiny | **tried and dropped** (4.4): inside the noise |
| 6 | Dwell / speed cue for doubled letters | Google patent, Grammarly | none: AUC 0.42-0.45 on real swipes (R24 7.2 addendum) | - | **tried, no signal** |
| 7 | Bigger margin before the word before is changed | Wilcox-O'Hearn; Golding | wrong changes cut by 80 %, about half of the fixes given up | tiny | **built (R42): margin 2.0** (4.6) |
| 8 | Show the change and let one tap undo it (iOS 17 style) | R40 section 2 | trust | medium: new strip UI, cannot be tested on a device here | open |
| 9 | Phrase-level decoding (several swipes decided together) | PhraseSwipe (not opened), LLM decoders | unknown; the existing revision of the word before is the cheap version of it | large | not started |

## 3. Real-word-error studies (the "did not need correction" complaint)

* **Mays, Damerau and Mercer 1991; Wilcox-O'Hearn, Hirst, Budanitsky 2008; Wilcox-O'Hearn 2014 (arXiv 1408.3153) "Detection is the central problem in real-word spelling correction"**: a model that treats every word as possibly wrong must be told how likely a word is to be right (alpha). With alpha 0.995 and the settings that find most errors, the system changed "more than four innocent bystanding words for every real error it detected" (detection precision 0.18 at recall 0.77); only a much stricter setting (precision 0.61) was usable, at recall 0.41 [read]. The paper's conclusion: the work is in **not changing correct words**, and the sentence "the correction presumes an error was made; bias towards not correcting" [snippet].
* Golding 1996 (arXiv cmp-lg/9606001): wrongly changing a correct word is much worse for users than missing an error, because they are "irritated by programs that badger them with bogus corrections" [snippet].
* So the published answer to "it changed a word that was fine" is **a high bar before any change plus a bias towards the word that is already there**. Swoop's `revisePrevious` (R26a) needed the next word to improve the total by a margin of 1.0 nat (since R40 it also refuses rare look-alikes); section 4.6 measures what a larger margin costs and R42 raised it to 2.0.

## 4. Measured today (2026-12-01), on real swipes

Data: the FUTO Swipe corpus (MIT), two 40 MB slices of `dev.jsonl` (A = offset 0, B = offset 150 MB, other donors), 12 703 swipes whose word is in our list; fetched into `core/build/` (git-ignored) by the test harness; never committed. Phone-sized keys, encyclopaedia sentences: NOT the owner's tablet and NOT texting. "Everyday" = the meant word is among the 5 000 commonest of the list (10 595 of the swipes). The whole shipped pipeline is run: decoder, trained shape network, `CommonGuard` (`R42RealTest`).

### 4.1 Baseline (reproduces R24 exactly)
Slice A alone, plain decoder: 86.8 % first / 93.8 % top-3 without the word before, 87.6 / 94.0 with it (R24: the same). Full pipeline on A+B: **92.99 % first, 96.63 % top-3** (everyday 95.04 / 97.88).

### 4.2 "in -> iv" is a real decoding failure, not a learning accident
* The shipped pipeline gave **"iv" twice in 12 703 real swipes** (meant "in" and "on") and "ad" for "as" six times, "wad" for "was", "eh" for "egg". 138 swipes (1.09 %) end with a first choice rarer than ln -11 although a commoner word was meant; 59 (0.46 %) rarer than -12.5. Of the rare wrong first choices 77 of 138 are words of 5+ letters ("military -> kiwi", "however -> hornet"), 7 are 2-letter words.
* In both "iv" swipes the finger really did end on the V key (0.64 and 0.31 pitch from it; "n" was never within 1.7 pitch). `debugTrace`: "in" costs 11.9 / 13.2 (fit per letter 5.9), "iv" 3.2 / 1.3. **The strict pass drops every word whose fit per letter is worse than `maxPerLetter` (3.4), so "in" was not even a candidate** ("iv, inc, pub" and "iv, ugh" were all it kept). The relaxed pass, which lets the language decide among poorer fits, **ran only when the strict pass found nothing** (R19d). With the decoder's own numbers "in" would have won swipe 1 (-16.8 against -20.8) and come within the `CommonGuard` margin in swipe 2 (-16.8 against -14.4): the language never got the chance.
* "iv" is ln -13.2, the 11th rarest of 113 two-letter words in the list (below it: md, ny, fa, fi, ai, bc, rs, du, il, th); it is **not a follower or predecessor of any listed pair**, so neither the pair table nor the next-word revision can favour it: 800 simulated "in" glides, with and without any of the words that precede it, never gave "iv", and the shipped list alone cannot produce it by pairs. (A learned-state cause on the owner's tablet cannot be excluded: the personal model, thumb habit and glide shapes were not available; the new Diagnostics counters say which it was next time.)
* Short rare answers are usually wrong: the share of first choices that are RIGHT, by length of the answer and how rare it is (A+B):

| answer length | ln -9 .. -10.5 | -10.5 .. -12 | -12 .. -13.5 | below -13.5 |
| :- | :- | :- | :- | :- |
| 2 letters | 0 of 2 | 2 of 4 (50 %) | 3 of 10 (30 %) | - |
| 3 letters | 52 of 70 (74 %) | 21 of 52 (40 %) | 6 of 19 (32 %) | 1 of 2 |
| 4 letters | 191 of 251 (76 %) | 77 of 123 (63 %) | 29 of 47 (62 %) | 8 of 12 |
| 5+ letters | 1 889 of 2 024 (93 %) | 1 280 of 1 425 (90 %) | 592 of 683 (87 %) | 292 of 321 (91 %) |

  A rare long word is mostly meant (names, jargon); a rare 2-3 letter word mostly is not.

### 4.3 The fix that was adopted: a second look when the strict answer is rare (`GlideParams.rescueBelow`)
When the strict answer's prior is below ln -11 the relaxed pass runs as well, and its answer (every word the strict pass found plus the common words its fit limit dropped, all scored the same way) is used; `CommonGuard` then works on it as before. Live previews keep the old behaviour (they are guesses while the finger moves, and the relaxed pass scans the whole list).

| trigger (ln prior of the strict answer) | first | top-3 | everyday first / top-3 | wrong rare first (< -11 / < -12.5) | glides changed | mended | spoiled |
| :- | :- | :- | :- | :- | :- | :- | :- |
| off (shipped) | 92.99 | 96.63 | 95.04 / 97.88 | 138 / 59 | - | - | - |
| -12.5 | 93.03 | 96.68 | 95.09 / 97.92 | 129 / 52 | 15 | 6 | 1 |
| **-11 (adopted)** | **93.14** | **96.79** | **95.18 / 98.01** | **119 / 56** | **58** | **22** | **3** |
| -9.5 | 93.16 | 96.87 | 95.21 / 98.08 | 114 / 53 | 84 | 29 | 7 |

Time for the whole 12 703 swipes: 49-56 s in every row (the second pass runs for about one glide in twelve). Seven mended for each one spoiled at -11; a looser trigger buys +3 more for +4 spoiled. The gain is small in points (+0.15) because only about 1 glide in 220 changes; it is exactly the kind of glide the owner reported.
On a clean synthetic grid (straight glides through everyday short words whose last point is moved up to 2.5 pitches, phone and tablet key sizes) the second look changes 483 / 501 first words and **mends 285 / 304 of them, spoils none**; the owner's "in" lifted 1.5 to 1.75 pitches beside "n" is "iv" before and "in" after, on both key sizes (`RescueRareTest`, mutation-checked: 4 of 7 tests fail with the rescue off).

### 4.4 Tried and dropped: a stricter rarity floor for short words
The table above suggested pricing a 2-3 letter word as rare from ln -10.5 instead of -12.5. With the rescue on, floors of -11.5 / -10.5 / -9.5 change 70 / 86 / 101 glides against the shipped decoder (mended 25 / 29 / 35, spoiled 4 / 8 / 9) against 58 (22 / 3) for the rescue alone: **+3 / +7 / +13 mended for +1 / +5 / +6 spoiled, first choice 93.15 / 93.15 / 93.19 against 93.14**: inside the noise (one standard error of a paired difference is about 0.4 point), so it is NOT built. Alone (floor -10.5 without the rescue): 31 changed, 9 mended, 5 spoiled.

### 4.5 The pair table is sparse in exactly the places where rare words live
`R42ProbeTest.ivAsAFirstWord`: 18 509 words have listed followers; **6 152 (33 %) have exactly one**, 10 172 (55 %) at most three. By the first word's own weight: below ln -14, 86 % of the 1 850 words have ONE listed follower (so the stored share of that follower is 100 %); between -14 and -12, 50 % of 7 825; above -6 the median word lists 1 110 followers. Shares are normalised over the LISTED pairs of that first word only, there is no back-off weight, and a pair that is not listed counts as zero in `prior()` (`0.6 p(word) + 0.4 p(pair)`). That is the mechanism behind "to it -> yo it" (R40) and the reason the weight rule `CorrectionGuard` is needed: a rare word with one listed follower gets a very large boost when that follower comes next. It is also the right shape of data (the top pairs of a rare word ARE its collocates: "guild of", "ave maria"), so no change was made without a measurement that shows a gain (4.7).

### 4.6 "It corrected the word before and it did not need correcting": how careful should the revision be (`GlideSession.revisePrevious`, R26a)
Replay of whole real sentences, word by word, on both slices (`RealSwipeEval` with `REAL_POST=1`): each word is glided with the word on screen before it as context, the next word is glided, and then the five readings of the earlier word are re-scored with how well the NEW word follows each (the production rule). The margin is how much better the other reading must score. 9 506 judged words (4 628 + 4 878). "Mended" = the meant word replaced a wrong one, "spoiled" = a right word was replaced by a wrong one.

| margin | glides changed | mended | spoiled | first-choice gain | mended per spoiled | one spoiled word per |
| :- | :- | :- | :- | :- | :- | :- |
| 0.5 | 167 | 109 | 29 | +0.84 points | 3.8 | 330 words |
| **1.0 (alpha 18 and earlier)** | 123 | 86 | 15 | +0.75 | 5.7 | 630 words |
| 1.5 | 80 | 60 | 9 | +0.54 | 6.7 | 1 060 words |
| **2.0 (adopted)** | 50 | 39 | 3 | +0.38 | 13 | 3 170 words |
| 3.0 | 20 | 18 | 1 | +0.18 | 18 | 9 500 words |

The weight rule of R40 (`CorrectionGuard` A1.5 + B5) changes nothing at these margins (it guards a loop that needs learned pairs, which real swipes do not carry). Every one of the 15 spoiled changes at margin 1.0 on slice A+B that was listed was between rare or middling words (ln -8 to -17), none involved a common word; none of the simple features checked (how much rarer or commoner the new word is, whether the old or new pair with the next word is listed) separates spoiled from mended changes, so no selective rule was built. **Adopted: margin 2.0.** A wrong change of a word the person already saw is worth more than a missed fix (Golding 1996: users are "irritated by programs that badger them with bogus corrections"; Wilcox-O'Hearn 2014: the setting that finds most errors changes more than four innocent words for every real one), and the owner has now complained of it twice. The price is about half of the automatic fixes (86 -> 39 of 9 506 words): a glide that is wrong stays wrong more often and is fixed on the strip as before. The Settings switch "Fix the word before" still turns the whole thing off.

### 4.7 Tried and dropped: believing the pair table less where a word lists few followers
`bigramSparseK`: the listed pair's share multiplied by n / (n + k) with n the number of followers the first word lists (k = 1, 3, 8). On the full pipeline, 12 703 real swipes: **0, 2 and 3 glides change** (first choice 93.14 / 93.14 / 93.13 %). The pair share of a word with few followers matters only for the (rare) words that follow a rare word; the revision step (4.6) is where it showed, and `CorrectionGuard` already covers that. Removed again; not shipped.

## 5. What was changed in the app (R42)

* `GlideParams.rescueBelow` (default -11 through `forPitchDp`, off in the plain constructor and in live previews) and `GlideDecoder.decode`: a strict answer rarer than ln -11 also starts the relaxed pass and uses its answer (4.3). `GlideDecoder.lastRescued`.
* `GlideSession.REVISE_MARGIN` 1.0 -> 2.0 (4.6).
* Diagnostics, numbers only: "a rare word came first N times (your own use had lifted M of them)" and "a rare answer replaced by a commoner word the first look had dropped N times": the next report of a strange word says whether the decoder or what the keyboard learned put it there.
* Tests: `RescueRareTest` (7, mutation-checked), the existing `PostCorrectionTest` / `GlideSessionTest` still green with the new margin (see the checkpoint), real-swipe harness `R42RealTest` (skipped unless `REAL_SWIPES=1 R42_REAL=1`), probes `R42ProbeTest` (`R42_PROBE=1`) and `R42FetchTest` (scratch: fetch one public file into `core/build`).

## 6. Limits, honestly

* **Nothing was run on the owner's tablet or phone.** The real swipes come from phone-sized keyboards in a web page; sentences are encyclopaedic, not texting; the tablet's wide keys, two-thumb habit and the owner's learned state are not in them. The 12 703 swipes are a sample (one standard error of a paired difference is about 0.4 point; gains of 0.15 point are small, the glides that change are few: they are exactly the failures the owner described).
* Two of the 12 703 real swipes gave "iv"; the owner's own "iv" was on his device. It may be the same cause (a finger that lifts a key and a half beside "n"; fixed here for the cases reproduced) or a learned-state cause; the new Diagnostics counters will tell.
* The Vertanen models could not be downloaded here (HTTP 403 from the host); nothing was measured with them.
* The Browser repo is not attached to this session (the session's repository scope is `tjshea90/Keyboard` only), so `tools/sync-browser.sh` was not run; `tools/resume.sh` will say "Browser link: BEHIND" until a session with the Browser checkout runs it (one command).
* The "in -> iv" fix cannot help when the finger really ends on "v" and the language gap is not large enough: a glide drawn exactly to "v" still gives "iv" (a clear glide of a rare word is kept on purpose; test `aGlideDrawnClearlyThroughARareWordStillGivesIt`).

## 7. How to repeat

All commands from the repository root; the data goes to `core/build/` (git-ignored); `--no-build-cache` and `cleanTest` because Gradle ignores environment variables as inputs.
* Everything in section 4.2-4.4: `REAL_SWIPES=1 R42_REAL=1 R42_FILES=A,B ./gradlew --no-build-cache :core:cleanTest :core:test --tests '*R42RealTest*' -i` (A = first 40 MB of the FUTO `dev.jsonl`, B = 40 MB from offset 150 MB; fetched when missing). One test only: `--tests '*R42RealTest.compareVariants'` with `R42_VARIANTS="1,-12.5,-11,-9.5"` (1 = rescue off; each value a trigger).
* Section 4.6: `REAL_SWIPES=1 REAL_SWIPES_FILE=build/real-swipes-A.jsonl REAL_POST=1 REAL_POST_ONLY=1 REAL_POST_MARGINS="0.5,1,1.5,2,3" REAL_POST_GUARDS="off,A1.5+B5" ./gradlew --no-build-cache :core:cleanTest :core:test --tests '*RealSwipeEval*' -i` (again with `-B`).
* Section 4.2 numbers about the list: `R42_PROBE=1 ./gradlew --no-build-cache :core:cleanTest :core:test --tests '*R42ProbeTest*' -i`.

## 8. Sources

* FUTO Swipe: https://arxiv.org/abs/2606.25247 , https://huggingface.co/futo-org/futo-swipe , https://swipe.futo.tech/ , https://huggingface.co/datasets/futo-org/swipe.futo.org
* Gboard: https://research.google/blog/the-machine-intelligence-behind-gboard/ ; Ouyang et al. https://arxiv.org/abs/1704.03987 ; Proofread https://arxiv.org/abs/2406.04523 ; Pixel 6 grammar https://research.google/blog/grammar-correction-as-you-type-on-pixel-6/
* Gesture2Text https://arxiv.org/abs/2410.18099 ; RingGesture https://arxiv.org/abs/2410.18100 ; Grammarly https://grammarly.com/blog/engineering/deep-learning-swipe-typing ; LLM text-entry decoding (CHI 2025) https://researchconnect.stonybrook.edu/en/publications/llm-powered-text-entry-decoding-and-flexible-typing-on-smartphone/
* Vertanen and Kristensson, Mining, analyzing, and modeling text written on mobile devices: https://digitalcommons.mtu.edu/mobiletext/ , https://www.keithv.com/software/mobiletext/
* Op-Ngram: https://arxiv.org/abs/2101.03967 ; Kneser-Ney: https://web.stanford.edu/~jurafsky/slp3/C.pdf
* Real-word errors: Wilcox-O'Hearn https://arxiv.org/abs/1408.3153 ; Golding https://arxiv.org/abs/cmp-lg/9606001 ; Mays, Damerau, Mercer 1991

## 9. R42-5: the Vertanen language model, measured (2026-12-01, file received from the owner)

The owner put the model on his server ("lm_mobile_word_3gram_small.arpa.gz", 41.8 MB, CC BY 4.0): an ARPA text file, **64 000 words, 2 120 233 bigrams, 2 585 445 trigrams**, lowercase, trained on 504 M words of forum, Twitter and blog text. The file stays in /tmp (never committed); `tools/glide/arpa_pairs.py` and `tools/glide/arpa_eval.py` read it. Owner, 2026-12-01: "File size doesn't matter. Make the apk big if it improves prediction".

**Test A, merging its bigrams into our pair list (`LexiconFile.mergePairs`), 8 lists** (pairs with a pseudo count of at least 500 / 200 / 50 / 20 / 6, blend weights 0.3 to 0.7): on 12 703 real swipes with the word before as context every list is identical to the shipped one within +-0.02 points; on the everyday sentences the next word in the strip's three places moves +0.7 to +0.9 points (28.7 -> 29.4-29.6, inside the noise of 1 250 words), "after two letters" gets 0.3 to 1.3 points WORSE; the average log-probability of the sentences' words gets worse (-4.85 -> -4.88 / -4.90 / -5.00). **Merging bigrams as normalised shares does not help.**

**Test B, how well does each model predict the everyday sentences** (`R42ProbeTest.dumpEvalLogProbs` for the keyboard's own context score, `arpa_eval.py` for the model; 168 hand-written sentences of `EvalCorpus`, 1 082 words that both vocabularies know, words from position 2 on, mean ln probability per word, higher is better):

| score | per word |
| :- | :- |
| the keyboard's context score today (word share + pair share) | -4.845 |
| the model used as a BIGRAM model | -5.305 |
| **the model used as a TRIGRAM model (ARPA back-off)** | **-3.928** |
| keyboard (1-w) + model trigram (w), w = 0.6 / 0.7 / 0.8 / 0.9 / 1.0 | -4.032 / -3.988 / -3.954 / -3.931 / -3.928 |

The gain is in the **trigram** (two words of context): 0.92 nats per word, the right word about 2.5 times more likely (perplexity about 127 -> 51), 10 standard errors. Mixing our score in only makes it worse: where the model knows the word it should REPLACE the shipped context score; our personal learning stays on top. The model is already entropy-pruned: 90 % of its bigrams and 87 % of its trigrams differ from their back-off estimate by more than 0.5 (log10), so it cannot be cut much without losing what it carries. Memory, not APK size, is the limit: about 1.9 M bigrams and 2.5 M trigrams are about 38 MB of arrays.

### 9.1 The model in the engine (first measurement, model's own unigram, nothing tuned)
`ContextModel` (core, "KLM1" file, 37.6 MB: 50 814 of our words, 1 901 757 bigrams, 2 271 353 trigrams) replaces the shipped context score (word share + pair share) where a word stands before and the model knows the word; personal learning stays on top; no word before = the earlier score (the weight rule `CorrectionGuard` is calibrated on it). 9 tests: random ARPA models against a naive implementation, round trip, the integration points, the engine loading a missing / damaged / foreign file safely. Decode time unchanged (48 s against 50 s for 12 703 swipes).

| | no model | with the model |
| :- | :- | :- |
| strip: next word (nothing typed), first / in 3 (1 250 everyday words) | 15.8 / 28.7 % | **25.8 / 40.8 %** |
| strip: after 2 letters, first / in 3 | 56.5 / 77.0 % | **69.1 / 84.8 %** |
| strip: after 3 letters, in 3 | 91.8 % | see log |
| keystrokes saved by tapping the strip | 51.7 % | **58.6 %** |
| web search words: after 2 letters first / in 3 | 35.9 / 47.9 % | 42.3 / 52.1 % |
| real swipes A+B (12 703, word before AND the one before it as context): first / top 3 | 93.14 / 96.79 % | 93.34 / 96.89 % |
| the next-word revision at margin 2.0 (9 506 judged words): changed / mended / spoiled | 50 / 39 / 3 | **103 / 81 / 4** |
| the next-word revision at margin 1.0: changed / mended / spoiled | 123 / 86 / 15 | 200 / 146 / 19 |

**A side effect found and being fixed:** wrong first choices that are RARE words (shipped ln < -12.5, the owner's "strange word" class) went from 56 to 109 (64 new, 11 gone): "kam", "mau", "leds", "bish", "rach", "ad", "wat", "se", "il". Cause: the model's unigram numbers are Kneser-Ney CONTINUATION probabilities (how many different words come before a word), not frequencies: inside the model's own interpolation that is right, but where no n-gram is listed a rare token that follows many different words looks nearly as likely as a common one ("the" -5.7, "and" -5.2 against "ad" -8.9, "ny" -9.6 in the model; -3.0, -3.7, -12.6, -13.7 in our list), so look-alike glide candidates are no longer told apart by frequency. 5 347 words are more than 3 nats higher in the model than in our list, 13 lower. "iv" is not in the model's vocabulary at all.
**The fix tried:** at the unigram back-off level use OUR frequency, renormalised over the words the model knows (`--frequency-unigram`): the everyday sentences score -3.932 per word (against -3.928), so nothing is lost where the model's n-grams speak; results in 9.2.

### 9.2 The model that ships (frequency unigram, rare price on plain frequency)
Built with `--frequency-unigram`; everything below on the same data as 9.1 (12 703 real swipes with two words of context, 1 250 everyday words for the strip, 9 506 judged words for the revision).

| | no model | model, its own unigram (9.1) | **model, frequency unigram, rare price on plain frequency (ships)** |
| :- | :- | :- | :- |
| everyday sentences, mean ln p per word | -4.845 | -3.928 | -3.932 |
| real swipes: first / top 3 | 93.14 / 96.79 | 93.34 / 96.89 | **93.66 / 96.94** |
| real swipes, everyday words: first / top 3 | 95.18 / 98.01 | 95.29 / 98.10 | **95.66 / 98.13** |
| wrong first choices that are rare words (shipped ln < -12.5) | 56 | 109 | **60** |
| strip: next word first / in 3 | 15.8 / 28.7 % | 25.8 / 40.8 % | **25.8 / 40.8 %** |
| strip: after 1 letter first / in 3 | 43.0 / 55.9 % | - | **56.4 / 68.5 %** |
| strip: after 2 letters first / in 3 | 56.5 / 77.0 % | 69.1 / 84.8 % | **69.1 / 84.8 %** |
| strip: after 3 letters first / in 3 | 73.0 / 91.8 % | - | **83.6 / 95.6 %** |
| keystrokes saved by tapping the strip | 51.7 % | 58.6 % | **58.5 %** |
| web-search words, after 2 letters first / in 3 | 35.9 / 47.9 % | 42.3 / 52.1 % | **41.5 / 52.8 %** |
| next-word revision, margin 2.0: changed / mended / spoiled | 50 / 39 / 3 | 103 / 81 / 4 | **94 / 79 / 1** |
| next-word revision, margin 1.0: changed / mended / spoiled | 123 / 86 / 15 | 200 / 146 / 19 | 197 / 140 / 23 |

Decoder weights re-swept with the model on the same swipes (each row relative to the model's baseline of 93.46 / 96.83): lmMin 0.3 / 0.65, lmMax 0.8 / 1.8, rareW 0.5 / 1.6, rareFloor -11.5 all move the first choice by -0.2 to +0.15 points, mostly inside the noise, so they stay at their earlier values; the one clear win is `rareByUnigram` (+0.20 points first, +0.11 top 3, 36 mended against 11 spoiled, wrong rare answers 66 -> 60). A second round around it (rareW 0.7 / 1.3, lmMin 0.65, rareFloor -11.5) changes first choice by at most 0.05 points: left alone. The revision margin stays 2.0: with the model the same bar mends twice as many words (79 against 39 of 9 506) and spoils one.

Cost: decode time is unchanged (47 to 50 s for the 12 703 swipes, with or without the model). The model file is 37.6 MB (about 16 MB deflated in the APK); heap and load time are measured in 9.3.
Where the model does not help: when no word stands before (nothing before the cursor in the field, or after a comma or full stop: the earlier score is used), for words it does not know (90 000 of our 140 000: names, rare words, the person's own words: the earlier score), and for the person's own learned words and pairs (they stay on top).

## 10. The "large" 400 MB model on the 2 GB tablet (owner 2026-12-02: "Is there a way you can implement this even on the lightweight 2gb ram tablet")

**Is it worth it? The authors' own numbers (Table 15 of the paper, keithv.com/software/mobiletext, average perplexity over four test sets: held-out forum posts, Enron BlackBerry mail, mobile tweets, SMS):** 64K words, 3-gram, mix: tiny 195.42 (4 MB), **small 144.88 (40 MB, what alpha20 ships)**, **large 133.34 (401 MB)**. Large is 8 % lower perplexity than small: ln(144.88 / 133.34) = **0.083 nats per word**. Small gave 0.92 nats per word over the earlier keyboard score (measured, section 9), which moved the strip's next word in the top three by +12 points and the keystrokes saved by +7 points. If the effect scales with the nats (it need not, but it is the best guess), large adds about a tenth of that: about +1 point on the strip's next word, about +0.6 on keystrokes saved, about +0.05 on a glided word's first choice. The forum-only 4-gram models are no better than 3-gram at the same size (167.4 large 3-gram, 4-gram similar), so there is no cheaper step up in order.

**Could it run on a 2 GB tablet? In principle yes, by NOT putting it in the Java heap:** (1) the heap limit of a normal app on a 2 GB Android Go tablet is small (about 128 to 256 MB, never `largeHeap`), and the small model already takes about 41 MB of it (the engine refuses to load it below 72 MB free); (2) a 400 MB ARPA text file becomes about 350 to 450 MB in the compact KLM1 layout (about 20 million bigrams and 25 million trigrams after keeping only our words: 8 bytes per bigram, 6 per trigram, 4 per bigram for the trigram index): too big for the heap, fine for **memory-mapping** (`FileChannel.map` of a file in the app's own folder: the kernel pages it in on demand and drops pages when RAM is needed, it never counts against the heap); (3) the layout of KLM1 is already flat sorted arrays, so a mapped reader with `IntBuffer` / `ShortBuffer` views of the same bytes needs no new format; (4) a lookup then costs a few page reads from the tablet's flash the first time a context is used (about 0.2 to 1 ms each on eMMC, none once cached) and nothing when warm; all lookups already run off the UI thread; (5) the file cannot live in the repository (GitHub refuses files over 100 MB) nor reasonably in the APK: it would be copied to the tablet once (a file picker in Settings, or the app's own folder over USB) and the 37 MB model in the APK stays the default and the fallback. Honest risks: page-cache thrashing when the tablet is short of RAM, cold-start latency, a 400 MB copy on the tablet, and a build tool that needs several GB of heap (this sandbox has the memory).

**What was tried to measure it (2026-12-02):** the file cannot be fetched from here: the dataset site answers HTTP 403 to the sandbox (2026-12-01) AND to a GitHub Actions runner (run 46794853380: all six files, HTTP/2 403, 5 867 bytes each); nothing was worked around. `tools/glide/arpa_eval.py --sentences` (model alone) and the `lm-eval` job of `count-pairs.yml` are in place: the small model scores **-3.9280** nats per word on `tools/glide/everyday_sentences.txt` (the 168 hand-written sentences of `EvalCorpus`), the number the large one has to beat.
**Decision pending with the owner:** if he wants it, he downloads the large row in his browser and puts it on his server as before; the first step is the one-minute measurement with `arpa_eval.py` on our own sentences; only a gain of about 0.1 nats per word or more justifies the mapped reader, the picker and the side-loaded file. Recommended: first see alpha20 on the tablet (Settings > Diagnostics says whether the model loaded and how long it took).

**10.1 Why every download failed (found 2026-12-02, read from the authors' own page https://keithv.com/software/mobiletext/ and the response headers).** The files are served by digitalcommons.mtu.edu behind a **Cloudflare bot check** (`HTTP/2 403`, header `cf-mitigated: challenge`, a 5.8 KB page that runs a JavaScript test): only a real browser passes it. That is why the sandbox, a GitHub runner and the owner's own server (wget, exit 8) all got 403: not a block on our addresses and not the owner's mistake. The link numbers were right all along: Table 15 (article=1001) filename=4 is the 64K-word 3-gram SMALL (40 MB), **filename=5 is the 64K-word 3-gram LARGE (401 MB)**; article=1002 holds the forum-only models. No attempt was made to get past the check (it is a bot check on someone else's server). The only route is the owner's phone browser, then Termux `scp` to his server (or pieces through Vigilant Lite). The `lm-eval` job of count-pairs.yml can therefore never fetch the file itself; if the owner gets the file onto his server, point it (or the sandbox) at his link instead.

**10.2 The large model, measured (2026-12-02; the owner put the 400 MB file on his server, fetched by the sandbox in 58 s: 419 611 423 bytes, gzip -t OK).** ARPA header: 64 000 words, **13 138 908 bigrams, 32 218 503 trigrams** (the small model: 2.1 M and 2.6 M). Compiled with the same settings as the shipped file (`:tools:glideContext ... --frequency-unigram`, heap raised to 6 GB, 24 s): **308.9 MB** (shipped `en.klm`: 37.6 MB), 50 814 of the list's words known, **11 432 297 bigrams, 28 432 908 trigrams** after keeping only the keyboard's words. On the heap it would be about 310 MB: the engine's guard refuses to load a model below 72 MB free heap and a 2 GB Android Go app has far less than that; only a memory-mapped reader could carry it.

| measure (same code, same data, only the model file differs) | small (shipped) | large | change |
| :- | :- | :- | :- |
| model as trigram model, ln p per word, 168 everyday sentences, 1 082 words both know (`arpa_eval.py --sentences`) | -3.928 | **-3.820** | +0.108 nats = perplexity -10 % |
| same, as bigram model | -5.305 | -5.294 | +0.012 |
| strip, next word, nothing typed: first / in 3 (`PredictionYardstickTest`, 1 250 words) | 25.8 / 40.8 % | 26.1 / **41.8 %** | +0.3 / **+1.0** |
| strip after 1 letter: first; after 2 letters: first / in 3 on the strip | 56.4 ; 69.1 / 84.8 % | 57.1 ; 70.1 / 85.8 % | +0.7 ; +1.0 / +1.0 |
| keystrokes saved by tapping the strip | 58.5 % | **59.2 %** | +0.7 |
| search box (40 searches): next word first / in 3; strip after 2 letters in 3; keystrokes saved | 14.6 / 23.6 ; 52.8 ; 41.1 % | 16.0 / 24.3 ; 56.3 ; 41.8 % | +1.4 / +0.7 ; +3.5 ; +0.7 (small n: 144 / 142 words) |
| real glides, 12 703 (FUTO slices A+B), the shipped rescue setting -11: first / top 3 | 93.46 / 96.83 % | **93.73 / 96.97 %** | **+0.27 / +0.14** |
| the same on everyday words (n = 10 595): first / top 3 | 95.55 / 98.10 % | 95.70 / 98.19 % | +0.15 / +0.09 |
| rare word put first by mistake (< -11 / < -12.5 in ln) | 110 / 66 | 102 / 58 | -8 / -8 |
The next-word revision (`REAL_POST`) was not measured with the large model.

**Reading:** a real, consistent gain on every measure and in the size the authors' table predicted (about a tenth of what the small model added): about +1 point on the strip's next word, +0.7 keystrokes saved, +0.3 points on the first glide choice (about one glide in 370). It passes the bar written in 10 (about 0.1 nats per word) only just (0.108). **Cost:** a 309 MB file that cannot be in the repository (100 MB limit per file) or sensibly in every APK update (the tablet's hotspot is capped at 5 Mbit/s: 340 MB per release); a mapped reader instead of the primitive arrays (every hot lookup in the decoder and the suggester changes); a 32-bit process maps it in pieces; the page cache of a 2 GB tablet competes with the browser; cold lookups read flash (not measurable here: no tablet; the CI emulator shows only that it loads and does not thrash). **Design if it is ever built:** keep `en.klm` in the APK as the model and the fallback; a second file `en_large.klm` installed once (a Settings button with the system file picker that copies it into the app's private folder, or USB/Termux on the Android 10 tablet); `ContextModel` gets a mapped implementation behind the same lookups (`FileChannel.map` per array, `IntBuffer`/`ShortBuffer` views, no heap); a size check against the list like today; Diagnostics says which model is in use; emulator smoke on API 29 asserts the load and the lookup time. **A cheaper middle:** prune the large model to 80 to 120 MB with our own entropy threshold (the authors' small one is the same idea at 40 MB) and measure the size/gain curve with this lab before deciding: not done.

**10.3 The shipped model on the real tablet (owner's Diagnostics paste, 2026-12-02, Swoop 0.7.0-alpha20 code 31, Android 10 API 29 "711", Swoop chosen).** Memory at the time: process 83 MB, **java heap 58 of 128 MB** (the model's 41 MB included). `language model with 1901 thousand word pairs and 2271 thousand word triples ready after 804 ms` (word list 395 ms, first decode 283 ms): it LOADED on the tablet, once, off the UI thread. 524 glides: best word kept 388, another candidate picked 3, deleted right away 17 (95 % of the glides whose result is known kept the first word); the word before was fixed by the next word 1 time (the revision margin of 2.0 is conservative); decode avg 190 ms (worst 613), word on screen 195 ms after the lift (worst 615), live preview avg 76 ms; the shape network answered 202 times (avg 270 ms, worst 454); strip: suggestions made 1 386 times, avg 36 ms, **worst 941 ms** (one slow call; probably the first one while the model was still loading, not proven); 11 strip taps replaced a glided word (2 of them the look-alike fix). Not compared with an earlier alpha (no earlier paste with the same fields). Reading: the 41 MB model fits the 128 MB heap with 70 MB to spare; any larger model must stay off the heap (mapped), as in 10.2.

