# R68: Optimized empties this keyboard's copies too (started 2026-12-31)

Everything found and decided for this job, saved as it is found. The other half: repo `tjshea90/Optimizer`, branch `claude/clipboard-swoop`, `docs/CLIPBOARD.md`.

## Where this keyboard holds a copy (read in the code of alpha43)
1. `ClipboardStore` in memory: up to 30 unpinned copies for an hour, pinned ones until they are deleted.
2. `filesDir/clipboard.txt` (and `clipboard.txt.tmp` while it is written).
3. `ClipboardHost.latest`: the newest copy, offered as the first box of the strip for 5 minutes (`CLIP_CHIP_TTL_MS`), also with the history off and also for a copy marked sensitive (shown as dots).
4. `ClipboardHost.pending`: copies made while the file is being read at the start.
5. `KeyboardPresenter.clipShown`: what the strip offers at this moment (a tap pastes it).

## Why it stays when Android's clipboard is emptied
`KeysService.clipListener` -> `ClipboardHost.capture()` -> `cm.primaryClipDescription ?: return false`: an empty clipboard changes nothing, so 1 to 5 stay.

## Decided
- The owner wants everything gone, pinned copies too. The keyboard's own "Clear all" keeps pinned ones, as before.

## R68-1: made to happen (2026-12-31, Android 10 Go emulator, Optimized 1.1 and alpha43 as released; lab run 29 of tjshea90/Optimizer, branch lab-results-29-swoopold)
Four copies, one press in Optimized: Android's clipboard is empty, `clipboard.txt` still has all four, the first box of the strip pastes the last one, the panel shows them all.

## Design (R68-2, R68-3)
- `CopiesReceiver`: exported, no intent filter, hears only an order that carries a PendingIntent made by `com.tj.optimized` (Android vouches for the maker). `ERASE_COPIES` erases, `LOOK_FOR_COPIES` only says whether there is any. The answer is the result code of the ordered broadcast: 1 = none left, 2 = some; 0 stays = nobody answered. No text goes out.
- Why a receiver and not a provider or a service: it costs nothing at the start of the keyboard (a provider is made at every process start), it works when the keyboard's process is not running, and it runs on the UI thread, where the copies live.
- What a stranger could do at worst: nothing without being installed as `com.tj.optimized`. On a device without Optimized an app of that name could empty the list; it never gets a text.
- `ClipboardHost.capture` forgets the newest copy when Android's clipboard is empty: the strip never offers what is gone there. The history stays then: a password manager that empties the clipboard after half a minute must not wipe it.

## Tested (2026-12-31)
- Unit: `CopiesReceiverTest` (who is heard, what goes, a true answer), and new cases in `ClipboardHostTest`, `KeysServiceTest`, `KeyboardPresenterTest`, `ClipboardPanelTest`. Run 53019873394: 517 of 519; the two red ones were the test's own (a test clock that stands still, and a keyboard left running by the first). Second run: 53021361472.
- Lab run 30 of tjshea90/Optimizer (branches `lab-results-30-swoop`, `lab-results-30-swoopodd`), both new versions on the Android 10 Go emulator: list, pinned, hidden (sensitive), newest copy, file: all gone after one press, also after a new start, with the process just ended, force-stopped, another keyboard in use, history off. The next copies are kept and offered as always. Another app sending the same order gets no answer. No crash.
- Fresh review (tjshea90/Optimizer, `docs/REVIEW_1.2.md`): no serious finding. Repaired here: `CopiesReceiver` and `ClipboardHost.eraseAll`/`holdsAny` catch every Throwable (a stranger's oversized extra can't end the process, an order never stays unanswered); a copy replaced by an empty text leaves the strip (list untouched, test in `ClipboardHostTest`).
- On that code (888b0927): unit suites and lint green (run 53025269764); emulator smoke test green on Android 16 (run 53025260451) and Android 10 (run 53025265148). The Android 16 run before it (53021446494, 54bddfaa) was red because the keyboard window never came up on that emulator, no crash; the repeat on the final code is green, as was alpha43: the emulator, as noted in HANDOFF section 5.

## Release check against alpha43 (2026-12-31, lab runs 32 and 33 of tjshea90/Optimizer, parts `swoopcost`; Android 10 Go emulator, both versions in turns, 19 cold starts and 20 openings each)
| middle value | alpha43 | alpha44 |
| :- | -: | -: |
| cold start until the keyboard is shown | 1487 ms | 1428 ms |
| processor time of a cold start | 2880 ms | 2800 ms |
| opening it again | 542 ms | 546 ms |
| processor time of five openings | 650 ms | 630 ms |
| half a minute of rest | 10 ms | 10 ms |
| memory (PSS) after a cold start, run 33 | 69.6 MB | 71.6 MB |
| the same, run 32 | 69.3 MB | 67.8 MB |

Memory goes up in one run and down in the other; both together: 0.5 MB more, which chance alone gives in more than half of such comparisons (the starts of one version differ by 11 MB among themselves). The change holds nothing new in memory.
Typing, gliding, the panel and the strip: the code of `core` and `input` is untouched, the smoke test (typing, glide, symbols, floating, night mode, keyboard list) is green on Android 10 and 16.
Nothing new runs by itself: no service, timer, wake lock or listener; the receiver is woken only by an order from Optimized.
Not tested: the owner's tablet; his phone (he uses Swoop on the tablet only).

## Released
swoop-v0.7.0-alpha44 (code 55), run 53027748498, 2026-12-31. The published APK was downloaded and checked: SHA-256 as listed on the release, versionCode 55, certificate = `signing/CERT_SHA256`.
Optimized 1.2 puts a blank clip (`application/x-nothing`, an empty text) on Android's clipboard instead of "no clip", because Brave and old web pages would go on pasting what they remember. Here that is a blank copy: the strip forgets the newest one, the list does not take it.
