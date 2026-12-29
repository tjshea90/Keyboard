# R66: the merged audit of 2026-12-29 (what was asked, why, and what was left out)

Kept from the AI Hub work order so a later session has it; the results are in TASKS.md and HANDOFF.md (R66).

**Counts:** 158 items read from 5 reports (the GPT and the DeepSeek 4.1 flash reports failed and hold nothing). 86 kept and merged into 26 fix items (F1–F26). 72 left out, each with a reason.

**Order of work**
1. F24 (crash record; F6 and F7 write into it).
2. F5, F6, F7.
3. F1, F8, F9, F10, then F22.
4. F2, F3, F4.
5. F11, F12, F13, then F23.
6. F15, F16, F17, F14.
7. F18–F21.
8. F25 (ships only what the labs prove).
9. F26 and release.

**Shortened:** lines were kept tight. No item was dropped for length.

## 2. The owner's wishes

**W1: "optimize the code for speed and efficiency and minimal battery cpu and ram use to be lightweight without sacrificing any speed or functionality"**
- **BUILT BY F15, F16, F17, F26.**
- The app is already light (30 MB memory on the tablet-match emulator). These four remove the waste that could be verified.

**W2: "long press the uppercase button to uppercase all letters until it is toggled off"**
- **BUILT BY F22.** It needs F1, F8 and F9 to behave properly.
- The long press has not been tried on a device; the test tools cannot hold a finger down.

**W3: "sometimes, but rarely, the keyboard app crashes and does not appear when he presses in a text box to type"**
- **FIRST SLICE: F5, F6, F7, F24.**
- Built now: the update-restart race is closed, background and show-time failures are contained, and failures are recorded.
- Left: the actual cause, which is unknown.
- Next step needs: after the next failure, Tj opens Settings → Help → Diagnostics → Copy and sends the text.

**W4: "improve the smoothness of the keyboard resizing feature without causing bugs or crashes"**
- **FIRST SLICE: F11, F12, F13.**
- Built now: no size jump on release, correct limits, and slow drags follow the finger.
- Left: frame smoothness itself.
- Next step needs: Tj's word on whether it still stutters, and if so, frame timings from the real tablet. The emulator's software graphics cannot show it.

**W5: "default keyboard size on screen to be slightly shorter (maybe 15%)"**
- **BUILT BY F23.**

**W6: "improve keyboard glide typing learning and prediction accuracy without causing any regression"**
- **FIRST SLICE: F3, F25.**
- Built now: learned weights survive export and import, and two accuracy changes ship only if the labs show a gain.
- Left: tuning on his real hands.
- Next step needs: a new Glide training after the height change, then that training file and Diagnostics after a week of use.

## 3. Hardware and operating system

```
HARDWARE AND OPERATING SYSTEM (read this first)
This app runs on one specific device. ALL code must be optimized for exactly this hardware and operating system. Judge every finding and every fix against it, and never propose anything that will not run well on it.
- Device: Alps 711 tablet (model tb8168p1_bsp)
- Processor: MediaTek MT8168B (four Cortex-A53 cores), 32-bit Android build
- Graphics: Mali-G52 MC2
- Memory: 2 GB RAM, a low-RAM (Android Go) device; an app's memory class is only 128 MB
- Operating system: modified Android 10 Go edition, API level 29, security patch July 5, 2021, kernel 4.14.141
- Screen: 600x973 at 170 dpi, font scale 1.2
- One user only, locked bootloader, stock Quickstep launcher
So the app must install and work on API 29 (guard anything newer), run in 32-bit (native code needs armeabi-v7a), use little memory, CPU and battery, start fast on slow cores, and every screen must fit this small screen with the larger font. Android Go normally switches off picture-in-picture, drawing over other apps and split screen, so nothing may depend on them.
```

The phone (Android 16) must keep working too, per the repo's `CLAUDE.md`. Follow that file while building: enter the wishes in `TASKS.md` before code, checkpoint after each step, add no dependency, and never log typed text.

## 4. Fix list

### A. Bugs, crashes, security and data problems

#### F1. A second thumb drops keys; a finger on the toolbar swallows the next letter
- **Reviewers:** Sonnet (R1-01, R1-02, R1-03).
- **Where:** `ime/…/KeysView.kt`: 899-901, `pressDown` 1035-1062, `finishHeldLetter` 1170-1177, toolbar lift 1124.
- **Now:**
  - When a second finger lands, only a held *letter* is typed first.
  - A held space, Shift, period, comma, digit, ?123 or Enter is overwritten, and its later lift is ignored, so the key is lost.
  - `toolDown` is never reset in `pressDown`. With one finger on a toolbar icon, the next letter's lift goes to the toolbar branch and is thrown away.
- **Change:** add `toolDown = -1` to the resets at line 1037. At line 900, call `finishHeldKey(e)` in place of `finishHeldLetter()`:
```kotlin
private fun finishHeldKey(e: MotionEvent) {
    if (pressedLetter != null) { finishHeldLetter(); return }
    val d = down ?: return; val key = d.key ?: return
    if (key === Key.Backspace || popup != null || sliding || spaceHeld || shiftHeld || noTap) return
    val j = e.findPointerIndex(activeId)
    if (j < 0 || keyAt(e.getX(j), e.getY(j)) !== d) return
    if (key !== Key.Shift && SystemClock.uptimeMillis() - downAt >= RESTING_MS) return
    handler.removeCallbacks(spaceHold)
    val alt = holdAlt; clearHold()
    lead = false; gn = 0; spaceIsDown = false; spaceDown = false; down = null
    light(d); emit(if (alt != null) Key.Ch(alt) else key)
}
```
  - `shiftHeld` is added by F22. Leave it out of the condition until then.
  - Press order is kept. A thumb resting on space for 300 ms or more types nothing (the existing resting rule).
