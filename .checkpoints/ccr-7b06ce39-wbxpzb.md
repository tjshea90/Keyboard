# CHECKPOINT 1928 — read me first, then TASKS.md

**Written:** 2026-12-11T22:15:48Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-7b06ce39-wbxpzb` · **builds on:** `caaf2654` (this checkpoint is the commit after it)

## Just done
R56-2/3 core: Gang (3 parked helpers, exact row/word split); GlideDecoder per-thread Judge + shared careful/refine; FutoNet+FutoDecoder row parts; DECODE_DUMP/PERSONAL/NET_DUMP(+QWERTY decoder rows) byte-identical with GLIDE_GANG=3 and without; JVM decode 3.28->1.63 ms, net 12.8->3.67 ms

## Do this next
wire Gang into GlideSupport (shared process gang on decoder, plainDecoder, shapeNet; not previewDecoder), Diagnostics line 'shared over N cores'; GangTest + exactness unit tests; then preview abort at lift, maybe quick-pass parallel, then R56-4 suggestions timing

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  6399f62a ckpt 1920: R56 written into TASKS.md (owner: speed over battery + alpha29 tablet Diagno
  de113c9e ckpt 1917: released swoop-v0.7.0-alpha29 (code 40), recorded; R55 done (verdicts resear
  63694145 ckpt 1914: R55-3 shipped gates for swoop-v0.7.0-alpha29 (code 40); full build dispatche
  831d300f ckpt 1913: gated swoop-v0.7.0-alpha29 (ime code 40) and pushed it: handoff self-test, u
  1058df91 ckpt 1911: R55-2 all fixes in + tests: forget-done-after-io (UpdateSafetyTest), first-d
  dffb014a ckpt 1900: R55-2 core: decoder trust numbers pass-local (B-F1), per-path visit table + 
  2df8841d ckpt 1890: R55-1 verdict draft research/R55-alpha28-audit-verdicts.md; new labs Suggest
  118a34c8 ckpt 1886: R55 request written into TASKS.md (two alpha28 audits)
  c71c7284 ckpt 1844: released swoop-v0.7.0-alpha28 (code 39), recorded
  9f9bf9de ckpt 1843: gated swoop-v0.7.0-alpha28 (code 39) by hand: ship.sh's local suite step can
```

(7 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
