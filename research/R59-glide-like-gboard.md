# R59: glide typing that learns like Gboard (2026-12-16)

Owner, 2026-12-16: "consider all the viable ways the keyboard can learn my glide patterns as i type. It still makes dumb mistakes like typing
the word access or ave when I'm trying to type the word "and" or typing very rare words over common ones. Popular keyboards like Gboard do not
behave like this. Figure out what makes them better and how this keyboard can incorporate it." Also: a letter typed in the middle of a word got a
capital, and an automatic fix could not be taken back from the strip.

This file holds the research, what Swoop already does, what was measured, and what changed in this round. Results are filled in at the end.

## 1. What makes the leading keyboards accurate

### 1.1 Gboard (Google)

* **One search over everything.** Gboard's decoder composes three finite-state machines: the spatial model (where the finger went),
  the lexicon (which key sequences are words) and an n-gram language model (which words follow which). It searches the combined graph with a beam,
  so the shape and the language are weighed together for every hypothesis (Ouyang et al. 2017, "Mobile Keyboard Input Decoding with Finite-State
  Transducers"). Gesture input used a minimum-jerk trajectory model or a recurrent network as the spatial model.
* **A learned spatial model.** Google replaced its Gaussian and rule-based touch models with one LSTM trained with CTC on real touch data. To label
  the data, they used what people did next: suggestion picks were positive examples and *reverted autocorrections were negative ones*. Reported on
  offline data: about 10% fewer wrongly decoded gestures and 15% fewer bad autocorrects (Google Research blog, "The Machine Intelligence Behind
  Gboard", 2017).
* **Post-correction.** A second pass over the decoded result gave the biggest gain in the paper's table: gesture word error 11.9% (baseline)
  → 11.5% (FST decoder) → 9.2% (FST plus post-correction).
* **Personalisation on the device.** "Dynamic" models collect the n-grams the person types, their contacts and other context, and *rescore the
  lattice on the fly* (like n-gram biasing) instead of rebuilding the decoder. The paper argues a person needs only about 100k words, so a personal
  model makes up for a small shipped one. Words learned on the device are spliced in at the unigram state, so they can be glided too.
* **Fleet learning.** The next-word language model itself is trained with federated learning on phones (Hard et al. 2018, "Federated Learning for
  Mobile Keyboard Prediction"). That is a fleet-wide gain, not a per-person one, and it needs a server, so it does not fit Swoop (no network use
  for typing, nothing leaves the phone).
* **A curated vocabulary.** The shipped language model has about 64k hand-curated words. Very rare, odd and offensive entries are simply not
  in the active list. That alone keeps "ave", "aces" and their like from being first choices for most people.

### 1.2 Other keyboards

* **SHARK2 / ShapeWriter** (Kristensson and Zhai 2004): the classic shape-writing recogniser. Two channels: *shape* (the path normalised for
  size and position) and *location* (where the path actually went), combined with a word-frequency prior. Swoop's decoder is built on this idea.
* **Grammarly keyboard:** a small LSTM encoder-decoder turns the touch points into letters. Its candidates then go through the *same autocorrect as
  tap typing*, which blends "how close to the decoded letters" with "how well it fits the text before". When training, each word's frequency was
  capped so "the" did not drown everything (Grammarly engineering blog, "Deep learning for swipe typing").
* **FUTO Keyboard / FUTO Swipe:** an open neural shape model (the one Swoop already runs as its second opinion), with a language model on top.
* **AOSP LatinIME / HeliBoard:** a user-history dictionary (words and pairs the person typed, with decay), and they never autocorrect a word the
  person took back. Gboard does the same.

### 1.3 The ideas that matter for the complaint

| Idea | Why it stops "ave" for "and" | In Swoop before this round |
| :- | :- | :- |
| Language prior weighed with the shape | a 400 times rarer word needs a much better fit | yes (decoder: shape cost plus prior; lm weight 0.45 to 1.2) |
| A curated active vocabulary | odd words are never candidates | partly: 140k-word list, with a rarity price below ln -12.5 |
| Corrections and reverted fixes as negative signals | a word the person rejected for this shape stops winning | yes, but weak: the lift from a correction was at most 1.6 nats, and the shape network could undo it afterwards |
| Personal n-grams rescoring the result | "and" after "you" is far likelier for this person | yes (personal pairs and triples) |
| Remembered shapes of this person's glides | their sloppy "and" looks like their last ten | yes (pattern memory) |
| A last check after every model has spoken | no later stage can put a rare word back | partly: the commonness guard, with one fixed margin |
| Never fixing what was taken back | no fight with the person | yes for Backspace; the strip had no undo |

## 2. What the code does today (before this round)

The glide pipeline: the shape decoder ranks 40 words (shape cost, language prior, rarity price, the person's corrections, remembered shapes and
their words); when its top two are close (margin under 3.5), the FUTO shape network rescores them, adding up to about 2.8 times its own score,
which also includes a bonus per letter; last, the commonness guard moves a much commoner word to the front when the first guess is at least
6 nats (about 400 times) rarer and the common word trails by at most 3 score units.

Findings from reading it and from the simulated test (section 3):

1. **The shape network is where most rare-over-common slips come from.** On simulated sloppy thumbs, the decoder alone made 10 such slips per 1,000
   common words on the phone; with the network 37; with the shipped guard 29. The same pattern held on both tablet layouts. On real recorded swipes
   the network helps overall (it lifted first-choice accuracy from about 90% to 95% when it was added), so it stays; it needs a firmer check after it.
2. **The guard's single margin is too strict for big gaps and blind to small ones.** "and" against "access" is about 5.6 nats apart, under the 6-nat
   line, so the guard never looks. And a word 10 nats rarer needs the same 3-unit closeness as one 6 nats rarer.
3. **Corrections are applied before the network.** When the person mends "ave" to "and", the next similar glide gets a lift of at most 1.6 nats in the
   decoder, but the network's rescoring comes after it and can put "ave" back first.
4. **Unnoticed slips are learned.** A slip the person does not notice is learned like a word they meant, so it gets easier the next time. This is
   the likeliest reason the same odd words keep coming back for one person (they were the "dumb mistakes" seen since November).

## 3. How it was measured

* **Simulated thumbs (runs here):** `core/src/test/.../R59GlideLab.kt`. Everyday sentences, the owner's phone (411 x 230 dp) and tablet in both
  orientations (564 x 272, 916 x 272), four thumbs from careful to "bad, undershooting every corner", plus 150 extra "and" glides after common
  words. Counts: first choice right, first choice right on common words, and **rare over common** (the meant word is common and the first choice
  is 4+ nats rarer, the "ave for and" slip). `R59=1` runs it. `learning()` is a person typing the corpus three times who mends slips from the strip
  (and misses a quarter of them), so it shows how the keyboard learns over time.
* **Real recorded swipes (runs on GitHub):** `R42RealTest.rareFirstChoices` on 12,703 swipes from the FUTO data set (slices A and B), the before
  side being the engine of the last release. This round added a sweep of guard variants and a cap on the network's rare promotions to the same run
  (`R42REAL R59 ...` lines).

## 4. Results

### 4.1 Why "and" came out "access" or "ave"

* With nothing learned, every simulated sloppy "and" (160 idealised misdrawn shapes, including undershoots that stop short of the d) comes out "and" from the decoder alone. The slips come from two later steps.
* The trained shape network, which knows nothing of this person, sometimes moves a rarer word that fits the drawn shape a little better to the front. On a phone-sized simulated thumb with bad undershoot, the network alone turned 10 rare-over-common slips into 37.
* The old guard against rare words only acted when the first word was about 400 times rarer than another guess (6 nats) and that guess fit almost as well. Many such pairs, once the word before is taken into account, fall below that gap, so the guard never looked at them.
* A kept glide of a rare word used to teach the keyboard that word. That loop was already weakened in an earlier round (a kept rare word now teaches a light lesson); this round's guard also holds against the damage that six old lessons did.

### 4.2 The guard, measured on 12,703 real swipes (the open FUTO set, slices A and B)

| Guard (smallest gap / margin at 6 nats / growth per nat) | First choice | Top three | Everyday words first | Rare word over a common one |
| :- | -: | -: | -: | -: |
| Shipped (6 / 3 / 0) | 94.40% | 97.11% | 96.25% | 92 |
| **Chosen (4 / 3 / 0.75)** | **94.40%** | **97.12%** | **96.36%** | **84** |
| 4 / 3 / 1 | 94.38% | 97.13% | 96.36% | 84 |
| 4 / 4 / 1 | 94.28% | 97.13% | 96.38% | 81 |
| 4 / 5 / 1 | 94.16% | 97.13% | 96.35% | 79 |
| 5 / 3 / 0.5 | 94.40% | 97.12% | 96.31% | 88 |
| Network capped at 3 nats + shipped guard | 93.00% | 97.11% | 95.78% | 62 |
| Network capped at 5 nats + 4 / 4 / 1 | 93.68% | 97.13% | 96.23% | 74 |

The chosen guard costs nothing on first choice and removes 8 of the 92 rare-over-common slips. Stronger guards remove a few more slips but lose first choices on the many real swipes in this set that really mean an uncommon word (names, places). Capping the network removes the most slips but loses up to 1.4 points of first choice, so it was not kept.

### 4.3 Learning over time (a simulated person typing the same 1,323 words three times, phone-sized keys)

The person keeps right words, mends a wrong word from the strip when it is among the three shown (and misses the mend a quarter of the time), and retypes a word that is not shown.

| Setup | Sloppy thumb, pass 1 | Sloppy, pass 3 | Bad undershoot, pass 1 | Bad, pass 3 |
| :- | -: | -: | -: | -: |
| Shipped | 90.02% | 96.75% | 78.46% | 90.25% |
| Chosen guard alone | 91.01% | 96.90% | 78.99% | 91.08% |
| Guard + corrections lifted harder (1.5, cap 3) | 91.01% | 97.05% | 79.06% | 91.01% |
| Guard + corrections asked again after the network | 90.85% | 97.20% | 79.29% | 91.31% |
| **Guard + both (shipped in this round)** | **90.93%** | **97.35%** | **79.14%** | **91.61%** |

All variants type "and" right 161 or 162 times out of 162. Learning a rare word that is kept without a correction at a quarter of its weight was also tried: it changed first choice by 0.1 point at most, so it was left out to keep the code simple.

### 4.4 What changed in the keyboard

1. The rare-word guard now looks from a gap of 4 nats (about 55 times rarer), with a margin that grows as the first guess gets rarer.
2. A word this person has mended before gets a stronger lift (1.5 ln(1 + n), capped at 3) and is asked about once more after the shape network, so the network cannot undo a lesson. This is the Gboard idea of personal models that rescore the final answer, not only the first pass.
3. A letter typed inside a word, or just before a lowercase word, is never auto-capitalised.
4. After an automatic correction the strip's first box shows the typed word with an undo arrow; one tap puts it back and teaches the keyboard that the typed word was meant.

### 4.5 What was not done, and why

* A trained per-person spatial model or federated learning: Gboard trains these on servers from millions of users. Swoop runs only on the device with no server, so the personal lifts above are the on-device version of the same idea.
* A curated 64k-word vocabulary like Gboard's: the guard and the personal model cover the same complaint (rare words winning) without removing words someone might mean.

## Sources

* Ouyang, Rybach, Beaufays, Riley: Mobile Keyboard Input Decoding with Finite-State Transducers (2017). https://arxiv.org/abs/1704.03987
* Google Research blog: The Machine Intelligence Behind Gboard (2017). https://research.google/blog/the-machine-intelligence-behind-gboard/
* Hard et al.: Federated Learning for Mobile Keyboard Prediction (2018). https://arxiv.org/abs/1811.03604
* Kristensson, Zhai: SHARK2, a large vocabulary shorthand writing system for pen-based computers (UIST 2004). https://pokristensson.com/pubs/KristenssonUIST2004.pdf
* Grammarly engineering blog: Deep learning for swipe typing. https://grammarly.com/blog/engineering/deep-learning-swipe-typing
* Earlier rounds in this repo: research/R45-every-way-to-improve-glide.md (the map of ideas), research/R32-punctuation-suggestions.md section 6 (the guard), research/R40-correction-policies.md.