- **Risk:** double typing cannot happen, because the first finger's later lift matches neither `activeId` nor `waitId` (916-917). The glide path (891) is untouched. Backspace already fired on touch-down.
- **Cost:** none; no allocation.
- **Test:** in `KeysViewTest` (two-finger helpers near :303):
  - Space then letter, both lifted, gives space, letter.
  - Shift then letter gives Shift, letter. Period and number-row digit work the same way.
  - Space rested 300 ms or more, then a letter, gives only the letter.
  - A finger on a toolbar icon plus a letter types the letter.
  - A space-bar cursor slide plus a letter types no space.

#### F2. "Learn from my typing: off" still learns glided words
- **Reviewers:** Muse (R7-04).
- **Where:** `core/…/input/glide/GlideSession.kt:90`; `ime/…/KeyboardPresenter.kt` 74, 292, 299.
- **Now:** `learnAllowed()` checks only the text field, not the Settings switch. Glide, strip-pick and retype learning continue with the switch off.
- **Change:**
  - In `GlideSession`, add `var learnEnabled = true` and make `learnAllowed() = learnEnabled && controller.field.learningAllowed`.
  - In `startInput`, after `learnOn` (299), set `session.learnEnabled = !safeMode && st.learn`.
  - Keep `session.finish()` (292) before it, so words still waiting keep the flag stored with them.
  - Already-learned words are still used. The explicit Glide training screen still teaches. Counters and the typing-check list are unchanged.
- **Risk:** with the switch on (the default), behaviour is identical.
- **Cost:** none.
- **Test:** switch off, then glide, pick another strip word, delete and retype: the personal model stays empty and no habit or judge learning is called. Switch on: unchanged.

#### F3. Export then import loses the learned decoder weights and says the file was cut off
- **Reviewers:** Gemini (R2-20, R2-21).
- **Where:** `core/…/input/glide/LearnedExport.kt` 60-66 and 89-96; `PersonalModel.kt` 345 and 204-226.
- **Now:** the model writes a `j` line (learned judge weights). Export counts it, but import's list of line types lacks `"j"`. The line is dropped, the counts differ, and `complete` is false.
- **Change:** add `"j"` to the list in the `when` at line 93. Update the file header comment and `docs/KEYBOARD-EXPORT.md`. R2-21 (merge should keep the better-trained weights) is already done at `PersonalModel.kt:213`.
- **Risk:** files without `j` still import as before.
- **Cost:** none.
- **Test:** round trip in `LearnedExportTest`: trust is preserved and `complete` is true. A file without `j` is still complete.

#### F4. A deleted clipboard card comes back, and the newest copy never expires
- **Reviewers:** Sonnet (R1-04).
- **Where:** `ime/…/ClipboardHost.kt` 87-107; `core/…/clipboard/ClipboardStore.kt` 27-34.
- **Now:** every keyboard open re-adds the current system clip. A deleted card returns, an existing one gets a new time (so it never ages out), and the history file is rewritten each time.
- **Change:** in `capture()`, after `if (sensitive || !history) return false`:
  - Compare `clip.description.timestamp` with a saved "last recorded" value in a private preferences file, `swoop_clip`.
  - If the stamp is above 0 and equal, return false.
  - Otherwise save it in both the pending path and the `store.add` path (one write per new copy).
  - Make the stamp reader replaceable for tests, since Robolectric may report 0.
- **Risk:**
  - The "just copied" box is set earlier and still works.
  - Copying the same text again gives a new stamp, so it is recorded.
  - A stamp of 0 keeps today's behaviour.
  - If the process dies between marking and saving, that one copy misses history but stays in the system clipboard.
- **Cost:** one tiny preference write per new copy, and fewer history rewrites.
- **Test:** delete, then capture again: the card stays deleted. It expires after an hour despite repeated captures. A new copy of the same text returns.

#### F5. The restart after an update can kill the keyboard just after a tap
- **Reviewers:** Gemini (R2-04), DeepSeek (R6-01, R6-05), Muse (R7-10).
- **Where:** `ime/…/FreshStart.kt` 48, 55-64.
- **Now:** `attempt()` checks that the keyboard is hidden, then queues `end()` (kill) behind pending disk writes. A keyboard shown while that queue drains is still killed.
- **Change:** bounce back to the main thread and check again.
  - Add `private var shows = 0`, incremented in `keyboardShown(true)`.
  - In `attempt()`, stop clearing `app`. After the existing checks, do `val seq = shows; Io.exec { main.post { restart(seq) } }`.
  - `restart(seq)`: return if `app` is null, or if `shown || held != 0`. If `seq != shows`, or `importance()` is below `IMPORTANCE_VISIBLE`, call `look()` and return. Otherwise set `app = null`, call `healthy()`, log, and `end()`.
  - The log line R6-05 asks for is already at line 62.
- **Risk:** the restart may wait a little longer. The window in which a tap can be lost shrinks from the length of the disk queue to one main-thread call.
- **Cost:** once per update; nothing otherwise.
- **Test:** in `FreshStartTest`, `pass()` must idle the main looper again after `settle()`. Add: block `Io`, let `attempt` run, show the keyboard, unblock: no kill. Hide it and wait: one kill.

#### F6. An out-of-memory error on a background thread kills the whole keyboard
- **Reviewers:** Sonnet (R1-16), Gemini (R2-07).
- **Where:** `ime/…/Io.kt:14`; `ime/…/GlideHost.kt` 35-48; `core/…/input/glide/GlideSupport.kt` 923-928.
- **Now:** these catch `Exception` only, or nothing. `OutOfMemoryError` is an `Error`; uncaught on any thread, it ends the process.
- **Change:**
  - `Io.exec` catches `Throwable` per task.
  - Wrap the engine, preview and io executors passed to `GlideTyping` so each task catches `Throwable`.
  - `saveNow` catches `Throwable` and sets `personalDirty = true` again.
  - Each catch reports the error class to F24's record (works without it).
