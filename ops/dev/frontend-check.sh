#!/bin/sh
# Frontend checks in one container, through the pnpm shim the entrypoint provides.
# Usage: frontend-check.sh full
#        frontend-check.sh changed <files relative to frontend/>...
set -eu

mode=${1:-}
case "$mode" in
  full | changed) ;;
  *)
    echo "usage: frontend-check.sh <full|changed> [files...]" >&2
    exit 2
    ;;
esac
shift

if [ ! -f package.json ] && [ -f ../frontend/package.json ]; then
  cd ../frontend || exit 1
fi

is_code() {
  case "$1" in
    *.ts | *.tsx | *.js | *.jsx | *.mjs | *.cjs) return 0 ;;
  esac
  return 1
}

is_test_file() {
  case "$1" in
    *.test.* | *.spec.*) return 0 ;;
  esac
  return 1
}

is_source_code() {
  is_code "$1" || return 1
  is_test_file "$1" && return 1
  return 0
}

has_script() {
  grep -q "\"$1\"[[:space:]]*:" package.json
}

run_prettier() {
  pnpm exec prettier --check --ignore-unknown "$@"
}

run_eslint() {
  pnpm exec eslint --max-warnings 0 --no-warn-ignored "$@"
}

run_test_files() {
  pnpm exec vitest run "$@"
}

run_vitest_related() {
  pnpm exec vitest related --run --passWithNoTests "$@"
}

list_files() {
  predicate=$1
  shift
  for file in "$@"; do
    "$predicate" "$file" || continue
    printf '%s\n' "$file"
  done
}

# Call <command> once with the newline-separated <list>.
run_list() {
  command=$1
  list=$2
  [ -n "$list" ] || return 0
  saved_ifs=$IFS
  IFS='
'
  set -f
  set -- $list
  set +f
  IFS=$saved_ifs
  "$command" "$@"
}

# Call <command> once with the files accepted by <predicate>.
select_files() {
  predicate=$1
  command=$2
  shift 2
  run_list "$command" "$(list_files "$predicate" "$@")"
}

pnpm install --frozen-lockfile

if [ "$mode" = full ]; then
  pnpm run format:check
  pnpm run lint
  if has_script check:api; then
    pnpm run check:api
  fi
  pnpm exec tsc -b
  pnpm exec vitest run
  pnpm exec vite build
  exit 0
fi

# Prettier ignores the files it has no parser for and follows .prettierignore, so every changed
# frontend file goes through it. eslint and vitest keep their own selections.
if [ "$#" -gt 0 ]; then
  run_prettier "$@"
fi
select_files is_code run_eslint "$@"
if has_script check:api; then
  pnpm run check:api
fi
pnpm exec tsc -b
test_files=$(list_files is_test_file "$@")
# src/test always runs; changed test files join it in the same vitest call.
run_list run_test_files "src/test${test_files:+
$test_files}"
select_files is_source_code run_vitest_related "$@"
