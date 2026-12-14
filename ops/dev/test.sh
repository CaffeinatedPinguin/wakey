#!/usr/bin/env bash
# Tests of the development tooling: syntax, the tools that happen to be installed, and the behaviour
# of the host scripts on a throwaway repository with a fake docker. No Docker and no network, so it
# runs in Git Bash and on Ubuntu alike.
set -uo pipefail

root=$(cd "$(dirname "$0")/../.." && pwd -P) || exit 1
cd "$root" || exit 1

fail() {
  echo "FAIL: $*" >&2
  exit 1
}

skipped() {
  echo "skipped: $*"
}

# --- syntax -------------------------------------------------------------------------------------

for file in ops/dev/*.sh; do
  bash -n "$file" || fail "bash -n $file"
done
sh -n ops/dev/entry.sh || fail "sh -n ops/dev/entry.sh"
sh -n ops/dev/frontend-check.sh || fail "sh -n ops/dev/frontend-check.sh"

if command -v shellcheck >/dev/null 2>&1; then
  shellcheck --severity=warning ops/dev/*.sh || fail "shellcheck"
else
  skipped shellcheck
fi

# --- configuration ------------------------------------------------------------------------------

if docker compose version >/dev/null 2>&1; then
  docker compose -f ops/dev/compose.yaml config -q || fail "docker compose config for the dev stack"
else
  skipped "docker compose config"
fi

if command -v just >/dev/null 2>&1; then
  just --list >/dev/null || fail "just --list"
else
  skipped "just --list"
fi

# --- a throwaway repository ---------------------------------------------------------------------

tmp=$(mktemp -d) || exit 1
trap 'rm -rf "$tmp"' EXIT
repo=$tmp/repo
mkdir -p "$repo/ops/dev" "$repo/scripts" "$repo/.github/workflows" \
  "$repo/server/src/test/java/demo/testsupport" "$repo/frontend/src/test"
cp ops/dev/*.sh "$repo/ops/dev/"
printf 'name: test\n' >"$repo/.github/workflows/ci.yml"
printf 'data/\n' >"$repo/.gitignore"
printf 'default:\n    @true\ndocs:\n    @true\n' >"$repo/justfile"
printf 'exit 0\n' >"$repo/scripts/ci.sh"
printf 'class GuardTest {\n    @Tag("guard")\n}\n' >"$repo/server/src/test/java/demo/GuardTest.java"
printf 'class PlainTest {\n}\n' >"$repo/server/src/test/java/demo/PlainTest.java"
printf 'export const value = 1;\n' >"$repo/frontend/src/test/example.test.ts"

git -C "$repo" init -q || fail "git init"
git -C "$repo" config user.email test@example.invalid
git -C "$repo" config user.name test
git -C "$repo" add -A || fail "git add"
git -C "$repo" -c commit.gpgsign=false -c core.hooksPath=/dev/null commit -qm init || fail "git commit"

# plan <BASE> [selector...]: the DRY_RUN plan of fast.sh, one line per entry.
plan() {
  (cd "$repo" && DRY_RUN=1 bash ops/dev/fast.sh "$@")
}

expect_line() {
  local plan=$1 line=$2
  grep -qxF "$line" <<<"$plan" || fail "missing plan line '$line' in: $plan"
}

# A selector adds its own class; every guard class always travels with a targeted run.
out=$(plan HEAD GuardTest) || fail "plan with a selector"
expect_line "$out" "server: targeted"
expect_line "$out" "java-test: GuardTest"
expect_line "$out" "frontend: skip"

out=$(plan HEAD PlainTest) || fail "plan for a plain test"
expect_line "$out" "java-test: PlainTest"
expect_line "$out" "java-test: GuardTest"

# The changed mode always runs the unit test directory in addition to the selected files.
out=$(plan HEAD frontend/src/test/example.test.ts) || fail "plan for a frontend file"
expect_line "$out" "frontend: changed"
expect_line "$out" "prettier: src/test/example.test.ts"
expect_line "$out" "eslint: src/test/example.test.ts"
expect_line "$out" "vitest: src/test"
expect_line "$out" "vitest: src/test/example.test.ts"
expect_line "$out" "server: skip"

out=$(plan HEAD frontend/src/test) || fail "plan for a frontend directory"
expect_line "$out" "vitest: src/test/example.test.ts"

# A contract change needs both stacks.
mkdir -p "$repo/api/openapi"
printf '{}\n' >"$repo/api/openapi/public.json"
out=$(plan HEAD) || fail "plan for an api change"
expect_line "$out" "frontend: full"
expect_line "$out" "server: full"
rm -rf "$repo/api"

# Not every path is checked, but the plan says so instead of hiding it.
printf 'name: test\n# changed\n' >"$repo/.github/workflows/ci.yml"
out=$(plan HEAD) || fail "plan with an unchecked path"
expect_line "$out" "not-checked: .github/workflows/ci.yml"
git -C "$repo" checkout -- . || fail "restore the CI workflow"

# An abstract test class and a test support file need the full suite.
printf 'abstract class AbstractTest {\n}\n' >"$repo/server/src/test/java/demo/AbstractTest.java"
out=$(plan HEAD) || fail "plan with an abstract test"
expect_line "$out" "server: full"
rm -f "$repo/server/src/test/java/demo/AbstractTest.java"

printf 'class HelperTest {\n}\n' >"$repo/server/src/test/java/demo/testsupport/HelperTest.java"
out=$(plan HEAD) || fail "plan with a test support file"
expect_line "$out" "server: full"
rm -f "$repo/server/src/test/java/demo/testsupport/HelperTest.java"

# A fixture that is not a *Test.java file needs the full suite as well.
printf 'class Helper {\n}\n' >"$repo/server/src/test/java/demo/Helper.java"
out=$(plan HEAD) || fail "plan with a test fixture"
expect_line "$out" "server: full"
rm -f "$repo/server/src/test/java/demo/Helper.java"

# An unchanged tree plans no check at all.
out=$(plan HEAD) || fail "plan without changes"
expect_line "$out" "frontend: skip"
expect_line "$out" "server: skip"

# --- rejected input ------------------------------------------------------------------------------

# An unknown BASE still plans the full checks; only an old branch name is worth a warning.
rc=0
out=$(cd "$repo" && DRY_RUN=1 bash ops/dev/fast.sh no-such-ref 2>"$tmp/err") || rc=$?
[ "$rc" -eq 0 ] || fail "an unknown base must still print a plan"
expect_line "$out" "frontend: full"
expect_line "$out" "server: full"
grep -q 'unknown base no-such-ref' "$tmp/err" || fail "no warning for an unknown base"

rc=0
(cd "$repo" && DRY_RUN=1 bash ops/dev/fast.sh HEAD Nope) >"$tmp/out" 2>"$tmp/err" || rc=$?
[ "$rc" -ne 0 ] || fail "unknown selector accepted"
grep -q 'Nope' "$tmp/err" || fail "unknown selector named in the error"

rc=0
(cd "$repo" && DRY_RUN=1 bash ops/dev/fast.sh HEAD "") >"$tmp/out" 2>"$tmp/err" || rc=$?
[ "$rc" -ne 0 ] || fail "empty selector accepted"

rc=0
(cd "$repo" && bash ops/dev/format.sh no-such-ref) >"$tmp/out" 2>"$tmp/err" || rc=$?
[ "$rc" -ne 0 ] || fail "format.sh accepted an unknown base"

# A git failure is an error, never an empty plan, even when BASE is known.
realgit=$(command -v git) || fail "git is required"
mkdir -p "$tmp/badgit"
cat >"$tmp/badgit/git" <<EOF
#!/bin/sh
case " \$* " in
  *" diff "*) echo "git: broken" >&2; exit 128 ;;
esac
exec "$realgit" "\$@"
EOF
chmod +x "$tmp/badgit/git"
rc=0
(cd "$repo" && PATH="$tmp/badgit:$PATH" DRY_RUN=1 bash ops/dev/fast.sh HEAD) >"$tmp/out" 2>"$tmp/err" || rc=$?
[ "$rc" -ne 0 ] || fail "a git failure was ignored"

# --- run.sh with a fake docker -------------------------------------------------------------------

mkdir -p "$tmp/bin"
cat >"$tmp/bin/docker" <<'EOF'
#!/bin/sh
printf '%s DEV_COPY=%s CI=%s\n' "$*" "${DEV_COPY:-0}" "${CI:-}" >>"$DOCKER_LOG"
if [ -n "${DEV_REPORT_CLASSES:-}" ]; then
  printf '%s\n' "$DEV_REPORT_CLASSES" >>"$DOCKER_LOG.classes"
fi
if [ -n "${DOCKER_STDIN:-}" ]; then
  cat >>"$DOCKER_STDIN"
fi
exit 0
EOF
chmod +x "$tmp/bin/docker"

printf 'gone\n' >"$repo/stale.txt"
git -C "$repo" add stale.txt || fail "git add stale.txt"
git -C "$repo" -c commit.gpgsign=false -c core.hooksPath=/dev/null commit -qm stale ||
  fail "git -c core.hooksPath=/dev/null commit stale"
rm -f "$repo/stale.txt"
printf 'kept\n' >"$repo/untracked.txt"
# The checkout has ignored local data, as in a real checkout: it never travels into the copy.
mkdir -p "$repo/data"
printf 'local\n' >"$repo/data/local.db"

# Without DEV_COPY the container works in the mounted checkout: no -T, no file list, no forced CI.
: >"$tmp/docker.log"
: >"$tmp/docker.stdin"
(cd "$repo" && unset CI && DOCKER_LOG="$tmp/docker.log" DOCKER_STDIN="$tmp/docker.stdin" \
  PATH="$tmp/bin:$PATH" bash ops/dev/run.sh java verify </dev/null) ||
  fail "run.sh java verify"
line=$(tail -n 1 "$tmp/docker.log")
case "$line" in
  *" run --rm "*) ;;
  *) fail "the default run starts no container: $line" ;;
esac
case "$line" in
  *" -T "*) fail "the default run must not copy: $line" ;;
esac
case "$line" in
  *" java ./mvnw verify DEV_COPY=0 CI=") ;;
  *) fail "the default run loses the mounted checkout or forces CI: $line" ;;
esac
if [ -s "$tmp/docker.stdin" ]; then
  fail "the default run feeds a copy list"
fi

# A CI value of the host is passed through, never invented.
: >"$tmp/docker.log"
(cd "$repo" && CI=from-host DOCKER_LOG="$tmp/docker.log" PATH="$tmp/bin:$PATH" \
  bash ops/dev/run.sh java verify </dev/null) || fail "run.sh java verify with CI"
line=$(tail -n 1 "$tmp/docker.log")
case "$line" in
  *" -e CI=from-host java ./mvnw verify DEV_COPY=0 CI=from-host") ;;
  *) fail "the host CI is not passed through: $line" ;;
esac

# DEV_COPY=1 (what check.sh and fast.sh set) works on a copy: -T, the file list, CI for java.
: >"$tmp/docker.log"
: >"$tmp/docker.stdin"
(cd "$repo" && unset CI && DEV_COPY=1 DOCKER_LOG="$tmp/docker.log" DOCKER_STDIN="$tmp/docker.stdin" \
  PATH="$tmp/bin:$PATH" bash ops/dev/run.sh java verify </dev/null) ||
  fail "run.sh java verify in copy mode"
line=$(tail -n 1 "$tmp/docker.log")
case "$line" in
  *" run --rm -T "*) ;;
  *) fail "the copy mode does not use -T: $line" ;;
esac
case "$line" in
  *" -e CI=true java ./mvnw verify DEV_COPY=1 CI=true") ;;
  *) fail "the copy mode does not force CI: $line" ;;
esac
tr '\0' '\n' <"$tmp/docker.stdin" >"$tmp/list.txt"
grep -qxF 'ops/dev/run.sh' "$tmp/list.txt" || fail "the tracked scripts are not in the copy list"
grep -qxF 'untracked.txt' "$tmp/list.txt" || fail "an untracked file is missing from the copy list"
if grep -qxF 'data/local.db' "$tmp/list.txt"; then
  fail "an ignored file is in the copy list"
fi
if grep -qxF 'stale.txt' "$tmp/list.txt"; then
  fail "a deleted file is still in the copy list"
fi

# Node keeps CI unforced even in copy mode, and --sh replaces the tool.
: >"$tmp/docker.log"
(cd "$repo" && unset CI && DEV_COPY=1 DOCKER_LOG="$tmp/docker.log" PATH="$tmp/bin:$PATH" \
  bash ops/dev/run.sh node --sh sh /workspace/ops/dev/frontend-check.sh full </dev/null) ||
  fail "run.sh node --sh in copy mode"
line=$(tail -n 1 "$tmp/docker.log")
case "$line" in
  *" node sh /workspace/ops/dev/frontend-check.sh full DEV_COPY=1 CI=") ;;
  *) fail "the node copy run is wrong: $line" ;;
esac

# The dev server publishes its port and stays in the checkout.
: >"$tmp/docker.log"
(cd "$repo" && unset CI && DOCKER_LOG="$tmp/docker.log" PATH="$tmp/bin:$PATH" \
  bash ops/dev/run.sh node dev --host 0.0.0.0 </dev/null) || fail "run.sh node dev"
line=$(tail -n 1 "$tmp/docker.log")
case "$line" in
  *" run --rm "*) ;;
  *) fail "node dev does not start a container: $line" ;;
esac
case "$line" in
  *" --service-ports "*) ;;
  *) fail "node dev publishes no ports: $line" ;;
esac
case "$line" in
  *" node pnpm dev --host 0.0.0.0 DEV_COPY=0 CI=") ;;
  *) fail "node dev does not run the dev server in the checkout: $line" ;;
esac
case "$line" in
  *" -T "*) fail "node dev must keep the terminal: $line" ;;
esac

rc=0
(cd "$repo" && bash ops/dev/run.sh nope verify) >"$tmp/out" 2>"$tmp/err" || rc=$?
[ "$rc" -ne 0 ] || fail "an unknown service was accepted"

# check.sh and fast.sh are the only callers that ask for the copy.
: >"$tmp/docker.log"
(cd "$repo" && unset CI && DOCKER_LOG="$tmp/docker.log" PATH="$tmp/bin:$PATH" \
  bash ops/dev/check.sh </dev/null) >"$tmp/out" 2>"$tmp/err" || fail "check.sh run"
runs=$(grep -c '^compose .* run ' "$tmp/docker.log") || runs=0
[ "$runs" -eq 2 ] || fail "check.sh did not start two stacks: $runs"
if grep '^compose .* run ' "$tmp/docker.log" | grep -v 'DEV_COPY=1'; then
  fail "check.sh did not use the copy"
fi

: >"$tmp/docker.log"
(cd "$repo" && unset CI && DOCKER_LOG="$tmp/docker.log" PATH="$tmp/bin:$PATH" \
  bash ops/dev/fast.sh HEAD GuardTest </dev/null) >"$tmp/out" 2>"$tmp/err" || fail "fast.sh run"
line=$(grep '^compose .* run ' "$tmp/docker.log" | tail -n 1)
case "$line" in
  *" run --rm -T "*) ;;
  *) fail "fast.sh does not use -T: $line" ;;
esac
case "$line" in
  *"DEV_COPY=1 CI=true") ;;
  *) fail "fast.sh does not use the copy with CI: $line" ;;
esac
# The entrypoint splits the class list on spaces, unlike Maven's comma separated -Dtest.
classes=$(tail -n 1 "$tmp/docker.log.classes")
[ "$classes" = GuardTest ] || [ "${classes% GuardTest}" != "$classes" ] ||
  fail "unexpected report class list: $classes"
case "$classes" in *,*) fail "the report class list must be space separated: $classes" ;; esac

# --- entry.sh: copy in, results out ---------------------------------------------------------------

entry() { # entry <workspace> <build> <stack> <list> <command...>
  local workspace=$1 build=$2 stack=$3 list=$4
  shift 4
  DEV_WORKSPACE="$workspace" DEV_BUILD="$build" DEV_STACK="$stack" DEV_COPY=1 \
    sh "$root/ops/dev/entry.sh" "$@" <"$list"
}

new_case() { # new_case <name>: a fresh workspace and build directory
  case_ws=$tmp/ws-$1
  case_bd=$tmp/bd-$1
  mkdir -p "$case_ws/server/target/surefire-reports" "$case_ws/server/src" "$case_ws/frontend/src" \
    "$case_ws/ops/dev" "$case_bd"
  cp ops/dev/check-reports.sh "$case_ws/ops/dev/"
  printf 'old\n' >"$case_ws/server/target/demo.jar"
  printf 'old\n' >"$case_ws/server/target/surefire-reports/TEST-Old.xml"
  mkdir -p "$case_ws/frontend/dist"
  printf 'old\n' >"$case_ws/frontend/dist/index.html"
  printf 'source\n' >"$case_ws/server/src/main.txt"
  printf 'source\n' >"$case_ws/server/src/other.txt"
  printf '%s\0' 'server/src/main.txt' >"$tmp/list-$1"
}

new_case ok
entry "$case_ws" "$case_bd" java "$tmp/list-ok" sh -c '
  [ -f server/src/main.txt ] || exit 9
  [ -f server/src/other.txt ] && exit 10
  mkdir -p server/target/surefire-reports
  printf "new\n" > server/target/demo.jar
  printf "new\n" > server/target/surefire-reports/TEST-Demo.xml
' || fail "entry.sh failed a successful command"
[ "$(cat "$case_ws/server/target/demo.jar")" = new ] || fail "the jar did not come back"
[ -f "$case_ws/server/target/surefire-reports/TEST-Demo.xml" ] || fail "the reports did not come back"
if [ -e "$case_ws/server/target/surefire-reports/TEST-Old.xml" ]; then
  fail "the reports of the previous run survived"
fi
if [ -e "$case_bd/server/src/other.txt" ]; then
  fail "the copy holds a file that was not listed"
fi

new_case failed
rc=0
entry "$case_ws" "$case_bd" java "$tmp/list-failed" sh -c '
  mkdir -p server/target/surefire-reports frontend/dist
  printf "new\n" > server/target/demo.jar
  printf "new\n" > server/target/surefire-reports/TEST-Demo.xml
  printf "new\n" > frontend/dist/index.html
  exit 7
' || rc=$?
[ "$rc" -eq 7 ] || fail "entry.sh changed the command exit code: $rc"
[ "$(cat "$case_ws/server/target/demo.jar")" = old ] || fail "a failed run replaced the jar"
[ "$(cat "$case_ws/frontend/dist/index.html")" = old ] || fail "a failed run replaced dist"
[ -f "$case_ws/server/target/surefire-reports/TEST-Demo.xml" ] ||
  fail "the reports of a failed run did not come back"

new_case reports
DEV_REPORT_CLASSES=MissingTest
export DEV_REPORT_CLASSES
rc=0
entry "$case_ws" "$case_bd" java "$tmp/list-reports" sh -c '
  mkdir -p server/target/surefire-reports
  printf "new\n" > server/target/demo.jar
  printf "new\n" > server/target/surefire-reports/TEST-Other.xml
' || rc=$?
unset DEV_REPORT_CLASSES
[ "$rc" -ne 0 ] || fail "a missing test report was accepted"
[ "$(cat "$case_ws/server/target/demo.jar")" = old ] || fail "the jar came back without its reports"

# A signal between the two renames must not take the previous result with it.
new_case interrupted
printf '%s\0' 'frontend/src/app.ts' >"$tmp/list-interrupted"
printf 'source\n' >"$case_ws/frontend/src/app.ts"
mkdir -p "$tmp/sigbin"
cat >"$tmp/sigbin/mv" <<'EOF2'
#!/bin/sh
case "$1" in
  */dist.new.*) kill -TERM "$PPID"; exit 0 ;;
