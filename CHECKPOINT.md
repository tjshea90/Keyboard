# CHECKPOINT 1946 — read me first, then TASKS.md

**Written:** 2026-12-11T22:44:10Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-7b06ce39-wbxpzb` · **builds on:** `0c4e8dfd` (this checkpoint is the commit after it)

## Just done
ship.sh green for swoop-v0.7.0-alpha30 (code 41), pushed 0c4e8dfd; lab run 48891652587 dispatched (lab=true, compare_ref=de113c9e, files A,B)

## Do this next
wait lab run 48891652587 (gh api repos/tjshea90/Keyboard/actions/runs/48891652587/jobs): lab-accuracy AFTER must be 94.40/97.11 (BEFORE side fails to compile: new tests use Gang); then dispatch full_build=true for swoop-v0.7.0-alpha30, then record-release

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  0c4e8dfd ckpt 1945: gated swoop-v0.7.0-alpha30 (ime code 41) and pushed it: handoff self-test, u
  f07ca7f1 ckpt 1940: R56-1..4 done: quick scores shared too (JVM decode 3.28->1.13 ms, digests id
  2bee7223 ckpt 1933: R56 wired: GlideTyping gang param (Gang.shared) on decoder/plainDecoder/shap
  4ac032ac ckpt 1928: R56-2/3 core: Gang (3 parked helpers, exact row/word split); GlideDecoder pe
  6399f62a ckpt 1920: R56 written into TASKS.md (owner: speed over battery + alpha29 tablet Diagno
  de113c9e ckpt 1917: released swoop-v0.7.0-alpha29 (code 40), recorded; R55 done (verdicts resear
  63694145 ckpt 1914: R55-3 shipped gates for swoop-v0.7.0-alpha29 (code 40); full build dispatche
  831d300f ckpt 1913: gated swoop-v0.7.0-alpha29 (ime code 40) and pushed it: handoff self-test, u
  1058df91 ckpt 1911: R55-2 all fixes in + tests: forget-done-after-io (UpdateSafetyTest), first-d
  dffb014a ckpt 1900: R55-2 core: decoder trust numbers pass-local (B-F1), per-path visit table + 
```
