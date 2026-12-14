# R58 — the erase key missed after a wrong glide (owner 2026-12-14)

Owner: after a wrong glided word, the thumb reaching for erase often lands on L or K instead.

## 1. Do other people have this problem?

Yes, in general terms. Missed small keys near the edge of the keyboard are a common touchscreen complaint. Reports about it, and about keyboard features meant to help with it:

- Gboard users asking how backspace should behave after an autocompleted or swiped word, and the "backspace, then swipe left" word delete: https://forums.androidcentral.com/threads/typying-behavior-in-google-keyboard-backspace-deleting-letters-vs-words.723602
- Gboard added an undo key because fixing a wrong word with erase is slow: https://9to5google.com/2023/12/22/gboard-undo-key/
- SwiftKey: swipe on the delete key to select and delete text: https://support.microsoft.com/en-us/topic/how-to-use-swipe-on-the-delete-key-to-select-and-delete-text-in-microsoft-swiftkey-keyboard-33c366e5-77b6-4cee-8a44-22955f363031
- Typing-accuracy complaints that blame the keyboard's hit areas (iPhone, Macworld): https://www.macworld.com/article/2952872/heres-proof-that-those-iphone-typos-you-keep-making-arent-your-fault.html

No source found that names "L/K instead of erase after a swipe" exactly. It is the same thing as the general reports: a fast thumb on a small key at the edge of the keyboard.

## 2. How popular keyboards handle it

1. **Whole-word erase after a glide.** Gboard, SwiftKey, Samsung, and AOSP LatinIME / HeliBoard all delete a just-glided word with ONE erase press. Swoop already does this (`InputController.backspace`, `lastGlide`).
2. **Bigger erase hit area without moving letters.** Swoop already did this in R38: the erase box grows into the gaps and the right margin (`KeysView.widenErase`).
3. **Dynamic hit areas (key-target resizing).** iOS and Gboard make each key's touch area depend on what is likely to come next. The research version: Gunawardana, Paek and Meek, "Usability Guided Key-Target Resizing for Soft Keyboards" (IUI 2010): https://www.microsoft.com/en-us/research/publication/usability-guided-key-target-resizing-for-soft-keyboards. The paper's key lesson is **anchoring**. Resize by likelihood, but keep each key's core area always that key, or people can't type what they mean. With anchoring, keystroke errors dropped significantly compared with unanchored resizing.
4. **Gesture delete / undo.** Swipe left from erase to delete words (Gboard, SwiftKey), or an undo key (Gboard 2023). These help someone who reached erase, not someone who missed it.

## 3. What fits Swoop (decided)

- **R58-2: erase reach after a glide** (an anchored dynamic target, like point 3). Right after a glided word, the next thing is usually a new glide, a space or punctuation, or erase if the word was wrong. A single TAP on L or K is rare at that moment. So for the FIRST touch within `ERASE_REACH_MS` of a glided word:
  - a tap in the LOWER half of a letter in the row right above erase, close to the erase box (within `ERASE_REACH_ROWS` of a row height), types Backspace instead;
  - anchors: the upper half of every letter stays the letter; a touch that MOVES (a glide that starts on L or K: "like", "know") is never changed, because the decision is made only at the lift of a tap; same-row M is not touched; only the first touch after the glide; a setting (Typing → "Easier erase after a glide", on).
  - Nothing is drawn differently and no letter moves (the glide shapes and the learned thumb habit depend on the letters' places).
- **R58-3: stray-letter repair.** If a stray letter still gets typed, Backspace removes it and gives back "one erase deletes the whole glided word". Before this, the stray letter also made the keyboard learn the wrong glided word as KEPT (GlideSession.beforeKey confirmed it). Now that confirmation waits one key: if the next key is the Backspace that takes the stray letter away, nothing is learned yet, and the following erase is learned as a deleted glide, as it should be.

Not done: swipe-left gesture delete (it doesn't help a missed key, and a sideways move on erase is already used by the other thumb's erase during a glide); an undo key (it would change the visible layout).
