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