- **Risk:**
  - A failed task's result is lost. The decode path already answers from its own catches, and the stall watchdog covers a missing answer.
  - Tests inject their own executors.
- **Cost:** none.
- **Test:** submit a task that throws `OutOfMemoryError`; the next task still runs. A failed save leaves the model marked unsaved.

#### F7. A failure while showing the keyboard leaves no keyboard
- **Reviewers:** Gemini (R2-06), Muse (R7-05, R7-31).
- **Where:** `ime/…/KeysService.kt` 146-153; `ime/…/ClipboardHost.kt` 87-107.
- **Now:** `onStartInputView` runs clipboard close, settings, clipboard capture and `presenter.startInput` unguarded. `capture` catches `Exception` only, while `coerceToText` on a file-type copy reads the whole file on the main thread.
- **Change:** wrap each of the four stages in its own `try/catch(Throwable)` that records class and code location (F24) and carries on. `capture` catches `Throwable`.
- **Risk:** identical when nothing throws. No fallback screen is added.
- **Cost:** none.
- **Test:** make the clipboard stage and the settings stage throw; the keyboard still starts its input.

#### F8. The double-tap timer is never reset, so Shift misbehaves
- **Reviewers:** Muse (R7-21).
- **Where:** `ime/…/KeyboardPresenter.kt` 126, 388-392, 684-695.
- **Now:** any two Shift taps within 350 ms lock caps. Tapping twice to unlock quickly can relock, and Shift, A, Shift typed fast locks.
- **Change:** with `NEVER = Long.MIN_VALUE / 2`:
  - In `handleKey`, set `lastShiftTap = NEVER` for every key other than Shift, and also in `onGlideEnd`.
  - In the Shift branch: `val was = controller.shift`. If `now - lastShiftTap < 350`, call `lockShift()` and set `lastShiftTap = NEVER`. Otherwise call `tapShift()` and set `lastShiftTap = if (was == LOCK) NEVER else now`.
- **Risk:** a true double tap still locks, including at a sentence start.
- **Cost:** none.
- **Test:** with a fake clock: double tap locks; unlock then tap does not relock; Shift, letter, Shift within 350 ms does not lock.

#### F9. With caps lock on, a picked suggestion can come out as "Hello"
- **Reviewers:** Muse (R7-23).
- **Where:** `core/…/input/editor/InputController.kt` `pickWord` 620+, line 631.
- **Now:** the lock is applied only when nothing has been typed yet (`stem` empty).
- **Change:** when `shift == LOCK`, uppercase the committed word whatever the stem is. The learner still receives the original word. How the suggestions are written on the strip is not changed.
- **Risk:** only the locked state changes.
- **Cost:** none.
- **Test:** lock, type "h", pick "hello": "HELLO " is committed.

#### F10. All-capitals and capitalise-each-word fields lose their capitals
- **Reviewers:** Muse (R7-22).
- **Where:** `InputController.kt`: `autoCaps` 152-176, `type` 275-323, `typeComposing` 1013-1022, `commitGlide` 568-588, `pickWord`.
- **Now:** the composing and glide paths use up the one-shot capital and never call `autoCaps()`.
- **Change:** call `autoCaps()` after `typeComposing` in `type()` and at the end of `commitGlide` and `pickWord`, only when `field.capsFlags and (CapFlags.WORDS or CapFlags.CHARACTERS) != 0`.
- **Risk:**
  - Plain and sentence-case fields are untouched and make no extra calls to the app.
  - A manual unshift still gives one lowercase letter, which is normal Android behaviour.
  - `autoCaps` never changes a lock.
- **Cost:** a small cursor read per letter or word, only in those two field types.
- **Test:** all-capitals field: typing "ab" gives "AB". Each-word field: gliding hello, world gives "Hello World ".

#### F11. Squeeze or pinch preview keeps the old height, then snaps on release
- **Reviewers:** Sonnet (R1-05, R1-17), Muse (R7-15).
- **Where:** `ime/…/KeyboardRoot.kt` 545-591.
- **Now:** while the width changes, the preview keeps the starting height. On release the height is recomputed for the new width (Sonnet computed jumps of about 28 to 70 px).
- **Change:**
  - Add `dockHeightAt(w) = gripHeight() + keys.heightFor(w - navLeft - navRight, dockHMul) + navBottom`.
  - In `gripSqueeze`, when not `dockResizing`, preview at `dockHeightAt(guessW)` instead of `sqStartH`. `gripPinch` passes `dockHeightAt(w)` the same way.
  - A vertical height drag keeps its current behaviour; remember its base height in `beginDockResize`.
- **Risk:** saved settings are unchanged. Keep the existing pinch and drift tests in `KeyboardRootTest` passing.
- **Cost:** one arithmetic call per move.
- **Test:** on a 564 dp screen, squeeze to 70, 60 and 50 % width: the last preview height equals the final height.

#### F12. Floating corner drag uses limits for the wrong width
- **Reviewers:** Muse (R7-14).
- **Where:** `KeyboardRoot.kt` `doResize` 646-654; `core/…/input/FloatingMath.kt` `resize`.
- **Now:** the minimum height is computed at the minimum width and the maximum at the maximum width, so release snaps by up to about 134 px.
- **Change:** in `doResize`, compute the new width first, with the same formula as `FloatingMath.resize` (corners 0 and 2 subtract dx, the others add it, then clamp). Compute `minH` and `maxH` at that width with `MIN_H_MUL` and `MAX_H_MUL`.
- **Risk:** width limits are unchanged.
- **Cost:** none.
- **Test:** extend the limit cases in `KeyboardRootTest`: the height on release equals the last preview.

