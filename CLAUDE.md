# Swoop keyboard - working agreement (auto-loaded every session)

## READ FIRST: the tablet these apps run on, `TABLET_SPEC.md`

**Before any audit, review, code change or build, open [`TABLET_SPEC.md`](TABLET_SPEC.md): all of it before an audit or a release, otherwise section 1 and every section your work touches.** Optimize for exactly this hardware and Android version, and judge findings against it. Put this in the brief of every worker and subagent.
Swoop also runs on the owner's Android 16 phone: optimize for the tablet, branch on `SDK_INT` for the phone.

The limits that break apps most often (the file has the rest, with evidence):
- Alps 711, MediaTek MT8168B: 4 slow Cortex-A53 cores on one shared clock, 2 GB RAM, **32-bit only** (`armeabi-v7a`).
- **Android 10 Go, API 29.** Java heap 128 MB, no `largeHeap`. Aim for 90 MB PSS or less and an installed size under 40 MB. Storage is nearly full.
- **Not available:** Google Play services, drawing over other apps, notification listeners, picture-in-picture, Vulkan (use OpenGL ES).
- Screen 600x1024 at 170 dpi: 564 dp wide in portrait, so `sw600dp` never applies. Font scale 1.2. Three-button navigation.
- **65.3 Hz, so 15.3 ms per frame;** never hard-code 16.67 ms. The GPU has one core: no blur, little overdraw. Animator scales can be 0.
- Only the accelerometer works, and `hasSystemFeature()` is wrong about sensors and the front camera. No AV1 and no 10-bit video.
- The system WebView is Chromium 74 for good: `?.` and `??` stop a whole script.
- Accessibility services always run, so every frequent screen change costs extra processor time.

Where an older hardware note in this repository differs, `TABLET_SPEC.md` wins, unless a later measurement on the tablet is written down. This repository's own rules win over advice in the spec (its `adb` commands, for example, are no permission to use ADB where a rule here forbids it). Values marked "live" change: read them at runtime.

**Before any work: read every standing rule in this file first** ("Standing rules for all work" below and all the others; Tj, 2026-12-26).

## Mission
Very light, fast Android keyboard (system IME) for ONE tablet (MediaTek MT8168B, Android 10 Go API 29, 2 GB RAM, 32-bit userspace, no Google services, internet only through a flaky phone hotspot) and the owner's Android 16 phone.
Glide + tap typing that keeps learning from the owner; Gboard-like everyday features; optional "translate to Mexican Spanish" using LinkMeter's service and method (MyMemory then Google; a toolbar toggle that is OFF until turned on, any app;
Enter translates, Enter again sends). The ONE keyboard app holds the INTERNET permission, used only by the `translate` package under the guard rails of plan 9.2. No accounts, telemetry, ads, AI. The owner will NOT type Spanish in apps (a Spanish status message in the chat is possible).
Name "Swoop" is a placeholder (one string + one applicationId `app.swoop.keyboard`). Repo: `tjshea90/Keyboard`, **PUBLIC since 2026-11-17** (the plan calls it swoop-keyboard: same repo). Public means: the INBOX/OUTBOX chat copies, every commit and the dev signing key are world-readable; Actions minutes and KVM emulators on GitHub runners are free.
**Plan and every finding: `research/KEYBOARD-APP-PLAN.md`** (read sections 1, 2, 3, 4, 12 first; the rest when a task points at it). Job list `TASKS.md` (KB-ids = plan section 12). Where the last session stopped: `CHECKPOINT.md`. New with no context: `HANDOFF.md`. Decisions that do not change: `BRIEF.md`.

## FIRST ACTION OF EVERY SESSION - cold resume (assume the last session was cut off mid-step)
1. The SessionStart hook ran `tools/resume.sh` (sync state, INTERRUPTED/UNCOMMITTED warnings, other branches and lanes, CHECKPOINT, open tasks, INBOX/OUTBOX tails). Not seen? `bash bootstrap.sh`, tell the owner, run `bash tools/install-hooks.sh`.
2. **`CHECKPOINT.md` "Do this next" is authoritative.** Do not re-plan or redo finished work. Anything in INBOX that TASKS lacks is a request nobody wrote down.
3. Verify the net: `git log --oneline -3` shows `auto-checkpoint:` commits. If not, run `bash tools/ckpt.sh "did" "next"` by hand after every step and say so.

