# HANDOFF - the single entry point for a session with NO context

**Before any audit, code change or build: read [`TABLET_SPEC.md`](TABLET_SPEC.md), the measured hardware and Android limits of the tablet.** Swoop also runs on the owner's Android 16 phone: optimize for the tablet, branch on `SDK_INT` for the phone.

You are probably a fresh Claude session. The owner builds Android apps from a phone/tablet and a chat, runs out of usage often, and wants any new session to continue exactly where the last one stopped. Everything below is on disk and pushed; nothing is in anybody's head.

## 1. Where things are (read in this order, 10 minutes)
1. `tools/resume.sh` already ran at session start (or `bash bootstrap.sh`). It printed `CHECKPOINT.md` ("Do this next" is authoritative), the open tasks, other sessions' lanes, and the INBOX/OUTBOX tails.
2. `CLAUDE.md` - the working agreement (auto-loaded): the save ladder, rules, commands.
3. `TASKS.md` - the job list. KB-ids are the steps of plan section 12; a `[~]` line is claimed by a running session.
4. `BRIEF.md` - decisions that do not change (device, five decisions, owner answers, privacy).
5. `research/KEYBOARD-APP-PLAN.md` - the full plan. Read sections 1, 2, 3, 4, 12 first; section 6 (architecture), 8 (learning engine), 9 (translation), 10 (Gboard features), 13 (tests), 14 (risks) when a task points at them. Evidence tags: `[R]` read in a repo, `[W]` web snippet, `[K]` general knowledge (verify before relying), `[I]` inference, `[T]` only the tablet can settle.
6. `docs/` (HARDWARE, DICTIONARY, KEYBOARD-EXPORT, and later ARCHITECTURE and IF-THE-KEYBOARD-BREAKS) and `research/kestrel-ref/` (the browser's glide research: measured accuracy tables, ideas, decisions; read GLIDE_TYPING.md sections 2, 8, 9, 11 before phase 4).

## 2. How to work (short)
- After every completed step: `bash tools/ckpt.sh "what I did" "what comes next (file, function, command)"`. Hooks also auto-save after every tool call, but only YOU know the intent. Work counts only once pushed.
- A new owner request goes into `TASKS.md` in their words first. Tick a box only with proof (`bash tools/claim.sh <ID> --done "test or run id"`).
- Claim long tasks (`bash tools/claim.sh <ID>`) so a parallel session does not duplicate them.
- Say honestly what was NOT run on the real tablet. Answer every owner message in plain words and re-list the open items.

## 3. Repository map
```
core/    pure Kotlin/JVM (package app.kestrel.core.* at first, renamed once in one mechanical commit after the inherited tests are green). Glide decoder, lexicon, personal model, input model. No Android imports.
ime/     the Android app (module :ime, package app.swoop.keyboard): InputMethodService, KeysView, setup/diagnostics/settings, clipboard, emoji; later the `translate` package (the ONLY network code).
tools/   shell tooling (the save ladder, release scripts) AND, from KB-001, the Gradle JVM CLI that compiles word lists (task :tools:glideLexicon). Shell tooling lives in tools/*.sh.
eval/    JVM lab: GestureSim, GlideEval, replay runner, parameter sweeps (from KB-002).
docs/ research/ TASKS.md CHECKPOINT.md BUILDLOG.md INBOX.md OUTBOX.md .checkpoints/ .claude/ .github/workflows/
```
(Modules appear as their KB task is done; `TASKS.md` and `CHECKPOINT.md` say which exist.)

## 4. Build, test, ship
- `./gradlew --offline :core:test` (JVM tests: the main safety net) | `./gradlew :ime:testDebugUnitTest` | `./gradlew :ime:lintDebug` | `bash tools/test_handoff.sh` (self-test of the save/release tooling, also run by every `ckpt`).
- **Release check first, every time (the owner, 2026-12-26; rule 3 of "Standing rules for all work" in `CLAUDE.md`):** before a release, compare with the last released version. Nothing that worked may be broken, slower or gone, and no more battery, CPU or RAM than needed (look for battery leaks and races). Write what was tested, and what was not, into the handoff.
- Release (GitHub builds and signs; local builds are tests only): bump `versionCode`/`versionName` in `ime/build.gradle.kts` -> `bash ship.sh "note"` -> dispatch `.github/workflows/android.yml` via `mcp__github__actions_run_trigger` (`run_workflow`, `ref` = the session branch, inputs `full_build=true`, `note`) -> wait in a background loop -> the Release shows the APK -> `bash tools/record-release.sh swoop-v<version> "same note"` -> give the owner the Release link as plain tappable text on its own line. Never ship a tag twice. A tag PUSH from the sandbox is refused (the workflow creates it).
- Signing: the PUBLIC dev key in `signing/dev/` (owner decision 2026-11-17), pinned in `signing/CERT_SHA256`; never regenerate it.

## 5. Things that bite
- **The Browser repo is LINKED, not free to edit** (docs/KESTREL-LINK.md): its keyboard engine is a pinned copy of ours, its panel opens Swoop. Work there only on your own branch through `git -C /home/user/Browser ...` or absolute paths, never `cd` into it (its own hooks would commit and push there), never main. LinkMeter stays a read-only reference (copy files, never link them).
- The sandbox shell blocks network-looking commands (curl/wget), recursive-delete text, and writing absolute home-directory paths into files. Use GitHub MCP tools, git, Gradle, the Edit tool.
- Hooks: in the cloud sandbox with several repos under one session root the hooks are merged into the ROOT settings by `bash tools/install-hooks.sh` (it never touches other projects' hooks); with this repo as the only project the committed `.claude/settings.json` is read directly.
- The repo is PUBLIC (since 2026-11-17): everything committed, including the INBOX/OUTBOX chat copies, is world-readable. No exports, replay logs, keystores, APKs, screenshots of the owner's screen, secrets or personal data, ever. Emulators on GitHub runners (KVM) and Actions minutes are free for public repos.
- `INBOX.md`/`OUTBOX.md` contain the chat history of the project; they merge as unions.
- **Editors in the keyboard's OWN app report inside the call on Android 10** (the Setup try-it field, the Dictionary field; every emulator smoke test types into the first): the cursor report arrives before the edit call returns. `InputController` copes (`Guarded` editor, `early` reports, `inlineEditor`; found with the debug-only SwoopDiag trace lines of a real Android 10 run, never by guessing). Test such things with `FakeEditor.inlineSink` / `Rig(inlineReports = true)` and the fuzz in inline mode. Fuzz streams beyond the default scale have known limits (KB-101b, TASKS Q-SMARTSPACE).
- **Colours:** the keyboard is DARK by default and everything it shows is painted in its own colour (panel, strips beside a squeezed panel, the settings screens' framework theme): check a change in DAY mode on an emulator too (`symbols.png` of the smoke run), a white strip or title bar only shows there.
- The Android 16 emulator image sometimes shows an ANR dialog of its own launcher ("Quickstep isn't responding"): the smoke test turns `hide_error_dialogs` on; a failure "no text field on the Setup screen" with a screenshot of that dialog is the emulator, not Swoop.

## 6. Status
See `CHECKPOINT.md` (latest card) and `TASKS.md` (done boxes with proof). `BUILDLOG.md` lists the published releases (newest: Swoop 0.5.x, the photo layout; its layout facts and the choices made are in `docs/LAYOUT.md`, the Kestrel browser link in `docs/KESTREL-LINK.md`). The emulator smoke test (`.github/workflows/emu-smoke.yml`, api 29 and 36) is the proof of what really runs on Android: read its screenshots (artifact `emu-smoke-<api>`, fetch with `python3 -I /home/user/Browser/tools/emu/fetch_artifact.py <url> <empty folder>`).

<!-- R69 -->
### R69 DONE, released (run 53057634118, 2026-12-31): swoop-v0.7.0-alpha45 (code 56), built on `claude/aihub-keyboard-audit-j7e0ea`, released from `claude/speed-profile`
- **The order:** the whole fix list of `research/R69-audit.md` (F1 to F35) and the owner's two wishes: can the prediction of glided words, and its learning from typed words, be improved? Answer, plan and every number: `research/R69-build.md`. Boxes with commits: TASKS.md R69.
- **Left out, measured:** F24 (the live guess got worse), all arms of F25 and F31 (within chance). No screen or settings screen was changed; no new permission, library or asset. The one new sentence: translating says that it was turned off after its quiet minutes (an existing text).
- **Release check against alpha44:** all tests of both modules pass (core 1018, ime 532; 55 skipped ones are labs that need an env variable or data), lint clean, `tools/test_handoff.sh` green. With nothing learned the final words of 4 197 real swipes are the same to the letter. Glide search 2.5 ms before and after (also at a sentence start); reading the two words before the cursor 180-280 ns before, 70 ns after (server, not the tablet). Less disk work: the learned words are written once a minute while typing, not every 10 s. No new timer, thread or start-up work.
- **Emulator smoke test green** on Android 10 and 16 (runs 53057659244, 53057661222). APK 21.89 MB (alpha44: 21.89). Daily-use simulation (Android 10 emulator, with the Kestrel browser; run 53057669633): 50 OK, 0 FAIL, private-tab row OK (learning off). Its 5 WARN rows are the same as in the November runs (3 of them the test expecting a small letter where a sentence starts; "helo" and "wierd" are not corrected there, before or after). Memory after typing 85.5 MB there.
- **Not tested on a device (the owner's tablet or phone):** all of it. Look first at: the margins beside a squeezed keyboard (they now take touches), the pinch on the bar, a tapped word followed by a glide, the message box emptied by the app's own Send button.
- **The next release builds on `claude/speed-profile`.** The default branch does not hold it (the owner's call).
<!-- /R69 -->
<!-- R68 -->
### R68 DONE, released (run 53027748498, 2026-12-31): swoop-v0.7.0-alpha44 (code 55), built on `claude/swoop-copies-erase`, released from `claude/speed-profile`
- **The owner's words:** "make it delete and clear swoop clipboard also ... Delete all the clipboard, even the last item so nothing can paste" (TASKS.md R68). One press in his app Optimized (1.2 or newer) now erases every copy here, the pinned ones too. The keyboard's own "Clear all" keeps pinned ones, as before.
- **How:** `CopiesReceiver` (exported, no filter, hears only Optimized) -> `KeysService.eraseCopies` -> `ClipboardHost.eraseAll`, `ClipboardPanel.forget`, `KeyboardPresenter.copiesErased`; it answers by the broadcast's result code. Also: a copy that is gone from Android's clipboard is no longer offered on the strip (`ClipboardHost.capture` -> `forgetNewest`); the list stays then.
- **Design, tests, numbers against alpha43 (nothing slower or heavier), review:** `research/R68-erase-copies.md`. The other half: repo `tjshea90/Optimizer`, `docs/CLIPBOARD.md`.
- **Not tested on a device (the owner's tablet):** all of it.
- **The next release builds on `claude/speed-profile`.** The default branch does not hold it (the owner's call).
<!-- /R68 -->
<!-- R67 -->
### R67 (AI Hub work order 2026-12-31): swoop-v0.7.0-alpha43 (code 54), built on `claude/aihub-keyboard-audit-piip0d`, released from `claude/speed-profile`
- **The owner's report:** the keyboard sometimes crashes or does not show, and another keyboard ("linkmeter") comes up by itself. The order, the reasons and what was left out: `research/R67-audit.md`; boxes: TASKS.md R67.
- **Found:** holding the space bar 0.6 s switched to the next keyboard at once and for good (`KeysView.spaceHold`). It now opens Android's list (`onPickKeyboard` -> `onShowPicker` -> `KeysService.showPicker`); only the globe key switches directly.
- **Changed besides:** every service callback, posted answer and touch is contained (`KeysService.stage`, `KeyboardPresenter.contained`, `InputController.recover`, `KeysView.touch`); Errors on worker threads too; a failed start clears everything of the box before; the clipboard is not fetched again at every opening and a copied file is never opened; Diagnostics > "keyboard starts" also says who switched or ended the keyboard (`CrashLog.note`); smaller fixes F6 to F15, F17, F18.
- **How to read the record when it happens again (ask the owner for the Diagnostics text BEFORE "clear"):** "asked for the next keyboard" = the globe key was used; "keyboard list opened" = the space bar was held; "service ended, chosen keyboard: X" = Android ended Swoop and X was chosen; a "new process" start with no "service ended" before it = the process was killed or force-stopped. After a force-stop Android 10 chooses another keyboard by itself: no app can prevent that.
- **Not tested on a device (the owner's tablet):** all of it: the space hold under his thumb, a real crash or memory shortage, a big copied file, a real translation failure.
- **The next release builds on `claude/speed-profile`.** The default branch does not hold it (the owner's call).
<!-- /R67 -->
<!-- R66 -->
### R66 DONE, released (run 52593112884, 2026-12-29): swoop-v0.7.0-alpha42 (code 53), built on `claude/aihub-keyboard-review-05gnur`, merged into and released from `claude/speed-profile`
- **Base:** `claude/speed-profile` 880eb05 (alpha41 + 8 commits). The next release builds on `claude/speed-profile`. The default branch does not hold it (the owner's call).
- **The report** with every finding, its reason and the skipped ones: `research/R66-audit.md`. The boxes with their proof: TASKS.md R66. Glide measurements: `research/R66-glide-lab.md`.
- **What changed:** crash and start record in Diagnostics (`CrashLog`, code locations only, never a message), failures on background threads and in the show path are contained (`Io`, `GlideHost`, `KeysService.stage`, `KeyboardPresenter.startFailed`), the restart after an update never takes a shown keyboard away (`FreshStart`); hold Shift = capitals until switched off; second-thumb key loss (`KeysView.finishHeldKey`); capitals in caps boxes; "Learn: off" covers glides; the export keeps the judge weights; a deleted clipboard card stays deleted; resizing previews the real height and follows slow fingers; the default keyboard is about 15 % shorter; less work per glide, per save and per long copy; four confirm/refresh fixes in the screens; a quarter of the first word of a sentence is judged by what sentences begin with (`GlideDecoder.START_MIX`).
- **R8:** `-dontobfuscate` and line numbers are kept so that the crash record can be read (the source is public).
- **Not tested on a device (only the owner's hands can say):** how holding Shift feels, two fast thumbs, how smooth the resize is, the look of the shorter keys, a crash record written by a real crash, glide accuracy on the shorter keys.
- **The rare "keyboard does not appear":** no crash report exists, so the cause is not proven. The likely causes were closed; if it happens again, the Diagnostics text now says what it was. Ask for that text first.
<!-- /R66 -->
<!-- R65 -->
### R65 DONE (owner request 2026-12-24, branch `claude/swoop-glide-r65`, from alpha40): released as swoop-v0.7.0-alpha41 (code 52), run 51720484399
- **What it is:** the Diagnostics counters count every glide once; lessons wait until four more glided words stand behind a word (`GlideSession.waiting`), words erased later are mistakes; an erased word is the first box of the strip (`ErasedText`, `InputController.erasedOffer/putBackErased`, `KeyboardPresenter.showErased`); the new first look of the search (`GlideDecoder.quickWithLength/keepInOrder`); four fresh reviews, their findings fixed and tested. Numbers and what was dropped: `research/R65-lab-versus-hands.md`, section 6.
- **Proof:** engine suite 924 ok; app tests + lint run 51719180259; Android 10 emulator smoke run 51719297583; release run 51720484399. NOT run on the owner's tablet.
- **Next:** the owner's tablet checks (glides, the erased word, Diagnostics after a few days: the counters start honest from this version, so its percentages will look LOWER than before). Nothing else is open.
- **Next release builds on this branch** (`claude/swoop-glide-r65`), the newest line of Swoop.
- **How to work without an Android SDK:** the app's tests and the real-swipe labs run on GitHub (`gh api -X POST repos/tjshea90/keyboard/actions/workflows/android.yml/dispatches -f ref=<branch> -f 'inputs[lab]=true' [-f 'inputs[lab_test]=<filter>']`). `GlideParams.forPitchDp(..., r65 = false)` is the old search, for comparisons only.
<!-- /R65 -->
