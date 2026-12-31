# R67: the merged audit of 2026-12-31 (what was asked, why, and what was left out)

Kept from the AI Hub work order so a later session has it. Base: `claude/speed-profile` 2fb2cf14 (alpha42 + 4 commits). Release from `claude/speed-profile` only (fast-forward it to the work branch), version above alpha42.
Rules of the order: check every claim in the code first; wishes are always built (largest safe first slice); no change to how any screen looks or reads; release when build and tests pass; the last message has one line per W and F number, a part "The second check", and branch/commit/version.
SIZE simple = a Sonnet helper may write it (no commits by helpers, read the diff); SIZE hard and wishes = the main session.

## Owner's wishes
- W1 "Sometimes this keyboard app crashes and when I press a field to type in, it doesn't show up." -> F2 F3 F4 F5 F16 (first slice; the real cause needs the Diagnostics text after the next failure)
- W2 "It automatically switches to a "linkmeter" input keyboard which is another one of my apps ... Inspect the code for any possible crash or keyboard switching bugs." -> F1 F16 (first slice; a force-stop from outside cannot be prevented by an app)

## Fix list (order: F1 F16 F2 F3 F4 F5, F6-F13, F14 F15 F17 F18)
- F1 hard: holding space 0.6 s called switchToNextInputMethod silently; it must open the keyboard list (KeysView.spaceHold -> Listener.onPickKeyboard -> presenter.onShowPicker -> KeysService.showPicker). The globe key still switches.
- F2 hard: every KeysService callback, posted work and KeysView.onTouchEvent contained with stage()/CrashLog.caught; super calls outside and always run. Second check: catching must not leave state half done (event queue `lane`, open edit batches, reset()).
- F3 simple: startFailed() also clears properOn emojiOn clipOn clipShown doubleSpaceOn capitalizeI, session.reviseBefore, controller.capitalizeI/autoSpace/caseForm.
- F4 hard: ClipboardHost.capture reads the description and its stamp first; a clip already seen is not read again; a copied file (content/file/android.resource) is never opened.
- F5 hard: Translator, DiagnosticsActivity.probe, SpeedUp, loadEmoji catch Throwable; CrashLog.install in DiagnosticsActivity and UpdatedReceiver.
- F6 simple: KeyboardRoot ACTION_DOWN resets resizeCorner; GripBar ACTION_DOWN resets mode/moved/dragging/pinchPointer.
- F7 hard: TypingLog.clear() before preload() lands must drop the old entries (dropOld).
- F8 simple: reset settings also calls Engine.host(this).typingLog(st.typingCheck).
- F9 hard: UserDictionary.blockKey keeps the apostrophe, so blocking "don't" works and "well" survives blocking "we'll".
- F10 hard: Translation.agree also turns an adjective BEFORE the noun (una nueva nevera -> un nuevo refrigerador; buen/mal short forms).
- F11 hard: TypingLearner.isWordChar: ' and digits also count in boxes without suggestions when a word stands before them.
- F12 simple: TrainingActivity "Save and leave" = save { finish() }.
- F13 simple: ClipboardPanel: a tap on the title bar (pressedHeader != 0) never reaches a card or the turn-on box behind it.
- F14 hard: TypingCheckActivity first draws after the saved list has loaded, and uses dictionarySnapshot (no word list / model load).
- F15 simple: GlideHost.learnedSummary keeps its text by (lastModified, length) of the file and its .bak.
- F16 hard: CrashLog.note: "asked for the next keyboard (globe key)", "keyboard list opened", "service ended, chosen keyboard: <package>"; STARTS = 20.
- F17 simple: remove the dead `adopt` counter in InputController.
- F18 simple: verify-apk.sh comment and docs/IF-THE-KEYBOARD-BREAKS.md: the public key does not prove who built an APK.

## Left out by the report, with its reason
Fallback view if building the view fails (would build the same view); resting finger on space (only letters get through); new signing key (owner's decision); engine preload with glide off; restart while showing (one thread); suggestions waiting behind the model (not measured); idle kills counted as crashes (would weaken safe mode); secret-scan filter (deliberate); end check for remembered words (accuracy change without lab numbers); direct-boot support (would need protected storage); LinkMeter changing the keyboard itself (not provable, its install changed nothing on the emulator).
Known from the report's emulator run: a FORCE-STOP of Swoop makes Android 10 choose another keyboard; installing LinkMeter does not.

## Second check (another agent): AGREE. F2, F4, F15 "real but need changes" - its notes on them were lost in the hand-over, so they were worked out again here (see Results).

## Results
(filled in as the work goes)
