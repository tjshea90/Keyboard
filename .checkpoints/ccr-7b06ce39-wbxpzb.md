# CHECKPOINT 1900 — read me first, then TASKS.md

**Written:** 2026-12-11T21:19:38Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-7b06ce39-wbxpzb` · **builds on:** `043c0599` (this checkpoint is the commit after it)

## Just done
R55-2 core: decoder trust numbers pass-local (B-F1), per-path visit table + pair segment cache (S1), stem via NetOps (B-F5), Suggester one-buffer variants + per-call context (B-F3); all 4 digests byte-identical vs alpha28, JVM 3.995->3.858 ms/glide. ime: forget done after io + Settings refresh (N1/B-F2), first-draw on detach (N2), preview glide serial (S7a), clipboard read only with history on (N5b)

## Do this next
R55-2 rest: ClipboardStore.version + ClipboardPanel key (B-F6), GlideTyping.retryContext + GlideHost.prepare same-size retry (N4), Practice/Training save on Io (B-F4); then tests: GlideHost forget queued-io test, KeysView first-draw detach test, LM retry test; run :core:test :ime:testDebugUnitTest :ime:lintDebug

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  2df8841d ckpt 1890: R55-1 verdict draft research/R55-alpha28-audit-verdicts.md; new labs Suggest
  118a34c8 ckpt 1886: R55 request written into TASKS.md (two alpha28 audits)
  c71c7284 ckpt 1844: released swoop-v0.7.0-alpha28 (code 39), recorded
  9f9bf9de ckpt 1843: gated swoop-v0.7.0-alpha28 (code 39) by hand: ship.sh's local suite step can
  29115f3a ckpt 1842: R54 fixes in: core tests green here, all three decode digests byte-identical
  f90e2a8a ckpt 1841: released swoop-v0.7.0-alpha27 (code 38), recorded
  28703295 ckpt 1840: gated swoop-v0.7.0-alpha27 (code 38) by hand: ship.sh's local suite step can
  d3516ec8 ckpt 1839: R53 note final + bump to alpha27 code 38
  7f0a6d7f ckpt 1838: lab grep fix
  9522b504 ckpt 1837: R53 verdict note drafted (lab result pending)
```

(9 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
