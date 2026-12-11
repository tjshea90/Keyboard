# R53 - two outside reviews of alpha26, checked claim by claim (2026-12-11)

The owner attached two reviews of `swoop-v0.7.0-alpha26` (tag commit 5ad1f8a), one by Gemini and one by Mica, with one instruction: "Do not assume any of the review findings are correct. Only implement verified findings". Every claim below was read against the code at the tag. The reviews themselves are not in the repository; only the verdicts are.

Verdicts: **VERIFIED** (the code does what the claim says, and the change is proven: same results bit for bit, or a test that fails without it), **WRONG** (the code does not do that), **STALE** (already handled), **UNPROVEN** (the code fact may be true, but the claimed gain or harm needs tablet timings or a real-swipe lab number that was not taken, so nothing was changed), **LEFT** (true, but a product choice for the owner or not worth the risk).

Proof tools added for this note: `DecodeDigestLab` (core test, skipped unless `DECODE_DUMP` / `NET_DUMP` is set) writes every top-5 decode score as raw float bits for 1 000 seeded glides at four noise levels plus a learning case, and the FUTO stack's emissions for 24 paths; a speed change counts as exact only when both files are byte-identical before and after. The release workflow gained a `lab` switch (never publishes) that compiles and tests the app module and runs the real-swipe comparison (`R42RealTest.rareFirstChoices`, slices A and B) against an older commit's engine code.

## Gemini

| # | Claim | Verdict | Evidence |
|---|---|---|---|
| G1 | The decoder's DP can use a running minimum, and refining a candidate re-runs a DP the first pass already did | **VERIFIED (second half), UNPROVEN (first half)** | `refine()` re-ran `dp()` with the same inputs: now `refineFrom` reuses the first cost and offset; decode digest byte-identical. The running-minimum DP changes float rounding (not bit-identical), so it needs a golden-tolerance and top-1/top-3 lab run first: not changed. |
| G2 | The FUTO network recomputes fixed things every glide; loops walk memory badly; blocking, a sigmoid table and a log-add table would speed it | **VERIFIED (caching, loop order), UNPROVEN (the rest)** | Key embeddings (`phiFor`) are cached by the exact key geometry, weights are resolved once into fields, GRN and squeeze-excite loops run time-major with the same summation order per channel: network digest byte-identical (a deliberate change to `GRN_EPS` does change it, so the check works). Blocking, a sigmoid table and a log-add table change the numbers: they need tablet timings and a tolerance lab. |
| G3 | `KeysView.reset()` does not stop the side-erase repeat | **VERIFIED, fixed** | `reset()` now stops the side erase and clears the tap state; the repeat is also stopped when the view leaves the window. |
| G4a | The preview thread copies the live touch plane while the engine thread changes it | **VERIFIED, fixed** | The engine publishes an immutable copy of the thumb offset and touch plane after each change; the preview reads only that copy. |
| G4b | `keys` is not volatile | **VERIFIED, fixed** | `@Volatile`. |
| G4c | The UI thread reads the personal model while the engine changes it (crash risk) | **WRONG** | Every `PersonalModel` read and write is `@Synchronized`, and the prior read uses no decoder scratch arrays. |
| G5 | The "exact path" alternatives zero the thumb offset but leave the touch plane on | **VERIFIED, fixed** | `GlideDecoder.ignoreHabit` switches both off for `Alternatives.find`. Test `aLearnedThumbDoesNotMoveTheExactPath` fails without the fix. |
| G6 | At the start of a sentence the trigram model is not asked | **UNPROVEN** | True in code (`prevText` empty skips it), but whether asking it helps first words is an accuracy question; no lab number. Not changed. |
| G7 | File reads on the UI thread in `prepare`, the personal words and the e-mail list | **VERIFIED, fixed** | Habit and personal files are read on the engine thread, habit saves and the e-mail list go through the IO thread. |
| G8 | Loading the language model holds the preview thread for a second or two; reading the file doubles peak heap before the memory check | **LEFT** | The load is on the preview thread on purpose (the engine thread stays free); the extra peak is the file's own size for a moment. A failed load is now retried (M12). |
| G9 | The common-word guard and the revise margin ignore the larger score scale when the shape network runs | **UNPROVEN** | Needs a real-swipe margin sweep. |
| G10 | The strip and key drawing allocate small objects every frame | **UNPROVEN** | The allocations exist; no trace shows they cost a frame on the tablet. Not changed (drawing code cannot be checked here). |
| G11 | Repeated per-candidate work: square roots, distinct-letter counts, a boxed sort | **VERIFIED, fixed** | A 26 x 26 key-distance table, one distinct-letter count per candidate, a selection by score with the same tie order: digest byte-identical. |
| G12 | Pattern memory fingerprints use the raw path, not the thumb-corrected one | **UNPROVEN** | True in code; whether matching on the corrected path is better needs the learning labs. |
| G13 | Auto-capitals asks the app for its caps mode on every key | **LEFT** | True; the cost of that call on the tablet was not measured. |
| G14 | The relaxed pass could reuse the strict pass's resampling and distances | **LEFT** | Start and end distances are now kept between passes (G11 work); the rest is small and unmeasured. |

## Mica

