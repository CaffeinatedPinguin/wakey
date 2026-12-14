#!/usr/bin/env bash
# Plan and run the checks a change needs: one frontend container, one server container.
# Usage: fast.sh <BASE> [selector...]
set -uo pipefail

usage() {
  echo "usage: fast.sh <BASE> [selector...]" >&2
  exit 2
}

[ "$#" -ge 1 ] || usage
base=$1
shift
selectors=("$@")

root=$(git rev-parse --show-toplevel 2>/dev/null) || {
  echo "fast.sh: not a git repository" >&2
  exit 2
}
cd "$root" || exit 2

# shellcheck source=ops/dev/lib.sh
. ops/dev/lib.sh

# An unknown BASE is not fatal here: the plan warns and asks for the full checks, so an old branch
# name still gives a safe answer. A failing git command below is an error.
base_known=1
if ! lib_base_known "$base"; then
  base_known=0
  echo "fast.sh: unknown base $base, running full checks" >&2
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

array_contains() {
  local needle=$1 item
  shift
  for item in "$@"; do
    [ "$item" = "$needle" ] && return 0
  done
  return 1
}

changed_file=$(mktemp) || exit 1
test_files_file=$(mktemp) || exit 1
cleanup() {
  rm -f "$changed_file" "$test_files_file"
}
trap cleanup EXIT
lib_changed_to "$base" "$changed_file" "$base_known"
if ! git ls-files -z --cached --others --exclude-standard -- server/src/test/java >"$test_files_file"; then
  echo "fast.sh: git ls-files failed" >&2
  exit 1
fi

java_test_class_exists() {
  local name=$1 file
  while IFS= read -r -d '' file; do
    [ "${file##*/}" = "$name.java" ] && return 0
  done <"$test_files_file"
  return 1
}

# A test class in server/src/main decides which tests cover it, by its simple name.
add_main_tests() {
  local name=$1 file class
  while IFS= read -r -d '' file; do
    case "${file##*/}" in
      "$name"*Test.java)
        class=${file##*/}
        array_contains "${class%.java}" "${required[@]}" || required+=("${class%.java}")
        ;;
    esac
  done <"$test_files_file"
}

is_guard() {
  [ -f "$1" ] && grep -qE '@(org\.junit\.jupiter\.api\.)?Tag\("guard"\)' "$1"
}

