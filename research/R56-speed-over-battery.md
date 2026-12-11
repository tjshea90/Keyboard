# R56 - speed over battery: the glide search and the shape model on all four cores

Owner 2026-12-11, his words: "Speed over battery. Unless it is very wasteful on battery with minimal gain. Look at the diagnostics:" (alpha29 Diagnostics from the tablet, INBOX 2026-12-11).

## 1. What the tablet numbers say (alpha29, 5 glides; and the big sample of 2026-12-02, 524 glides)

| number | alpha29 (5 glides) | 2026-12-02 (524 glides, the older open network) |
|---|---|---|
| decode (search + shape model when asked) | avg 77 ms, worst 88 | avg 190 ms, worst 613 |
| shape model asked | 0 of 5 (skipped 5: shipped answer clearly ahead) | 202 of 524, avg 270 ms, worst 454 |
| word shown after the lift | avg 79 ms, worst 89 | avg 195 ms, worst 615 |
| live preview | 16, avg 70 ms | 1991, avg 76 ms |
| tap suggestions | 9, avg 88 ms, worst 461 | 1386, avg 36 ms, worst 941 |

- With no shape model run, the word is on screen ~80 ms after the lift: the glide search itself (one core) is ~77 ms on the tablet.
- The shape model was not asked in this tiny sample; the FUTO stack has NEVER been timed on the tablet. R46 measured it at 12.2 ms per asked glide on the x86 JVM against 14.6 ms for the open network that took 270 ms on the tablet: about 160-220 ms per asked glide expected, on ~47 % of glides (the gate). That is where the slow words come from.
- The "suggestions made" timer counted two different things: the strip for tapped letters (cheap) AND "other words for a word you tapped" ([Alternatives], a whole glide search of that word's pattern: ~70 ms on the tablet). Its 88 ms average is mostly the second kind; now counted apart (section 4).
- "first move after avg 98 ms" is the touch screen (time from finger down to its first move report), not the keyboard.

## 2. Where the time goes (x86 JVM profile, DecodeTimeLab, JFR)

One thread: `GlideDecoder.dp` 80 %, the quick pass 10 %, the rest (priors, heap, language model look-ups) 10 %. The shape model is 45 M multiply-adds (encoder 35 M, decoder 10 M) in `NetOps.linear` loops.

Both are made of independent pieces: dp is run once per surviving word (400 words, each with its own path tables), the quick score once per word of the list, and every matrix product row of the networks is one time step. So they split over threads with NO change to any number: each value is still worked out by one thread with exactly the same float steps.

## 3. What was built

- `Gang` (core, Java 8 `java.util.concurrent` only): 3 helper threads (one per spare core, at most 3) plus the asking thread. A job is cut into numbered parts; whoever is free takes the next. Helpers stay awake 0.2 ms after a job (the jobs of one glide come microseconds apart), then park (no CPU) until woken. The asking thread does every part no helper took, so a sleepy helper makes a job slower, never stuck. A second caller during a job does its own job alone. A failing part fails the job after the others ran. One process-wide gang (`Gang.shared`), threads started at its first job.
- `GlideDecoder`: the per-word scratch (path as judged, DP rows, segment/visit tables, letters, offsets) moved into an inner `Judge`, one per worker. The careful pass and the second look run on the gang (8 / 4 words per part); priors, the language weight, sorting and everything order-dependent stay on the decoding thread in the old order. The quick pass with helpers: the gang writes every reachable word's quick score into one array in the one-thread visiting order, then the decoding thread feeds the heap in that order: the same survivors in the same heap slots.
- `FutoNet`: stem, each block's front (depthwise conv + expansion + gate) and back (norm apply + reduction), and the read-out (adapter, gate, coefficients, key softmax) run as row parts (8 x 8 time steps, 8 x 4 frames); the norm over time, the squeeze-excite and the residual stay between the parts on the asking thread. 12 shared jobs per pass.
- `FutoDecoder`: frame parts (8 x 4); a block's parts read one projection buffer and write the next block's into the other (the memory reads neighbouring frames). 9 shared jobs per pass.
- `GlideTyping`: the shared gang on the engine's decoder, the shadow (plain) decoder, the shape stack, and the "other words for a tapped word" search. NOT on the live previews: they run while the finger moves, when the UI and render threads need the other cores to draw the trail. A live guess still running when the finger lifts is stopped (`GlideDecoder.stopped`, a lift counter), and one queued before the lift is skipped, so all four cores go to the real glide.
- Diagnostics: "the glide search ran on N cores at once"; "other words for a word you tapped N times (avg, worst)" apart from "suggestions made".

## 4. Proof

- Byte-identical to alpha29 with three helpers AND without: DECODE_DUMP (1000 simulated glides, 4 noise levels, habit learning), DECODE_DUMP_PERSONAL (learned memory), NET_DUMP (now with QWERTY rows so the refinement decoder is in the file; baseline made by running the same lab on alpha29 in a separate worktree). `GLIDE_GANG=3` switches the labs to helpers.
- `GangTest` (8 tests): every part once, one worker = one thread, no helpers = in order on the caller, failure after all parts, nested caller alone, idle helpers parked, decoder (60 glides with a learned model and habit) and shape stack (QWERTY + other keys) bit-identical alone vs shared. Mutation-checked: one shared judge for all workers, and the decoder writing the next projection into the buffer being read, each make the matching test fail.
- `GlideSupportTest`: a live guess asked before the lift is not worked out after it (fails without the lift counter); a stopped decoder gives up, and once cleared answers exactly as a fresh one.

## 5. Speed (x86 JVM, 4 cores, best of 8 rounds; the tablet's numbers are what count)

| | one thread | 3 helpers | |
|---|---|---|---|
| glide search (DecodeTimeLab, 300 glides with a learned model) | 3.28 ms | 1.13 ms | 2.9x |
| shape model, encoder + decoder (NET_TIME, 200 passes) | 12.8 ms | 3.67 ms | 3.5x |

Expected on the tablet (NOT measured): search ~77 ms -> ~30 ms; shape model ~160-220 ms -> ~50-70 ms; word on screen after the lift ~80 ms -> ~35 ms when the shape model is not asked, ~250 -> ~100 ms when it is.

Battery: the same total work as before (each value computed once), plus at most 0.2 ms of waiting per helper after each burst of jobs; between glides the helpers sleep. The cost is that four cores run at once for a few tens of ms per glide instead of one core for longer: about the same energy, much less waiting. Not "very wasteful with minimal gain".

## 6. Not done, and what to check on the tablet

- Live previews stay on one thread (screen smoothness while the finger moves). If the trail stays smooth with this release, sharing the previews too is the next step.
- The priors and the final sort (about a fifth of the shared search's time on the JVM) stay on one thread: they read the personal model under its lock and decide order.
- On the tablet after a day of use: Diagnostics "decode avg / worst", "word shown ... after the lift", "shape model asked about N glides (avg, worst)", "the glide search ran on 4 cores at once", "other words for a word you tapped". Any stutter of the trail or of the keys while gliding would argue for fewer helpers.