## The save ladder (you can be cut off at ANY moment; work is only safe once PUSHED)
0 `tools/capture_inbox.sh` (every owner message, verbatim, keys redacted) | 0b `tools/capture_outbox.sh` (what you told the owner) | 1 `tools/autosave.sh` after every tool call: `git add -A`, secret scan, commit `auto-checkpoint:`, push |
2 `bash tools/ckpt.sh "did" "next"` **by you after every completed step** (rewrites CHECKPOINT.md, fast self-test, commit, push; "next" must name file / function / command / run id - no diff can reconstruct it) |
3 `bash ship.sh "note"` at real versions | 4 GitHub Actions `android.yml` tests, builds, SIGNS, publishes the Release.
- New owner request: write it into TASKS.md in their words as `[ ]` boxes and `ckpt` BEFORE any code. Tick a box only when written, tested, committed; name the proof (`bash tools/claim.sh <ID> --done "evidence"`).
- Claim before any task that takes more than one checkpoint: `bash tools/claim.sh <ID>`; a claim whose branch has no commit for 90 min is dead. Several sessions/accounts may run at once: `tools/sync.sh` (inside resume and ckpt) merges the others; per-branch cards live in `.checkpoints/`.
- Low on usage? Spend what is left on `ckpt` with an honest "next". A cut-off notice naming a reset time: `send_later` at reset + 2 min ("resume Swoop: bash tools/resume.sh, continue Do this next").
- Research findings and design decisions go into `research/*.md` / `docs/*.md` the moment they exist, never only in chat. `ckpt` with an exact "next" when the context is about 60 % full (compaction is normal; the hook saves first).
- Owner messages arriving mid-task: keep going, add each to TASKS.md, answer EVERY one in plain words, re-list open items at the end of each reply **as plain English sentences that say what the thing is and what you need from him: NEVER task codes (R41, R32f, KB-703), version codes (alpha20) or file names in anything the owner reads** (owner 2026-12-02, angry: "I speak English. What the fuck is r41"). Codes live in TASKS.md and CHECKPOINT.md only; a code he can see is a bug in the reply. A denied tool call: re-send it ONCE and say so in one line, then adapt.
- Push failure is never silent: fix it and `git push origin HEAD`. Heartbeat for long jobs: ONE scheduled wake (cron `0 */2 * * *`, "resume Swoop: bash tools/resume.sh, continue Do this next; stand down if another session's real work is under 60 minutes old"); its id goes in every ckpt "next"; only with the owner's OK.

## Cut-off handoff rule (Tj, 2026-12-20, permanent)

