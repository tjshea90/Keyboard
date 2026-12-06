# CHECKPOINT 1682 — read me first, then TASKS.md

**Written:** 2026-12-06T20:22:48Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `a52f0e9` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha22 (ime code 33) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref ccr-e100497e-hnrg50, inputs {"full_build":"true","note":"Glide reading now uses FUTO's official Swipe models (their path reader and their English second stage) with their own word scoring instead of the earlier open network: on 6,036 real swipes the right word comes first 94.9 percent of the time (94.5 with the old network, 90.2 without any network), top three 97.5; only ONE network runs now, the old one is removed; Settings shows the required 'powered by FUTO Swipe' credit. Speed on the tablet is not measured yet (Diagnostics shows it, and the keyboard switches the network off by itself if it is ever too slow). Not run on the tablet or phone"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha22), then:  bash tools/record-release.sh swoop-v0.7.0-alpha22 "Glide reading now uses FUTO's official Swipe models (their path reader and their English second stage) with their own word scoring instead of the earlier open network: on 6,036 real swipes the right word comes first 94.9 percent of the time (94.5 with the old network, 90.2 without any network), top three 97.5; only ONE network runs now, the old one is removed; Settings shows the required 'powered by FUTO Swipe' credit. Speed on the tablet is not measured yet (Diagnostics shows it, and the keyboard switches the network off by itself if it is ever too slow). Not run on the tablet or phone"
NEVER ship swoop-v0.7.0-alpha22 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  a52f0e9 ckpt 1681: pre-ship: Glide reading now uses FUTO's official Swipe models (their path rea
  f27b48a ckpt 1680: R46 BUILT AND GATED: the official FUTO encoder+decoder (FutoNet, FutoDecoder,
  a2ee1c8 ckpt 1649: R46: FUTO paper read (decoder adds 0.76 in THEIR search); lab now caches rows
  fc62f7e ckpt 1635: R46 MEASURED on real swipes (3 slices incl. the TEST split): the official enc
  030cda2 ckpt 1629: R46-3 FutoNet (pure Kotlin) written and GOLDEN-TESTED against the real ExecuT
  9bbee60 ckpt 1620: R46-2 DONE: the official FUTO encoder is fully decoded and my numpy copy (too
  21a6b27 ckpt 1615: R46-7 written into TASKS (owner 19:14Z: use FUTO's models and library in Swoo
  0feee33 ckpt 1612: R46-2 progress: tools/futo/pte_xnn.py opens every XNNPACK delegate of the off
  9ecd8e2 ckpt 1605: R46-6 written into TASKS (owner sent the official FUTO swipe-library link); R
  f857e85 ckpt 1602: R46 written into TASKS (owner 2026-12-06 19:04Z: 'yes, add the FUTO credit an
```
