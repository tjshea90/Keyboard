# R69: the audit report of the AI Hub work order (2026-12-31), as received. Base: claude/speed-profile 79099a3d, release alpha44.
What was built and what was skipped, with reasons and numbers: `research/R69-build.md`.

---- MERGED REPORT ----

I'll start with the server status and the first part of the bundle.

## Ledger: REPORT 1, Qwen4-Max
(Its 21 CLAIM lines are accounted for in section 9; this ledger holds what its report says besides.)

- R1-01 Learned summary parses the whole learned file on the UI thread when Settings opens | GlideHost.kt:65
- R1-02 Forget does not clear the `past` ring or `deletedJudged`, so an old glide might be re-learned | GlideSupport.kt:942
- R1-03 Wish: prediction and learning pipeline already extensive; labs exist in eval/ | eval/build.gradle.kts:31
- R1-04 Narrows its own settle() claim: the stale entry is normally dropped by the next own report | InputController.kt:1114
- R1-05 1500 ms lane watchdog may drop the first glide of a cold start behind the dictionary load | KeyboardPresenter.kt:736
- R1-06 Floating grip drag does two measure passes and a layout per move | KeyboardRoot.kt:532
- R1-07 Wish: the one provable prediction defect is the space-only context cut | KeyboardPresenter.kt:87
- R1-08 `sync-browser --status` says "identical" without checking the word-list and network pins | tools/sync-browser.sh:34
- R1-09 Workflow YAML check silently skips when PyYAML is missing | tools/test_handoff.sh:39
- R1-10 Probe's raw socket not closed when connect or createSocket throws | ConnectionProbe.kt:106
- R1-11 Speed profile writes CRC32 of the dex, ART may match on the header Adler32 | tools/SpeedProfile.java:217
- R1-12 Wish 1 slice A: keep the word before a comma or semicolon as context | InputController.kt:938
- R1-13 Wish 1 slice B: retrain the shape network at tablet key size (cloud GPU) | assets/glide
- R1-14 Wish 1 slice C: fine-tune on his own strokes (needs his training file) | GlideTeaching.kt
- R1-15 Wish 1: FUTO's two context-LM variants were never evaluated | research/R65
- R1-16 Wider keys would win back about 3 points; reviewer leaves it out as a layout change | research/R66
- R1-17 Wish 2: clean old wrongly learned words with LearningReview (needs his export) | core test sources
- R1-18 Wish 2: character-level personal model (PPM) for rare names, later, needs a lab run | new
- R1-19 Gate the context fix behind PredictionEval and R42RealTest before/after | core tests
- R1-20 Reviewer left out: shadow decode, parked helper threads, preview-thread model load are intended | GlideSupport.kt:572

## Ledger: REPORT 2, Claude Sonnet 5.5 (Google)
(1 CLAIM line in section 9.)

- R2-01 Did not read the Spanish rewrite tables and rules | Translation.kt:320-733
- R2-02 Read FriendlyTu, SafeReason and TranslateResult only in part | core/translate
- R2-03 Wish: TypingLog already records outcomes, UserDictionary holds added and blocked words | TypingLog.kt
- R2-04 Wish: corrections and the trigram model already feed the ranking; no blocking defect seen | GlideLearning.kt
- R2-05 Wish: touch capture is only the path; prediction must be judged elsewhere | KeysView.kt:1211
- R2-06 A glide over 4096 points loses its last points; reviewer proposes no fix | KeysView.kt:1212

## Ledger: REPORT 6, GPT 6.1 Sol free
(28 CLAIM lines in section 9.)

- R6-01 Compile helper waits for end of output before its 5 s limit starts | SpeedUp.java:192
- R6-02 Old Browser mirroring path does not refuse main/master; path is dormant | tools/sync-browser.sh:44

## Ledger: REPORT 7, DeepSeek4.1 flash max Alibaba
(20 CLAIM lines in section 9.)

- R7-01 Unknown how many recorded coordinates are fractional | GlidePractice.kt:70
- R7-02 Correction to an earlier agent: the four settings files are present and were read | SettingsUi.kt:1
- R7-03 "Try it" keyboard always has glide on, whatever the Glide switch says | SetupActivity.kt:218
- R7-04 Comma/newline context fix must be measured before it is kept | InputController.kt:939
- R7-05 serialize() holds the model's lock while the UI thread may want it | PersonalModel.kt:337
- R7-06 Fresh start waits for the disk queue only, not the engine's queued save | FreshStart.kt:63
- R7-07 Personal start-word share must be measured in the lab first | GlideDecoder.kt:1114
- R7-08 The wish has no implementation in tools/ | tools/build.gradle.kts:37
- R7-09 Wish 1 step 1: give the glide decoder his own sentence-start words | GlideDecoder.kt:1114
- R7-10 Wish 1 step 2: lab sweep of the pair/triple trust thresholds and a two-sighting gate | PersonalModel.kt:357
- R7-11 Wish 1 step 3: pruned large language model, memory-mapped | ContextModel.kt
- R7-12 Wish 1 step 4: per-user refit of the FUTO decoder's last layer (needs his data) | FutoDecoder.kt
- R7-13 Wish 2 b: the last typed word is lost when the app's own Send button takes the text | TypingLearner.kt:147
- R7-14 Wish 2 c: no lab arm measures half-tapping, half-gliding | R65PersonLab.kt:83

## Ledger: REPORT 8, Muse
(32 CLAIM lines in section 9, which also cover its F1-F19 and O1-O13.)

- R8-01 Coverage gap: build, CI, signing and translate transport not audited | whole tree
- R8-02 Typing-check diary records the same address fragments when on | TypingLearner.kt:149
- R8-03 Save queue is unbounded and holds about 1 MB strings when the disk is slow | Io.kt:11
- R8-04 `clipLabel` regex runs on every suggestion refresh at a word start | KeyboardPresenter.kt:655
- R8-05 Settings object built three times per keyboard show | KeysService.kt:176
- R8-06 Recorded-clip stamp read from preferences on every capture | ClipboardHost.kt:127
- R8-07 Wish 1 step 4: fit the final score constants jointly, offline | ShapeRescorer.kt
- R8-08 Wish 1 step 5: smarter gate for asking the shape network, lab first | ShapeRescorer.kt:48
- R8-09 Wish 1 step 6: word-list beam search from the network's output | new CtcBeam.kt
- R8-10 Wish 1: acceptance bar for any ranking change (+0.30 points, no arm down over 0.10) | labs
- R8-11 Wish 2: typed known-rare slips teach at full weight, kept rare glides do not | TypingLearner.kt:166
- R8-12 Wish 2: two-letter and apostrophe own words can never be glided | GlideSupport.kt:203
- R8-13 Wish 2: pairs cross line breaks, and are lost after punctuation | InputController.kt:938
- R8-14 Wish 2: replaced auto-fix leaves the typed-to-fix correction standing | TypingLearner.kt:141
- R8-15 Wish 2: seed training drills from the typing check's problem words | GlideTraining.kt
- R8-16 Wish 2: evaluation design with a synthetic personal vocabulary | R65PersonLab.kt
- R8-17 Left out by reviewer: erase does not clear Android's own clipboard (by design) | ClipboardHost.kt:93
- R8-18 Left out by reviewer: endBatch lowers its depth before the call | InputController.kt:1074
- R8-19 Left out by reviewer: crash guard's small disk use on the main thread | KeysService.kt:31
- R8-20 Left out by reviewer: broadcast answer waits on the shared disk thread | CopiesReceiver.kt
- R8-21 Left out by reviewer: a sensitive copy stays in memory after its chip expires | ClipboardHost.kt:110
- R8-22 Left out by reviewer: shadow decode may delay the next glide | GlideSupport.kt:571
- R8-23 Left out by reviewer: unbuffered touch dispatch, trail decimation | KeysView.kt:891
- R8-24 Left out by reviewer: wall-clock decay, non-ASCII words, wider completion pool | PersonalModel.kt

## Ledger: REPORT 14, Gemini Helium free
- R14-01 No finding: 11 files of the top folder and core/input read, nothing worth changing | top folder

