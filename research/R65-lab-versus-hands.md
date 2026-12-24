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