# Every targeted run carries all guard tests, so a changed test never hides a broken rule.
add_guards() {
  local file class
  while IFS= read -r -d '' file; do
    is_guard "$file" || continue
    class=${file##*/}
    array_contains "${class%.java}" "${required[@]}" || required+=("${class%.java}")
  done <"$test_files_file"
}

changed=()
while IFS= read -r -d '' path; do
  changed+=("$path")
done <"$changed_file"

frontend_selectors=()
java_selectors=()
for selector in "${selectors[@]}"; do
  selector=${selector#./}
  if [ -z "$selector" ]; then
    echo "fast.sh: empty selector" >&2
    exit 2
  fi
  if [[ $selector == frontend/* ]]; then
    if [ -d "$selector" ]; then
      found=0
      while IFS= read -r -d '' file; do
        if is_test_file "$file"; then
          frontend_selectors+=("${file#frontend/}")
          found=1
        fi
      done < <(git ls-files --cached --others --exclude-standard -z -- "$selector")
      if [ "$found" = 0 ]; then
        echo "fast.sh: no test files in selector $selector" >&2
        exit 2
      fi
    elif [ -f "$selector" ]; then
      frontend_selectors+=("${selector#frontend/}")
    else
      echo "fast.sh: unknown selector $selector" >&2
      exit 2
    fi
    continue
  fi

  if [[ $selector == */* || $selector == *.java ]]; then
    if [ ! -f "$selector" ]; then
      echo "fast.sh: unknown selector $selector" >&2
      exit 2
    fi
    name=${selector##*/}
    java_selectors+=("${name%.java}")
    continue
  fi

  if ! java_test_class_exists "$selector"; then
    echo "fast.sh: unknown selector $selector" >&2
    exit 2
  fi
  java_selectors+=("$selector")
done

frontend_full=0
frontend_changed=0
server_full=0
java_main_changed=0
postgres_docs_changed=0
changed_test_classes=()
changed_main_classes=()
not_checked=()
if [ "$base_known" = 0 ]; then
  frontend_full=1
  server_full=1
fi
for path in "${changed[@]}"; do
  case "$path" in
    justfile | ops/dev/*)
      frontend_full=1
      server_full=1
      ;;
    ops/app/* | .github/* | .gitignore)
      not_checked+=("$path")
      ;;
    api/*)
      frontend_full=1
      server_full=1
      ;;
    docs/decisions/*postgresql-only.md)
      postgres_docs_changed=1
      ;;
    frontend/src/app/* | frontend/src/routes/* | frontend/src/shared/*)
      frontend_full=1
      ;;
    frontend/src/test/*)
      if is_test_file "$path"; then
        frontend_changed=1
      else
        frontend_full=1
      fi
      ;;
    frontend/src/*)
      frontend_changed=1
      ;;
    frontend/*)
      frontend_full=1
      ;;
    pom.xml | server/pom.xml | lombok.config | mvnw* | .mvn/* | config/*)
      server_full=1
      ;;
    server/src/main/resources/*)
      server_full=1
      ;;
    server/src/main/*)
      java_main_changed=1
      case "$path" in
        *.java)
          name=${path##*/}
          changed_main_classes+=("${name%.java}")
          ;;
      esac
      ;;
    server/src/test/*)
      # Only a concrete test class outside testsupport selects the targeted run; anything else,
      # including a deleted file, needs the full suite.
      name=${path##*/}
      case "$path" in
        *testsupport/*)
          if is_guard "$path"; then
            changed_test_classes+=("${name%.java}")
          else
            server_full=1
          fi
          ;;
        *Test.java)
          if [ -f "$path" ] && ! grep -q 'abstract class' "$path"; then
            changed_test_classes+=("${name%.java}")
          else
            server_full=1
          fi
          ;;
        *) server_full=1 ;;
      esac
      ;;
    server/*)
      server_full=1
      ;;
  esac
done

if [ "$frontend_full" = 1 ]; then
  frontend_mode=full
elif [ "$frontend_changed" = 1 ] || [ "${#frontend_selectors[@]}" -gt 0 ]; then
  frontend_mode=changed
else
  frontend_mode=skip
fi

if [ "$server_full" = 1 ]; then
  server_mode=full
elif [ "$java_main_changed" = 1 ]; then
  if [ "${#java_selectors[@]}" -eq 0 ] && [ "${#changed_test_classes[@]}" -eq 0 ]; then
    server_mode=full
  else
    server_mode=targeted
  fi
elif [ "${#changed_test_classes[@]}" -gt 0 ] || [ "${#java_selectors[@]}" -gt 0 ] ||
  [ "$postgres_docs_changed" = 1 ]; then
  server_mode=targeted
else
  server_mode=skip
fi

required=()
if [ "$server_mode" = targeted ]; then
  for name in "${changed_test_classes[@]}" "${java_selectors[@]}"; do
    array_contains "$name" "${required[@]}" || required+=("$name")
  done
  if [ "$java_main_changed" = 1 ]; then
    for name in "${changed_main_classes[@]}"; do
      add_main_tests "$name"
    done
  fi
  add_guards
  if [ "${#required[@]}" -eq 0 ]; then
    server_mode=full
  fi
fi

frontend_files=()
prettier_files=()
eslint_files=()
for path in "${changed[@]}"; do
  [[ $path == frontend/* ]] || continue
  [ -f "$path" ] || continue
  file=${path#frontend/}
  array_contains "$file" "${frontend_files[@]}" || frontend_files+=("$file")
  array_contains "$file" "${prettier_files[@]}" || prettier_files+=("$file")
  if is_code "$file"; then
    array_contains "$file" "${eslint_files[@]}" || eslint_files+=("$file")
  fi
done
# A selector goes through the same tools as a changed file, so the plan lists it there as well.
for file in "${frontend_selectors[@]}"; do
  array_contains "$file" "${prettier_files[@]}" || prettier_files+=("$file")
  if is_code "$file"; then
    array_contains "$file" "${eslint_files[@]}" || eslint_files+=("$file")
  fi
done
vitest_files=("${eslint_files[@]}")
for file in "${frontend_selectors[@]}"; do
  array_contains "$file" "${vitest_files[@]}" || vitest_files+=("$file")
done

printf 'frontend: %s\n' "$frontend_mode"
for file in "${prettier_files[@]}"; do
  printf 'prettier: %s\n' "$file"
done
for file in "${eslint_files[@]}"; do
  printf 'eslint: %s\n' "$file"
done
if [ "$frontend_mode" = changed ]; then
  # The changed mode always runs the unit test directory in addition to the selected files.
  printf 'vitest: src/test\n'
fi
for file in "${vitest_files[@]}"; do
  printf 'vitest: %s\n' "$file"
done
printf 'server: %s\n' "$server_mode"
for name in "${required[@]}"; do
  printf 'java-test: %s\n' "$name"
done
for path in "${not_checked[@]}"; do
  printf 'not-checked: %s\n' "$path"
done

if [ "${DRY_RUN:-}" = 1 ]; then
  exit 0
fi

if command -v just >/dev/null 2>&1; then
  just docs || exit $?
else
  bash scripts/ci.sh || exit $?
fi

# Both stacks work on a copy: a check never writes the checkout.
export DEV_COPY=1

# shellcheck source=ops/dev/parallel.sh
. ops/dev/parallel.sh

parallel_setup
if [ "$frontend_mode" = full ]; then
  parallel_start node bash ops/dev/run.sh node --sh sh /workspace/ops/dev/frontend-check.sh full
elif [ "$frontend_mode" = changed ]; then
  frontend_args=("${frontend_files[@]}")
  for file in "${frontend_selectors[@]}"; do
    array_contains "$file" "${frontend_args[@]}" || frontend_args+=("$file")
  done
  parallel_start node bash ops/dev/run.sh node --sh \
    sh /workspace/ops/dev/frontend-check.sh changed "${frontend_args[@]}"
fi
if [ "$server_mode" = full ]; then
  parallel_start java bash ops/dev/run.sh java verify
elif [ "$server_mode" = targeted ]; then
  classes=""
  for name in "${required[@]}"; do
    classes="${classes:+$classes,}$name"
  done
  # The entrypoint checks the reports in the copy, before any artifact comes back.
  export DEV_REPORT_CLASSES="${required[*]}"
  parallel_start java bash ops/dev/run.sh java -pl server test "-Dtest=$classes" \
    checkstyle:check@checkstyle-check checkstyle:check@checkstyle-test spotless:check
fi

status=0
if [ "${#parallel_pids[@]}" -gt 0 ]; then
  parallel_wait || status=$?
fi
parallel_cleanup
exit "$status"
