# R66: glide accuracy measurements (2026-12-29)

Two ideas of the audit for better glide guesses (F25), plus what the shorter keyboard costs. Simulated hands unless "real swipes" is said. Nobody glided on a device for this.

## A. The first word of a sentence: a small say for the language model (SHIPS at 0.25)
The language model knows what sentences begin with ("I'm", "do", "it's"), but the first word was judged by plain word frequency only, because replacing the frequency by the model was worse. Mixing the two:
`p = (1 - m) * frequency + m * model(start of sentence)`; `GlideDecoder.START_MIX`, asked for by `GlideSession.atSentenceStart` (an ordinary text box, nothing before the word or the end of a sentence).

First guess right (%):

| test | m = 0 (alpha41) | 0.25 | 0.5 | 0.75 | 1.0 |
|---|---|---|---|---|---|
| first words of everyday sentences, his squeezed keys (n 1390) | 82.95 | **84.10** | 84.96 | - | 86.26 |
| the same, full-width keys (n 1390) | 83.38 | **84.32** | 85.18 | - | 85.97 |
| REAL swipes with no word before (n 1190) | 95.80 | 95.63 | 95.38 | 95.55 | 95.21 |
| REAL swipes of any word, as if a sentence began there (n 1500; the worst case) | 95.27 | 95.27 | 94.80 | 94.67 | 93.07 |
| REAL, his squeezed keys and scatter, no word before (n 1190) | 89.41 | 89.41 | 89.24 | 89.41 | 89.16 |
| REAL, his squeezed keys and scatter, any word (n 1500) | 88.60 | 88.40 | 88.53 | 88.07 | 85.33 |

More than a quarter wins more on everyday sentences but costs words that are not typical beginnings. At 0.25 the cost on real swipes is 0 to 0.2 points (0 to 3 words of 1200 to 1500, within noise) and the gain on everyday first words about 1 point.
The real swipes are lines from books, so few of them begin the way a chat message does: they measure the cost, not the gain. 

The whole person lab (`R65PersonLab.simulated`: 4 people, 4692 scored words, 556 first words of sentences ending with a full stop):

| | all words | first words of sentences | in the first three |
|---|---|---|---|
| nothing learned, m = 0 | 91.07 | 82.91 | 94.24 |
| nothing learned, m = 0.25 | 91.11 | 83.27 | 94.96 |
| learning on, m = 0 | 96.31 | 89.75 | 97.66 |
| learning on, **m = 0.25** | **96.42** | **90.47** | **98.02** |

(An earlier run with 2 people and sentences ended with Enter gave mixed numbers and never used the rule as it ships.)

## B. Teach the judge at today's weights (DROPPED)
`JudgeTrust` compares words at the weights that were in use when the glide was decoded; the idea was to use today's weights. All keyboards together 97.63 -> 97.79 on the last pass, but tablet portrait with a bad undershoot fell 97.00 -> 96.43 on the second pass, and the
person lab gave 94.93 -> 95.18 with 2 people and 96.31 -> 96.23 with 4. It goes up and down by about as much as chance does: not worth a change to the learning.

## C. What the shorter keys cost (the owner asked for about 15 % less height)
`ImeGeometryAccuracyTest`, first guess right, new height against alpha41's:

| hand | wide (564 dp) | narrow (360 dp) |
|---|---|---|
| steady | 97.4 (was 97.5) | 96.2 (was 95.1) |
| sloppy | 94.8 (was 96.3) | 91.4 (was 92.1) |

About nothing for a steady hand, about 1 word in 100 for a sloppy one. Settings > key height gives the old height back.

The same with 3000 REAL swipes laid onto the full-width keys (row step 68 dp before, 54.6 dp now; the hand's scatter in dp is the same on both), first guess right: steady hand 95.53 -> 95.43, sloppy hand 93.27 -> 92.33. The same answer as the simulation.
