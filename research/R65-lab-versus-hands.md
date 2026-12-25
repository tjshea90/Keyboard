# R65: why glide typing is worse in his hands than in the lab (2026-12-24)

## 1. His tablet's own numbers (Diagnostics, alpha40, Android 10, sent 2026-12-24; numbers only)

616 glides: "best word kept 513 (97 %), another candidate picked 3, deleted right away 12"; strip taps after a glide replaced the glided word 24 times, added a next word 3 times; learning changed the first guess 122 times (kept 81, the plain
decoder's word picked 11); shape model asked about 184 glides (avg 127 ms, worst 205), skipped 432, changed the first word 45 times; learned weights (R60) word list x0.94, shape model x0.47 after 1363 lessons, IN USE; decode avg 82 ms (worst 321);
word shown 83 ms after the lift; language model loaded (700 ms); thumb habit -3.8 / -4.0 dp, touch plane up to 22.2 dp; 1469 corrections, 9074 triples, 2403 shapes of 1059 words (a shape helped 528 times, changed the first guess 28 times);
a rare word came first 13 times; common-word guard acted 29 times; keys 342, backspaces 277, enters 1, picks 28; 36 screen re-touches; 13 taps on L / K taken as erase.
So both big parts (language model, FUTO network) ARE running on the tablet: the gap has another cause.

## 2. The 97 % was a counting mistake

`GlideStats` kept ONE mark "a glide is open". The engine set it for glide N; the keyboard then settled glide N-1 and cleared it; so what happened to N (a pick, a deletion) was not counted, and N-1 was counted as kept even when it had been
picked. Shown by `R65HonestLearningTest`: 8 glides, 4 deleted at once read "best word kept 4 (100 %), deleted right away 0"; 4 glides all picked from the strip read "kept 3, picked 1". His 24 strip replacements against "picked 3" and the 88
glides that are in no column are the same thing. Counted by hand from his other counters (24 replacements, 277 Backspaces against 342 keys) his first guess was right somewhere between 80 and 90 % of the time, which is what his own training file
of November said (R38: 86.6 %). Now every glide is counted once, when it is settled: kept, picked, deleted right away, erased later.

## 3. The lab's swipes are neater than his, and his keys are squarer

`R65HandLab.hands` (GitHub run 51660088840, 8 394 real FUTO swipes, shipped settings, nothing learned). "His scatter" = 0.42 key widths across and 0.18 up and down added to the donors' own, which gives the 0.55 / 0.25 measured on his glides (R38).

| keyboard and hand | first right | in three | everyday words, first | the word meant is among the 40 looked at |
|---|---|---|---|---|
| phone-shaped keys, swipes as recorded (every lab until now) | 94.82 | 97.36 | 96.84 | 97.83 |
| his squeezed tablet keys (37.5 x 39.5 dp), swipes as recorded | 94.46 | 97.05 | 96.70 | 97.45 |
| **his squeezed tablet keys, his scatter** | **86.16** | **91.48** | **89.89** | **93.45** |
| wide tablet keys (55.5 x 45 dp), the same scatter in dp | 90.27 | 94.22 | 93.86 | 95.14 |

So the key shape costs almost nothing, his scatter costs 8 points, and wider keys give half of that back. The lab's 86 agrees with his own file's 86.6. The learned weights of R60 as his tablet has them (x0.47 / x0.94) cost 0.1 to 0.3 points
overall and gain about as much on everyday words: not the cause. About half of his misses are words the search never offers at all (6.5 of 13.8).

Single settings, his scatter: end letters priced at 1.5 instead of 3: +0.5; a looser fit limit (5 instead of 3.4): +0.4; the shift of the whole path at half price: +0.4; network always asked: +0.3; the network's weight, its bonus per letter and
the language weight: already where they should be. On the corpus as it is none of these loses more than 0.05.

## 4. The word is lost in the FIRST look, not in the careful one

`R65HandLab.recall` (GitHub run 51663271335) and `R65QuickLab.ranks` (run 51668074044), same 8 394 swipes. The search looks at about 20 000 words roughly, keeps the 400 best for the careful look, and lists those that fit. The rough look asked only
"how near did the path come to each key of the word", in any order, with nothing about the gesture's length.

- No fit limits at all: his hand 86.16 -> 86.62; with softer ends (1.5) and a softer whole-path shift (1.5) 87.05 (everyday 89.89 -> 90.83, a rare word typed for a common one 91 -> 61 times); keeping 800 words instead of 400 on top of that: **88.44**
  (in three 93.94). On the corpus as recorded 94.82 -> 95.34. So the loss sits in the 400.
- Where the word meant stands in the rough look, share within the best N (his scatter / corpus as recorded):

| rough look | best 100 | best 200 | best 400 | best 1200 |
|---|---|---|---|---|
| shipped | 87.85 / 95.03 | 91.95 / 96.96 | 95.04 / 98.36 | 97.95 / 99.20 |
| + the length of the gesture (x.3) | 94.03 / 97.90 | 96.24 / 98.76 | 97.81 / 99.13 | 98.92 / 99.38 |
| + letters met in order | 97.22 / 99.11 | 98.26 / 99.25 | 98.83 / 99.36 | 99.26 / 99.43 |
| + ends for less (x.2) | **98.03 / 99.25** | **98.82 / 99.36** | 99.15 / 99.42 | 99.34 / 99.44 |

  So 200 words chosen well hold more of the words meant than 1 200 chosen the old way. Built in two steps (length first over every word, order over the best 1 200): the first look costs the same as before, the careful one half
  (scratch JVM, one thread: 4.0-5.3 ms a glide before, 2.9-3.3 ms with 200 words).

## 5. Learning, measured with a person who types everyday words

Same sentences for every arm, the same luck for the same word (`R65PersonLab`): the person fixes about half of the wrong words at once, more a word or two later, and leaves the rest. First guess right in the second half of about 3 500 words each.

| | simulated strokes | real strokes, his scatter (run 51664752421) |
|---|---|---|
| nothing learned | 89.55 | 86.14 |
| learns at once (alpha40) | 94.72 | 92.37 |
| **learns when a word has stayed (R65)** | **95.48** | **92.76** |
| the judges' weights (R60) never used | 93.92 | 91.68 |
| no remembered shapes | 94.62 | 92.19 |
| no corrections in the search | 94.93 | 92.93 |
| no touch plane | 95.21 | 92.73 |
| thumb habit a third as fast | 95.00 | 92.57 |

Every part of the learning earns its place or costs nothing measurable, so none is removed. The sentences come round again, so these numbers flatter learning. The other extreme, 8 394 swipes of other people's sentences that never come round
(run 51663271335, `real`): nothing learned 86.73, learns at once 85.47, learns late 86.26. So waiting takes back most of what learning at once cost there; what is left (0.5) is looked at next.

## 6. The new search as shipped, and what the reviews changed

First look: nearness of the path to each key of the word, 0.3 x the length of the gesture against the word's own, ends at 0.4; the best 1 200 of those are asked for their letters IN ORDER (12 pieces of the path) and 200 go on to the careful look.
Careful look: letters may be a little further away (fit limits 5 / 2.2), ends and a shift of the whole path cost half on squeezed keys and the full price from 70 dp a key on; the second look at rare answers (R42) is off, the wider first look does its work.

**Nothing learned, 8 394 real swipes** (`R65HandLab.round4`): first guess right / in three / everyday words

| | alpha40 | R65 |
|---|---|---|
| his scatter on his squeezed keys | 86.16 / 91.48 / 89.89 | **89.96 / 95.79 / 92.09** |
| corpus as recorded | 94.82 / 97.36 / 96.84 | **95.83 / 98.53 / 97.33** |
| his scatter on the full-width keys | 90.27 / 94.22 / 93.86 | **93.01 / 97.13 / 95.27** |

A rare word typed for a common one: 91 -> 41, 22 -> 9, 42 -> 14 times. The network is asked for 65 % of his glides instead of 59 %. Decode time on a GitHub runner, one thread: mean 3.7 -> 2.5 ms, slowest hundredth 12.4 -> 5.1, worst about 15.7 -> 6-7 ms.

**With learning** (`R65PersonLab.round3`, run 51714062253, the search's final numbers), second half of each person's words, first right / in three:

| | alpha40 (learns at once, old search) | R65 | nothing learned, old -> new search |
|---|---|---|---|
| everyday sentences, real strokes, his scatter | 92.41 / 95.36 | **94.49 / 97.80** | 86.34 -> 87.94 |
| other people's sentences, his scatter | 87.85 / 92.85 | **90.30 / 96.31** | 86.11 -> 89.40 |
| other people's sentences, corpus as recorded | 94.59 / 97.62 | **95.40 / 98.67** | 94.59 -> 95.62 |

So in his hand about 27 of 100 wrong first guesses are gone. What is left of the gap: his scatter on squeezed keys. The full-width keyboard gives back about 3 of the points a squeezed one costs.

**Tried and dropped:** the network's weight 1.4 instead of 2 (+0.3 on everyday words, but his learned weights already do that), the network asked always (+0.15 for 15-30 % more of its time), 300 or 400 words for the careful look, a short list of
100 (+0.1), softer ends on big keys (costs neat hands 0.1-0.9), a second look at rare answers on top of the new search (no gain, the slowest glides). Neat, exactly drawn swipes lose about 1 in 100 with the new search, loose ones win 2 to 16 depending on
how common the word is. FUTO's two context models were not evaluated: their weights are not reachable from the session or the runner, and a second network would cost time on this tablet.

**Four fresh reviews** (learning; search; erased word; then the fixes themselves) found about 22 real mistakes, all replayed before they were fixed and each now held by a test (`R65HonestLearningTest`, `ErasedTextTest`, `TypingLearnerTest`,
`KeyboardPresenterTest`). The ones a person would have noticed: a right word erased along with a wrong one was swapped for another word when it was glided again (91 % of the time, now 0); an erased word was offered in the next message; the end of a typed
word could be taken for a glide deleted before it, so one Backspace took four letters; a fixed typo erased and put back made the typo a word of his own.

**Not run on a real device:** all of it. Numbers above are strangers' real swipes loosened to his scatter, plus simulated ones.
