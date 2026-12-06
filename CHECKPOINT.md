# CHECKPOINT 1596 — read me first, then TASKS.md

**Written:** 2026-12-06T18:45:15Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `d5a8529` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha21 (ime code 32) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref ccr-e100497e-hnrg50, inputs {"full_build":"true","note":"R45: learning can no longer turn a common word into a rare look-alike (the -> thee after one earlier 'of thee'; a rare word now needs real use), strokes that begin on the number row, comma, full stop or space bar become glides instead of typing one letter, short flicks between neighbouring keys on the tablet are read, Diagnostics counts the remaining one-letter suspects"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha21), then:  bash tools/record-release.sh swoop-v0.7.0-alpha21 "R45: learning can no longer turn a common word into a rare look-alike (the -> thee after one earlier 'of thee'; a rare word now needs real use), strokes that begin on the number row, comma, full stop or space bar become glides instead of typing one letter, short flicks between neighbouring keys on the tablet are read, Diagnostics counts the remaining one-letter suspects"
NEVER ship swoop-v0.7.0-alpha21 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  d5a8529 ckpt 1595: pre-ship: R45: learning can no longer turn a common word into a rare look-ali
  20b7713 ckpt 1585: R45-1 bounded learning DONE: GlideDecoder.prior caps what the person's own da
  d596b56 ckpt 1569: R45-3 code: KeysView lead glide (a stroke that starts on a digit/comma/full s
  79d4365 ckpt 1549: R45 (owner 2026-12-06: ridiculous glide predictions the->thee, glide that typ
  4b3c7a4 ckpt 1540: owner pasted the tablet Diagnostics (alpha20): the language model loaded in 8
  abf91b4 ckpt 1537: R42-7h: the large model measured (research/R42 section 10.2): compiled 309 MB
  23f1753 ckpt 1531: owner: the 400 MB file is on his server, fetch and study; no link in his mess
  b0f4359 ckpt 1528: docs/KESTREL-LINK.md: one-keyboard decision on top (sections 4-7 are history)
  b70130d ckpt 1527: R44-6 stage 1: the browser always uses Swoop (navSwoop always true, switch + 
  69fa119 ckpt 1525: owner decided: the browser ALWAYS uses Swoop, no second keyboard at all (R44-
```
