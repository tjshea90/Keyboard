# R69: what was built from the audit of 2026-12-31, and the numbers

The report with the whole fix list is `research/R69-audit.md`. This file holds the measurements and the reasons. Lab code: `core/src/test/.../glide/R69Lab.kt`, new arms in `R65PersonLab.kt` (both need `REAL_SWIPES=1 R60=1`,
the FUTO swipes are fetched into `core/build/` and never committed). "His scatter" = the real swipes laid on the squeezed keyboard of the tablet with the scatter of the owner's thumb. Nothing here was tried on the tablet.

## The two wishes, in short
- **Can the prediction of glided words be improved? Yes, a little, at three places that were simply wrong or unused**: the words before a glide were thrown away at a comma and mixed up across a new line (F5, F22), and the words he
  begins sentences with were known to the strip but not to the glide search (F23). Searching wider, asking the shape network more often or trusting his word pairs differently does NOT help (F25, below).
- **Can the learning from typed words be improved? Yes, mostly by learning what was dropped**: a tapped word that a glide follows (F26), the last word of a sent message (F27), searches typed into the browser's box (F30), the newest
  glide before the keyboard hides (F13); by not learning pieces of addresses (F30); and by letting his own words grow with use and survive an export (F29), and a learned fix work when the word is also a completion (F28).

## Number checks
| Item | Before | After | Kept |
|---|---|---|---|
| F22 comma: 620 swipes one or two words behind a comma, first guess, his scatter | 88.06 | 88.23 | yes |
| F22 same, corpus as it is | 94.19 | 94.19 | |
| F22 the word meant is one of the strip's three next words behind a comma | 15.81 | 17.74 | |
| F23 first word of a sentence, a person who begins his own way (1 665 strokes), his scatter | 84.32 | 85.23 | yes |
| F23 same, corpus as it is | 91.77 | 92.19 | |
| F23 real first words of OTHER people (1 115), his scatter / corpus | 90.13 / 95.78 | 90.04 / 95.70 (one swipe each) | |
| F24 last live guess = the final word (4 197 swipes), his scatter / corpus | 83.15 / 89.56 | 81.42 / 87.94 | **no: it had to rise** |
| F28 PredictionYardstickTest, the whole table | | identical; words typed right that a space would change 0 of 916 | yes |

F23 with a share of 0.08: 84.86 / 92.01, with 0.25: 85.47 / 92.43 but other people 89.96; 0.15 stands. The final words of 4 197 swipes with nothing learned are the same to the letter before and after (digests equal).

F24, why it failed: the common-word rule was made for the list AFTER the shape network has spoken. The live guess has no network answer, and there the rule pushes right rare words aside (live guess right: 83.20 -> 81.56).

## F25: where the right word gets lost (8 394 real swipes)
| Hand | first 5 | 12 | 40 | 80 | 120 | 200 | 400 |
|---|---|---|---|---|---|---|---|
| corpus | 97.64 | 98.53 | 99.07 | 99.27 | 99.31 | 99.31 | 99.31 |
| squeezed, corpus scatter | 96.83 | 98.07 | 98.96 | 99.18 | 99.26 | 99.31 | 99.31 |
| squeezed, his scatter | 94.35 | 96.72 | 97.99 | 98.39 | 98.56 | 98.64 | 98.64 |
| wide, his scatter | 95.03 | 96.89 | 98.12 | 98.53 | 98.63 | 98.70 | 98.70 |

Bar for an arm: +0.30 points overall. None reached it, so nothing of F25 ships:
- A, the network is asked about 80 or 120 words instead of 40: first guess +0.02 / +0.05 / +0.08 / +0.22 (the four hands), for two to three times the network's list.
- B, likely next words added to the 200: at the very best (every missing word found AND chosen) 0.12 to 0.23.
- C, 12 words instead of 5 for "Fix the word before": the same to the word (22 mended, 1 spoiled of 6 520 on his scatter, both ways). R69Lab.wordBefore.
- D, the network asked at a margin of 2.5 / 3 / 4 / 4.5 / 5 instead of 3.5: his scatter -0.43 / -0.18 / +0.12 / +0.18 / +0.18, and it would run on 71 to 81 % of the glides instead of 65 %.
- E, his own pairs trusted later and less (half after 8, triples 6, at most 0.5): 48 simulated people, -0.10 on the first 24, +0.12 on the others: chance.

## F31: words typed instead of glided (simulated people, only words that every arm glides are scored)
- typed 0 / 30 / 60 %: 93.32 / 93.55 / 93.27 (16 people). A typed word teaches about as much as a glided one; typing more neither helps nor hurts.
- a rare word typed counts half: 92.75 against 93.27: worse, dropped.
- a wrong automatic fix taken back whole: +0.43 (people 1 to 16), -0.31 (17 to 40), +0.17 (41 to 64): chance, dropped.
- Differences up to about 0.3 to 0.4 between two arms of this lab are noise: one changed word changes all that is learned after it. Word-by-word checks with the same strokes (R69Lab) do not have that problem.

- With 0 % typed and `R69_STARTS=0` the extended lab gives the numbers of the lab as it was (89.92 / 91.99). Both versions differ now and then by a few words between two identical runs; not looked into (test side only).

## Decisions beyond the report's text
- F4: a word picked over "iPhone" at the start of a sentence still gets its capital (a flag remembers that the glide asked for one).
- F29: a wrong glide never takes an own word off the list, only taking back a TYPED word lowers it; a new own word starts with the weight it has earned.
- F12: a new sentence says that translating is off, because the old one gives a reason that would be untrue here.
- F30: the ".com" key counts as an address sign; "and/or" teaches nothing (cheaper than guessing).