| # | Claim | Verdict | Evidence |
|---|---|---|---|
| M1 | Same as G1 | **as G1** | |
| M2 | Split the network's matrix work over the four cores | **UNPROVEN** | Needs tablet timings with the preview thread busy. |
| M3 | Sigmoid table, cached key embeddings, reused scratch | **as G2** | |
| M4a | A quick second glide is decoded and learned with the context from before the first glide's word landed | **VERIFIED, fixed** | The glide now waits its turn in the line before it reads the field and starts decoding; with nothing waiting it starts at once. Test `aQuickSecondGlideIsReadWithTheFirstGlidedWordBeforeIt`. |
| M4b | A paste or cursor move jumps ahead of a glide still being read | **VERIFIED, fixed** | Both go through the line now. Test `aPasteKeepsItsPlaceBehindAGlide`. |
| M4c | A restarted field keeps the line | **LEFT** | True, but the field key includes the hint text, so dropping the line on a "different" key could throw away a word the person glided into the same box. |
| M5 | The comparison ("shadow") of one glide is lost when the next glide starts, so its learning guard is skipped | **VERIFIED, fixed** | The last four comparisons are kept; a word confirmed while its comparison is still running is judged after it. Two tests. |
| M6 | Sentence start is not used; a missing word two back is read as a sentence start | **UNPROVEN** | Accuracy change without a lab number. |
| M7 | The quick first pass ignores context and uses another score scale than the final one | **UNPROVEN** | Needs a keep-size lab. |
| M8a | The habit file is written on the engine thread after every kept glide | **VERIFIED, fixed** | Writes go through the IO thread. |
| M8b | The first learned word writes the whole personal file | **LEFT** | True and small. |
| M8c | Queues are unbounded; a stale decode is not skipped | **UNPROVEN** | No measurement of a real backlog. |
| M9 | The shape-network gate ignores word length; a 700 ms cut-off instead of a ladder | **UNPROVEN** | Needs the gate lab. |
| M10 | Personal evidence counted up to three times | **UNPROVEN** | Needs the learning labs. |
| M11a | A failed engine set-up is never retried | **VERIFIED, fixed** | Retried up to three times. Test `aSetUpThatFailedSaysSoAndASecondOneCanSucceed`. |
| M11b | A shape-network failure (or running out of memory) loses the whole glide; only `Exception` is caught | **VERIFIED, fixed** | The network's opinion is dropped, the decoder's answer is kept, the network switches itself off and Diagnostics counts it; `OutOfMemoryError` is caught too. Test `aShapeNetworkThatRunsOutOfMemoryCostsOnlyItsOpinion`. |
| M11c | The crash guard is cleared at the first draw | **LEFT** | A design choice for the owner. |
| M11d | A shape-network load failure is permanent | **LEFT** | It is a fixed asset; a failure is not transient. |
| M12 | The language model is skipped for good after one low-memory check | **VERIFIED, fixed** | Tried again, at most three times. Test `aModelSkippedForMemoryIsTriedAgainAFewTimes`. The "no reserve for the network" part is UNPROVEN. |
| M13 | Drawing allocations; key geometry rebuilt before the size check; file reads in `prepare` | **UNPROVEN / fixed / fixed** | See G10; the key geometry is now built only when the size changed; file reads as G7. |
| M14a | A glide the app refused is still offered for swaps and learned | **VERIFIED, fixed** | `commitGlide` reports failure and the session drops the word. Test `aWordTheEditorRefusedIsNotLearnedOrOfferedForSwaps` fails without the fix. |
| M14b | A glided word always gets a trailing space | **LEFT** | Product behaviour for the owner. |
| M14c | The shape network drops capital letters, so "I'm" is scored as "m" and "I" as no letters | **VERIFIED, fixed (no change on real swipes)** | Test `aCapitalisedWordIsScoredOnAllItsLetters` fails without the fix; the real-swipe lab shows identical numbers (see "Lab"). |
| M14d | Non-QWERTY keys get the refined network weight | **LEFT** | True; the network only runs on QWERTY letter keys today. |
| M14e | Key width and height are taken from the last letter | **WRONG in effect** | All letter keys share one size on every shipped layout. |
| - | `cancelSuggest` has no caller | **TRUE, LEFT** | Dead but harmless. |

## Lab

Real-swipe lab (release workflow, `lab=true`, run 48706569760, 2026-12-11): the shipped decoder + shape network + common-word guard on FUTO swipe slices A and B (12 703 swipes, two donor sets), this branch against the engine code of 217a25431 (everything here except the capital-letter fix).

| | first choice | top 3 | wrong rare first choices (ln < -11) | two-letter words right |
|---|---|---|---|---|
| before | 94.40% | 97.11% | 92 | 97.3% |
| after | 94.40% | 97.11% | 92 | 97.3% |

Every printed line is identical. The shipped word list stores its words in lower case (the capital is put on later), so on this corpus no candidate reached the network with a capital: the fix changes nothing here and costs nothing. It only matters for a word that reaches the network with a capital letter, which is exactly the case the test covers. Kept, as a correctness fix with no measured accuracy change. The same run's app job compiled the app module and passed every engine and app test and lint.

## What was changed

One commit per fix on `claude/swoop-review-verdicts-r53`: decoder repeated work (G1/G11), network caching (G2), side erase (G3), habit copy and shadow list (G4a/b, M5), exact-path alternatives (G5), shape-network failure and out-of-memory (M11b), language model retry (M12), refused glide (M14a), file IO off the typing threads and set-up retry (G7, M8a, M11a, M13), capital letters in the shape network (M14c), glide context at its turn (M4a), paste and cursor in the line (M4b).

## What it does NOT do

- Nothing that changes ranking without a lab number: the running-minimum DP, the network approximations, the sentence-start model, the gates and margins are all listed above as UNPROVEN.
- Not run on the tablet or the phone. Speed gains were not measured on the device; the exactness checks only prove the answers did not change.
