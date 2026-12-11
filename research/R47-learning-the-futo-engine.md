# R47 - Can the FUTO engine get better from the owner's own typing? (2026-12-06)

Owner 2026-12-06 21:06Z: "Is it possible to improve the new futo engine even further, such as by constantly learning from my use as i type or uploading to ai".

## 1. What the keyboard already learns from him, and where each part is used (alpha22)

| what is learned | from what | feeds |
| :- | :- | :- |
| his words, word pairs and triples (`PersonalModel`), corrections (`CorrectionGuard`) | what he types and keeps | the decoder's language score |
| glide shapes of words he fixed (`PatternMemory`, a fingerprint of the stroke) | glides he corrected | the decoder |
| **where his thumb lands**: one shift of the whole path (`GlideDecoder.biasX/biasY`, 12 % of the way per kept glide, at most 0.6 key) and a touch plane (`TouchField`, 6 numbers: how far the thumb lands from the key as a function of where on the keyboard the key is) | the first and last letter of every kept glide | **the decoder only** |
| (nothing) | | the FUTO network: its weights are fixed |

His real numbers (Diagnostics, 524 glides on the tablet): **thumb habit x -30.3 dp, y -8.6 dp, touch plane up to 17.2 dp** - roughly 0.4 of a key to the left. (The 40-glide training file from the phone: 0.03 key, i.e. nothing; the habit is a tablet thing.)

## 2. The gap found (R47-1)

`GlideDecoder.decodePass` takes the learned shift and plane off every path before it judges it. `GlideTyping.decode` handed the FUTO network the RAW path (`net.rescore(px, py, ...)`): the two judges of one glide read two different thumbs. On a hand like his the network read every key one neighbour over, and its term (weight 2.0 on top of the decoder's score) pulled the answer the wrong way.

## 3. The lab (R47-2): `core/src/test/.../R47AdaptLab.kt`, skipped unless `REAL_SWIPES=1 R47=1`

Real swipes of the FUTO corpus (dev, dev2, test slices, fetched into core/build, never committed), grouped by donor session (a session is one person on one phone in one sitting), replayed in time order the way a keyboard meets them: decode with what it has learned so far, answer, then learn from the word that was meant (labels are true: the ceiling of what learning gives; with the real 95 % kept rate the noise is small and the shift is clipped). 34 sessions with at least 50 usable swipes, 4,899 swipes, the first 25 of each session only warm up, 4,049 scored. The corpus is globally calibrated to the keys (one affine map for everybody), so each donor's own offset is still in it ("natural"); two further hands add a fixed offset to every swipe: "tablet thumb" (0.40 key left, 0.12 up, plane 0.2 / 0.1) like his, and "other thumb" (0.30 right, 0.15 down). First choice right, percent:

| arm | natural | tablet thumb | other thumb |
| :- | :- | :- | :- |
| S0 plain decoder alone (nothing learned, no network) | 90.49 | 85.60 | 87.11 |
| L0 decoder that learned the thumb, no network | 91.06 | 91.18 | 91.16 |
| S1 plain decoder + FUTO network on the raw path | 94.99 | 90.15 | 92.37 |
| **L1 learned decoder + FUTO on the RAW path = alpha22** | 95.36 | 94.02 | 94.17 |
| **L2 learned decoder + FUTO on the CORRECTED path = alpha23** | 95.43 | **95.38** | **95.51** |
| L2 against L1, swipes only L2 / only L1 gets right | 21 / 18 (z 0.5) | **84 / 29 (z 5.2)** | **65 / 11 (z 6.2)** |

- A thumb that lands 0.4 key away costs the network on the raw path 4.8 points (S1: 94.99 -> 90.15); learning in the decoder alone wins back 3.9 of them (L1); handing the network the corrected path wins back all of it (L2 = the natural-hand result). For a hand like his the change is worth about **+1.4 points of first choice (about 1 to 2 more right words per 100 glides)**.
- For hands that land close to the keys (most of the corpus: mean learned shift 0.10 / 0.06 key) it makes no difference (+0.07, z 0.5) and does no harm.
- The network still pays off on top of a learned decoder (L1 against L0: +206 / -32 natural).
- The estimate for HIM is an inference from other people's swipes moved by hand: his own tablet glides were never in a lab file (R36f: still waiting for a longer training file).

## 4. Shipped in 0.7.0-alpha23 (R47-3)

`GlideDecoder.corrected()` (same arithmetic as `decodePass`: shift, then plane at the shifted point, in pitch units) and `GlideTyping.decode` hands `net.rescore` that path whenever `hasHabit` (nothing learned: the raw path, unchanged). Tests: `HabitPathTest` (6: identity without a habit, shift, plane, equality with what the decoder judges, the engine hands the network the corrected path, the raw path when nothing is learned). Resetting the thumb habit in Settings (`forgetThumb`) resets this too. Costs nothing (a loop over the touch points).

## 5. Considered, measured or bounded, and not built (R47-2 / R47-4)

- **Per-user refit of the decoder's last layer** (a few thousand numbers, regularised toward FUTO's own): the ceiling is small. About 97.5 % of glides have the meant word among the 44 candidates; the first choice is right on 95.4 %, so re-ranking can win at most about 2 points for anybody, and a per-user refit would get a fraction of that (a guess: 0.1 to 0.3). It needs CTC gradients on the tablet, a hold-out check, a reset button and its own tests. Not worth it before there is a file of HIS glides (500+ strokes) to measure on.
- **A search for the network's own preferred shift** (a grid of small shifts scored by the network's likelihood of the kept word): not needed: under a 0.4-key thumb the corrected path already scores the same as a natural hand (95.38 vs 95.43), nothing is left to win.
- **Per-user scoring weights** (gamma, beta, weight): the optimum is flat (all within 0.1 over a wide range, research R46 3e), so there is nothing to fit.
- **Uploading to an AI.** Live upload of what he types is not possible under the app's rules and is a bad idea anyway: the one network use is the translate package (two hosts), the repository is PUBLIC (a personal weight file or swipe log must never be committed), a hotspot that comes and goes cannot serve a per-glide round trip, and everything typed would leave the device. What does work, and is how the keyboard has been improved all along: he attaches a file to the chat (the glide-training file, the learning export, the Diagnostics text), the analysis runs here, and the result ships as a normal release. The most valuable file would be a longer glide-training file (500+ strokes): the first lab on HIS hand.
- **More candidate words for the network** (the shipped decoder hands it 40; would 100 find words it misses?): measured with `R46_CAND=100 ... R46NetLab.gateLab` on the 6,036 real swipes: first choice 94.70 / top 3 97.37 at the shipped setting against 94.68 with 40: no gain (+0.02). Recall is not the limit, so a FUTO-style trie beam search as an extra word source would not help either (R46-3b).

