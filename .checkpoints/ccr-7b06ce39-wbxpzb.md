# CHECKPOINT 1911 — read me first, then TASKS.md

**Written:** 2026-12-11T21:25:33Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-7b06ce39-wbxpzb` · **builds on:** `cb03e6e5` (this checkpoint is the commit after it)

## Just done
R55-2 all fixes in + tests: forget-done-after-io (UpdateSafetyTest), first-draw on detach (KeysViewTest x2), stale live guess (KeyboardPresenterTest, mutation-checked: fails without the fix), LM retry same size (ContextModelIntegrationTest x2), ClipboardStore.version test; Practice/Training save on Io; ClipboardPanel version key

## Do this next
wait for full gate (core test, tools build, eval compile, ime test, ime lint) background run; if green: bump ime/build.gradle.kts to 0.7.0-alpha29 code 40, bash ship.sh, dispatch android.yml full_build=true ref ccr-7b06ce39-wbxpzb, then record-release.sh

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  dffb014a ckpt 1900: R55-2 core: decoder trust numbers pass-local (B-F1), per-path visit table + 
  2df8841d ckpt 1890: R55-1 verdict draft research/R55-alpha28-audit-verdicts.md; new labs Suggest
  118a34c8 ckpt 1886: R55 request written into TASKS.md (two alpha28 audits)
  c71c7284 ckpt 1844: released swoop-v0.7.0-alpha28 (code 39), recorded
  9f9bf9de ckpt 1843: gated swoop-v0.7.0-alpha28 (code 39) by hand: ship.sh's local suite step can
  29115f3a ckpt 1842: R54 fixes in: core tests green here, all three decode digests byte-identical
  f90e2a8a ckpt 1841: released swoop-v0.7.0-alpha27 (code 38), recorded
  28703295 ckpt 1840: gated swoop-v0.7.0-alpha27 (code 38) by hand: ship.sh's local suite step can
  d3516ec8 ckpt 1839: R53 note final + bump to alpha27 code 38
  7f0a6d7f ckpt 1838: lab grep fix
```

(10 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