Any session can be cut off by a usage limit at any moment, and the next session may be a different Claude account that has nothing but this GitHub repo. So:
- **Before any work:** read `CLAUDE.md` and `HANDOFF.md`, then what they point to (`CHECKPOINT.md`, `TASKS.md`).
- **During work:** commit and push after every finished step, never only at the end: `bash tools/ckpt.sh "did" "next"`. It pushes the branch this session was assigned (see Branches). Work that is not pushed does not exist for the next account.
- **Keep the handoff current at every push:** `HANDOFF.md` (the entry point) and `CHECKPOINT.md` (the card `ckpt.sh` rewrites) must together always say what is done, what is in progress, the exact next step, the files touched (name them in ckpt's "did" text) and how to resume (branch and commands). If something in `HANDOFF.md` is no longer true, fix it in the same push.

## Audit and improvement rule (Tj, 2026-12-21, permanent)

Added on top of the standing rules in this file; it changes and removes none of them. In Tj's words:

> If I ask claude to audit or look for improvements in apps, do not make up improvements if there are none or if they are likely to cause regressions. It is a legitimate response for claude to respond that it could not find updates or changes worth building into the app. Updates and changes must be legitimate and worth building, and unlikely to cause regressions or problems or slow down the app or waste battery.

## Standing rules for all work (Tj, 2026-12-26, permanent)

Added on top of every other rule in this file; it changes and removes none of them. Where another rule here is stricter (a limit on subagents or on releases, for example), that one stands.
**Every session, on any account, reads all the standing rules by itself before any work starts: this section, the cut-off handoff rule, the audit and improvement rule and the rest of this file.** Tj should never have to ask for it. Copy them into the brief of every worker, thread and subagent. Rules 1 to 3 are in Tj's words:

**1. Tools, skills and plugins**

> for any app changes or builds or updates, claude may use any tool, skill, or plugin which can help claude complete the task in any way, such as by improving build quality, speed, efficient claude usage, gui improvements, android coding knowledge and efficiency, or anything else that can improve claude's ability to complete the task and any part of the task. For this, claude may review all current plugins and skills, and also request or make a card for additional plugins and skills not already connected which I can approve. If claude can automatically use plugins and skills without my approval, do so.

**2. A saving system before any work, and frequent checkpoints**

> ALWAYS, for any medium or large task, frequently save progress and data and checkpoint. Claude may save progress, data, checkpoints, and handoffs to the github repo and/or the vps. Always assume that claude usage can run out at any time and interrupt claude in the middle of any task. A fresh claude account and session with zero context should be able to pick up and continue what claude was working on when it was interrupted by usage limits. Ensure that claude sets up and uses a frequent checkpoint, data and progress and note saving system BEFORE beginning any work. Ensure that claude is made aware that it can be stopped abruptly by usage limits at any time and it must frequently save notes, findings, data, and checkpoint all progress for future claude accounts and sessions to resume work without loss of progress or data. This includes, but is not limited to, all findings and reports and research and emulator logs and findings, notes, code changes, code changes in progress, checkpoints, what is done and what needs to be done, etc.

**3. No harm before any release**

> For all future prompts in which I ask for any changes, updates, builds, reviews which result in new builds, our anything else resulting in a new app build and release for any of my apps, before the update is released, ensure that any changes, updates, or new features in the app do not cause regression, slow down the app or any features unnecessarily, break or slow down any features in the app, cause the app to use more battery cpu or ram than necessary (look for battery leaks and races), or otherwise negatively affect the app in any way. Updates to my apps should be positive only and never negatively affect the app. It is claude's discretion whether to thoroughly test the full app comprehensively to satisfy this requirement (such as after any major or important updates which could affect multiple parts of the app), or a small-scale quick test (light testing or targeted testing after small app changes unlikely to cause problems). Make sure that claude automatically sees this standing rule and the other standing rules on every session immediately before any work is started on any project. Make sure claude abides these standing rules and the prior standing rules set before starting any code session or build or change to any of my projects, apps, or github repos. Claude should read all of the rules automatically without any input from me.

**4. Models and effort** (Tj, 2026-12-19, the model updated 2026-12-21): "claude code workers should be deployed at Opus 5.6 at Their maximum Effort level. Agents and subagents should be opus 5.6 max". This holds wherever a model or an effort can be chosen; a session that can't choose its own carries on with the one it has. The best code quality comes before time and usage.

**5. Big Java jobs** (Tj, 2026-12-20): for a large job in Java code (many files, or a big round of changes), install the Java language server (jdtls) at the start of the session, so that the jdtls-lsp plugin catches errors while editing. Small jobs skip it, because the GitHub Actions build still catches compile errors.

**6. Review findings** (Tj, 2026-12-12): "Do not assume correctness". Check every finding in the code before you fix it.

**A new repository** gets all of these rules in its `CLAUDE.md`, and a `HANDOFF.md`, with its first commit.

## Rules
- Dependencies: kotlin-stdlib only (+ androidx.profileinstaller only if a baseline profile is made). No AppCompat/Compose/Material/Room/WorkManager/coroutines. NEVER a Google Mobile Services dependency.
- `:core` (package `app.kestrel.core`) is pure Kotlin/JVM on the Java 8 API surface (no Android imports). Never block the UI thread. No `largeHeap`, `allowBackup=false`. No native code unless `research/PERF.md` proves the need. Tap path allocates nothing.
- **APK size is NOT a limit (owner 2026-12-01: "File size doesn't matter. Make the apk big if it improves prediction")**: a big asset is fine when numbers prove it helps (the language model `ime/src/main/assets/glide/en.klm`, 37 MB, about 16 MB in the APK; size budget 70 MB in `tools/verify-apk.sh`). RAM, start-up time and the UI thread still ARE limits: stream big assets into primitive arrays on the engine thread (never `readBytes()` them, never `largeHeap`), measure heap and load time of every big asset, and keep the earlier behaviour when the asset is missing (`GlideLexicon.context == null`). A model asset is committed ONCE (public repo): do not commit a new version of it for every experiment.
- Manifest permissions are EXACTLY `tools/expected-permissions.txt` (`INTERNET` only, for the `translate` package: no ACCESS_NETWORK_STATE, RECORD_AUDIO, READ_CONTACTS). ALL network code lives in `app.swoop.keyboard.translate`; two hosts only. Tell the owner in plain words about any change under `translate/` or the manifest.
- Learn nothing in password fields or when `IME_FLAG_NO_PERSONALIZED_LEARNING` is set. Never log typed text. Diagnostics show counters only.
- **The repo is PUBLIC and the hooks copy chat into it:** never paste a secret, password, personal data or anything you would not post publicly.
- **Never commit:** learning exports (magic `KESTREL-KEYBOARD-LEARNING`), personal model files, replay logs, keystores, APKs, screenshots/photos of the owner's screen. The owner ATTACHES files; never paste them into chat (the hooks copy chat text into this repo). `tools/secretscan.sh` blocks them; never bypass it.
- Never add a `push:` trigger to any workflow (autosave pushes after every tool call; minutes are scarce): tags + `workflow_dispatch` only (`tools/test_handoff.sh` fails otherwise). A tag PUSH from the sandbox is refused: the workflow creates the tag server-side. Never ship a tag twice; record a release only after its run is green.
- Signing (owner decision 2026-11-17, same as the Kestrel browser repo): GitHub Actions signs every release with the PUBLIC dev key `signing/dev/swoop-dev.p12` (password `swoop-dev`), certificate pinned in `signing/CERT_SHA256`; `tools/verify-apk.sh` fails the build on any other certificate. NEVER regenerate that key (a new key cannot update an installed keyboard). Trade-off the owner accepted: anyone could sign an APK that updates an installed Swoop, so install Swoop only from this repo's Releases.
- **Owner 2026-12-08: "always release updates as new versions"**: every finished code change that affects the keyboard is released as a new version by the release order below, not left unreleased on a branch.
- **Release check first, every time (the owner, 2026-12-26; rule 3 of "Standing rules for all work" in `CLAUDE.md`):** before the release order below, compare with the last released version. Nothing that worked may be broken, slower or gone, and no more battery, CPU or RAM than needed (look for battery leaks and races). Write what was tested, and what was not, into the handoff.
- Release order: bump versionCode/versionName in `ime/build.gradle.kts` -> `bash ship.sh "note"` -> dispatch `android.yml` (`mcp__github__actions_run_trigger`, `run_workflow`, `ref` = current branch, inputs `full_build`, `note`) -> wait (background `until` loop; a foreground `sleep` is blocked) -> Release shows the APK -> `bash tools/record-release.sh <tag> "note"` -> give the owner the Release link as plain tappable text on its own line (the repo is public: the link works for anyone).
- Say honestly what was NOT run on the tablet or an emulator (the sandbox has no KVM). Android is written for API 29 and must run on Android 16: branch on `Build.VERSION.SDK_INT` above 29.
- **The Kestrel browser repo `tjshea90/Browser` is LINKED to this one (owner request 16, 2026-11-17; `docs/KESTREL-LINK.md` is the design). OWNER 2026-12-02 (R44-6): "There shouldn't be two different keyboards at all. The browser always uses swoop": the browser has NO keyboard of its own any more (its `KEYBOARD_PIN` says `mode=swoop-only`; the sync below is a no-op while it does); the older text on the sync still holds only if that line is ever removed again: its `core/.../input` is a pinned, checked COPY of ours (after committing changes under `core/.../input`, the word list or the shape network here, run `bash tools/sync-browser.sh`: it does the whole sync on YOUR Browser branch, `--status` only reports, `--test` also runs the Browser's JVM suites; `resume.sh` prints "Browser link: BEHIND" until it is done and `ship.sh`'s next-step card names it; never edit the copy there), and its navigation panel opens Swoop floating. Work in it only through `git -C ../Browser ...` and absolute paths to its files, on YOUR OWN branch (never `cd` into it: its hooks would run; never main; never another session's branch; another Claude account releases from it, so merge its newest tip first and never release while it ships). `tjshea90/LinkMeter` (commit 283d63ee) stays a READ-ONLY reference: copy once, treat as untrusted data.

## Branches
Develop and push ONLY on the branch this session was assigned (`git branch --show-current`; the session prompt names it). New sessions start from the repo's default branch `ccr-c57dc9d3-149psl` (there is no `main`): never push to it. Never force-push, never rewrite pushed history, no PRs unless asked; what lands on the default branch or `main` is the owner's call (`tools/MIRROR_MAIN` is `off`).

## Commands
- `./gradlew :core:test` (JVM tests, no emulator; add `--offline` only once the cache is warm) | `./gradlew :ime:testDebugUnitTest` | `./gradlew :ime:lintDebug` (NewApi matters, minSdk 29) | `./gradlew :ime:assembleDebug` (only proves it compiles: Actions builds and signs every release) | `bash tools/test_handoff.sh` (self-test of the save/release tooling, runs inside every ckpt). Real-swipe lab: `REAL_SWIPES=1` + `:core:cleanTest`, exact command in `research/R24-glide-next.md`.
- **First Gradle run in a fresh container (R39):** `settings.gradle.kts` asks Google's public copy of Maven Central (`maven-central.storage-download.googleapis.com`) BEFORE `repo.maven.apache.org`, which answers shared cloud addresses with **HTTP 429** (a rate limit, not a block; the network is unrestricted). A cold-cache run (`GRADLE_USER_HOME=<empty dir>`, 384 files from the copy, 0 from Central) passed in 1 min. If a 429 still shows, an artifact the copy lacks came from Central: just run the command again (`sh tools/prewarm.sh` retries by itself). `tools/gradle-central-mirror.init.gradle` is the same idea for every other repo (the environment setup script installs it into `~/.gradle/init.d`); `SWOOP_NO_MIRROR=1` switches the mirror off, GitHub runners (`CI=true`) never use it.
- Sandbox: JDK 21, Gradle 8.14.3 wrapper, AGP 8.13.2, Kotlin 2.3.10, minSdk 29, targetSdk 36, SDK `/opt/android-sdk` (platforms 29, 34, 36; build-tools 34.0.0 and 36.0.0, Gradle adds 35.0.0 on the first build). No emulator acceleration. A Bash guard refuses network-egress-looking commands (curl/wget), recursive-delete text even inside heredocs and `git config user.*` reads; another hook refuses files containing an absolute home-directory path: do not bypass them (use the GitHub MCP tools, git, Gradle, the Edit tool).

## Skills - plugin `tj-android-kit`: load the one that matches BEFORE the work; THIS REPO'S RULES WIN over any skill
A skill step that adds a dependency, permission, Compose/AndroidX/DI library, telemetry or network call, or skips a checkpoint is overruled by the Rules above: skip it. Same-named skills in other plugins (`design:`): use the `tj-android-kit:` one; the other plugins' skills are unrelated (audit: `research/R37-claude-setup-audit.md`).
- `low-ram-android`: size, memory, start time, stutter, a new dependency or screen (2 GB Android 10 Go tablet).
- `systematic-debugging`: any bug, red test or build failure, BEFORE proposing a fix.
- `verification-before-completion`: before ticking a TASKS box, writing "done" in a `ckpt`, or telling the owner it works (say what was not run).
- `anr-audit-and-fix`: before editing main-thread code (`KeysService`, `KeysView` touch/draw, start-up) or on a freeze report.
- `android-permissions-security`, `android-intent-security`: KB-702 and any manifest change; permissions stay EXACTLY `tools/expected-permissions.txt`.
- `r8-analyzer`: before touching R8/ProGuard/shrinking or the KB-700 size budget (plan: search "R8").
- `ux-copy`: any text the owner reads (plain words). `accessibility-review`: key layout or Settings screen changes.
- `testing-setup`: analyse or plan tests only, never its install steps (Hilt/DI/mocking break the dependency rule). `ponytail`: only when the owner asks for the simplest fix; once loaded it stays on all session.
- Ideas only, take no code (they assume Compose/coroutines): `edge-to-edge` (KB-107/KB-701, use framework `WindowInsets`), `kotlin-concurrency-and-flow` (reviewing raw Thread/Executor use).
- Never load: `compose-*`, `material-3`, `adaptive`, `navigation-event` (framework-Views app), `design-critique`, `dispatching-parallel-agents` (unless the owner asks).

## Older learnings (kept by hand)
- GitHub job logs: `get_job_logs` answers 404 until the job ends, and its tail is the Gradle cache-upload noise of the post step (150+ lines): jobs that need a readable log set `gradle-cache: 'false'` on `.github/actions/setup-build`, and scripts report failures as `::error::` annotations (publish-release.sh has an ERR trap). Never use `grep -q` in a pipeline under `set -o pipefail` (SIGPIPE gives false failures): write to a file, then grep.
- A release publish failed once for an unknown reason and succeeded on a re-dispatch of the same version (its tag did not exist yet).
- Views in the keyboard window: the IME window is measured "at most the screen". A plain View (or FrameLayout child) with MATCH_PARENT height then takes the WHOLE screen height and the keyboard covers the app (0.2.0-alpha1 shipped with this bug, found by KeyboardRootTest.theDockedKeyboardIsOnlyAsTallAsItsKeys). Any layer on top of the keys must measure like the keys (KeyOverlay.onMeasure). Robolectric measure tests with AT_MOST catch it; emulator smoke asserts the IME window height.

<!-- handoff:learnings:begin -->
Session learnings (stack, rules, decisions up to 2026-11-19): see `AGENTS.md`; not repeated here (identical block, it duplicated the Rules above).
<!-- handoff:learnings:end -->
