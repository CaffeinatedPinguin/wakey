#!/bin/sh
# Frontend checks inside the node development container.
#
# Runs in a single container with the current directory set to frontend/.
# Every tool goes through the pinned pnpm from ops/dev/compose.yaml:
#   npx --yes pnpm@<version> --store-dir /pnpm-store ...
# The first failing step stops the script with a non-zero exit code.
set -eu

compose=../ops/dev/compose.yaml
pnpm_version=12.21.0
if [ -f "$compose" ]; then
  pinned=$(grep -o -m 1 'pnpm@[0-9][0-9.]*' "$compose" | sed 's/^pnpm@//')
  [ -n "$pinned" ] && pnpm_version=$pinned
fi

pnpm() {
  npx --yes "pnpm@$pnpm_version" --store-dir /pnpm-store "$@"
}

has_script() {
  [ -f package.json ] && grep -q "\"$1\"[[:space:]]*:" package.json
}

full() {
  pnpm install --frozen-lockfile
  pnpm format:check
  pnpm lint
  has_script check:api && pnpm check:api
  pnpm exec tsc -b
  pnpm exec vitest run
  pnpm exec vite build
}

changed() {
  pnpm install --frozen-lockfile
  if [ $# -gt 0 ]; then
    pnpm exec prettier --check --ignore-unknown "$@"
    eslint_files=$(for file in "$@"; do
      case "$file" in
        *.ts|*.tsx) printf '%s\n' "$file" ;;
      esac
    done)
    if [ -n "$eslint_files" ]; then
      saved=$(printf '%s\n' "$@")
      set -f
      IFS='
'
      set -- $eslint_files
      pnpm exec eslint --max-warnings 0 "$@"
      set -- $saved
      unset IFS
      set +f
    fi
  fi
  has_script check:api && pnpm check:api
  pnpm exec tsc -b
  test_files=$(for file in "$@"; do
    case "$file" in
      *.test.*|*.spec.*) printf '%s\n' "$file" ;;
    esac
  done)
  source_files=$(for file in "$@"; do
    case "$file" in
      *.test.*|*.spec.*) ;;
      *) printf '%s\n' "$file" ;;
    esac
  done)
  if [ -n "$source_files" ]; then
    saved=$(printf '%s\n' "$@")
    set -f
    IFS='
'
    set -- $source_files
    pnpm exec vitest related --run --passWithNoTests "$@"
    set -- $saved
    unset IFS
    set +f
  fi
  if [ -n "$test_files" ]; then
    set -f
    IFS='
'
    set -- $test_files
    pnpm exec vitest run src/test "$@"
    unset IFS
    set +f
  else
    pnpm exec vitest run src/test
  fi
}

mode=${1:-}
case "$mode" in
  full)
    full
    ;;
  changed)
    shift
    changed "$@"
    ;;
  *)
    echo "usage: frontend-check.sh <full|changed> [file...]" >&2
    exit 2
    ;;
esac
