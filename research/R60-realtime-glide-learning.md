# R60: learning from the owner's glides in real time

Owner, 2026-12-16: "Have another separate worker review my keyboard app on github and do deep research online to figure out the best way to make the keyboard learn from my glide typing in real time, so that the more i use it, the more accurate it becomes. If any changes are warranted, build it"

## 1. What Swoop already learns, glide by glide (review of alpha34)

Everything below happens on the phone, after each word, and is kept only in the keyboard's own files. Nothing is learned in password fields or where the app asks for no learning.

| What the person does | What Swoop learns | Where |
| :- | :- | :- |
| Keeps a glided word | the word, its pair and three-word phrase (recency-weighted, decaying); the glide's shape for that word; where the thumb lands (one shift + a 6-number touch plane) | `PersonalModel.add`, `PatternMemory.add`, `GlideDecoder.learnFrom` |
| Keeps a RARE glided word | the same, but at a quarter weight until it is used again (a slip that was not noticed must not feed itself) | `keepTrust`, `LearnGuard` |
| Picks another word from the strip | the word at 3x; "guessed X, meant Y" (a confusion); the shape for Y, and "this shape is not X"; X loses 2 | `learn(..., guessed)`, `addConfusion`, `contradict`, `UNLEARN_WRONG` |
| Deletes the word and glides again | the retyped word; the confusion; the deleted glide's shape taught to the new word | `shapeOfDeleted`, `retyped` |
| Undoes an automatic fix | the fix rate: the keyboard gets more careful for a person who undoes fixes | `PersonalModel.addFix` |
| Repeats a correction | the corrected word is lifted over the network's choice, up to 3 nats (R59) | `CorrectionLift` |

That is already most of what the literature and the big keyboards describe for on-device learning (section 2). What Swoop did NOT learn per person: how much to believe each of its own judges. The shape network's weight (2.0) and the word list's weight (1.0) are the same for every hand, tuned on the FUTO corpus and on simulated thumbs.

## 2. What the research says

- **Gboard, spatial model** (Sivek & Riley, "Spatial model personalization in Gboard", 2022, arXiv 2209.11311): per-user shift of each key-cluster centre from the last ~800 committed, not-reverted taps. Taps only: gesture personalization is left as future work. Gain: word-modification rate −0.6 to −1.9% relative. Lesson: learn only from words the person kept and did not revert (Swoop does), and the gain from finer key offsets is small (Swoop's shift + plane already covers the large part).
- **Hierarchical spatial back-off** (Yin, Ouyang, Partridge & Zhai, CHI 2013): a per-user, per-key touch model needs about 50 to 55 points per key before it beats the shared model; backed off to the shared one before that, it cut the character error rate 13% (8.64 to 7.50%). Lesson: personal models must start at the shared model and move only as evidence grows (shrinkage), which is how the per-person weights below are built.
- **Language-model personalization** (Fowler, Partridge, Chelba, Bi, Ouyang & Zhai, CHI 2015): a cache of the person's own words mixed with the background model (λ 0.8) cut the word error rate 19% (5.7 to 4.6%); people with fewer than ~1,500 words of their own text got slightly WORSE. Lesson: personal word counts help most, and a light hand while little is known. Swoop's personal model is this, with recency and decay.
- **Gboard ML blog / federated learning** (Hard et al. 2018; Google AI blog on the Gboard decoder): reverted autocorrections and deletions are the negative examples; only committed text is learned. Swoop does both (R59).
- **SHARK2** (Kristensson & Zhai 2004) and **FUTO's swipe model**: shape and location channels combined with the language model by fixed weights; the weights were set on populations, not on one hand.

## 3. The idea tested: per-person trust of the judges

Every glide ends with a choice among candidates, each scored as: shape cost (decoder) + prior (word list + personal model) × **a** + shape-network score × **w**. Shipped: a = 1, w = 2.0 for everybody.
When the person keeps, picks or retypes a word, the keyboard now knows which candidate was meant, and how far the scores were from ranking it first. One small online step (pairwise logistic, the textbook way to learn a ranker from clicks) moves a and w towards the values that would have ranked the meant word higher, and a constant pull drags them back towards the shipped values, so nothing moves far without steady evidence (the CHI 2013 lesson). A kept word teaches at a fifth of the weight of a pick or a retype (the decoder chose it, not the person). Bounds: a 0.6 to 1.6, w 0 to 2× the shipped weight.

Also tested: **rejected-word penalty** (a word the person keeps correcting away loses up to 1.5 to 2.5 nats against every rival, until it is used on purpose), on top of the existing pair-wise CorrectionLift.

## 4. Results

### Simulated thumbs (R60LearnLab.simulated, here: phone 411×230 and tablet 564×272, a sloppy and a bad undershooting thumb, three passes of fresh glides of the everyday corpus, the person misses 25% of wrong words)

Last pass, all four hands (4,930 glides):

| Arm | first choice right | rare over common | words to fix |
| :- | -: | -: | -: |
| SHIPPED learning | 96.31% | 9 | 182 |
| trust, step 0.05 | 97.69% | 5 | 114 |
| trust, step 0.2 | 97.81% | 4 | 108 |
| trust, network weight only | 97.32% | 4 | 132 |
| trust, prior weight only | 96.96% | 9 | 150 |
| rejected-word penalty 0.8 / cap 1.5 | 96.43% | 8 | 176 |
| rejected-word penalty 1.2 / cap 2.5 | 96.57% | 4 | 169 |
| trust 0.05 + penalty 0.8 | 97.63% | 2 | 117 |

The gain is in the bad thumbs: phone 93.43 to 95.78%, tablet 93.84 to 96.76% (fixes 81 to 52 and 76 to 40). For those hands the keyboard learned to lean less on the shape network (w 2.0 to about 0.7) and more on the word list (a about 1.3 to 1.5). Caution: simulated glides are not drawn like real ones, so a network trained on real glides is naturally worth less on them; the real-swipe run decides.

### Real swipes (R60LearnLab.real, GitHub run REAL_RUN)

REAL_RESULTS

## 5. Decision

DECISION