#### F13. Slow drags lose movement, and a cancelled floating move is not saved
- **Reviewers:** Gemini (R2-15, R2-16).
- **Where:** `KeyboardRoot.kt` `GripBar.onTouchEvent` 154-210 (199), `gripDrag` 516-525, `gripSlide` 579.
- **Now:** each step rounds a fraction of a pixel away. `gripDrop` runs only on a normal lift, so a cancelled floating move is forgotten.
- **Change:**
  - In `gripDrag` and `gripSlide`, keep a remainder: `rem += dx; val step = rem.roundToInt(); rem -= step`, and do the same for dy. Reset on lift.
  - On cancel, if the bar moved and the keyboard is floating, save its position without auto-docking.
- **Risk:** docking on a normal drop is unchanged.
- **Cost:** none.
- **Test:** many 0.4 px moves add up to the right distance; a cancelled floating move is still there after reopening.

#### F14. The "common word first" counter also counts another correction
- **Reviewers:** Gemini (R2-27).
- **Where:** `core/…/input/glide/GlideSupport.kt` 544-545.
- **Now:** `ordered !== five` is also true when only `CorrectionLift` reordered.
- **Change:** `val lifted = CorrectionLift.apply(personal, five); val ordered = CommonGuard.apply(lifted); if (ordered !== lifted) stats.onCommonFirst()`.
- **Risk:** counter only.
- **Cost:** none.
- **Test:** a lift-only case leaves the counter unchanged.

### B. Slow or wasteful code and memory

#### F15. A second full glide decode runs when it cannot change anything
- **Reviewers:** Muse (R7-25). Gemini's R2-30, a different shadow change, is rejected (section 5).
- **Where:** `core/…/input/glide/GlideSupport.kt` 557-569; `GlideDecoder.kt:1049` (`staticLn`); `LearnGuard.kt` 17 and 28.
- **Now:** once anything has been learned, each glide is decoded a second time without learning. The result only matters if the plain word is at least 3.0 nats commoner than the chosen one.
- **Change:**
  - When the main word list loads, compute `maxLn`, the largest log probability in it (about -3.0; do not hard-code it).
  - Add to `wantShadow`: `&& d.staticLn(m, r[0].text) <= maxLn - LearnGuard.GAP_NATS`.
  - Count the skipped ones in Diagnostics.
- **Risk:** none to learning, because the gap cannot reach 3 for a skipped word. Unknown and personal words score -20 and are never skipped. Only the shadow counters change.
- **Cost:** saves a whole decode on roughly the 50 commonest words and shortens the queue ahead of the next glide.
- **Test:** `ShadowAndThumbTest` (use a rare word where it relies on a very common one): a common word starts no shadow; a rare one does.

#### F16. Saving the learned model creates a large burst of garbage
- **Reviewers:** Gemini (R2-31).
- **Where:** `core/…/input/glide/PersonalModel.kt` 337-350 and 405-413; `PatternMemory.kt` 186-194.
- **Now:** each decimal value allocates a builder and a string, and patterns are built as a second big string and then copied. Gemini measured about 6.6 MB for an 857 KB file (not re-measured), at most every 10 s and when the keyboard hides.
- **Change:**
  - Append the digits straight into the one `StringBuilder` (`appendF2`, `appendF3`), keeping the `String.format` fallback.
  - Add `PatternMemory.serializeTo(sb)`.
  - Include the patterns in the starting capacity.
- **Risk:** output must be byte-identical.
- **Cost:** less memory churn, no new state.
- **Test:** `FixedFormatTest`, `PersonalModelTest`, `PatternMemoryTest`, plus one large-model comparison of old and new output.

#### F17. A very long copied text is processed in full just to show a short label
- **Reviewers:** Sonnet (R1-09), Muse (R7-34).
- **Where:** `ime/…/KeyboardPresenter.kt` 622-624; `ime/…/ClipboardPanel.kt:101`.
- **Now:** the strip label runs a regex over the whole copy (up to 20,000 characters or more), and each history card lays out its full text.
- **Change:** the label uses `c.text.take(2000).trim()…`. The card's `StaticLayout` uses `text.take(600)`.
- **Risk:** pasting still uses the full text, and a card only shows a few lines. A copy that starts with 2,000 spaces would give an empty label.
- **Cost:** saves CPU and memory.
- **Test:** a 20,000-character clip: the label and card look as before and paste is complete.

Muse's other R7-34 idea, a cap on pinned cards and file size, is not taken. Pins are the person's choice.

### C. GUI and design

#### F18. Setup still says "choose Swoop" after it has been chosen
- **Reviewers:** Sonnet (R1-06).
- **Where:** `ime/…/SetupActivity.kt` 223 and 226.
- **Now:** state refreshes only in `onResume`. The keyboard picker does not pause the screen.
- **Change:** add `override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) refreshState() }`.
- **Risk:** `refreshState` updates only the top card.
- **Cost:** negligible.
- **Test:** choose Swoop in the picker; the card changes at once.

#### F19. "Clear this list" deletes without asking
- **Reviewers:** Sonnet (R1-07).
- **Where:** `ime/…/TypingCheckActivity.kt` 111-114.
- **Now:** one tap on the red row erases the recorded words.
- **Change:** show a framework `AlertDialog`.
  - Title: "Clear this list?"
  - Message: "The recorded words are deleted. This can't be undone."
  - Buttons: "Clear" (the current action, toast and redraw) and "Cancel" (nothing).
- **Risk:** one extra tap.
- **Cost:** none.
- **Test:** update `TypingCheckScreenTest` (about line 130): Cancel keeps the list, Clear empties it.

#### F20. Training "Start again" throws away unsaved glides
- **Reviewers:** Sonnet (R1-08).
- **Where:** `ime/…/TrainingActivity.kt` 299 and 104-108.
- **Now:** leaving asks when 10 or more are answered and not saved. "Start again" does not.
- **Change:** under the same condition, show a dialog like `confirmLeave`:
  - Title: "Start again without saving?"
  - "Save and start again": use the existing save; restart only if it succeeds, otherwise stay with the existing save error.
  - "Start again": today's action.
  - "Stay": close the dialog.
