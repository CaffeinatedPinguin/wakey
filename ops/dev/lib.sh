# Sourced by fast.sh and format.sh: the shared BASE validation and changed-file list.
# shellcheck shell=bash

# lib_fail <message>: the caller's name and a non-zero exit, never an empty plan.
lib_fail() {
  echo "${0##*/}: $*" >&2
  exit 2
}

# lib_base_known <base>: is BASE a commit in this repository?
lib_base_known() {
  git rev-parse --verify -q "$1^{commit}" >/dev/null 2>&1
}

# lib_require_base <base>: BASE must be a commit, otherwise the caller stops.
lib_require_base() {
  git rev-parse --show-toplevel >/dev/null 2>&1 || lib_fail "not a git repository"
  lib_base_known "$1" || lib_fail "unknown base $1"
}

# lib_changed_to <base> <file> [<known>]: writes the changed and untracked paths, NUL separated.
# With an unknown BASE only untracked files are listed; a failing git command is always an error.
lib_changed_to() {
  local base=$1 out=$2 known=${3:-1}
  : >"$out" || lib_fail "cannot write $out"
  if [ "$known" = 1 ]; then
    if ! git diff --no-renames --name-only -z "$base" -- >>"$out"; then
      lib_fail "git diff failed for base $base"
    fi
  fi
  if ! git ls-files --others --exclude-standard -z >>"$out"; then
    lib_fail "git ls-files failed"
  fi
}
