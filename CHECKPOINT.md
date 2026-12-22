# CHECKPOINT 1964 — read me first, then TASKS.md

**Written:** 2026-12-22T10:10:00Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `claude/speed-profile` (from `claude/swoop-clear-clipboard`) · **builds on:** `1c9a9f36` (this checkpoint is the commit after it)

## Just done
R64: the speed profile (TASKS.md, last block): written, tested on emulators, version bumped to 0.7.0-alpha40 (code 51). Files: tools/SpeedProfile.java, gradle/speed-profile.gradle, ime/.../SpeedUp.java, FreshStart.kt, KeysService (window shown/hidden), SetupActivity, Diagnostics, manifest, tools/verify-apk.sh.

## Do this next
One fresh review of `git diff c347e76..HEAD`, fix what is real, then dispatch android.yml on this branch with full_build=true and a note; when green: `bash tools/record-release.sh swoop-v0.7.0-alpha40 "note"`. Check BUILDLOG.md and the Releases first: never ship a tag twice.

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M TASKS.md

## Last ten checkpoints
```
  9c24b48e ckpt 1963: R63: Clear all in the clipboard panel also empties Android's clipboard (clea
  4e64f3c0 ckpt 1962: gated swoop-v0.7.0-alpha38 (ime code 49) and pushed it: handoff self-test, u
  99534ed1 ckpt 1961: pre-ship: Audit fixes: glide learning uses the right glide's shape and revis
```

(1 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