- **Risk:** below 10 answers or after saving, no change.
- **Cost:** none.
- **Test:** 10 answered gives the dialog and Stay keeps them; 9 answered restarts at once.

#### F21. The clipboard title runs into "Clear all" on a narrow floating keyboard
- **Reviewers:** Gemini (R2-28).
- **Where:** `ime/…/ClipboardPanel.kt` 78-79 and 155.
- **Now:** the title is centred on the whole width. At 232 dp it spans about 79-153 dp, while "Clear all" starts at 128 dp.
- **Change:** centre the title between the right edge of Back and the left edge of Clear (when Clear is shown). If it does not fit there, do not draw it. Unchanged when the keyboard is wide.
- **Risk:** drawing only.
- **Cost:** none (one text measure).
- **Test:** draw at 232 dp and 564 dp: no overlap, and the title is unchanged when wide.

### D. New features and feature improvements

#### F22. Long-press Shift for caps lock (W2). Needs F1, F8, F9.
- **Reviewers:** Sonnet (R1-10, R1-11), Gemini (R2-01, R2-02, R2-03), Qwen (R3-02), DeepSeek (R6-04), Muse (R7-01, R7-02).
- **Where:** `ime/…/KeysView.kt` 293-299, `holdFired` 864-873, 1053, 1086-1167; `ime/…/KeyboardPresenter.kt` 280-332 and 366-407.
- **Now:** caps lock is reachable only by double tap. Holding Shift does nothing special.
- **What the person sees:** hold Shift for 420 ms (the existing hold time) and feel a buzz. Shift turns accent-coloured with a bar under the arrow (already drawn at 446-459 and 481-489), and the keys show capitals. Typed and glided words are capitals. A tap on Shift, or another long press, turns it off. Double tap works as before.
- **Change, `KeysView`:**
  - Add `Listener.onShiftLock() {}` and `private var shiftHeld = false`.
  - At line 1053, also arm `hold` when `k.key === Key.Shift && !noTap`.
  - In `holdFired`, after line 866: `if (k0.key === Key.Shift) { shiftHeld = true; haptic(); litKey = null; dyn(); listener?.onShiftLock(); return }`.
  - In `pressMove`, after the popup line: `if (shiftHeld) return`.
  - In `pressUp`, next to `spaceHeld` (1121): `if (shiftHeld) { shiftHeld = false; down = null; litKey = null; dyn(); return }`.
  - Set it false in `pressDown`, `pressCancel` and `reset()`.
- **Change, presenter:**
  - `onShiftLock() = inOrder { shiftHold = true; try { handleKey(Key.Shift) } finally { shiftHold = false } }`. This is the `deleteWordPending` pattern, so it queues behind a glide and the learning hooks still run.
  - In the Shift branch, when `shiftHold`: `if (controller.shift == LOCK) controller.tapShift() else controller.lockShift()`, then `lastShiftTap = NEVER`.
  - In `startInput`, before `controller.startInput`: `val keepLock = sameBox && controller.shift == LOCK && field.kind != PASSWORD`. After it: `if (keepLock) controller.lockShift()`.
- **Risk:**
  - The flag stops the lift from also counting as a tap.
  - Sliding off before 420 ms already cancels the hold.
  - A second finger while Shift is held under 420 ms gives one capital (F1).
  - The lock never carries into another box or a password.
- **Cost:** one delayed message per Shift press; nothing stored.
- **Test:**
  - `KeysViewTest`: fires once; the lift emits no Shift; a short press is a tap; slide-off and cancel do nothing; second finger.
  - Presenter: type and glide "HELLO"; tap unlocks; holding twice toggles; restart of the same box keeps the lock; a new box or password does not.
  - The feel is not tested on a device.

#### F23. Default keyboard about 15 % shorter (W5)
- **Reviewers:** Sonnet (R1-18, R1-19, R1-20), Gemini (R2-18, R2-19), Qwen (R3-08, R3-09, R3-14), DeepSeek (R6-08, R6-16), Muse (R7-03).
- **Where:** `ime/…/KeysView.kt` 357-363, 465, 472, and 1302-1309.
- **Now:** a row is 56 dp on the tablet, and the row gap is 1.5 times the column gap.
- **Change:**
  - `ROW_H_MAX_DP` 56 → 45.5 and `GAP_Y_MUL` 1.5 → 1.2. `ROW_H_MIN_DP` stays 44.
  - Keep letters readable. At line 465 the one-character factor 0.44 becomes `min(h * 0.50f, box.width() * 1.05f)`, so wide letters such as W still fit a narrow floating key. The other two factors stay.
  - At line 472 the corner digit factor becomes 0.25.
- **Result (computed, not yet seen on a screen):**

| Keyboard | Before | After |
|---|---|---|
| Tablet, with grip bar | 351 px | 299 px |
| Tablet, with number row | 406 px | 344 px |
| 412 dp phone, with grip bar | 314 dp | 274 dp |

- **What stays:** the Key height setting and dragged heights remain multipliers on the new base, with no migration. "Extra large" is about the old height. A narrow floating keyboard barely changes, because of the 44 dp floor.
- **Risk:**
  - Glide columns are unchanged. The row step drops from about 68 to 55 dp. Learned shapes are normalised, so they survive.
  - Accuracy at the new height is not measured. Run `ImeGeometryAccuracyTest` and `R65HandLab` old against new, and tell Tj the difference in plain words. Ship it, since it is his order.
- **Cost:** none; slightly less to draw.
- **Test:**
  - `KeysViewTest:326` (240-320 dp) should still pass, at about 260 dp.
  - In `KeysViewLookTest`, change the Enter-corner probe at line 152 to `(ex + 24 dp, ey - 21 dp)`. At 24 dp it would miss the key altogether. Re-run the bubble probe at line 115.
  - Update `tools/emu/smoke.sh` 92-93 (1.2 and 45.5) and `docs/LAYOUT.md`.
  - Look at the tablet-match emulator: nothing clipped, labels readable.

