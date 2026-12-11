# CHECKPOINT 1940 — read me first, then TASKS.md

**Written:** 2026-12-11T22:29:55Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-7b06ce39-wbxpzb` · **builds on:** `d9a06ad6` (this checkpoint is the commit after it)

## Just done
R56-1..4 done: quick scores shared too (JVM decode 3.28->1.13 ms, digests identical), live guess stopped at lift + tests, research/R56-speed-over-battery.md, bumped to 0.7.0-alpha30 (code 41)

## Do this next
wait for background gate (scratchpad r56/gate.log EXIT line: :core:test :ime:testDebugUnitTest :ime:lintDebug); then bash ship.sh note; dispatch android.yml lab=true then full build; record-release swoop-v0.7.0-alpha30

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
     M ime/build.gradle.kts

## Last ten checkpoints
```
  2bee7223 ckpt 1933: R56 wired: GlideTyping gang param (Gang.shared) on decoder/plainDecoder/shap
  4ac032ac ckpt 1928: R56-2/3 core: Gang (3 parked helpers, exact row/word split); GlideDecoder pe
  6399f62a ckpt 1920: R56 written into TASKS.md (owner: speed over battery + alpha29 tablet Diagno
  de113c9e ckpt 1917: released swoop-v0.7.0-alpha29 (code 40), recorded; R55 done (verdicts resear
  63694145 ckpt 1914: R55-3 shipped gates for swoop-v0.7.0-alpha29 (code 40); full build dispatche
  831d300f ckpt 1913: gated swoop-v0.7.0-alpha29 (ime code 40) and pushed it: handoff self-test, u
  1058df91 ckpt 1911: R55-2 all fixes in + tests: forget-done-after-io (UpdateSafetyTest), first-d
  dffb014a ckpt 1900: R55-2 core: decoder trust numbers pass-local (B-F1), per-path visit table + 
  2df8841d ckpt 1890: R55-1 verdict draft research/R55-alpha28-audit-verdicts.md; new labs Suggest
  118a34c8 ckpt 1886: R55 request written into TASKS.md (two alpha28 audits)
```

(6 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
