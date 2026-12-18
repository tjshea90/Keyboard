# CHECKPOINT 1963 — read me first, then TASKS.md

**Written:** 2026-12-18T19:11:01Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/swoop-clear-clipboard` · **builds on:** `6474750` (this checkpoint is the commit after it)

## Just done
R63: Clear all in the clipboard panel also empties Android's clipboard (clearPrimaryClip) and forgets the strip's newest copy; 2 tests; bumped to 0.7.0-alpha39 code 50. Unit tests NOT run here (no Android SDK in this sandbox): the release run's test-jvm job runs them.

## Do this next
TRIGGER THE BUILD: android.yml workflow_dispatch on ref claude/swoop-clear-clipboard, full_build=true, note 'Clear all in the clipboard also empties the Android clipboard, so the last copy can no longer be pasted'. When green: bash tools/record-release.sh swoop-v0.7.0-alpha39 'same note'. NEVER ship alpha39 twice.

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md
     M ime/build.gradle.kts
     M ime/src/main/kotlin/app/swoop/keyboard/ClipboardHost.kt
     M ime/src/main/kotlin/app/swoop/keyboard/ClipboardPanel.kt
     M ime/src/main/kotlin/app/swoop/keyboard/KeysService.kt
     M ime/src/test/kotlin/app/swoop/keyboard/ClipboardHostTest.kt
     M ime/src/test/kotlin/app/swoop/keyboard/ClipboardPanelTest.kt

## Last ten checkpoints
```
  4e64f3c ckpt 1962: gated swoop-v0.7.0-alpha38 (ime code 49) and pushed it: handoff self-test, un
  99534ed ckpt 1961: pre-ship: Audit fixes: glide learning uses the right glide's shape and revise
```

(1 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