## Ledger: REPORT 15, Qwen3.8 Flash free
(9 CLAIM lines in section 9.)

- R15-01 24-byte input events would desync on a 32-bit emulator image | tools/sim/swoopdrive.py:64
- R15-02 pyarrow returning dicts was reasoned, not run | tools/glide/fetch_soda.py:51

Reports 3, 4, 5, 9, 10, 11, 12 and 13 stopped with 0 characters: nothing to list. Every report has been passed over once.

CHECKED: C20, C22 | keep, not reproduced on the emulator (my taps missed the keys) | InputController.kt:581,604,638, KeyboardPresenter.kt:605 | a form that starts small gets a capital: "IPhone"

BLUEPRINT

# 1. Summary

The app is well built. No crash was found that a person would meet in normal use. The round found:
- small places where typed or learned things get lost
- one confirmed prediction fault: the word before a comma or a new line is handled wrongly
- gaps in the scripts that guard the public repository

| Count | Number |
|---|---|
| Reports with text | 7 of 15 (1, 2, 6, 7, 8, 14, 15); the other 8 are empty |
| Claims read | 100 (C1 to C100) |
| Extra ledger items read | 71 |
| Claims used in a fix | 59 |
| Claims merged into another claim | 8 |
| Claims rejected | 33 |
| Fix items | 35 (F1 to F35) |

**What I tested**
- I used `vps status`, then `vps emu start go` (**the tablet match**: Android 10 Go, 600x1024) with swoop-0.7.0-alpha44, and `launch`, `ui`, `tap`, `perf`, `crashes`, `stop`.
- Confirmed: after "yes " the first suggestion is "I". After "yes, " it is an unrelated recent word ("hello"). The comma makes the keyboard forget the word before it (F22).
- `perf`, one run: cold start 1,743 ms, memory 31 MB. The crash list held only the emulator's own start-up abort, nothing from Swoop.
- `shot` saved a picture, but I was not allowed to open it. I read the typed text from `ui`, so I never saw the strip itself.

**What I did not test**
- Builds and unit tests: my mode is read only. Everything else below comes from reading the code.
- The squeezed keyboard (F14, F15): `vps emu` has no drag or two-finger command.
- "IPhone" (F4): my taps missed the keys.

**Order of work**
1. F32 to F34, because the scripts protect the repository while you work.
2. F1 to F19, then F20 and F21.
3. F26 to F30 (learning), then F22 to F24 (prediction), each behind its number check.
4. F25 and F31, the lab rounds. Only an arm that passes its bar is shipped.
5. F35, then one new release by the repository's release order.

# 2. The owner's wishes

**W1. "Investigate if the keyboard glide typing word prediction can be improved": yes. Status: FIRST SLICE (F5, F22, F23, F24, F25).**

Why it would work:
- The glide search weighs the shape of the stroke against how likely the word is after the words before it. That second half is missing after every comma, and wrong after a new line (F5, F22).
- The keyboard learns which words he starts sentences with, but the glide search never reads that table (F23).
- The live guess skips the last safety rule, so the strip can change at the lift (F24).
- The shape network only sees the 40 best words of 200. Nobody has measured how often the right word sits at place 41 to 200. F25 measures it first, then tries wider pools.

What is left, and what it needs:
- Tuning on his own hand (R1-14, R1-17, R7-12): his Glide training file, attached to a chat and never committed.
- A second word source built from the network's own output, and joint tuning of the score weights: only if F25 shows the right word is often missing from the 200.
- Wider keys (R1-16): a layout change, off this round.

**W2. "Investigate if the keyboard glide typing word prediction learning from actual typed words by the user can be improved": yes. Status: FIRST SLICE (F13, F26, F27, F28, F29, F30, F31).**

Why it would work: typed words already feed the same memory the glides use. Lessons are lost or spoiled in these places:
- A tapped word followed by a glide is never learned (F26).
- The last typed word is lost when Send empties the box (F27).
- A word of his own stays at "used once" for ever (F29).
- Pieces of web and e-mail addresses are learned as words, while typed searches in the Kestrel address box are not learned (F30).
- A learned fix can be blocked by an older, weaker offer of the same word (F28).
- The newest glide is not saved when the keyboard hides (F13).

What is left, and what it needs: weighing typed rare words more carefully, and taking a wrong fix back completely. Both are arms in F31 and need its numbers.

# 3. The hardware and operating system

