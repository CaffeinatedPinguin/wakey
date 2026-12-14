#!/usr/bin/env bash
# Format only the files changed since BASE: prettier for the frontend, spotless for Java.
# Usage: format.sh <BASE>
set -uo pipefail

usage() {
  echo "usage: format.sh <BASE>" >&2
  exit 2
}

[ "$#" -ge 1 ] || usage
base=$1

root=$(git rev-parse --show-toplevel 2>/dev/null) || {
  echo "format.sh: not a git repository" >&2
  exit 2
}
cd "$root" || exit 2

# shellcheck source=ops/dev/lib.sh
. ops/dev/lib.sh
lib_require_base "$base"

changed_file=$(mktemp) || exit 1
cleanup() {
  rm -f "$changed_file"
}
trap cleanup EXIT
lib_changed_to "$base" "$changed_file"

frontend=()
java=()
while IFS= read -r -d '' path; do
  [ -f "$path" ] || continue
  case "$path" in
    frontend/*) frontend+=("${path#frontend/}") ;;
    server/*.java) java+=("$path") ;;
  esac
done <"$changed_file"

if [ "${#frontend[@]}" -gt 0 ]; then
  # Formatting writes the sources, so it runs in the mounted checkout; prettier skips the files it
  # has no parser for and .prettierignore stays in charge.
  bash ops/dev/run.sh node exec prettier --write --ignore-unknown "${frontend[@]}" || exit $?
fi

if [ "${#java[@]}" -gt 0 ]; then
  files=""
  for path in "${java[@]}"; do
    escaped=$(printf '%s' "/workspace/$path" | sed 's![][\\.^$*+?(){}|]!\\&!g')
    files="${files:+$files|}.*$escaped"
  done
  bash ops/dev/run.sh java spotless:apply "-DspotlessFiles=$files" || exit $?
fi

git diff --stat