#### F24. Crash and start record in Diagnostics (W3)
- **Reviewers:** Sonnet (R1-12, R1-13, R1-14, R1-15, R1-25), Gemini (R2-09, R2-26, R2-39), Qwen (R3-03, R3-04, R3-05, R3-06, R3-17), DeepSeek (R6-03, R6-06, R6-14, R6-15), Muse (R7-09, R7-41, R7-59).
- **Where:** new `ime/…/CrashLog.kt`; `KeysService.kt` 27-39; `SetupActivity.onCreate`; `DiagnosticsActivity.kt` 96-112; `Diagnostics.kt`; `ime/proguard-rules.pro`.
- **Now:** nothing records why the keyboard failed. Release names are scrambled. Diagnostics reads the APK file on the main thread.
- **Record:**
  - `CrashLog.install()` runs once from both `onCreate`s and passes on to the previous default handler.
  - For each crash it writes to a private file: time, version, thread, exception class names including causes, top frames as `class.method:line`, and free memory.
  - **Never the message**, which can contain typed text.
  - Keep the last 3 crashes, the last 3 caught failures (from F6 and F7) and the last 10 keyboard start times. Write off the main thread, except in the crash handler. All of it is inside `try`.
- **Screen:**
  - Diagnostics adds "Last crash: none" or the records, "Caught failures", "Keyboard starts", and the crash-guard state (safe mode yes or no).
  - A "Clear crash record" button asks first.
  - Show "Reading…" while the text is built on `Io`. Copy waits for it, uses the cached text, and guards `setPrimaryClip` with a short failure message.
  - Footer: "(numbers and code locations only: this text never contains anything you typed)".
- **Build:** add `-dontobfuscate` and `-keepattributes SourceFile,LineNumberTable`.
- **How to read it:** many starts with no crash means Android killed the keyboard. Only then consider freeing the language model under memory pressure.
- **Risk:** the old handler still runs, so crash behaviour is unchanged. The speed profile is made from the final code, so it still matches. Update tests that assert the old footer.
- **Cost:** a slightly bigger APK and a few hundred bytes per start or crash; nothing while typing.
- **Test:** a thrown error with a secret message records type and frames but not the message; only 3 are kept; the previous handler is called.

#### F25. Two glide accuracy changes, shipped only if the labs show a gain (W6)
- **Reviewers:** Gemini (R2-22, R2-23, R2-25, R2-40), Sonnet (R1-21, R1-22), Qwen (R3-10, R3-11), DeepSeek (R6-09).
- **Where:** `core/…/input/glide/GlideDecoder.kt` 1092-1123; `JudgeTrust.kt` 53-76; `PersonalModel.kt` 162-168; `InputController.kt` 957-961.
- **Now:**
  - With no previous word, the language model is not used, even at a clear sentence start.
  - `JudgeTrust.teach` picks the rival and margin from the scores at judging time, then tests them at today's weights.
- **Change A:**
  - Pass `sentenceStart = controller.nextWordStartsSentence()` into the decode.
  - In `priorCore`, when it is true and there is no previous word, blend `lm.lnProb` after `lm.start` with the plain word share. Try weights 0.5 and 1.0.
  - Optionally add the person's own sentence starters from `startWords`.
- **Change B:** in `teach`, compute the rival and the margin from each score re-worked at the current `prior` and `net`, using the expression already at line 72.
- **Gate:** build each separately and run `GlideEval`, `R65PersonLab`, `R60LearnLab` and `JudgeTrustTest` before and after. Ship only on a gain (for example, sentence-first words up 0.5 point or more) with nothing worse. Otherwise drop it and write the numbers in `research/`.
- **Tell Tj, in the release note:**
  - Do a new Glide training after the height change.
  - In simulation, full width gave about 3 more words in 100.
  - Send Diagnostics after a week; it also shows whether the language model was skipped.
- **Risk:** without a language model, both paths behave as today.
- **Cost:** the same lookup as in mid-sentence.
- **Test:** the gate above.

### E. Organization, code quality and tests

#### F26. Remove dead code, then test and release
- **Reviewers:** Gemini (R2-29), DeepSeek (R6-02), Muse (R7-56).
- **Where:** `ime/src/main/java/app/swoop/keyboard/SpeedUp.java` 47, 121-123, 153, 185-193; `ime/…/KeyboardRoot.kt:152`.
- **Now:** `unused()` has no callers and is the only reader of `opened`. `pinchDistance` has an `if` whose two branches are the same.
- **Change:** delete the screen-callback registration, `opened` and `unused()`, keeping anything else the callback does. Replace the `if` with `dx`.
- **Tests and release:**
  - Add each item's tests.
  - Run `./gradlew :core:test :ime:testDebugUnitTest :ime:lintDebug :ime:assembleDebug`.
  - On the tablet-match emulator (`vps emu start go`): install, type, run `vps emu perf app.swoop.keyboard` and `vps emu crashes`, then stop it.
  - Compare with the last release, including on the Android 16 phone where possible.
  - Bump `ime/build.gradle.kts` 25-26 to 53 / "0.7.0-alpha42" and follow the release order in `CLAUDE.md`.
  - Write the release note in plain words, with no codes or file names.
- **Risk:** dead code only.
- **Cost:** slightly smaller.
- **Test:** `SpeedUpTest` compiles and passes.

## 5. Disagreements between reviewers, and the decisions

