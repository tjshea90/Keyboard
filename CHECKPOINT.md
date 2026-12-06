# CHECKPOINT 1597 — read me first, then TASKS.md

**Written:** 2026-12-06T18:45:50Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `4ce47f1` (this checkpoint is the commit after it)

## Just done
R45 all four boxes ticked; alpha21 (code 32) gated green (core 783 tests 0 fail, ime 391 tests 0 fail, lintDebug, tools:build, eval compile) and pushed; android.yml dispatched on branch ccr-e100497e-hnrg50: run id 47687201506 (build + sign + publish Release swoop-v0.7.0-alpha21)

## Do this next
next: poll gh api repos/tjshea90/Keyboard/actions/runs/47687201506 until completed (background until-loop, no long foreground sleep); green -> confirm Release swoop-v0.7.0-alpha21 holds the APK (gh api repos/tjshea90/Keyboard/releases/tags/swoop-v0.7.0-alpha21), then bash tools/record-release.sh swoop-v0.7.0-alpha21 '<same note as ship.sh>', then give the owner the Release link as plain text on its own line + the plain-English reply (no task codes/version codes/file names; say nothing ran on tablet or phone; ask for: Diagnostics paste after a day, the learning export file, a longer glide training file, OK for the FUTO credit notice, decision on the large language model). Browser link is a no-op (no Browser checkout; browser pin is swoop-only)

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  4ce47f1 ckpt 1596: gated swoop-v0.7.0-alpha21 (ime code 32) and pushed it: handoff self-test, un
  d5a8529 ckpt 1595: pre-ship: R45: learning can no longer turn a common word into a rare look-ali
  20b7713 ckpt 1585: R45-1 bounded learning DONE: GlideDecoder.prior caps what the person's own da
  d596b56 ckpt 1569: R45-3 code: KeysView lead glide (a stroke that starts on a digit/comma/full s
  79d4365 ckpt 1549: R45 (owner 2026-12-06: ridiculous glide predictions the->thee, glide that typ
  4b3c7a4 ckpt 1540: owner pasted the tablet Diagnostics (alpha20): the language model loaded in 8
  abf91b4 ckpt 1537: R42-7h: the large model measured (research/R42 section 10.2): compiled 309 MB
  23f1753 ckpt 1531: owner: the 400 MB file is on his server, fetch and study; no link in his mess
  b0f4359 ckpt 1528: docs/KESTREL-LINK.md: one-keyboard decision on top (sections 4-7 are history)
  b70130d ckpt 1527: R44-6 stage 1: the browser always uses Swoop (navSwoop always true, switch + 
```
