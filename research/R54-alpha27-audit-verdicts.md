# R54 - two outside audits of alpha27, checked claim by claim (2026-12-11)

The owner attached two audits of `swoop-v0.7.0-alpha27` (tag commit 2870329): "Swoop Keyboard Alpha27 Audit" (findings P1-1 to P3-3) and "Swoop fresh audit" (accuracy A1 to A13, speed and bugs S1 to S18, plus a status table of the older F1 to F14). His instruction: "do not assume that any of the reports is correct. Do independent review of each claim and only implement and build claims which Claude agrees with. Build and release any updates automatically". Every claim was read against the code at the tag. The audits themselves are not in the repository; only the verdicts are.

Verdicts as in R53: **VERIFIED** (the code does what the claim says, and the change is proven: same results bit for bit, or a test that fails without it), **WRONG** (the code does not do that), **STALE** (already handled), **UNPROVEN** (the code fact may be true, but the claimed gain or harm needs tablet timings or a real-swipe lab number that was not taken, so nothing was changed), **LEFT** (true, but a product choice for the owner, or too small or too risky to change now).

Proof tools added: `DecodeDigestPersonalLab` (skipped unless `DECODE_DUMP_PERSONAL` is set): 400 seeded glides decoded with a learned memory of 3 000 words, pairs and triples hung on the decoder, every top-5 score as raw float bits (the R53 digest has no learned memory, so it never runs the person's part of the prior). `CtcBandTest` keeps the old full CTC loop as a reference and compares bits on 3 000 random cases. `FixedFormatTest` compares the new number writer with `String.format` on 200 000 values.

## Alpha27 audit (P findings)

| # | Claim | Verdict | Evidence |
|---|---|---|---|
| P1-1a | `PersonalModel.serialize()` holds the model's lock while `String.format` writes thousands of numbers; the UI thread waits on the same lock | **VERIFIED, fixed** | `f2`/`f3` now round the exact double (a float times 100 or 1000 is exact) half up and append digits; negative, signed zero, huge and non-finite values still use `String.format`. `FixedFormatTest`: identical text on 200 000 values including every tie. The lock is held for a fraction of the time. |
| P1-1b | The learned-words, own-words and dictionary files are written synchronously on the engine thread | **VERIFIED, fixed** | All three go through the disk thread now, like the habit file in R53. One thread, first in first out, so "Forget" (an empty write) still lands after any earlier save. |
| P1-2 | `ClipboardHost.capture()` reads the history file on the UI thread even with the history off | **VERIFIED, fixed** | The file is read only just before a copy is added to the history. Turning the history on reads it first. |
| P1-3 | Loading the network holds both raw files at once and an out-of-memory error in the decoder load is not caught | **VERIFIED, fixed** | The encoder is parsed before the decoder's file is read; a decoder that does not fit costs some accuracy (encoder only), not the whole network. |
| P1-4 | Cancelling a translation closes the connection on the UI thread | **VERIFIED, fixed** | The close runs on a short-lived thread of its own; the abort count still goes up at once (the retry-wait test still holds). This is the one change inside the translate package: it opens no new connection and sends nothing new. |
| P2-1 | The FUTO decoder looks its weights up by name on every glide and both networks keep the name map | **VERIFIED, fixed** | Weights resolved once into fields; neither class keeps the map. Network digest byte-identical. |
| P2-2 | `Ctc.logP` computes states that cannot matter; the rescorer allocates per candidate | **VERIFIED (band), LEFT (allocations)** | Only states between "reachable yet" and "can still reach the end" are computed; `CtcBandTest` bit-identical. Scratch reuse in an `object` shared by threads would need thread-local state for a small saving: left. |
| P2-3 | The careful pass builds each candidate's text up to four times and asks the person's model for the same pair and triple trust per candidate | **VERIFIED, fixed** | The text is built once per candidate (only when a memory exists), the two trust numbers once per pass and cleared after it. Both digests byte-identical. |
| P2-4 | The plain "shadow" decode runs on the engine thread, keeps the own-words list and is not out-of-memory safe | **UNPROVEN** | Moving or dropping it changes when the learning guard judges a word; needs the learning labs. |
| P2-5 | The backup copy is not used for own words, habit or the Settings summary; Forget leaves backup and half-written copies | **VERIFIED, fixed** | Own words, habit and the summary read the backup when the main file is missing or empty; Forget deletes main, backup and temporary copy of the learned words, own words and habit. A non-empty but damaged main file still does not fall back (that needs a parse-aware read): left. |
| P2-6a | No `onTrimMemory` | **UNPROVEN** | What to drop under pressure (the language model, the network) and what reloading costs needs tablet heap numbers. |
| P2-6b | The keys view and the service leave posted callbacks running after close | **VERIFIED, fixed** | Leaving the window now does what a field change does (every timer and held key cleared) and removes everything the view posted; the service clears its own posts on destroy. |
| P3-1 | Debug trace lines are built in the release build on every layout pass and insets call | **VERIFIED, fixed** | Guarded by `Diag.enabled` (true only in a debuggable build). |
| P3-2 | The typing-check list is serialised on the UI thread every 20 words | **LEFT** | True, but only while the owner's opt-in typing check is on; small. |
| P3-3 | Small allocations in `TouchField` and `ConnectionLog` | **LEFT** | True and negligible (a few doubles per tap). |

## Fresh audit: accuracy (A findings)

All of these change which word wins. By the R53 rule nothing that changes ranking ships without a real-swipe lab number, so none was changed. The code facts were spot-checked.

| # | Claim | Verdict | Evidence |
|---|---|---|---|
| A1 | The learning guard's shadow compares the plain decoder with the full one, so network flips count as circular learning | **UNPROVEN** | The comparison is plain against full by design; whether it blocks good learning needs the learning labs. |
| A2 | Learned lifts stack past the learning cap | **UNPROVEN** | Needs a learning lab. |
| A3 | Double letters counted three ways | **UNPROVEN** | Ranking change. |
| A4 | Gate and pool measured before cleaning and de-duplication | **UNPROVEN** | Ranking change. |
| A5 | Sentence start never reaches the glide prior | **UNPROVEN** | True in code (as R53 G6); needs a lab. |
| A6 | Personal evidence enters at three weights | **UNPROVEN** | Ranking change. |
| A7 | Remembered-word injection uses the strict end check in the relaxed pass | **LEFT** | The strict check is the documented intent (a remembered word must still end near the lift point). |
| A8 to A13 | Refine selection, guard scales, trajectory frame, model back-off, pattern feedback, pitch scaling | **UNPROVEN** | Ranking or learning changes; each needs a lab number. |

## Fresh audit: speed and bugs (S findings)

| # | Claim | Verdict | Evidence |
|---|---|---|---|
| S1 | Exact DP savings R53 missed | **LEFT** | Exact, but small next to the running-minimum DP, which needs a tolerance lab (still R53 G1). |
| S2 | Prior work per candidate | **as P2-3** | |
| S3 | Personal-model scans under the lock | **UNPROVEN** | Needs timings. |
| S4 | FUTO decoder weight lookups | **as P2-1** | |
| S5 | CTC: unreachable states, tiny-term skip, scratch | **VERIFIED (band), UNPROVEN (skip)** | The band is exact. Skipping a negligible term changes the numbers: needs a tolerance lab. |
| S6 | Learned files written on the engine thread | **as P1-1b** | |
| S7 | Preview queueing and identity | **UNPROVEN** | Needs tablet timings. |
| S8 | A language model that failed to read is never tried again | **VERIFIED, fixed** | A failed or damaged read is tried again at the next set-up, within the same three tries as a skip for memory. Test `aModelThatFailedToReadIsTriedAgainAtTheNextSetUp`. |
| S9 | The set-up check ignores the number row and screen density | **WRONG (number row), LEFT (density)** | The number row changes the keyboard's height, so the size check already sees it. A density change recreates the keyboard. |
| S10a | Replacing a selection leaves the selected text in the "after" window | **WRONG** | The "after" text starts after the selection end (as Android reports it), so it is still right after the selection is replaced. |
| S10b | The glide backspace registers its expected cursor move after the batch | **WRONG** | Reports that arrive early are matched first; the pending entry is used only for editors that report late. |
| S10c | Backspace predicts one code point, the editor deletes a whole emoji cluster | **UNPROVEN** | The mismatch only causes a resync; needs an emoji test on the tablet. |
| S11 | Keys view detach leaves callbacks | **as P2-6b** | |
| S12 | Forget leaves the temporary copy; backup unused | **as P2-5** | |
| S13 to S15 | Shadow and warm-ups on the engine, heap peaks, drawing allocations | **UNPROVEN** | Need tablet timings or heap numbers. |
| S16 | Privacy gates to confirm (typing check in private tabs, clipboard capture while hidden, engine warm-up in password fields) | **LEFT** | Owner policy questions; nothing is learned in password fields today. |
| S17 | Crash guard and its non-atomic file | **LEFT** | Owner left the guard as is in R53. |
| S18 | Damaged-asset validation | **LEFT** | The assets ship with the app; existing catches already fall back. |

The F1 to F14 status table repeats R53's verdicts; nothing new to check there.
