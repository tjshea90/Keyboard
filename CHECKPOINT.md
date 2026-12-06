# CHECKPOINT 1680 — read me first, then TASKS.md

**Written:** 2026-12-06T20:13:47Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `2f0333b` (this checkpoint is the commit after it)

## Just done
R46 BUILT AND GATED: the official FUTO encoder+decoder (FutoNet, FutoDecoder, FutoStack) are the ONLY glide network; the open network, ShapeNet, swipe_encoder.bin and their tests are deleted; credit row in Settings + README notice + SetupActivityTest; tools/verify-apk.sh fails a build with swipe_encoder or without the FUTO files; Diagnostics says 'FUTO Swipe: encoder + decoder'; :core:test 791 tests 0 failures, :ime:testDebugUnitTest 392 tests 0 failures, :ime:lintDebug green, test_handoff 82 passed, debug APK 26 MB passes verify-apk; R46-1/2/3/3b/4/6/7 ticked

## Do this next
RELEASE: bump versionCode 33 / versionName 0.7.0-alpha22 in ime/build.gradle.kts, bash ship.sh '<note>', dispatch .github/workflows/android.yml with gh api (POST repos/tjshea90/Keyboard/actions/workflows/android.yml/dispatches, ref ccr-e100497e-hnrg50, inputs full_build=true and note), wait with a background until-loop on the run id, bash tools/record-release.sh swoop-v0.7.0-alpha22 '<note>', tick R46-5 with claim.sh, then answer the owner in plain words (no codes): five mid-turn messages, FUTO credit, one network, tablet speed not measured; open items: Diagnostics after a day, learning export, longer glide file, 400 MB model decision, delete old browser keyboard code

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  a2ee1c8 ckpt 1649: R46: FUTO paper read (decoder adds 0.76 in THEIR search); lab now caches rows
  fc62f7e ckpt 1635: R46 MEASURED on real swipes (3 slices incl. the TEST split): the official enc
  030cda2 ckpt 1629: R46-3 FutoNet (pure Kotlin) written and GOLDEN-TESTED against the real ExecuT
  9bbee60 ckpt 1620: R46-2 DONE: the official FUTO encoder is fully decoded and my numpy copy (too
  21a6b27 ckpt 1615: R46-7 written into TASKS (owner 19:14Z: use FUTO's models and library in Swoo
  0feee33 ckpt 1612: R46-2 progress: tools/futo/pte_xnn.py opens every XNNPACK delegate of the off
  9ecd8e2 ckpt 1605: R46-6 written into TASKS (owner sent the official FUTO swipe-library link); R
  f857e85 ckpt 1602: R46 written into TASKS (owner 2026-12-06 19:04Z: 'yes, add the FUTO credit an
  0b7a41a ckpt 1599: R45 DONE AND RELEASED: swoop-v0.7.0-alpha21 (code 32): Actions run 4768720150
  5beb2c8 ckpt 1597: R45 all four boxes ticked; alpha21 (code 32) gated green (core 783 tests 0 fa
```

(30 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