esac
exec "$REAL_MV" "$@"
EOF2
chmod +x "$tmp/sigbin/mv"
rc=0
REAL_MV=$(command -v mv) PATH="$tmp/sigbin:$PATH" entry "$case_ws" "$case_bd" node "$tmp/list-interrupted" \
  sh -c 'mkdir -p dist && printf "new\n" > dist/index.html' >/dev/null 2>&1 || rc=$?
[ "$rc" -ne 0 ] || fail "an interrupted copy reported success"
[ "$(cat "$case_ws/frontend/dist/index.html" 2>/dev/null)" = old ] || fail "an interrupted copy lost dist"

new_case node
printf '%s\0' 'frontend/src/app.ts' >"$tmp/list-node"
printf 'source\n' >"$case_ws/frontend/src/app.ts"
entry "$case_ws" "$case_bd" node "$tmp/list-node" sh -c '
  printf "marker\n" > marker.txt
  mkdir -p dist
  printf "new\n" > dist/index.html
' || fail "entry.sh failed a successful node command"
[ -f "$case_bd/frontend/marker.txt" ] || fail "the node command did not run in the frontend copy"
[ "$(cat "$case_ws/frontend/dist/index.html")" = new ] || fail "the node dist did not come back"

new_case nodefailed
: >"$tmp/list-nodefailed"
rc=0
entry "$case_ws" "$case_bd" node "$tmp/list-nodefailed" sh -c '
  mkdir -p dist
  printf "new\n" > dist/index.html
  exit 4
' || rc=$?
[ "$rc" -eq 4 ] || fail "entry.sh changed the node command exit code: $rc"
[ "$(cat "$case_ws/frontend/dist/index.html")" = old ] || fail "a failed node run replaced dist"

echo "tooling tests OK"
