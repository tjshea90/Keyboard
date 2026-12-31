#!/usr/bin/env bash
# test_handoff.sh - hermetic self-test of the handoff/checkpoint/release tooling itself (~10 seconds).
# Runs as a fast check inside ckpt.sh, as a ship.sh gate, and as the first gate of the android.yml workflow. It builds a throwaway
# clone with a fake remote and never touches the real settings file or the real remote.
#   bash tools/test_handoff.sh        # exit 0 = all green
set -uo pipefail
D="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
PASS=0; FAIL=0
ok(){ PASS=$((PASS+1)); }
bad(){ FAIL=$((FAIL+1)); echo "  FAIL  $1"; }
check(){ if eval "$2" >/dev/null 2>&1; then ok; else bad "$1"; fi; }
unset CLAUDE_PROJECT_DIR SWOOP_ALLOW_MAIN

# ---------------------------------------------------------------- workflow minute rules (the owner's rule on all repos: minutes are scarce)
# R69: the whole push: block is read (branches after tags used to pass), and so are the short forms `on: push` / `on: [push]`.
tags_only_push(){ python3 -I - "$1" <<'PY'
import sys, re
lines = [l for l in open(sys.argv[1]).read().splitlines() if l.strip() and not l.lstrip().startswith('#')]
indent = lambda l: len(l) - len(l.lstrip())
value = lambda v: re.sub(r'(^|\s)#.*$', '', v).strip()
in_on = False
for i, l in enumerate(lines):
    if indent(l) == 0 and not l.startswith('-'):
        m = re.match(r"""["']?on["']?\s*:(.*)$""", l)
        in_on = bool(m)
        if m and re.search(r'\bpush\b', value(m.group(1))): sys.exit(1)
        continue
    if not in_on: continue
    if indent(l) <= 2 and re.match(r"""\s*-\s*["']?push\b""", l): sys.exit(1)
    m = re.match(r"""  ["']?push["']?\s*:(.*)$""", l)
    if not m: continue
    if value(m.group(1)): sys.exit(1)
    body = []
    for n in lines[i+1:]:
        if indent(n) <= 2: break
        body.append(n)
    keys = [n.strip().split(':')[0] for n in body if indent(n) == indent(body[0]) and not n.lstrip().startswith('-')]
    if 'tags' not in keys or any(k not in ('tags', 'tags-ignore') for k in keys): sys.exit(1)
sys.exit(0)
PY
}
for W in "$D"/.github/workflows/*.yml; do
  [ -f "$W" ] || continue
  # No `push:` trigger that is not tags-only (autosave pushes after every tool call).
  if tags_only_push "$W"; then ok; else bad "$(basename "$W") has a non-tag push trigger (would burn Actions minutes)"; fi
done
mkdir -p "$T/samples"
printf "on:\n  push:\n    tags: ['v*']\n\n    # c\n    branches: [main]\n" > "$T/samples/late.yml"
printf 'on: [push, workflow_dispatch]\n' > "$T/samples/short.yml"
printf 'on: push\n' > "$T/samples/word.yml"
printf "on:\n  push:\n    tags:\n    - 'v*'\n  workflow_dispatch:\n" > "$T/samples/good.yml"
check "the push-trigger check refuses branches after tags and the short forms, and accepts tags only" 'tags_only_push "$T/samples/good.yml" && ! tags_only_push "$T/samples/late.yml" && ! tags_only_push "$T/samples/short.yml" && ! tags_only_push "$T/samples/word.yml"'

# A workflow file that does not parse silently LOSES its triggers (GitHub then says "Workflow does not have 'workflow_dispatch' trigger"): a colon inside a step name does it.
if python3 -I -c "import yaml" >/dev/null 2>&1; then
  for W in "$D"/.github/workflows/*.yml; do
    [ -f "$W" ] || continue
    if python3 -I - "$W" <<'PY'
import sys, yaml
d = yaml.safe_load(open(sys.argv[1]))
on = d.get(True, d.get('on')) or {}
name = sys.argv[1].rsplit('/', 1)[-1]
if name == 'android.yml':
    wd = on.get('workflow_dispatch') if isinstance(on, dict) else None
    if not isinstance(wd, dict) or 'note' not in (wd.get('inputs') or {}) or 'full_build' not in (wd.get('inputs') or {}):
        sys.exit(1)
sys.exit(0)
PY
    then ok; else bad "$(basename "$W") does not parse as YAML or lost its workflow_dispatch inputs (a colon inside a step name does that)"; fi
  done
fi
check "android.yml publishes with 'gh release create --target' (a tag PUSH from the sandbox is refused with 403)" 'grep -q "gh release create" "$D/.github/workflows/android.yml" && grep -q -e "--target" "$D/.github/workflows/android.yml"'
check "android.yml can write the Release (permissions: contents: write)" 'grep -q "contents: write" "$D/.github/workflows/android.yml"'

# ---------------------------------------------------------------- the repo's own wiring
check "the Browser link is wired in: tools/sync-browser.sh exists, resume.sh prints its status and ship.sh's next-step card names it (owner R40-6)" '[ -f "$D/tools/sync-browser.sh" ] && grep -q "sync-browser.sh --status" "$D/tools/resume.sh" && grep -q "tools/sync-browser.sh" "$D/ship.sh"'
check "every tools/*.sh and ship.sh passes bash -n" 'for f in "$D"/tools/*.sh "$D"/ship.sh "$D"/bootstrap.sh; do bash -n "$f" || exit 1; done'
check ".claude/settings.json is valid JSON and every hook command points at an existing tools/ script" 'python3 -I - "$D" <<PY
import json, re, sys, os
d = sys.argv[1]
s = json.load(open(os.path.join(d, ".claude/settings.json")))
n = 0
for ev in s["hooks"].values():
    for e in ev:
        for h in e["hooks"]:
            m = re.search(r"tools/([A-Za-z_.-]+\.sh)", h["command"])
            assert m and os.path.isfile(os.path.join(d, "tools", m.group(1))), h["command"]
            n += 1
assert n >= 6, n
PY'
star_hook(){ python3 -I -c 'import json,sys
sys.exit(0 if all(any(e.get("matcher")=="*" and "posttool.sh" in json.dumps(e) for e in json.load(open(p))["hooks"]["PostToolUse"]) for p in sys.argv[1:]) else 1)' "$@"; }
check "a PostToolUse hook with matcher * (every tool, MCP included) is registered in settings and template" 'star_hook "$D/.claude/settings.json" "$D/tools/session-root-hooks.json"'
printf '{"hooks":{"PostToolUse":[]}}' > "$T/samples/nohook.json"
check "that hook check reads the second file too" '! star_hook "$D/.claude/settings.json" "$T/samples/nohook.json"'
# the APK permission list must include the uses-permission-sdk-23 form (run with verify-apk.sh's own sed program)
PSED="$(grep -o 's/^uses-permission[^"]*/p' "$D/tools/verify-apk.sh")"
printf "uses-permission: name='a.B'\nuses-permission-sdk-23: name='a.C'\n" > "$T/samples/perm.txt"
check "verify-apk lists both forms of a permission" '[ -n "$PSED" ] && [ "$(sed -n "$PSED" "$T/samples/perm.txt" | tr "\n" " ")" = "a.B a.C " ]'
check "the hook template is valid JSON with the Swoop marker on every command" 'python3 -I -c "
import json,sys
t=json.load(open(sys.argv[1]))
cmds=[h[\"command\"] for ev in t[\"hooks\"].values() for e in ev for h in e[\"hooks\"]]
assert cmds and all(\"swoop-checkpoint-hooks\" in c for c in cmds)
" "$D/tools/session-root-hooks.json"'
check "signing/CERT_SHA256 pins the certificate of the public dev key signing/dev/swoop-dev.p12" '[ "$(keytool -list -v -keystore "$D/signing/dev/swoop-dev.p12" -storetype PKCS12 -storepass swoop-dev -alias swoop-dev 2>/dev/null | sed -n "s/.*SHA256: *//p" | head -1 | tr -d ":" | tr "A-F" "a-f")" = "$(tr -d " \r\n" < "$D/signing/CERT_SHA256")" ]'
check "the only keystore in the repo is the public dev key in signing/dev/" '! git -C "$D" ls-files 2>/dev/null | grep -E "\.(jks|keystore|p12)$" | grep -qv "^signing/dev/"'
check "settings.gradle.kts asks the Google copy of Maven Central BEFORE mavenCentral() in both repository lists (R39: Central answers HTTP 429), and the init script is valid" 'python3 -I -c "
import re,sys
t=open(sys.argv[1]).read()
blocks=re.findall(r\"repositories \\{(.*?)\\n    \\}\", t, re.S)
assert len(blocks)==2, len(blocks)
for b in blocks: assert \"centralMirror\" in b and b.index(\"centralMirror\") < b.index(\"mavenCentral()\"), b
assert \"maven-central.storage-download.googleapis.com\" in t
i=open(sys.argv[2]).read(); assert \"centralMirror\" in i and \"catch (Throwable\" in i
" "$D/settings.gradle.kts" "$D/tools/gradle-central-mirror.init.gradle"'
check "tools/MIRROR_MAIN is on or off" 'grep -Eq "^(on|off)$" "$D/tools/MIRROR_MAIN"'
check "HANDOFF.md, BRIEF.md, TASKS.md, BUILDLOG.md and CLAUDE.md exist" '[ -f "$D/HANDOFF.md" ] && [ -f "$D/BRIEF.md" ] && [ -f "$D/TASKS.md" ] && [ -f "$D/BUILDLOG.md" ] && [ -f "$D/CLAUDE.md" ]'
check "the app is readable through appinfo.sh (version, tag, asset) and only swoop-v tags count" '[ "$(bash "$D/tools/appinfo.sh" tag)" = "swoop-v$(bash "$D/tools/appinfo.sh" vname)" ] && [ -n "$(bash "$D/tools/appinfo.sh" asset)" ] && bash "$D/tools/appinfo.sh" of-tag swoop-v1.0 && ! bash "$D/tools/appinfo.sh" of-tag kestrel-v1.0'
check "BUILDLOG.md lines have the format the gates read (| tag | code N | time | note)" '! grep -E "^\| " "$D/BUILDLOG.md" | grep -vqE "^\| swoop-v[^ |]+ \| code [0-9]+ \| "'
check "no workflow or script points git or gh at the Browser repo (read-only reference): no clone/push URL, no cd into it" '! grep -rEIl "github\.com/tjshea90/Browser|tjshea90/Browser\.git|cd +/home/user/Browser|git +-C +/home/user/Browser +(push|commit|add|reset|checkout|merge)" "$D/tools" "$D/.github" "$D/ship.sh" "$D/bootstrap.sh" 2>/dev/null | grep -v test_handoff.sh | grep -q .'
check "the privacy rules are in .gitignore (keystores, APKs, learning exports, replay logs)" 'grep -q "\*.jks" "$D/.gitignore" && grep -q "\.apk" "$D/.gitignore" && grep -q "replay" "$D/.gitignore" && grep -q "personal" "$D/.gitignore"'

# ---------------------------------------------------------------- fixture repo + fake remote
git init -q --bare "$T/remote.git"
git clone -q "$T/remote.git" "$T/work" 2>/dev/null
mkdir -p "$T/work/tools" "$T/work/ime" "$T/work/signing"
cp "$D"/tools/*.sh "$D"/tools/fit-brief.py "$D"/tools/session-root-hooks.json "$D"/tools/MIRROR_MAIN "$D"/tools/expected-permissions.txt "$T/work/tools/" 2>/dev/null
echo off > "$T/work/tools/MIRROR_MAIN"
cp "$D"/ship.sh "$D"/signing/CERT_SHA256 "$T/work/" 2>/dev/null
cp "$D/.gitattributes" "$T/work/.gitattributes" 2>/dev/null
mv "$T/work/CERT_SHA256" "$T/work/signing/CERT_SHA256"
cd "$T/work" || exit 1
rm -f tools/test_handoff.sh   # the fixture must not recurse into this test via ckpt.sh
git config user.email t@t; git config user.name t
printf '        versionCode = 1\n        versionName = "0.1.0"\n' > ime/build.gradle.kts
printf '# BUILDLOG\n' > BUILDLOG.md
printf '# TASKS\n- [ ] first task\n' > TASKS.md
git checkout -q -b sess1
export CLAUDE_HOOK_SETTINGS="$T/settings.json" CLAUDE_REPO_ROOT="$T"   # never the real file

# ---------------------------------------------------------------- hooks installer
echo '{"permissions":{"allow":["Bash"]},"hooks":{"Stop":[{"hooks":[{"type":"command","command":"echo other # launcher-checkpoint-hooks"}]}]}}' > "$CLAUDE_HOOK_SETTINGS"
check "install-hooks reports MISSING before install" '! bash tools/install-hooks.sh --check'
check "install-hooks installs"                      'bash tools/install-hooks.sh --quiet && bash tools/install-hooks.sh --check'
check "install-hooks is idempotent (no change)"     'B=$(cat "$CLAUDE_HOOK_SETTINGS"); bash tools/install-hooks.sh --quiet; [ "$B" = "$(cat "$CLAUDE_HOOK_SETTINGS")" ]'
check "install-hooks keeps permissions + a sibling repo's hook" 'python3 -I -c "
import json,os
d=json.load(open(os.environ[\"CLAUDE_HOOK_SETTINGS\"]))
assert d[\"permissions\"][\"allow\"]==[\"Bash\"]
assert any(\"launcher-checkpoint-hooks\" in h[\"command\"] for e in d[\"hooks\"][\"Stop\"] for h in e[\"hooks\"])
assert any(\"swoop-checkpoint-hooks\" in h[\"command\"] for e in d[\"hooks\"][\"Stop\"] for h in e[\"hooks\"])
"'
check "hooks point only at this repo's tools/" 'python3 -I -c "
import json,os
d=json.load(open(os.environ[\"CLAUDE_HOOK_SETTINGS\"]))
cmds=[h[\"command\"] for ev in d[\"hooks\"].values() for e in ev for h in e[\"hooks\"] if \"swoop-checkpoint-hooks\" in h[\"command\"]]
assert cmds and all(\"$PWD/tools/\" in c and \"*\" not in c for c in cmds), cmds
"'
# the single-repo case: the repo IS the session root, its committed settings are read directly and nothing else is written
mkdir -p .claude; cp "$D/.claude/settings.json" .claude/settings.json
check "install-hooks: when the repo is the session root it only checks the committed settings (writes nothing elsewhere)" 'S0=$(cat "$CLAUDE_HOOK_SETTINGS"); unset CLAUDE_HOOK_SETTINGS; CLAUDE_PROJECT_DIR="$PWD" bash tools/install-hooks.sh --check && CLAUDE_PROJECT_DIR="$PWD" bash tools/install-hooks.sh --quiet; [ "$S0" = "$(cat "$T/settings.json")" ]'
rm -rf .claude

# ---------------------------------------------------------------- secret scan + path guard
printf '%s\n' "token=ghp_$(printf 'a%.0s' $(seq 1 36))" > leak.txt
git add -A >/dev/null 2>&1
check "secretscan blocks a GitHub token" '! bash tools/secretscan.sh'
git reset -q; rm -f leak.txt
mkdir -p signing/dev; echo pub > signing/dev/swoop-dev.jks; echo priv > my-private.jks; truncate -s 91M huge.bin
git add -A >/dev/null 2>&1
bash tools/secretscan.sh >/dev/null 2>&1
check "path guard unstages a private keystore and a 91 MB file but keeps the public dev key" '[ -n "$(git diff --cached --name-only | grep -x signing/dev/swoop-dev.jks)" ] && [ -z "$(git diff --cached --name-only | grep -e my-private.jks -e huge.bin)" ]'
git reset -q; rm -rf signing/dev my-private.jks huge.bin
# the keyboard's private data: learning export, replay log, APK, a screenshot of the owner's screen, a journal
mkdir -p personal replay; echo x > personal/en.snap; echo x > replay/a.bin; echo x > app-debug.apk; printf 'PNG' > Screenshot_2026.png; echo x > en.journal
mkdir -p docs/img ime/src/main/res/drawable; printf 'PNG' > docs/img/ok.png; printf 'PNG' > ime/src/main/res/drawable/ic.png
git add -A >/dev/null 2>&1
bash tools/secretscan.sh >/dev/null 2>&1
check "path guard unstages learned data, replay logs, APKs, journals and stray pictures but keeps pictures in docs/img and res/" '[ -z "$(git diff --cached --name-only | grep -e personal/ -e replay/ -e app-debug.apk -e Screenshot_2026 -e en.journal)" ] && git diff --cached --name-only | grep -qx docs/img/ok.png && git diff --cached --name-only | grep -qx ime/src/main/res/drawable/ic.png'
git reset -q; rm -rf personal replay app-debug.apk Screenshot_2026.png en.journal docs ime/src
# a pasted learning export (magic header at the start of a line) blocks the commit, in a normal file; a source test fixture is allowed
printf 'KESTREL-KEYBOARD-LEARNING 1\nhabit 1 2\nw hello 5\nend 1\n' > pasted-export.txt
git add -A >/dev/null 2>&1
check "secretscan blocks a pasted learning export" '! bash tools/secretscan.sh'
git reset -q; rm -f pasted-export.txt
mkdir -p core/src/test/resources; printf 'KESTREL-KEYBOARD-LEARNING 1\nend 0\n' > core/src/test/resources/export-v1.txt
git add -A >/dev/null 2>&1
check "secretscan allows a learning-export fixture under src/test" 'bash tools/secretscan.sh'
git reset -q; rm -rf core
# R34a2: a glide practice file (the owner's real swipes) is private too
printf 'SWOOP-GLIDE-PRACTICE 1\napp 0.7\nw the | the | 1,2,0\n' > pasted-practice.txt
git add -A >/dev/null 2>&1
check "secretscan blocks a pasted glide practice file" '! bash tools/secretscan.sh'
git reset -q; rm -f pasted-practice.txt

# R69: the five gaps closed in the scan
printf '\xef\xbb\xbfKESTREL-KEYBOARD-LEARNING 1\nw hello 5\nend 1\n' > bom.txt; git add -A >/dev/null 2>&1
check "secretscan blocks a learning export that starts with the invisible mark" '! bash tools/secretscan.sh'
printf '\xef\xbb\xbfSWOOP-GLIDE-PRACTICE 1\n' > bom.txt; git add -A >/dev/null 2>&1
check "secretscan blocks a practice file that starts with the invisible mark" '! bash tools/secretscan.sh'
A40="$(printf 'a%.0s' $(seq 1 40))"
for TOK in "ghp_$A40 # an example" "ghs_$A40" "ghu_$A40" "glpat-$A40" "sk_""live_$A40" "rk_""live_$A40" "-----BEGIN ""PRIVATE KEY----- example"; do
  printf '%s\n' "$TOK" > bom.txt; git add -A >/dev/null 2>&1
  check "secretscan blocks ${TOK:0:8}" '! bash tools/secretscan.sh'
done
printf '%s\n' "ghp_EXAMPLE$A40" > bom.txt; git add -A >/dev/null 2>&1
check "secretscan lets a key pass that says in itself that it is an example" 'bash tools/secretscan.sh'
git reset -q; rm -f bom.txt
echo priv > "clé.jks"; git add -A >/dev/null 2>&1; bash tools/secretscan.sh >/dev/null 2>&1
check "path guard sees a keystore whose name has an accent" '[ -z "$(git -c core.quotepath=false diff --cached --name-only | grep jks)" ]'
git reset -q; rm -f "clé.jks"
echo a=1 > .env; git add -f .env; git commit -q -m "a tracked .env"; git rm -q --cached .env; bash tools/secretscan.sh >/dev/null 2>&1
check "path guard leaves the deletion of a tracked .env alone" 'git diff --cached --name-status | grep -q "^D.*\.env$"'
git commit -q -m "without it"; rm -f .env

# ---------------------------------------------------------------- autosave + push
echo hi > a.txt
check "autosave commits and pushes"  'bash tools/autosave.sh --text >/dev/null; git log -1 --format=%s | grep -q "^auto-checkpoint:" && [ "$(bash tools/unpushed.sh)" = 0 ]'
check "branch reached the remote"    'git ls-remote --heads origin sess1 | grep -q sess1'
check "main is NOT touched while MIRROR_MAIN=off" '! git ls-remote --heads origin main | grep -q main'
printf 'ghp_%s\n' "$(printf 'b%.0s' $(seq 1 36))" > leak2.txt
check "autosave refuses a credential"  'bash tools/autosave.sh --text | grep -q "AUTOSAVE BLOCKED"; ! git log --format=%s | head -1 | grep -q leak; ! git ls-tree -r HEAD --name-only | grep -q leak2'
rm -f leak2.txt
# a merge with unresolved conflicts is never auto-committed (`git add -A` would mark the files resolved and publish the conflict markers)
CONF_BR="$(git rev-parse --abbrev-ref HEAD)"
git checkout -q -b conf_other; echo other > conf.txt; git add conf.txt; git commit -q -m "conf other"; git checkout -q "$CONF_BR"
echo mine > conf.txt; git add conf.txt; git commit -q -m "conf mine"
git merge conf_other >/dev/null 2>&1
CONF_HEAD="$(git rev-parse HEAD)"
check "autosave does NOT commit a merge with unresolved conflicts" 'bash tools/autosave.sh --text | grep -q "AUTOSAVE PAUSED" && [ "$(git rev-parse HEAD)" = "$CONF_HEAD" ] && [ -n "$(git diff --name-only --diff-filter=U)" ]'
CONF_CK="$(bash tools/ckpt.sh "x" "y" 2>&1)"   # (captured first: ckpt exits 1 here and this script runs with pipefail)
check "ckpt does NOT commit a merge with unresolved conflicts either" 'echo "$CONF_CK" | grep -q "ckpt NOT committed" && [ "$(git rev-parse HEAD)" = "$CONF_HEAD" ] && [ -n "$(git diff --name-only --diff-filter=U)" ]'
echo resolved > conf.txt; git add -A >/dev/null 2>&1; git commit -q --no-edit >/dev/null 2>&1
echo more > a2.txt
check "autosave saves again once the conflict is resolved and committed" 'bash tools/autosave.sh --text >/dev/null; git log -1 --format=%s | grep -q "^auto-checkpoint:" && [ "$(bash tools/unpushed.sh)" = 0 ]'
# a session that is (wrongly) on main never pushes it by itself
git checkout -q -b main; echo m > m.txt; git add -A; git commit -q -m "on main"
check "push.sh never pushes main/master from a session" 'bash tools/push.sh; ! git ls-remote --heads origin main | grep -q main'
git checkout -q sess1; git branch -q -D main

# ---------------------------------------------------------------- ckpt numbering + CHECKPOINT.md
bash tools/ckpt.sh "did one" "do two" >/dev/null 2>&1
N1="$(sed -n '1s/^# CHECKPOINT \([0-9]*\).*/\1/p' CHECKPOINT.md)"
check "ckpt writes CHECKPOINT.md with did/next" '[ -n "$N1" ] && grep -q "did one" CHECKPOINT.md && grep -q "do two" CHECKPOINT.md'
bash tools/ckpt.sh "did two" "do three" >/dev/null 2>&1
N2="$(sed -n '1s/^# CHECKPOINT \([0-9]*\).*/\1/p' CHECKPOINT.md)"
check "ckpt numbers only go up"  '[ "${N2:-0}" -gt "${N1:-99}" ]'
check "ckpt pushed everything"   '[ "$(bash tools/unpushed.sh)" = 0 ]'

# ---------------------------------------------------------------- resume: briefing, interruption, stranded branch
OUT="$(bash tools/resume.sh --text 2>&1)"
check "resume prints CHECKPOINT + open task" 'printf "%s" "$OUT" | grep -q "do three" && printf "%s" "$OUT" | grep -q "first task"'
check "resume reports a clean state (no interruption warning)" '! printf "%s" "$OUT" | grep -q "INTERRUPTED MID-CHANGE"'
echo wip > b.txt; bash tools/autosave.sh --text >/dev/null
OUT="$(bash tools/resume.sh --text 2>&1)"
check "resume flags an interrupted session"  'printf "%s" "$OUT" | grep -q "INTERRUPTED MID-CHANGE"'
bash tools/ckpt.sh "finished wip" "next" >/dev/null 2>&1
git checkout -q -b sess2 2>/dev/null; echo more > c.txt; bash tools/ckpt.sh "other session work" "continue" >/dev/null 2>&1
git checkout -q sess1 2>/dev/null
OUT="$(bash tools/resume.sh --text 2>&1)"
check "resume MERGES another session's checkpointed work (sync), keeps its card, and lists its lane" 'printf "%s" "$OUT" | grep -q "merged sess2" && [ -f c.txt ] && [ -f .checkpoints/sess2.md ] && printf "%s" "$OUT" | grep -q "lane sess2"'
check "resume briefing fits the 10,000-char hook cap (with a long INBOX + TASKS + CHECKPOINT)" '
  for i in $(seq 1 80); do echo "- [ ] open task number $i with a reasonably long description of what must be done" >> TASKS.md; done
  head -c 6000 /dev/zero | tr "\0" "x" >> INBOX.md
  bash tools/ckpt.sh "$(head -c 7000 /dev/zero | tr "\0" "d")" "$(head -c 3000 /dev/zero | tr "\0" "n")" >/dev/null 2>&1
  [ "$(bash tools/resume.sh --text | wc -c)" -lt 10000 ]'
# The hook path (JSON) is what a new session sees. A fresh session branch merges many branches first, so its briefing outgrows the
# cap (12 KB seen on 2026-11-26: cut to a 2 KB preview, 'Do this next' lost). fit-brief.py squeezes it, least important parts first.
check "resume in hook mode prints valid hook JSON that carries the briefing" '
  bash tools/resume.sh 2>/dev/null | python3 -I -c "import json,sys; d=json.load(sys.stdin)[\"hookSpecificOutput\"]; assert d[\"hookEventName\"]==\"SessionStart\" and \"RESUMING SWOOP\" in d[\"additionalContext\"]"'
check "fit-brief leaves a small briefing untouched" '
  [ "$(printf "%s" "small briefing" | python3 -I "$D/tools/fit-brief.py" | python3 -I -c "import json,sys; print(json.load(sys.stdin)[\"hookSpecificOutput\"][\"additionalContext\"])")" = "small briefing" ]'
check "fit-brief squeezes a briefing with 12 merged branches under the hook cap and keeps the CHECKPOINT" '
  {
    echo "=== RESUMING TEST ==="
    for i in $(seq 1 12); do echo "  sync: MERGED branch-$i (30 commit(s), its newest $i min old - cut off? read its card and the diff of its last commits)"; done
    echo "######## CHECKPOINT.md - where the last session stopped. START HERE. ########"
    echo "## Do this next"; echo "KEEPME-NEXT-STEP"; head -c 3000 /dev/zero | tr "\0" "c"; echo
    echo "######## TASKS.md - the 18 NEWEST open items (line numbers; older ones: grep) ########"
    for i in $(seq 1 18); do echo "$i:- [ ] task $(head -c 110 /dev/zero | tr "\0" "t")"; done
    echo "  (5 done - not shown)"; echo
    echo "######## INBOX.md tail - x ########"; head -c 2500 /dev/zero | tr "\0" "i"; echo
    echo "######## OUTBOX.md tail - x ########"; head -c 2500 /dev/zero | tr "\0" "o"; echo
    echo "######## RULES (x) ########"; head -c 1200 /dev/zero | tr "\0" "r"
  } > "$T/big.txt"
  python3 -I "$D/tools/fit-brief.py" < "$T/big.txt" > "$T/fit.json"
  [ "$(wc -c < "$T/fit.json")" -le 9900 ] && grep -q KEEPME-NEXT-STEP "$T/fit.json" && grep -q "RESUMING TEST" "$T/fit.json" && grep -q "older branches" "$T/fit.json"'
check "fit-brief still prints valid JSON under the cap for a hopeless 60 KB single line" '
  head -c 60000 /dev/zero | tr "\0" "z" | python3 -I "$D/tools/fit-brief.py" > "$T/cut.json"
  [ "$(wc -c < "$T/cut.json")" -le 9900 ] && python3 -I -c "import json,sys; json.load(open(sys.argv[1]))" "$T/cut.json"'

# ---------------------------------------------------------------- many sessions and accounts: cards, merge driver, union files, conflicts, claims, cold clone
check "ckpt keeps this session's own card in .checkpoints/" '[ -f .checkpoints/sess1.md ] && grep -q "^# CHECKPOINT" .checkpoints/sess1.md'
git checkout -q -b sess3; echo "from sess3" >> INBOX.md; bash tools/ckpt.sh "sess3 work" "sess3 next" >/dev/null 2>&1
git checkout -q sess1; echo "from sess1" >> INBOX.md; bash tools/ckpt.sh "sess1 later" "sess1 next" >/dev/null 2>&1
check "parallel sessions merge with NO conflict: INBOX keeps both lines, CHECKPOINT.md is the newest card, both cards survive, all pushed" 'grep -q "from sess1" INBOX.md && grep -q "from sess3" INBOX.md && ! grep -q "<<<<<<<" INBOX.md CHECKPOINT.md && grep -q "sess1 later" CHECKPOINT.md && [ -f .checkpoints/sess3.md ] && grep -q "sess3 next" .checkpoints/sess3.md && [ -z "$(git status --porcelain)" ] && [ "$(bash tools/unpushed.sh)" = 0 ]'
printf -- '- [ ] Z1 claim test item\n- [ ] Z2 second item\n' >> TASKS.md; bash tools/autosave.sh --text >/dev/null 2>&1
check "claim marks an item [~] with branch and time, release gives it back, done ticks it with evidence" 'bash tools/claim.sh Z1 >/dev/null && grep -Eq "^- \[~\] Z1 claim test item \{sess1 [0-9T:-]+Z\}$" TASKS.md && bash tools/claim.sh Z1 --release >/dev/null && grep -q "^- \[ \] Z1 claim test item$" TASKS.md && bash tools/claim.sh Z1 --done "proved by run 7" >/dev/null && grep -q "^- \[x\] Z1 claim test item - proved by run 7$" TASKS.md'
git push -q origin sess1:refs/heads/sess9 >/dev/null 2>&1
sed -i "s/^- \[ \] Z2 second item$/- [~] Z2 second item {sess9 2026-11-11T00:00Z}/" TASKS.md
check "an item claimed by a LIVE other session is refused; --force takes it over" '! bash tools/claim.sh Z2 >/dev/null 2>&1 && bash tools/claim.sh Z2 --force >/dev/null 2>&1 && grep -q "Z2 second item {sess1 " TASKS.md'
OUT="$(bash tools/resume.sh --text 2>&1)"
check "resume lists the claimed items" 'printf "%s" "$OUT" | grep -q "CLAIMED by sessions"'
git checkout -q -b sess4 sess1; echo "sess4 version" > a.txt; bash tools/ckpt.sh "sess4 edits a.txt" "n" >/dev/null 2>&1
git checkout -q sess1; echo "sess1 version" > a.txt; bash tools/ckpt.sh "sess1 edits a.txt" "n" >/dev/null 2>&1
check "a real conflict is reported, the merge is aborted and nothing is lost" 'OUTS="$(bash tools/sync.sh 2>&1)"; printf "%s" "$OUTS" | grep -q "SYNC CONFLICT" && [ -z "$(git status --porcelain)" ] && [ "$(cat a.txt)" = "sess1 version" ] && [ -z "$(git diff --name-only --diff-filter=U)" ]'
git merge -q -s ours --no-edit origin/sess4 >/dev/null 2>&1; bash tools/push.sh
git clone -q -b sess1 "$T/remote.git" "$T/cold" 2>/dev/null
NEXTWORD="$(sed -n '/^## Do this next/{n;p}' CHECKPOINT.md | cut -c1-12)"
check "a COLD clone with no context is told the exact next step" 'COUT="$(cd "$T/cold" && bash tools/resume.sh --text 2>&1)"; printf "%s" "$COUT" | grep -q "RESUMING SWOOP" && printf "%s" "$COUT" | grep -q "Do this next" && printf "%s" "$COUT" | grep -qF "$NEXTWORD"'

# ---------------------------------------------------------------- inbox capture
printf '{"prompt":"please build X, my key is ghp_%s ok"}' "$(printf 'c%.0s' $(seq 1 36))" | bash tools/capture_inbox.sh
check "inbox captures the message, redacts the key, and commits it" 'grep -q "please build X" INBOX.md && grep -q "REDACTED-KEY" INBOX.md && ! grep -q "ghp_c" INBOX.md && [ "$(bash tools/unpushed.sh)" = 0 ]'
# a private attachment link (the drop address that comes with attached files) is a secret in a public repo: it must never reach INBOX.md (2026-12-01: it did once, before this rule)
printf '{"prompt":"look at this\\ncurl -o /tmp/a.png https://203-0-113-9.sslip.io/drop/SECRETTOKEN/t1-00ca/1-shot.png\\nthanks"}' | bash tools/capture_inbox.sh
check "inbox never keeps a private attachment link" 'grep -q "look at this" INBOX.md && ! grep -q "SECRETTOKEN" INBOX.md && ! grep -q "sslip.io/drop" INBOX.md'
# the owner's own server (any path, e.g. a file he uploaded for me to download) is private too: the hook copies messages into a PUBLIC repo
printf '{"prompt":"get it here\\nhttps://203-0-113-9.sslip.io/files/PRIVATEPATH/model.bin\\nok"}' | bash tools/capture_inbox.sh
check "inbox never keeps any link on the owner's server" 'grep -q "get it here" INBOX.md && ! grep -q "PRIVATEPATH" INBOX.md && ! grep -q "sslip.io" INBOX.md'
printf '{"prompt":"here you go\\nhttps://example-owner.duckdns.org/drop/ABCDEFGHIJKLMNOP1234/big.gz\\nthanks"}' | bash tools/capture_inbox.sh
check "inbox never keeps a duckdns or /drop/ link" 'grep -q "here you go" INBOX.md && ! grep -q "ABCDEFGHIJKLMNOP1234" INBOX.md && ! grep -q "duckdns" INBOX.md'

printf '{"prompt":"here is my export:\\nKESTREL-KEYBOARD-LEARNING 1\\nw secretword 9\\nend 1"}' | bash tools/capture_inbox.sh
check "inbox NEVER copies a pasted learning export into git (replaced by a note)" '! grep -q secretword INBOX.md && grep -q "NOT saved here on purpose" INBOX.md'
printf '{"prompt":"my practice file:\\nSWOOP-GLIDE-PRACTICE 1\\nw secretpath | the | 1,2,0"}' | bash tools/capture_inbox.sh
check "inbox NEVER copies a pasted glide practice file into git (replaced by a note)" '! grep -q secretpath INBOX.md && grep -q "glide practice file" INBOX.md'
printf '{"prompt":"big paste: %s"}' "$(head -c 25000 /dev/zero | tr '\0' 'q')" | bash tools/capture_inbox.sh
check "inbox does not copy a message over 20 KB (a note with its first 200 characters instead)" '! grep -Eq "q{300}" INBOX.md && grep -q "over 20 KB is not copied" INBOX.md'

# ---------------------------------------------------------------- outbox capture
OB_T="$T/ob.jsonl"
printf '%s\n' '{"type":"user","message":{"role":"user","content":"hi"}}' "{\"type\":\"assistant\",\"message\":{\"role\":\"assistant\",\"content\":[{\"type\":\"text\",\"text\":\"Finding: the answer is 42, my key is ghp_$(printf 'c%.0s' $(seq 1 36))\"}]}}" > "$OB_T"
printf '{"hook_event_name":"Stop","transcript_path":"%s"}' "$OB_T" | bash tools/autosave.sh >/dev/null 2>&1
check "outbox captures Claude's last reply on Stop, quoted, key redacted, and commits it" 'grep -q "^> Finding: the answer is 42" OUTBOX.md && grep -q "REDACTED-KEY" OUTBOX.md && ! grep -q "ghp_c" OUTBOX.md && [ -z "$(git status --porcelain OUTBOX.md)" ]'
printf '{"hook_event_name":"Stop","transcript_path":"%s"}' "$OB_T" | bash tools/capture_outbox.sh
check "outbox does not repeat an identical reply" '[ "$(grep -c "^## 20" OUTBOX.md)" = 1 ]'
printf '{"hook_event_name":"PostToolUse","transcript_path":"%s"}' "$OB_T" | bash tools/autosave.sh >/dev/null 2>&1
check "outbox: a tool-call hook adds nothing for the same short reply" '[ "$(grep -c "^## 20" OUTBOX.md)" = 1 ]'
printf '%s\n' "{\"type\":\"assistant\",\"message\":{\"role\":\"assistant\",\"content\":[{\"type\":\"text\",\"text\":\"Short narration\"}]}}" > "$OB_T"
printf '{"hook_event_name":"PostToolUse","transcript_path":"%s"}' "$OB_T" | bash tools/autosave.sh >/dev/null 2>&1
check "outbox: a tool-call hook skips short narration (under 200 characters)" '[ "$(grep -c "^## 20" OUTBOX.md)" = 1 ]'
printf '%s\n' "{\"type\":\"assistant\",\"message\":{\"role\":\"assistant\",\"content\":[{\"type\":\"text\",\"text\":\"Finding two, mid-turn: $(printf 'z%.0s' $(seq 1 260))\"}]}}" > "$OB_T"
printf '{"hook_event_name":"PostToolUse","transcript_path":"%s"}' "$OB_T" | bash tools/autosave.sh >/dev/null 2>&1
check "outbox: a tool-call hook keeps substantial text, so a chat that dies mid-turn still leaves its findings" '[ "$(grep -c "^## 20" OUTBOX.md)" = 2 ]'

# ---------------------------------------------------------------- release recording + the ship gate (one app, one BUILDLOG)
check "record-release refuses a tag that is not Swoop's"              '! bash tools/record-release.sh v0.1.0 "x"'
check "record-release refuses a tag whose version is not the Gradle one" '! bash tools/record-release.sh swoop-v9.9.9 "x"'
HK="$(git rev-parse --git-path hooks)"; mkdir -p "$HK"; [ -f "$HK/pre-commit" ] && mv "$HK/pre-commit" "$T/pre-commit.old"; printf '#!/bin/sh\necho no; exit 1\n' > "$HK/pre-commit"; chmod +x "$HK/pre-commit"
SUM0="$(cksum < BUILDLOG.md)"
check "record-release: a commit that fails leaves BUILDLOG.md as it was and says so" 'if bash tools/record-release.sh swoop-v0.1.0 "first release"; then false; else [ "$(cksum < BUILDLOG.md)" = "$SUM0" ] && [ -z "$(git diff --cached --name-only)" ]; fi'
rm -f "$HK/pre-commit"; [ -f "$T/pre-commit.old" ] && mv "$T/pre-commit.old" "$HK/pre-commit"
check "record-release writes the line and pushes it"                  'bash tools/record-release.sh swoop-v0.1.0 "first release" && grep -q "^| swoop-v0.1.0 | code 1 | " BUILDLOG.md && [ "$(bash tools/unpushed.sh)" = 0 ]'
check "record-release is idempotent"                                  'bash tools/record-release.sh swoop-v0.1.0 "again" | grep -q "already in BUILDLOG" && [ "$(grep -c "^| swoop-v0.1.0 |" BUILDLOG.md)" = 1 ]'
check "the gates read the recorded code (1)"                           '. tools/appinfo.sh; [ "$(app_last_code)" = 1 ]'
SHIPOUT="$(bash ship.sh "x" 2>&1)"
check "ship refuses a non-increased versionCode" 'printf "%s" "$SHIPOUT" | grep -q "not higher" && ! printf "%s" "$SHIPOUT" | grep -q "ready for GitHub"'
OUT="$(bash tools/resume.sh --text 2>&1)"
check "resume shows the recorded code" 'printf "%s" "$OUT" | grep -q "last recorded release code 1"'

# R69: with more than 20 tags the newest ones are the ones looked at; a recorded release is a deliberate step
for i in $(seq 1 25); do git tag "swoop-v0.0.$i"; [ "$i" = 25 ] || printf '| swoop-v0.0.%s | code 1 | x | x\n' "$i" >> BUILDLOG.md; done
OUT="$(bash tools/resume.sh --text 2>&1)"
check "resume warns about the newest unrecorded tag of 25" 'printf "%s" "$OUT" | grep -q "swoop-v0.0.25 WAS RELEASED BUT NEVER RECORDED"'
git tag -l "swoop-v0.0.*" | xargs git tag -d >/dev/null 2>&1; git checkout -q -- BUILDLOG.md
printf '%s\n' "x=ghp_$A40" > leak.txt
check "toobig says when a file is not saved" 'bash tools/toobig.sh --text | grep -q "1 file(s) are NOT saved"'
rm -f leak.txt

echo "handoff self-test: $PASS passed, $FAIL failed"
[ "$FAIL" -eq 0 ]
