# CHECKPOINT 1704 — read me first, then TASKS.md

**Written:** 2026-12-06T21:44:29Z · **tests:** all 1 fast checks green (gradle suite: see ship.sh)
**Branch:** `ccr-e100497e-hnrg50` · **builds on:** `8a2874b` (this checkpoint is the commit after it)

## Just done
gated swoop-v0.7.0-alpha23 (ime code 34) and pushed it: handoff self-test, unit suites and the versionCode check passed here. NOT yet built - GitHub has not been asked.

## Do this next
TRIGGER THE BUILD: mcp__github__actions_run_trigger, method run_workflow, workflow_id android.yml, ref ccr-e100497e-hnrg50, inputs {"full_build":"true","note":"FUTO's glide network now reads your thumb the way the keyboard has learned it. The keyboard already learned where your thumb lands (on the owner's tablet about a third of a key to the left), but only the older word search used that and FUTO's network read every glide a key off. Replaying real people's swipes in order with a thumb like that, the right word comes first 95.4 percent of the time instead of 94.0 (84 glides gained, 29 lost); for hands that land close to the keys nothing changes. Not run on the tablet or phone"}.
When the run is green, confirm the Release shows the APK (mcp__github__get_release_by_tag swoop-v0.7.0-alpha23), then:  bash tools/record-release.sh swoop-v0.7.0-alpha23 "FUTO's glide network now reads your thumb the way the keyboard has learned it. The keyboard already learned where your thumb lands (on the owner's tablet about a third of a key to the left), but only the older word search used that and FUTO's network read every glide a key off. Replaying real people's swipes in order with a thumb like that, the right word comes first 95.4 percent of the time instead of 94.0 (84 glides gained, 29 lost); for hands that land close to the keys nothing changes. Not run on the tablet or phone"
NEVER ship swoop-v0.7.0-alpha23 twice (check BUILDLOG.md and the Releases first).
THEN keep the Kestrel browser's built-in keyboard identical (owner R40-6): bash tools/sync-browser.sh   (merges the Browser's newest tips into MY Browser branch, copies the engine + word list + shape network, checks the pin, commits and pushes that branch only; add --test for the Browser's JVM suites).

*(resuming? CLAUDE.md's "FIRST ACTION OF EVERY SESSION" says how; the briefing is tools/resume.sh. Do that first, or autosave may stay off all session.)*

## Uncommitted right now
    (nothing — the tree is clean as of this checkpoint)

## Last ten checkpoints
```
  a73740a ckpt 1702: R47: found and fixed a real gap: the thumb habit the decoder learns (his tabl
  ab76f2c ckpt 1691: R47 written into TASKS in the owner's words (21:06Z: can the new FUTO engine 
  d97fb76 ckpt 1687: R46 DONE AND RELEASED: swoop-v0.7.0-alpha22 (code 33), Actions run 4769729202
  b36442f ckpt 1683: dispatched .github/workflows/android.yml for swoop-v0.7.0-alpha22 (code 33): 
  368efce ckpt 1682: gated swoop-v0.7.0-alpha22 (ime code 33) and pushed it: handoff self-test, un
  a52f0e9 ckpt 1681: pre-ship: Glide reading now uses FUTO's official Swipe models (their path rea
  f27b48a ckpt 1680: R46 BUILT AND GATED: the official FUTO encoder+decoder (FutoNet, FutoDecoder,
  a2ee1c8 ckpt 1649: R46: FUTO paper read (decoder adds 0.76 in THEIR search); lab now caches rows
  fc62f7e ckpt 1635: R46 MEASURED on real swipes (3 slices incl. the TEST split): the official enc
  030cda2 ckpt 1629: R46-3 FutoNet (pure Kotlin) written and GOLDEN-TESTED against the real ExecuT
```

(1 automatic checkpoint(s) since the last deliberate one — the
session was still mid-step. `git diff` against it shows what changed.)