HARDWARE AND OPERATING SYSTEM (read this first)
This app runs on one specific device. ALL code must be optimized for exactly this hardware and operating system. Judge every finding and every fix against it, and never propose anything that will not run well on it. These facts were measured on the tablet itself; if you have the `vps` command, `vps tablet` prints the full spec (codecs, sensors, WebView, settings screens, measured timings).
- Device: Alps 711 tablet (Build.MODEL "711", Build.DEVICE tb8168p1_bsp). Not rooted, bootloader locked, one user only.
- Processor: MediaTek MT8168B, four small Cortex-A53 cores at 850 to 2001 MHz on one shared clock (one busy thread speeds up and drains all four; there are no big cores). 32-bit only: native code must include armeabi-v7a, arm64-v8a cannot load. Keep heavy work to 2 or 3 threads.
- Graphics: Mali-G52 with ONE core (the driver's name says "MC2"; ignore it). OpenGL ES 3.2, ASTC textures. Do not use Vulkan. Keep overdraw low; no full-screen blur, large shadows or stacked transparency.
- Memory: 2 GB RAM (1.91 GiB visible, about 1 GB available), low-RAM Android Go device. Java heap limit 128 MB; do not use largeHeap. Background apps are killed early: save state early, free caches in onTrimMemory().
- Storage: 32 GB eMMC, about 90% full, slow when writing. Bound every cache and database, batch writes, no disk work on the main thread.
- Operating system: Android 10 Go edition, API level 29 exactly, security patch July 5, 2021, kernel 4.14.141. Guard anything newer (no dynamic colour, RenderEffect, platform splash screen, predictive back, runtime notification permission).
- Screen: 600x1024 px at 170 dpi, 7.2 inch, used upright: 564x891 dp between the bars (600x947 px), three-button navigation bar. sw600dp resources never apply; decide layouts from the window width. Font scale 1.2: text must fit at 1.2 and survive 1.3. mdpi or vector images.
- Refresh rate: 65.3 Hz, so a frame has 15.3 ms, not 16.7. Never hard-code 60 Hz. Animator scales are sometimes 0: never make logic wait for an animation.
- Not available: drawing over other apps, notification listeners, picture-in-picture, split screen, pinned shortcuts, Google Play services (no FCM, Play Billing, Play Integrity, GMS location or downloadable fonts), NFC, cellular, app widgets (not declared). Nothing may depend on them.
- Sensors: only the accelerometer sends data. Gyroscope, compass, light, proximity and every fused sensor are listed but were silent in a test, and hasSystemFeature() wrongly claims them and a front camera. Check that real events arrive before showing such a feature.
- Camera: one rear 2 MP camera, fixed focus, no flash, sensor orientation 270 degrees. Location is GPS only.
- WebView: Chromium 74 (2019) and it will not be updated. `?.` and `??` are syntax errors that stop the whole script; no flexbox gap, aspect-ratio, clamp(), :has() or prefers-color-scheme. Build web code for chrome74; prefer native screens.
- Video: H.264, HEVC and VP9 in hardware, 8-bit only, best at 480p to 720p (1080p30 at most). No AV1, 10-bit, HDR, Dolby or DTS. One video at a time.
- The owner's setup: his launcher (com.tj.launcher) and LinkMeter always run as accessibility services, so every screen update costs extra CPU: no per-second or per-frame text changes over large areas. His keyboard is Swoop (app.swoop.keyboard). Battery saver goes on and off often; the VPN drops when the screen goes off.
- Targets: installed size under 40 MB, memory (PSS) 90 MB or less (games 150), cold start far under 5 s, frames under 15.3 ms (a tuned app here already has a median of 11 ms). R8 and a baseline profile in the release build. No polling, wake locks or services off screen unless the owner asked for them.
- Not known, so do not guess: the true battery capacity (read the percentage only), the real top graphics clock, whether FM radio works, and whether the silent sensors ever work.

# 4. The fix list

Paths: `core/` = core/src/main/kotlin/app/kestrel/core, `ime/` = ime/src/main/kotlin/app/swoop/keyboard. Reviewer names: Qwen = report 1, Sonnet = 2, GPT = 6, DeepSeek = 7, Muse = 8, Flash = 15. Unless an item says otherwise, its cost is nothing in size, speed and memory.

## A. Bugs, crashes, security and data problems

**F1. A fix taken back in the strip stays taken back**
- From: Qwen (C18, C24). Checked: core/input/editor/InputController.kt:676-692.
- Now: `undoCorrection` sets only `revertedCorrection`. Backspace (line 456) also sets `keepAsTyped`. So the same word can be auto-fixed again as it is finished.
- Change: right after `revertedCorrection = fix` add `keepAsTyped = fix.typed`.
- Risk: none new; it is what Backspace already does.
- Test: InputControllerTest: fix, undo from the strip, type a space; the typed word stays.
- SIZE: simple

**F2. Erasing a glided word uses the guarded edit batch**
- From: Muse (C17), agreed by Sonnet. Checked: InputController.kt:487-494; `recover()` at 1106 closes only counted batches.
- Now: raw `ed.beginBatch()` / `ed.endBatch()`. If the delete fails with an error, the app's text box can stay frozen in an open batch.
- Change: `val s0 = selStart; val e0 = selEnd; beginBatch(); val ok = ed.deleteSurrounding(n, 0); if (ok) { before = before.dropLast(n); moveSel(-n) }; endBatch(s0, e0); lastGlide = null; if (!ok) { resync(); return }`, then the lines that follow today, without repeating the two that moved up. `n = g.text.length`.
- Risk: the selection report must still count as ours. Every other edit in the file uses this same form.
- Test: glide then Backspace; and an editor stub that throws in `deleteSurrounding`, then `recover()`: batch depth is 0.
- SIZE: simple

**F3. The automatic fix reads the word after settling, not before**
- From: DeepSeek (R7-15). Checked: InputController.kt:694-703.
- Now: `typed = composing` is read, then `settle()` may end that word, and the old value is still used to cut the text.
- Change: call `settle()` as the first line, then read `typed`. The null check stays and types only the boundary.
- Risk: when nothing had to settle, the result is the same.
- Test: a composing word that `settle()` ends, then `typeCorrected`: only the boundary is added and no letters are lost.
- SIZE: simple

**F4. "iPhone" is no longer written "IPhone"**
- From: Qwen (C20, C22). Checked: InputController.kt:581, 604, 638, 699; ime/KeyboardPresenter.kt:605.
- Now: at a sentence start the first letter is made a capital even when the word has its own capitals.
- Change:
  - Add `fun withCapital(w: String) = if (w.any { it.isUpperCase() }) w else w.replaceFirstChar { it.uppercase() }` to the controller's companion object.
  - Use it in the ONCE branches at 581, 604 and 638, for `fix` at 699, and for the strip words at KeyboardPresenter 605.
  - The capitals-lock branches stay `uppercase()`.
- Risk: only words that already hold a capital change.
- Test: "iPhone", "eBay" and "hello" at a sentence start: glided, swapped, picked and auto-fixed. Expect "iPhone", "eBay", "Hello".
- SIZE: hard

**F5. A new line ends the context of the words before it** (also W1, W2)
- From: Qwen (C19, C23, C26), DeepSeek (C25), Muse. Checked: InputController.kt:856-860, 938-944.
- Now: both functions split on spaces only. After "hello" and Enter, "hello" still counts as the word before. "hello⏎world " gives no context at all. A lone apostrophe counts as a word.
- Change: one private helper `lastWords(text)` that both functions use:
  1. Take `afterPaste(text)`, then only what stands after the last `'\n'`. If that is blank, return no words.
  2. Walk back from the end over any white space (space, tab, non-breaking space) to find the last two pieces. Do not use a regular expression.
  3. For each piece keep today's rules (opening marks removed, at most 24 long, letters and apostrophes only), and also ask for at least one letter.
  4. `. ! ?` still end the context, as now.
- Both functions must agree, because GlideSession.kt:318 compares their answers.
- Risk: the first word of a new line now counts as a sentence start. That is what `atSentenceStart` was made for.
- Test: "hello⏎" gives none. "hello⏎world " gives "world". "a  b " with two spaces gives (a, b). "' " gives none. PredictionYardstickTest stays level.
- SIZE: hard

**F6. A failed save of the learned words is tried again**
- From: Muse (C16), GPT (C6). Qwen and DeepSeek agree. Checked: core/input/glide/GlideSupport.kt:934-939; ime/GlideHost.kt:39, 175-183.
- Now: the "changed" mark is cleared before the write is even queued, and a failed write (full disk) is swallowed. The lessons of that save are lost if the process then ends.
- Change:
  1. `writeAtomically` returns Boolean and deletes a half-written `.tmp` when it fails.
  2. For the personal file: `io.execute { if (!writeAtomically(personalFile, text)) engine.personalSaveFailed() }`.
  3. New in GlideTyping: `fun personalSaveFailed() { executor.execute { personalDirty = true } }`.
- Risk: no loop, because the retry waits for the next lesson or the next hide. After a Forget the retry writes the empty table again, which is harmless.
- Test: a target folder that cannot be written, then one that can: the second `saveLearned()` writes everything.
- SIZE: hard

**F7. An import counts as done only when it is saved**
- From: GPT, Muse (C7). Qwen agrees. Checked: ime/KeyboardFlow.kt:104-108; ReceiveLearnedActivity.kt:29.
- Now: after "Yes" the screen that received the file closes at once, while the import is still queued. If Android then ends the process, the import is lost without a word.
- Change: call `done()` at once only for "No". For "Yes" hand `done` to `importNow`, and call it after the engine's answer through `Io.exec { Io.ui { done() } }`, so it runs behind the queued writes. Call it in the failure path too.
- Risk: the screen stays a moment longer. It must always close, so every path calls `done` exactly once.
- Test: a good file, a bad file and an engine error: `done` comes once each, and after the files exist.
- SIZE: hard

**F8. "Forget what I learned" keeps the dictionary and drops the rest**
- From: GPT (C34), Qwen (R1-02). Checked: GlideSupport.kt:942-956, 373.
- Now: `userLex = null` also removes the words he added in My dictionary from the glides, until something rebuilds the list. The last 12 glides stay in `past`, so a late lesson can bring forgotten data back.
- Change: in `forgetAll` also clear `past`, `deletedJudged` and `shadows`. After `done()` has cleared the own words, call `ensureDictionary()` and then `rebuildUserLexicon()`.
- Risk: the order matters. The rebuild must come after `done()`, or the old own words return.
- Test: add "zorblax" to the dictionary, forget, glide it: still found. Own words are gone. A late correction after Forget teaches nothing.
- SIZE: hard

**F9. Copied text: nothing lost, nothing kept too long, no false "just copied"**
- From: GPT (C4, C33), Muse (C50, R8-06); better fix for C4 from Qwen. Checked: ime/ClipboardHost.kt:48-66, 93-99, 127, 139-148, 156-163; core/clipboard/ClipboardStore.kt:56-73.
- Now:
  - (a) A copy is marked as recorded before it is saved, so a failed save loses it for good.
  - (b) Copies older than an hour leave the list, but stay in `clipboard.txt` until some later change.
  - (c) A copy older than a day is reported as made now.
- Change:
  1. Keep `recorded` in memory (read once in `preload`, or at first use). Lines 127, 141 and 142 use only that.
  2. `save()` takes the stamp with the text. Its Io task writes the stamp to the preferences only after the rename worked.
  3. `eraseAll` writes the stamp too, so an erased copy cannot come back.
  4. `ClipboardStore.load` returns how many entries it dropped. `applyLoad` saves when that is above 0.
  5. New `tidy()`: `if (loaded && store.version != savedVersion) save()`, called in KeysService `onWindowHidden`. Set `savedVersion` in `save()`, `eraseAll` and `applyLoad`.
  6. `copyTime`: before the last `return n` add `if (stamp in 1_500_000_000_000L..n) return stamp`.
- Risk: a card he deleted must not return: the stamp stays in memory, and deleting saves it. A since-boot time can never reach that number.
- Cost: at most one extra write of a few KB when the keyboard hides after something expired.
- Test: ClipboardHostTest: failed save then restart brings the copy back; delete then reopen does not; the file is empty after expiry and hide; a copy three days old is not offered.
- SIZE: hard

**F10. The clipboard panel pastes the card that was pressed, at the right text size**
- From: GPT (C5, agreed by Sonnet), Qwen (C66). Checked: ime/ClipboardPanel.kt:63, 124, 194, 208, 250-254.
- Now: the pressed card is remembered by its place. If something is copied while the finger is down, another card's text is pasted. And while a Pin/Delete menu is open, the cards after it are drawn with letters of size 15 in a layout made for 14.
- Change:
  - Keep `pressedText` (the card's text) at touch down. In `release` and in `longPress` go on only when `cards[i].item.text == pressedText`. Clear it on lift, cancel, `close()` and `forget()`.
  - In `onDraw`, just before `card.layout.draw(c)`, set `tp.textSize = dp(14f); tp.typeface = Typeface.DEFAULT`.
- Risk: none for normal taps. The cards keep the size they have when no menu is open.
- Test: down, add a copy, refresh, draw, up: nothing is pasted.
- SIZE: simple

**F11. Double space and double Shift use the time of the touch**
- From: GPT (C9), agreed by DeepSeek. Checked: ime/KeyboardPresenter.kt:397-428.
- Now: keys wait in line behind a glide that is still being read, and the clock is read when the line moves on. Two slow spaces can then become ". ".
- Change: in `onKey` and `onShiftLock` read `val at = clock()` before `inOrder`, pass it to `handleKey(key, at)`, and use `at` in place of each `clock()` there (space check, Shift `now`, `lastSpaceAt`).
- Risk: with no glide waiting, both times are the same.
- Test: hold the engine's answer, press space twice 2 s apart, let the answer in: no full stop. Twice within the limit: full stop.
- SIZE: hard

**F12. Translation no longer switches itself off while he types**
- From: GPT (C10), agreed by Qwen. Checked: KeyboardPresenter.kt:375, 210; core translate/TranslateFlow.kt:166.
- Now: only changes made by the app or the cursor refresh the ten-minute timer. His own typing does not.
- Change: add to TranslateFlow `fun typed(now: Long): Boolean { if (!isOn()) return false; if (tick(now)) return true; lastActive = now; return false }`, using the class's own names. Call it after a letter, Backspace, a paste, a strip pick and a glide that went in. When it returns true, switch off with the message used today. Do not call it for Enter.
- Risk: after ten quiet minutes it must still switch off. `tick` is asked first, so it does.
- Test: type once a minute for 15 minutes: still on. Wait 11 minutes, then type: off, with the message.
- SIZE: hard

**F13. The newest glide is saved when the keyboard hides** (also W2)
- From: GPT (C40). Checked: KeyboardPresenter.kt:369; core/input/glide/GlideSession.kt:145, 299-303, 386-393; ime/KeysService.kt:189-191.
- Now: `saveLearned()` hands over only confirmed words. The last glide waits for a next word that never comes, and is lost when Android ends the process.
- Change: in `saveLearned()` replace `session.learnWaiting()` by `session.finish()`.
- Risk: it runs twice (view finished, window hidden), and `finish()` does nothing the second time. It does not touch the app's text. If he comes back and swaps that word, the swap still works but teaches as a new choice.
- Test: glide one word, `saveLearned()`, new engine from the file: the word is known. Call it twice: counted once.
- SIZE: hard

**F14. A pinch on the bar is not undone by the second finger**
- From: GPT (C38). Checked: ime/KeyboardRoot.kt:158-170, 200-206.
- Now: when the first finger lifts, the pinch is stored and the state is reset. The other finger's lift then counts as a tap, and in the middle of the bar it presses "Full size".
- Change: in the `mode == 3` branch set `mode = 5` instead of 0 on ACTION_POINTER_UP (0 stays for UP and CANCEL). After the block that starts a pinch add `if (mode == 5) return true`. ACTION_DOWN already sets `mode = 0`.
- Risk: a second pinch in the same touch still works, because that check comes first.
- Test: two-finger test with the remaining finger over the pill: the width stays as pinched and is saved once.
- SIZE: simple

**F15. The margin beside a squeezed keyboard really takes touches**
- From: GPT, DeepSeek (C39). Checked: KeyboardRoot.kt:483-488, 622-627; KeysService.kt:130-135.
- Now: touches up to 36 dp beside the keys are meant to belong to the edge keys, but the window tells Android that only the panel takes touches. So they go to the app behind.
- Change: in `touchRegion()`, when docked, squeezed, not previewing, not `previewOnly`, and `keys.width > 0`, add two rectangles from `p.top + grip.height` to `p.bottom`: `max(0, p.left - m)..p.left` and `p.right..min(width, p.right + m)`, with `m = EDGE_MARGIN_DP * d`. Let `inKeyMargin` use the same two rectangles.
- Risk: the strips are painted in the keyboard's colour, so no part of the app is seen there. KeyboardRootTest.kt:280 expects x = 10 to belong to the app; it must still hold for a panel standing further away than the margin.
- Test: that test, plus one point inside each margin. On the tablet: squeeze, start a glide just left of "a".
- SIZE: hard

**F16. A second finger no longer triggers the first finger's hold on the strip**
- From: Muse (C83). Checked: ime/KeysView.kt:228-231, 1048-1065, 1205.
- Now: `pressDown` stops the key timers but not `stripHold` and `spaceHold`. Two quick touches on the strip can open the "remove this word" question too early.
- Change: in the first line of `pressDown` add `handler.removeCallbacks(stripHold); handler.removeCallbacks(spaceHold)`.
- Risk: none; both are started again further down for the new finger.
- Test: finger one on a box, finger two on another at 300 ms: the hold fires a full hold time after the second.
- SIZE: simple

**F17. Boxes that ask for plain keys get letters at once**
- From: Muse (C48). Checked: ime/FieldInfos.kt:17-32; core/input/editor/FieldInfo.kt:44.
- Now: a box with no input type (terminals, some games) is treated as normal text, so letters are held back as an unfinished word.
- Change: in the last `else` branch: `else -> { if (cls == 0) noSuggestions = true; FieldKind.TEXT }`.
- Risk: glides and the strip still work; only the held-back word goes.
- Test: InputConnectionBridgeTest: input type 0 gives `noSuggestions` true and `composingAllowed` false; class text unchanged.
- SIZE: simple

**F18. Four small guards for odd input**
- From: Qwen and Muse (C72), Sonnet (C73), DeepSeek (C75, C76). Checked: core/input/glide/ PersonalModel.kt:224, EmailBook.kt:53-59, GlideSupport.kt:547, JudgeTrust.kt:79.
- Now and change:
  - PersonalModel 224: corrections of equal weight at the limit are all kept, so the table grows past its cap. Use `<=` instead of `<`.
  - EmailBook 59: the place of "@" is taken from the lower-case copy and used on the original, which fails for letters such as "İ". Use `raw.indexOf('@')` for the cut.
  - GlideSupport 547: when the shape network fails, that one glide skips the learned weights. Both catches use `cleaned(tr.judge(cands, null, 0f), 5)`, as line 532 does.
  - JudgeTrust 79: also refuse `lessons.isNaN()`.
- Risk: with `<=` a tie can drop a few more corrections than needed, all of the lowest weight.
- Test: one unit test each: tied import, "İİ@", a network that throws, "j 1 1 NaN 0".
- SIZE: simple

**F19. The connection test closes its socket and has one rule for limits**
- From: DeepSeek (C81, C82), Qwen (R1-10). Checked: ime/translate/ConnectionProbe.kt:68, 106-113; AndroidLimits.kt:21.
- Change: `val blocksNetwork = f.limits` (the same terms). Put the connect and handshake inside `try { … } finally { try { raw.close() } catch (_: Exception) { } }`.
- Risk: closing a closed socket does nothing. The text on the screen stays the same.
- Test: ConnectionProbeTest stays green.
- SIZE: simple

## B. Slow or wasteful code and memory

**F20. The learned words are written once a minute while typing, not every ten seconds**
- From: Muse (C60), DeepSeek (R7-05). Checked: GlideSupport.kt:1047 and its seven uses; PersonalModel.kt:140, 337.
- Now: while he types, the whole table (about half a megabyte at his size, my estimate) is written every 10 s. While the text is made, the table is locked, and the screen's thread needs that lock for capitals (KeyboardPresenter 807).
- Change: `SAVE_EVERY_MS = 60_000L`. Saving when the keyboard hides or the box is left stays as it is.
- Do it after F6 and F13.
- Risk: a crash in the middle of typing can now lose up to a minute of lessons instead of ten seconds.
- Gain: about a sixth of the writes and lock waits. Not measured on the tablet.
- Test: lessons for 59 s cause one write (the first), hiding causes another.
- SIZE: hard

**F21. Saving a Glide training file no longer formats numbers the slow way**
- From: DeepSeek (C42, C79). Checked: core/input/glide/GlidePractice.kt:70, 84; ime/TrainingActivity.kt:321; PracticeActivity.kt.
- Now: every touch point with a fraction calls `String.format` twice, on the screen's thread. A full training holds tens of thousands of points.
- Change: in PersonalModel's companion add `internal fun f1(v: Float): String = fixed(v, 10L, "%.1f")`. In `fmt` use it for the fractional case.
- Risk: the text must be the same to the letter. `fixed` already sends negative and huge values to `String.format`.
- Test: extend FixedFormatTest with f1 against `String.format(Locale.ROOT, "%.1f", v)` for 100,000 values, including x.x5 and negatives.
- SIZE: simple

## C. GUI and design improvements

Empty this round, as ordered.

## D. New features and feature improvements (the owner's wishes)

**Bar for every item marked "number check":** run the named tests before and after, on the same machine. Keep the change only if the overall score is level or better, no group drops by more than 0.10 points, and "right word changed" in PredictionYardstickTest stays 0. If it misses the bar, take the change out, write the numbers into `research/`, and release without it.

**F22 (W1, W2). A comma no longer wipes the word before it**
- From: Qwen (C65, R1-12), DeepSeek (C25), Muse (R8-13). Checked: InputController.kt:940. Confirmed on the tablet match, see section 1. The comma is also listed as open in research/LEARNING_RESULTS.md:59-60.
- Now: "hello, " has no word before it, because the piece holds a comma. Glides, suggestions and learned pairs all lose their context.
- Change: in F5's helper remove trailing `,` and `;` from a piece before the letter check.
- Why it works: "yes, I", "but, you" and "hi, how" are pairs the language model and his own pairs already know.
- Risk: some pairs across a comma are weaker. The number check decides.
- Number check: PredictionYardstickTest, PredictionEval, and the running-text glides of RealSwipeEval.
- Test: "hello, " gives (null, hello); "a, b" gives (a, b); "hello. " gives none. On the tablet: "yes, " offers what "yes " offers.
- SIZE: hard

**F23 (W1). The glide search knows the words he starts sentences with**
- From: DeepSeek (R7-09). Checked: core/input/glide/GlideDecoder.kt:1114-1116; PersonalModel.kt:154-169.
- Now: his sentence starts are learned and used by the strip, but the glide search uses only the shipped model's starts.
- Change:
  1. PersonalModel: `@Synchronized fun startShare(word: String): Float`: 0 when `startTotal <= 0`, else `startTotal / (startTotal + START_HALF) * (starts[ctx(word)] ?: 0) / startTotal`.
  2. In the `atStart` branch, only when the personal model takes part: with `s = startShare(word)` and `s > 0`, set `pu = (1 - MY_START_MIX) * pu + MY_START_MIX * s`, `MY_START_MIX = 0.15`.
- Why it works: people begin with a small set of words, and at a sentence start there is no word before to help.
- Risk: with nothing learned the result is the same to the bit. The existing cap on learned influence still applies.
- Cost: one table look-up per candidate, only at a sentence start.
- Number check: the R66 start arms, `REAL_SWIPES=1` as in research/R24-glide-next.md, and R65PersonLab.
- SIZE: hard

**F24 (W1). The live guess follows the same rule as the final word**
- From: Muse (C88). Checked: GlideSupport.kt:670-692 (preview), 535-571 (final).
- Now: the final word passes CommonGuard (a rare word gives way to a common one that fits about as well). The live guess does not, so the strip can show one word and the text gets another.
- Change: in `preview` use `cleaned(…, 5)`, apply CommonGuard exactly as the final path does, then `.take(3)`. Leave CorrectionLift out: it needs the network's answer.
- Cost: one pass over five words per live guess.
- Number check: over the real swipes, how often the last live guess equals the final word. It must rise. The final words must not change at all.
- SIZE: hard

**F25 (W1). Measure where the right word gets lost, then try four changes**
- From: Muse (C56, C57, C87, R8-10), DeepSeek (R7-10). Checked: GlideSupport.kt:535, 554, SHAPE_POOL at 1060; GlideDecoder.kt:631.
- Now: 200 words survive the quick pass, the shape network sees 40 plus 4, and the fix of the word before sees 5.
- Change, test code first (core/src/test, R65HandLab):
  1. Add to its rows how often the wanted word is among the first 40, 80 and 200.
  2. Arm A: SHAPE_POOL 80 and 120. Only worth running if "among 200" beats "among 40" by at least 0.5 points.
  3. Arm B: add up to 24 likely next words to the 200, using the same end and length checks as remembered shapes. Only if words are missing from the 200.
  4. Arm C: keep 12 words instead of 5 for the fix of the word before.
  5. Arm D: the limits that decide when the network is asked, in small steps.
- Bar for an arm to ship: at least +0.30 points overall on hands not used for tuning, no group down more than 0.10, top three not worse, rare-for-common mistakes not up, decode time up less than 5 %.
- Why it works: it spends effort only where the numbers show the right word is dropped.
- Risk: a wider pool costs network time on the A53 cores; the time limit guards that. With no arm shipped, the app does not change.
- Test: run the arms as separate Gradle test runs, and write the table into `research/` either way.
- SIZE: hard

**F26 (W2). A tapped word that is followed by a glide is learned**
- From: GPT (C37). Checked: KeyboardPresenter.kt:732-745; InputController.kt:574-586 (`commitGlide` ends the word); TypingLearner.kt:149-171.
- Now: a word is learned when a space, a mark or Enter ends it. When a glide ends it, nobody tells the learner.
- Change:
  1. TypingLearner: split the lesson part out of `finishWord`. `fun beforeGlide(): Snap?` returns the typed word, its two words before, its place, whether it starts a sentence, and its case. It returns null when learning is off, or when the word was not typed key by key.
  2. `fun glideEnded(s: Snap)` gives the normal lesson with weight 1 and sets `last`.
  3. In `step.action`, take the snapshot before `session.onDecoded`. Call `glideEnded` only when `controller.lastGlide != null` afterwards.
  4. Skip it when the strip held an automatic fix for that word: it is probably a typing slip.
- Why it works: mixing taps and glides is how people write names and short words. Today those lessons are thrown away.
- Risk: learning a word twice. The glide path clears the typed word, so no later key can finish it again.
- Test: tap "zorblax", glide "is": learned once, with its pair. An empty glide answer, a password box and a pasted word: nothing learned.
- SIZE: hard

**F27 (W2). The last typed word is learned when Send empties the box**
- From: DeepSeek (R7-13). Checked: KeyboardPresenter.kt:375; InputController.kt:211-226.
- Now: when he taps the app's own Send button, the box empties. The report counts as foreign and `settle()` drops the unfinished word.
- Change: in the controller's foreign-report branch, before it clears its state, keep the typed word and its two words before in `lostWord`, but only when the box is now empty. In the presenter, before `learner.settle()`, give a weight-1 lesson when all of these hold: the box kind is TEXT, learning is allowed, the word has 2 or more letters and `engine.knows(word)`. No sentence start, no case lesson. Then clear `lostWord`.
- Why it works: every chat message has a last word, so this is one lost lesson per message.
- Risk: a box cleared by a Cancel button teaches one known word once. That is small and allowed.
- Test: type "see you soon", report an empty box: "soon" is learned once. Unknown word, search box, private tab: nothing.
- SIZE: hard

**F28 (W2). A learned fix is not blocked by an older offer of the same word**
- From: Muse (C53). Checked: core/input/glide/Suggester.kt:41, 53-58, 125.
- Now: when the same word is offered twice and the second score is better, only the score is taken. The marks "this is a fix" and its bonus stay from the first offer.
- Change: make `fix` and `bonus` in `Cand` `var`. In the winning branch: `old.score = score; old.fix = old.fix || fix; old.bonus = maxOf(old.bonus, bonus)`.
- Risk: more automatic fixes than today, which is why it has the number check.
- Number check: PredictionYardstickTest with "right word changed" at 0, and SuggesterLearningTest.
- SIZE: simple

**F29 (W2). His own words grow with use, and survive an export**
- From: DeepSeek, Muse (C47); GPT, DeepSeek (C8, C43); DeepSeek (C14, C77); Sonnet agrees on C8 and C14. Checked: GlideSupport.kt:166-197, 736-757, 918; core/input/glide/LearnedExport.kt:33, 65, 93; GlideHost.kt:142.
- Now: a word is added once and its count never rises, so a name used daily counts like one used twice. When the list is full, the oldest go, not the least used. An export writes up to 1,400 own words, the import reads 800 and then calls the file cut off. An import never raises a count.
- Change:
  1. UserWords: constant `MAX_COUNT = 1000`, and `add` clamps to it. New `sub(word, n)` lowers the count and removes the word at 0.
  2. `learnWord`: when the word is already in the list, `o.add(n)`. Call `setOwn` and `saveOwn` only when a word joins or leaves, or when `min(count, 12)` changed.
  3. `unlearnWord`: `o.sub(n, 1)`, then the same rule.
  4. LearnedExport: `MAX_OWN = 1400`, used by GlideHost too. On reading accept any count from 1 up and clamp it to 1000.
  5. `importText`: take the larger of the two counts, like the other tables.
- Why it works: the glide list weighs a word by its count, up to 12 uses. Today that part never moves.
- Risk: the gain is modest, because the other table already grows with use. The file format does not change, so an older version can read it, up to its own 800 words.
- Cost: the list is rebuilt at most 12 times per word, on the engine's thread.
- Test: type a name 15 times: count 15, at most 12 rebuilds. Unlearn down to 0: gone. Export 1,400 words and import them: 1,400, and the file is "complete". Old files still read.
- SIZE: hard

**F30 (W2). Learn typed searches, not pieces of addresses**
- From: Muse (C15, C31), DeepSeek (C31 and the better fix for C15), GPT (C31). Checked: TypingLearner.kt:43, 58-72, 149-171; InputController.kt:774.
- Now: typing "https://example.com" teaches "https", "example" and "com" as his words, and they go into the export. Words typed in the Kestrel address box are not learned at all, although glided ones are.
- Change:
  1. `finishWord(g, fix, ender)` gets the key that ends the word. Learn nothing when the ender is `@` or `/`, or when the character right before the word is one of `. / @ \ : _`.
  2. When such a sign shows that the current run (no spaces) is an address, take back only the lessons whose place lies inside that run. Never touch the word before the run.
  3. `active()` also accepts OMNIBOX, but no `learnStart` there.
  4. The typing check (his diary) stays as it is: he asked for all typed words there.
- Do step 3 only together with steps 1 and 2.
- Risk: "and/or" teaches only "or" less. Unsure cases learn nothing, which is safe.
- Test: "mail me at bob.smith@example.com now": learned are mail, me, at, now. "see example.com/page": learned is "see". A typed search in the address box is learned; a URL there is not.
- SIZE: hard

**F31 (W2). Lab arms for typed words**
- From: GPT (C36), DeepSeek (R7-14), Muse (R8-16 and its plan points 3 and 5). Checked: core/src/test R65PersonLab.kt:27-50. It already drives the real controller, session, learner and engine.
- Change (test code only at first), each as one more `Arm`:
  1. A share of the words is typed instead of glided (0, 30 and 60 %), to show how much typing helps the glides.
  2. A lesson from a typed word that the list knows as rare counts half (weight 0.5).
  3. When a word that was fixed automatically is replaced later, the fix is taken back completely, including the remembered correction.
- Bar: as in F25. Arm 1 is a measurement only.
- Risk: none for the app unless an arm passes.
- Test: the arm with 0 % typed and no change must give today's numbers exactly.
- SIZE: hard

## E. Organization, code quality and tests

These are scripts. They cost the app nothing.

**F32. The secret scan closes five gaps**
- From: Qwen (C2, C68, C69), GPT (C12, C69, R6-03); DeepSeek agrees on C2 and C12. Checked: tools/secretscan.sh:36, 39, 46, 54, 82-95.
- Change:
  1. Lines 46 and 54: allow the invisible mark some editors put first: `grep -m1 -E $'^\\+(\xef\xbb\xbf)?(KESTREL-KEYBOARD-LEARNING|SWOOP-TYPING-CHECK) [0-9]'`, and the same for the practice file.
  2. Line 39: `git -c core.quotepath=false diff --cached --name-only --diff-filter=d -z`, read with `while IFS= read -r -d '' F`. Names with accents are then checked, and deleting a tracked `.env` is no longer cancelled.
  3. Line 82: do not drop whole lines. First collect the matching tokens with `grep -oE`, then drop only tokens that themselves hold EXAMPLE, DUMMY and so on. "BEGIN … PRIVATE KEY" is never excused.
  4. Add `ghs_`, `ghu_` (30 or more), `glpat-` (20 or more), `sk_live_`, `rk_live_` (24 or more).
- Risk: a false alarm stops every automatic save. I searched the audited copy for these shapes, except `glpat-` and the `_live_` ones: no file holds one. Search again before the commit.
- Test, in test_handoff.sh: an export with the mark, a token with "example" in the comment, an accented keystore name, a staged deletion of `.env`, one token per new shape. The existing cases stay green.
- SIZE: hard

**F33. Release and resume scripts tell the truth**
- From: Qwen (C1, C27, C28, C70), GPT (C1, C11, C13, C28); better fix for C11 from Sonnet; Qwen agrees on C13. Checked: tools/record-release.sh:28-52, resume.sh:30, 83, 88, toobig.sh:29-37, sync.sh:49.
- Change:
  1. record-release.sh: copy BUILDLOG.md to a temporary file before adding the line. If the scan or the commit fails, put it back, `git reset -q -- BUILDLOG.md`, print the error and exit 1. Test the commit with `if ! git commit …`.
  2. resume.sh:30: delete old lock files only when no git runs: `pgrep -x git >/dev/null 2>&1 || find …`.
  3. resume.sh:83: `git tag -l 'swoop-v*' --sort=-v:refname | head -20`. With 55 lines in BUILDLOG.md, the newest tags are never looked at today.
  4. resume.sh:88: add `|record ` to the pattern, as sync.sh has it.
  5. toobig.sh: also run `git status --porcelain`. When it prints anything, say how many files are not saved.
- Risk: without `pgrep` the locks are deleted as today.
- Test in the throwaway clone: a commit that fails leaves BUILDLOG.md unchanged and exits 1; 25 tags with the newest unrecorded gives the warning; an unsaved file gives the warning text.
- SIZE: hard

**F34. Two checks that pass without checking**
- From: GPT (C41), Qwen (C71), DeepSeek (C45). Checked: tools/test_handoff.sh:20-31, 75; tools/verify-apk.sh:63.
- Change:
  1. test_handoff.sh:75: test both files in a loop and exit once at the end. Today it stops after the first.
  2. test_handoff.sh:20-31: read every line of the `push:` block, not only the next one, and refuse the short form `on: [push…]`.
  3. verify-apk.sh:63: use `s/^uses-permission\(-sdk-[0-9]*\)\{0,1\}: name='\([^']*\)'.*/\2/p`, so the second form of a permission is listed too.
- Test: a broken second file, a workflow with `tags` and then `branches`, and a text sample with `uses-permission-sdk-23`: each must fail its check.
- SIZE: simple

**F35. Test tools that give a false answer**
- From: Flash (C63, C64, C97), GPT (C29). Checked: tools/sim/dailysim.py:658, swoopdrive.py:369-373, .github/workflows/count-pairs.yml:98, tools/emu/net_probe.sh:56.
- Change:
  1. dailysim.py: `last = lines[-1] if len(lines) > before else ""`, so an old line can no longer pass the private-tab check.
  2. swoopdrive.py: `backspaces` calls `_taps(…, hold=0.03, gap=gap)`, which has the fallback.
  3. count-pairs.yml: `WANT: auto`.
  4. net_probe.sh: a scenario "works" when the log has a line `: answer` with `became`.
- Test: run the daily simulation once on GitHub; the private-tab row must still say OK.
- SIZE: simple

# 5. Disagreements, and how each was decided

- **Signing key (C3).** GPT: move to a private key. Qwen: keep the default, allow a private one. Decided: change nothing. CLAUDE.md records his own decision, "NEVER regenerate that key".
- **Recorded copies (C4).** GPT: put the stamp into the history file. Qwen: that breaks erasing. Decided: Qwen is right; F9 keeps the stamp apart and writes it after the save.
- **Old lock files (C11).** GPT: only report them. Sonnet: that blocks every later session. Decided: Sonnet; F33 deletes them only when no git runs.
- **Address pieces (C15).** Muse: take back the last one or two words. DeepSeek: that can hit an ordinary word. Decided: DeepSeek; F30 takes back only what lies inside the address.
- **Failed saves (C16).** Muse: keep the mark until the write worked. Qwen: the write runs on another thread. Decided: F6 lets the disk thread report the failure back.
- **Language model load at the start (C44).** DeepSeek: a fault. Muse and Qwen: unproven. Decided: left out. research/R65 records 700 ms, once per process, and moving it needs a third thread.
- **Taps after an unfinished word (C21).** Qwen first claimed a fault, then narrowed it. Decided: no fault; the code handles a late report on purpose.
- **Shape lesson from training on the tablet (C78).** DeepSeek: teach it. The repository's own lab: 0.1 to 1.0 points worse on tablet keys. Decided: the measurement wins.
- **Own words (C47).** DeepSeek: raise the count. Muse: also lower it. Decided: both, in F29.
- **Addition to F25:** the sweep DeepSeek asked for (R7-10) is arm E, not arm D. In R65PersonLab try `PAIR_HALF` 8, `TRIPLE_HALF` 6 and `MAX_PAIR_TRUST` 0.5. The repository measured that learning costs 0.47 points on text that never comes back (86.73 to 86.26). Same bar. Arm D comes from Muse's plan.

# 6. Left out, and why

**Needs a screen change, not built**
- C46: when Google fails but MyMemory translated, Diagnostics still says the device is offline. ConnectionProbeTest.kt:72 asks for exactly this rule, and another answer changes what the screen says. For the owner to decide.

**Claims left out.** Section 9 gives each reason with its line: C3, C21, C30, C32, C35, C44, C46, C49, C51, C52, C54, C55, C58, C59, C61, C62, C67, C74, C78, C80, C84, C85, C86, C89 to C96, C98, C99.

**Ledger items left out**
- R1-01, reading the learned summary: already done on the disk thread (SetupActivity.kt:267).
- R1-04: same as C21.
- R1-05, first glide lost at a cold start: not confirmed, see section 7.
- R1-06, dragging the floating keyboard: same as C59.
- R1-08 and R6-02, browser sync script: it ends at line 28, because the browser has no keyboard of its own.
- R1-09, a check that is skipped without PyYAML: not confirmed.
- R1-11, checksum in the speed profile: not confirmed, and SpeedUp.java compiles everything when the profile is refused.
- R1-13, R1-15, R1-18, R7-11, R8-07 to R8-09, new or retrained models and a second word source: they need a rented graphics computer or new large files. Listed under W1 as "what is left".
- R1-14, R1-17, R7-12, tuning on his own strokes: need his training file.
- R1-16, wider keys: a layout change.
- R6-01, SpeedUp waits for the compile command: no hang was ever seen, and stopping it early could break the compile.
- R7-03, the "Try it" keyboard ignores the Glide switch: it changes how the settings screen behaves.
- R7-06, restart before a slow save: needs the engine to be busy for over 4 s, once after an update.
- R8-02, addresses in the typing check: he asked for all typed words there.
- R14-01: the report found nothing to change.
- R15-01, event size in the simulator: right for the 64-bit test device it runs on.
- R15-02: same as C62.

My notes were shortened during the work, so I no longer have the ledger numbers of these smaller remarks and give them by title:
- Report 1: general remarks on the wishes. They are answered by F22, F25 and section 2.
- Report 2, six remarks (R2-01 to R2-06): parts it did not read, notes that the wishes belong to other files, and a stroke of over 4,096 points losing its end. No change follows; the last needs tens of seconds of gliding.
- Report 7: whether touch points have fractions (F21 is right either way), files wrongly called missing, the need to measure the comma (F22) and the starts (F23).
- Report 8:
  - Erasing leaves Android's own clipboard: by design (research/R68).
  - `endBatch` failing inside itself, the crash guard's small file, a late broadcast answer: no failing case known.
  - Unbuffered touch, a shorter trail, a second decode behind each glide: not measured.
  - Time-based fading, words with accents, own words of two letters: no evidence, or a change to the whole search.
  - Training drills made from his mistakes: changes what the training screen shows.
  - Its small drawing savings (icon width, digit text, sound lookup, background, settings read three times): not measured.

# 7. Claims I could not confirm

- C44: how much the 0.7 s model load is felt. It needs the real tablet.
- C59: whether dragging the floating keyboard stutters. The code does lay it out twice per move, but `vps emu` cannot drag.
- R1-05: whether the first glide after a cold start can pass the 1.5 s limit. It needs his Diagnostics text.
- R1-09, R1-11: need the GitHub machine and Android's own source.
- C58, C90: Android ignores the given drawing area since API 21. That is from memory; the documentation page I opened was cut off before that entry.
- C39 and C38 are clear in the code but were not tried by hand.

# 8. Coverage check

- W1: F5, F22, F23, F24, F25.
- W2: F5, F13, F22, F26, F27, F28, F29, F30, F31.

| Report | Items | Kept in | Rest |
|---|---|---|---|
| 1 Qwen | 21 claims, 20 ledger items | F1, F4, F5, F8, F10, F18, F19, F22, F32, F33, F34 | C21, C67 and the ledger items in section 6 |
| 2 Sonnet | 1 claim, 6 ledger items | F18 | six remarks in section 6 |
| 6 GPT | 28 claims, 3 ledger items | F6 to F15, F26, F29 to F35 | C3, C30, C32, C35, R6-01, R6-02 |
| 7 DeepSeek | 20 claims, 15 ledger items | F3, F5, F15, F18 to F23, F25, F27, F29, F30, F31, F34 | C44, C46, C74, C78, C80 and section 6 |
| 8 Muse | its claims, 24 ledger items | F2, F5 to F7, F9, F16 to F18, F20, F22, F24, F25, F28 to F31 | C49, C51, C52, C54, C55, C58, C59, C61, C84 to C86, C89 to C94 and section 6 |
| 14 Gemini | 0 claims, 1 ledger item | none | nothing to change |
| 15 Flash | 9 claims, 2 ledger items | F35 | C62, C95, C96, C98, C99, R15-01, R15-02 |
| 3, 4, 5, 9 to 13 | 0 | none | stopped, no text |

All text in the bundle could be read. The numbers of the smaller remarks above are the one gap.

# 9. Claims

C1 | USED | F33
C2 | USED | F32
C3 | REJECTED | the owner decided to keep this key, CLAUDE.md "NEVER regenerate that key"; ime/build.gradle.kts:31
C4 | USED | F9
C5 | USED | F10
C6 | MERGED | C16
C7 | USED | F7
C8 | USED | F29
C9 | USED | F11
C10 | USED | F12
C11 | USED | F33
C12 | USED | F32
C13 | USED | F33
C14 | USED | F29
C15 | USED | F30
C16 | USED | F6
C17 | USED | F2
C18 | USED | F1
C19 | USED | F5
C20 | USED | F4
C21 | REJECTED | the expected report is needed for a late answer of the app, InputController.kt:1114, 1159
C22 | MERGED | C20
C23 | MERGED | C19
C24 | MERGED | C18
C25 | MERGED | C19
C26 | MERGED | C19
C27 | USED | F33
C28 | USED | F33
C29 | USED | F35
C30 | REJECTED | touches an old lab comparison only, no shipped number is known to rest on it, tools/futo/decoder_lab.py:68
C31 | USED | F30
C32 | REJECTED | wrong: SENSITIVE_EXTRA is not private, the test compiles, ClipboardHost.kt:165
C33 | USED | F9
C34 | USED | F8
C35 | REJECTED | at most one glide's tiny thumb shift is missing from an export, KeyboardFlow.kt:34
C36 | USED | F31
C37 | USED | F26
C38 | USED | F14
C39 | USED | F15
C40 | USED | F13
C41 | USED | F34
C42 | USED | F21
C43 | MERGED | C8
C44 | REJECTED | 0.7 s once per process, felt effect not measured, the cure needs a third thread, GlideSupport.kt:477
C45 | USED | F34
C46 | REJECTED | needs a screen change: the rule is tested on purpose, ConnectionProbeTest.kt:72
C47 | USED | F29
C48 | USED | F17
C49 | REJECTED | his lists are short, the add button stops at 5,000, nothing measured, DictionaryActivity.kt:79, UserDictionary.kt:27
C50 | USED | F9
C51 | REJECTED | the history refuses texts over 20,000 letters and Android limits a copy, ClipboardStore.kt:28
C52 | REJECTED | the relaxed pass runs only when the normal one found nothing, GlideDecoder.kt:334
C53 | USED | F28
C54 | REJECTED | only the app writes this file, and its add() has the limits, UserDictionary.kt:26-38
C55 | REJECTED | no failing path was found, a guess about errors, ClipboardPanel.kt:63
C56 | USED | F25
C57 | USED | F25
C58 | REJECTED | Android ignores the given area since API 21 (from memory), so nothing is saved, KeysView.kt:101
C59 | REJECTED | true in the code, but no stutter was measured, KeyboardRoot.kt:437, 532
C60 | USED | F20
C61 | REJECTED | short lists, nothing measured, no effect a person sees, TypingCheckActivity.kt:66
C62 | REJECTED | wrong: the data card lists each dialogue as plain texts, tools/glide/fetch_soda.py:51
C63 | USED | F35
C64 | USED | F35
C65 | USED | F22
C66 | USED | F10
C67 | REJECTED | a few ms per copy; the cure could hide the offer of a new copy, KeyboardPresenter.kt:669
C68 | USED | F32
C69 | USED | F32
C70 | USED | F33
C71 | USED | F34
C72 | USED | F18
C73 | USED | F18
C74 | REJECTED | a file without its key positions cannot be used; null is the written rule, GlidePractice.kt:86
C75 | USED | F18
C76 | USED | F18
C77 | USED | F29
C78 | REJECTED | the lab measured it as worse on tablet keys, GlideTeaching.kt:20-28
C79 | USED | F21
C80 | REJECTED | only a counter in Diagnostics is one too high, InputController.kt:1041
C81 | USED | F19
C82 | USED | F19
C83 | USED | F16
C84 | REJECTED | unused in the app, used by a lab, costs nothing while running, GlideDecoder.kt:279
C85 | REJECTED | one small list is built once for a closed screen, no visible effect, DictionaryActivity.kt:77
C86 | REJECTED | harmless double test; the small keyboard model is not used by this app, MiniKeyboard.kt:70
C87 | USED | F25
C88 | USED | F24
C89 | REJECTED | the buffer grows only in the rare relaxed pass, not measured, GlideDecoder.kt:727
C90 | REJECTED | same as C58: the given area is ignored, KeyboardRoot.kt:292
C91 | REJECTED | small one-time work on a layout change, not measured, MiniKeyboardGeometry.kt:46
C92 | REJECTED | the late timer only clears a time that is already 0, KeysView.kt:226, 283
C93 | REJECTED | tiny savings, none measured, KeysView.kt:688
C94 | REJECTED | corrects itself at the next report; the proposed call would hide that report, KeyboardPresenter.kt:225
C95 | REJECTED | matters only if the word pairs are counted again, count_pairs.py:73
C96 | REJECTED | the code is stricter than its help text; loosening it adds rare words, build_wordlist.py:183
C97 | USED | F35
C98 | REJECTED | a lab script stops with an error instead of a sentence, arpa_eval.py:63
C99 | REJECTED | a test server that runs only during a simulation, labserver.py:113
C100 | MERGED | C99

SCORE 1 | right 18 | wrong 1 | alone 9
SCORE 2 | right 1 | wrong 0 | alone 1
SCORE 3 | right 0 | wrong 0 | alone 0
SCORE 4 | right 0 | wrong 0 | alone 0
SCORE 5 | right 0 | wrong 0 | alone 0
SCORE 6 | right 26 | wrong 1 | alone 17
SCORE 7 | right 21 | wrong 1 | alone 14
SCORE 8 | right 28 | wrong 3 | alone 23
SCORE 9 | right 0 | wrong 0 | alone 0
SCORE 10 | right 0 | wrong 0 | alone 0
SCORE 11 | right 0 | wrong 0 | alone 0
SCORE 12 | right 0 | wrong 0 | alone 0
SCORE 13 | right 0 | wrong 0 | alone 0
SCORE 14 | right 0 | wrong 0 | alone 0
SCORE 15 | right 7 | wrong 1 | alone 7

BUILD DECISION: GO

---- SECOND CHECK (another agent, in a fresh chat, who read the code and took no part in the report) ----
Weigh every line of it. An item marked WRONG: check it in the code yourself and do not build it if the check is right. RISKY: build it only once you have checked what it names. A claim marked ACTUALLY REAL was rejected by the report: check it, and fix it if it is real. It is no permission for anything else. Your last message has a short part called "The second check": one line for each WRONG, RISKY and ACTUALLY REAL saying what you found and did.

I'll start with the code layout, then the rejected claims, writing each line as I check it.

Starting with the rejected claims that touch security or data. First: C3 (signing key) and C21.

F16 **CONFIRMED**: `pressDown` leaves the older `stripHold` and `spaceHold` queued (KeysView.kt:1049, 1055, 1065), so a second touch can get the first finger's shorter timer.

F31: **CONFIRMED**: the lab types a word only after three failed glides (`R65PersonLab.kt:83`), so tap learning is unmeasured. It is test code only. Choose tapped words with a separate random seed per word, so arms stay comparable (line 41), and leave them out of the glide score.

**What was and wasn't done**
- I edited nothing. I used only `vps status` and `vps help`, and never started the emulator.
- I ran no builds or tests and tried nothing on the tablet, so no speed, memory or prediction gain is measured.
- The merged report's wording for the last items had dropped out of my context. For F12, F22, F23, F25, F29, F30, F31, F34 and F35, I worked from this round's reviewer reports and the code. Those verdicts may not match the merged fix text exactly, especially F29.
- My one attempt to recover the text from my session log was outside the allowed folders. It was refused, and I did not retry it.

CHECK RESULT: DISPUTED 1