1. **Cause of the rare crash.** Sonnet and Qwen found none proven; Gemini offered four; DeepSeek blamed the update restart; Muse leads with memory pressure from the language model. **No cause is proven:** close the provable gaps (F5–F7) and record the rest (F24).
2. **Memory pressure in particular.** Muse would defer or free the model; Gemini measured 58-65 of 128 MB in use. **Record first;** deferring it changes suggestions without evidence.
3. **Update restart.** Gemini bounces back through the main thread; DeepSeek kills only a cached process; Muse re-checks at kill time. **Counter plus re-check:** a bound keyboard is never cached, so DeepSeek's rule would switch the restart off. No `volatile` is needed, as it all runs on the main thread.
4. **How to shorten.** Qwen, DeepSeek and Muse make "Small" the default (Muse also rescales dragged heights); Gemini retunes four constants; Sonnet two. **Sonnet's two:** "Small" cuts keys 15 % but the whole keyboard only about 10 %, and does nothing for a stored "Normal". Four constants also shrink narrow keys to 36 dp.
5. **Shadow decode.** Gemini aborts it at the next touch; Muse skips it when it cannot matter. **Muse:** shadows protect learning, so aborting loses that protection.
6. **A second long press.** Gemini, DeepSeek and Muse: unlocks; Qwen: locks only. **Toggle**, matching "until it is toggled off".
7. **Lock across a restart of the box.** Sonnet keeps it; Muse resets it. **Keep it only for the same box, never a password.**
8. **Resizing.** Qwen and DeepSeek see nothing to change; Sonnet, Gemini and Muse found defects. **The defects are in the code** (F11–F13).
9. **Hardware layer while resizing.** Gemini adds one; Muse and Sonnet measure first. **Measure first.**
10. **A cancelled resize or move.** Gemini: save the floating position; Muse: undo and save nothing. **Keep what is on screen** (F13); a surprise snap back is worse.
11. **Null `EditorInfo`.** Gemini adds a guard. **Not needed:** Android 10's own framework code uses it before the app is called.

## 6. Left out, and why

None of these is an owner wish.

**Sonnet**
- R1-23 Cache the keyboard picture while resizing: no frame timing shows a need.
- R1-24 Avoid the window hitch at resize start: unmeasured, and window sizing is fragile here.
- R1-26 Rotate practice words: minor and not verified.

**Gemini**
- R2-05 Guard a null `EditorInfo`: the framework uses it first (disagreement 11).
- R2-08 Free the model in `onTrimMemory`: no measured need and reloading is slow; revisit with F24's records.
- R2-10 Read Android's exit reasons: needs API 30; the tablet is 29.
- R2-11 Jump while dragging height: the layout is anchored to the bottom; only an internal value is stale until the next move.
- R2-12 Dark flash on release: not reproduced; the window is laid out before it draws. Watch for it on the tablet.
- R2-13 Hardware layer while resizing: unmeasured, with a risk of a stuck transform.
- R2-14 Move the floating keyboard without relayout: needs real frame timings first.
- R2-17 Fewer gesture-exclusion calls: unmeasured.
- R2-24 Let training teach the judge weights: training words are deliberately confusable and could worsen daily typing.
- R2-30 Abort the shadow decode: wrong, because it feeds learning (F15).
- R2-32 Out-of-memory theory: the reviewer could not reproduce it.
- R2-33 Signing keystore in the repo: the owner's recorded decision.
- R2-34 `commit()` use: the reviewer asks no change.
- R2-35 Screens fit the display: no change asked.
- R2-36 Debug-only allocation: no change asked.
- R2-37 Lint: no change asked.
- R2-38 Settled micro-optimisations: no change asked.

**Qwen**
- R3-01 No bug found: nothing to build.
- R3-07 Resizing needs no change: defects were verified.
- R3-12 Cache row weights: the reviewer's own left-out.
- R3-13 Blind tuning of glide settings: the reviewer's own left-out.
- R3-15 A speculative crash fix: the reviewer's own left-out.
- R3-16 Settings screens stutter: seen on software graphics, which says nothing about the tablet (80 % janky frames in my run too).

**DeepSeek**
- R6-07 Resizing needs no change: defects were verified.
- R6-10 Change glide weights: the reviewer's own left-out.
- R6-11 Cache settings reads: the reviewer's own left-out.
- R6-12 Rework resizing: the reviewer's own left-out.
- R6-13 Tell a kill from a crash: the reviewer's own left-out; F24's start times cover it.

**Muse**
- R7-06 Wrong preference type crashes start: needs a damaged preference file.
- R7-07 Crash guard misses later crashes: widening it risks false safe mode; record first (F24).
- R7-08 Non-atomic guard write: the reader tolerates a damaged file.
- R7-11 Engine loads even with glide off or in a password box: he types by glide, so it is needed anyway; gating it risks features that share it.
- R7-12 Context model holds 36 MB: fits the limit; no measured need to free it.
- R7-13 Its loading delays first suggestions: unmeasured.
- R7-16 A cancelled gesture commits the resize: keeping what was shown is reasonable.
- R7-17 Stale gesture state: needs a missing cancel event; not reproduced.
- R7-18 Floating move measures twice: unmeasured; part of W4's next step.
- R7-19 Window hitch at height drag: the reviewer says keep it.
- R7-20 Allocations per resize move: unmeasured; part of W4's next step.
- R7-24 Glide learns in email and web-address boxes but taps do not: a design choice; these are ordinary words, and passwords are excluded.
- R7-26 Imports can exceed limits: needs repeated imports; the app's own files hold no duplicates.
- R7-27 Look-alike replacement learns at once: a rare safety net after an explicit pick.
- R7-28 Invalid number in the habit file: the app writes only finite numbers.
- R7-29 A failed model write is forgotten: the next lesson rewrites the whole model.
- R7-30 Model header not validated: the files ship inside the app.
- R7-32 Harmless races: no effect.
- R7-33 Public signing key: the owner's recorded decision.
- R7-35 Dictionary screen with thousands of rows: far beyond normal use; not observed.
- R7-36 Any app can offer a learning file: nothing is imported without his tap.
- R7-37 Import reports done early: needs the app to die in a very narrow moment.
- R7-38 Translation disclosure: he chose these services, and Setup says when text is sent.
- R7-39 Connection test skips host-name checking: it carries no user data.
- R7-40 No `fsync`, weak backup fallback: the backup covers an empty file, and `fsync` adds writes.
- R7-42 One-tap export has no confirmation: it is an explicit button with a warning.
- R7-43 Small touch targets and clipboard font scale: usable as built; bigger ones crowd this screen.
- R7-44 Clipboard history caveat: the present text is accurate.
- R7-45 Fill empty next-word suggestions: changes suggestions and needs a new test arm; a candidate for the next W6 round.
- R7-46 Wider personal completion pool: same reason.
- R7-47 Early exit in pattern matching: unmeasured.
- R7-48 Bounded top-k search: unmeasured.
- R7-49 Combine pending writes: unmeasured.
- R7-50 A lasting seeded-person test harness: only needed with R7-45 or R7-46.
- R7-51 Parse an import once: unmeasured and a rare action.
- R7-52 Skip debug strings in release: unmeasured.
- R7-53 Check the APK for native libraries in CI: none exist today.
- R7-54 Clamp float preferences: unmeasured, no observed bad value.
- R7-55 Run `lintRelease`: CI only, no current risk.
- R7-57 The reviewer's own left-outs.
- R7-58 The reviewer's own unsure points.

