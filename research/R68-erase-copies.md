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