**Parts of kept items not taken**
- R7-05: a plain fallback keyboard if building the view fails. It is new code for a failure never seen; F24 will show if it happens.
- R7-31: moving start-up reads off the main thread. Unmeasured.
- R7-34: a cap on pinned cards and the history file. Pins are the person's choice, and each copy is already limited.
- R7-23: capital letters on the suggestion strip while locked. Cosmetic, and it touches several paths.
- R7-01: rebuild keys only when the letter case changes. F22's flag makes it unnecessary.
- R2-18: changing all four size constants (disagreement 4).

## 7. Claims not confirmed

- **The cause of the rare crash.** Every theory is unproven. Muse's questions for Tj, which do not hold up the build: does it happen after updates, after a restart or the lock screen, in particular apps, or after copying a large text?
- **Memory with the language model loaded on the tablet.** My 30 MB emulator reading is below the reviewers' figure for the engine alone (about 45 MB), so the large model had probably not loaded. Do not treat 30 MB as the full figure.
- **Smoothness while resizing,** and the reported dark flash.
- **Glide accuracy and letter readability** at the shorter height. The F23 sizes are computed from the code.
- **Two-thumb, long-press and drag behaviour.** None was run.
- **Reviewers' measurements** (6.6 MB per save, snap sizes, 3 words in 100) were not re-measured.

## 8. Coverage check

**Wishes**

| Wish | Built by | Status |
|---|---|---|
| W1 lighter and faster | F15, F16, F17, F26 | built |
| W2 long-press caps lock | F22 (with F1, F8, F9) | built |
| W3 rare no-show | F5, F6, F7, F24 | first slice |
| W4 smoother resizing | F11, F12, F13 | first slice |
| W5 shorter keyboard | F23 | built |
| W6 better glide typing | F3, F25 | first slice |

**Reviewers** (bare numbers are that reviewer's ledger positions)

- **Sonnet: 26 items, 23 kept, 3 left out.**
  - F1: 01-03. F4: 04. F6: 16. F11: 05, 17. F17: 09. F18: 06. F19: 07. F20: 08.
  - F22: 10, 11. F23: 18-20. F24: 12-15, 25. F25: 21, 22.
  - Left out: 23, 24, 26.
- **Gemini: 40 items, 23 kept, 17 left out.**
  - F3: 20, 21. F5: 04. F6: 07. F7: 06. F13: 15, 16. F14: 27. F16: 31. F21: 28.
  - F22: 01-03. F23: 18, 19. F24: 09, 26, 39. F25: 22, 23, 25, 40. F26: 29.
  - Left out: 05, 08, 10-14, 17, 24, 30, 32-38.
- **Qwen: 17 items, 11 kept, 6 left out.**
  - F22: 02. F23: 08, 09, 14. F24: 03-06, 17. F25: 10, 11.
  - Left out: 01, 07, 12, 13, 15, 16.
- **DeepSeek V4 Pro: 16 items, 11 kept, 5 left out.**
  - F5: 01, 05. F22: 04. F23: 08, 16. F24: 03, 06, 14, 15. F25: 09. F26: 02.
  - Left out: 07, 10-13.
- **Muse: 59 items, 18 kept, 41 left out.**
  - F2: 04. F5: 10. F7: 05, 31. F8: 21. F9: 23. F10: 22. F11: 15. F12: 14. F15: 25. F17: 34.
  - F22: 01, 02. F23: 03. F24: 09, 41, 59. F26: 56.
  - Left out: 06-08, 11-13, 16-20, 24, 26-30, 32, 33, 35-40, 42-55, 57, 58.
- **GPT 6.3 Astra and DeepSeek 4.1 flash:** their reports failed and are empty.

**Total:** 158 items = 86 kept + 72 left out. All five written reports were read in full.

## How this was checked

- **Code:** every item was checked by reading the code at 880eb05. No files were changed.
- **Tablet:** I ran `vps status`, then tested on the tablet match (network off). That was the released alpha41, which is 8 commits older than the audited code.
  - The setup screen and try-it keyboard opened.
  - Cold start: median 1152 ms (2041, 1152, 1128).
  - Memory 30 MB; APK 20.8 MB.
  - Scrolling: 457 of 572 frames janky. This is software graphics and not representative.
  - No crashes were logged. The emulator was stopped afterwards.
- **Not tested, though the emulator could have:** the tap-only items (the deleted clipboard card in F4, and F18, F19, F20). They rest on the code alone.
- **Not possible here:** builds and unit tests (my access was read-only), and two-finger, long-press or drag gestures.

BUILD DECISION: GO