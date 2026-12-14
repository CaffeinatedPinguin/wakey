#!/usr/bin/env bash
# Plan and run only the checks affected by the changes since BASE.
#
# Usage: fast.sh <base> [selector...]
# Selector: a test file or directory under frontend/ (path from the repository
# root) or a Java test class name. Change detection stays on the host, because
# the node container has no working git for a worktree.
set -uo pipefail

base=${1:-}
if [ -z "$base" ]; then
  echo "usage: fast.sh <base> [selector...]" >&2
  exit 2
fi
shift

dry_run=${DRY_RUN:-}

changed=()
unknown_base=0
if git rev-parse --verify --quiet "$base^{commit}" >/dev/null; then
  while IFS= read -r -d '' path; do
    changed+=("$path")
  done < <(
    git diff --no-renames --name-only -z "$base" --
    git ls-files --others --exclude-standard -z
  )
else
  unknown_base=1
  echo "warning: base '$base' is not a known revision; running full checks" >&2
fi

frontend_selector=0
frontend_selector_files=()
java_selectors=()
for selector in "$@"; do
  case "$selector" in
    frontend/*)
      frontend_selector=1
      if [ -d "$selector" ]; then
        while IFS= read -r path; do
          [ -n "$path" ] && frontend_selector_files+=("$path")
        done < <(find "$selector" -type f \( -name '*.test.*' -o -name '*.spec.*' \) | sort)
      elif [ -f "$selector" ]; then
        frontend_selector_files+=("$selector")
      else
        echo "unknown frontend selector: $selector" >&2
        exit 2
      fi
      ;;
    *)
      if ! printf '%s' "$selector" | grep -qE '^[A-Za-z_$][A-Za-z0-9_$]*$'; then
        echo "unknown Java test class: $selector" >&2
        exit 2
      fi
      if [ -z "$(find server/src/test/java -type f -name "$selector.java" -print -quit 2>/dev/null)" ]; then
        echo "unknown Java test class: $selector" >&2
        exit 2
      fi
      java_selectors+=("$selector")
      ;;
  esac
done

is_test_file() {
  case "${1##*/}" in
    *.test.*|*.spec.*) return 0 ;;
  esac
  return 1
}

frontend_state=skip
server_state=skip
server_main_changed=0
server_test_changed=0
postgres_only_docs=0
full_both=0
main_classes=()

for path in "${changed[@]}"; do
  case "$path" in
    justfile | ops/dev/*) full_both=1 ;;
  esac
  case "$path" in
    docs/decisions/*postgresql-only.md)
      postgres_only_docs=1
      ;;
    api/*)
      full_both=1
      ;;
    frontend/src/shared/* | frontend/src/routes/* | frontend/src/app/*)
      frontend_state=full
      ;;
    frontend/src/test/*)
      if is_test_file "$path"; then
        [ "$frontend_state" = full ] || frontend_state=changed
      else
        frontend_state=full
      fi
      ;;
    frontend/src/*)
      [ "$frontend_state" = full ] || frontend_state=changed
      ;;
    frontend/*)
      frontend_state=full
      ;;
    pom.xml | server/pom.xml | lombok.config | mvnw | mvnw.cmd | .mvn/* | config/*)
      server_state=full
      ;;
    server/src/main/resources/*)
      server_state=full
      ;;
    server/src/main/*.java)
      server_main_changed=1
      name=${path##*/}
      main_classes+=("${name%.java}")
      ;;
    server/src/main/*)
      server_main_changed=1
      ;;
    server/src/test/*)
      case "${path##*/}" in
        *Test.java) server_test_changed=1 ;;
        *) server_state=full ;;
      esac
      ;;
    server/*)
      server_state=full
      ;;
  esac
done

if [ "$frontend_selector" = 1 ] && [ "$frontend_state" != full ]; then
  frontend_state=changed
fi

if [ "$server_state" != full ]; then
  if [ "$server_main_changed" = 1 ]; then
    if [ "$server_test_changed" = 0 ] && [ ${#java_selectors[@]} -eq 0 ]; then
      server_state=full
    else
      server_state=targeted
    fi
  elif [ "$server_test_changed" = 1 ] || [ ${#java_selectors[@]} -gt 0 ]; then
    server_state=targeted
  fi
fi

if [ "$postgres_only_docs" = 1 ] && [ "$server_state" != full ]; then
  server_state=targeted
fi

if [ "$unknown_base" = 1 ] || [ "$full_both" = 1 ]; then
  frontend_state=full
  server_state=full
fi

classes=()
add_class() {
  local candidate=$1 existing
  for existing in "${classes[@]}"; do
    [ "$existing" = "$candidate" ] && return 0
  done
  classes+=("$candidate")
}

add_if_exists() {
  local name=$1 path
  path=$(find server/src/test/java -type f -name "$name.java" -print -quit 2>/dev/null)
  [ -n "$path" ] && add_class "$name"
}

if [ "$server_state" = targeted ]; then
  for path in "${changed[@]}"; do
    case "$path" in
      server/src/test/java/*Test.java)
        if [ -f "$path" ]; then
          name=${path##*/}
          add_class "${name%.java}"
        fi
        ;;
    esac
  done
  if [ "$server_main_changed" = 1 ]; then
    for base in "${main_classes[@]}"; do
      while IFS= read -r path; do
        [ -n "$path" ] || continue
        name=${path##*/}
        add_class "${name%.java}"
      done < <(find server/src/test/java -type f -name "$base*Test.java" | sort)
    done
    for required in ArchitectureTest ServerConventionsTest OpenApiContractTest; do
      add_if_exists "$required"
    done
    while IFS= read -r path; do
      [ -n "$path" ] || continue
      name=${path##*/}
      add_class "${name%.java}"
    done < <(find server/src/test/java -type f -name '*IsolationContractTest.java' | sort)
    for required in PostgresOnlyRegistryTest IntegrationContextGuardTest ErrorCodeContractTest \
      ErrorCodeWireFormatTest ControllersUseSpringHttpStatusTest ConstraintErrorCodesTest \
      SecurityFilterChainTest ExceptionNamingTest; do
      add_if_exists "$required"
    done
  fi
  for selector in "${java_selectors[@]}"; do
    add_class "$selector"
  done
  if [ "$postgres_only_docs" = 1 ]; then
    add_if_exists PostgresOnlyRegistryTest
  fi
  if [ ${#classes[@]} -eq 0 ]; then
    server_state=full
  fi
fi

frontend_files=()
add_frontend_file() {
  local path=$1 relative existing
  case "$path" in
    frontend/*) ;;
    *) return 0 ;;
  esac
  [ -f "$path" ] || return 0
  relative=${path#frontend/}
  case "$relative" in
    dist/* | node_modules/* | pnpm-lock.yaml | src/shared/api/generated/*) return 0 ;;
  esac
  case "$relative" in
    *.ts | *.tsx | *.js | *.jsx | *.mjs | *.cjs | *.mts | *.cts | *.json | *.jsonc | *.css | *.scss | *.less | *.html | *.md | *.yml | *.yaml) ;;
    *) return 0 ;;
  esac
  for existing in "${frontend_files[@]}"; do
    [ "$existing" = "$relative" ] && return 0
  done
  frontend_files+=("$relative")
}

if [ "$frontend_state" = changed ]; then
  for path in "${changed[@]}" "${frontend_selector_files[@]}"; do
    add_frontend_file "$path"
  done
fi

prettier_list=""
eslint_list=""
vitest_list=""
if [ "$frontend_state" = changed ]; then
  for file in "${frontend_files[@]}"; do
    prettier_list="${prettier_list:+$prettier_list }$file"
    case "$file" in
      *.ts | *.tsx) eslint_list="${eslint_list:+$eslint_list }$file" ;;
    esac
  done
  if [ "$frontend_selector" = 1 ]; then
    for path in "${frontend_selector_files[@]}"; do
      [ -f "$path" ] || continue
      file=${path#frontend/}
      vitest_list="${vitest_list:+$vitest_list }$file"
    done
  else
    for file in "${frontend_files[@]}"; do
      case "$file" in
        *.ts | *.tsx | *.js | *.jsx | *.mjs | *.cjs | *.mts | *.cts | *.css | *.scss | *.json) vitest_list="${vitest_list:+$vitest_list }$file" ;;
      esac
    done
  fi
fi

plan_line() {
  if [ -n "$2" ]; then
    printf '%s: %s\n' "$1" "$2"
  else
    printf '%s:\n' "$1"
  fi
}

plan_line frontend "$frontend_state"
[ -z "$prettier_list" ] || plan_line prettier "$prettier_list"
[ -z "$eslint_list" ] || plan_line eslint "$eslint_list"
[ -z "$vitest_list" ] || plan_line vitest "$vitest_list"
plan_line server "$server_state"
if [ "$server_state" = targeted ]; then
  for class in "${classes[@]}"; do
    plan_line java-test "$class"
  done
fi

if [ -n "$dry_run" ]; then
  exit 0
fi

bash scripts/ci.sh || exit $?

csv=""
if [ "$server_state" = targeted ]; then
  for class in "${classes[@]}"; do
    csv="${csv:+$csv,}$class"
  done
fi

run_frontend() {
  if [ "$frontend_state" = full ]; then
    exec env DEV_COPY=1 bash ops/dev/run.sh node exec sh /workspace/ops/dev/frontend-check.sh full
  elif [ "$frontend_state" = changed ]; then
    exec env DEV_COPY=1 bash ops/dev/run.sh node exec sh /workspace/ops/dev/frontend-check.sh changed "${frontend_files[@]}"
  fi
}

run_server() {
  if [ "$server_state" = full ]; then
    exec env CI=true DEV_COPY=1 bash ops/dev/run.sh java verify
  elif [ "$server_state" = targeted ]; then
    local rc=0
    CI=true DEV_COPY=1 bash ops/dev/run.sh java -pl server test "-Dtest=$csv" \
      checkstyle:check@checkstyle-check checkstyle:check@checkstyle-test spotless:check || rc=$?
    [ "$rc" -eq 0 ] || return "$rc"
    bash ops/dev/check-reports.sh server/target/surefire-reports "${classes[@]}"
    return $?
  fi
}

case "$server_state" in
  full | targeted)
    rm -rf server/target/surefire-reports || exit 1
    ;;
esac

if [ "$frontend_state" != skip ] && [ "$server_state" != skip ]; then
  logs=$(mktemp -d) || exit 1
  frontend_pid=''
  server_pid=''
  cleanup() {
    trap - INT TERM
    [ -n "$frontend_pid" ] && kill "$frontend_pid" 2>/dev/null
    [ -n "$server_pid" ] && kill "$server_pid" 2>/dev/null
    wait 2>/dev/null
    rm -rf "$logs"
    exit 130
  }
  trap cleanup INT TERM
  run_frontend >"$logs/frontend.log" 2>&1 &
  frontend_pid=$!
  run_server >"$logs/server.log" 2>&1 &
  server_pid=$!
  frontend_rc=0
  server_rc=0
  wait "$frontend_pid" || frontend_rc=$?
  wait "$server_pid" || server_rc=$?
  cat "$logs/frontend.log"
  cat "$logs/server.log"
  rm -rf "$logs"
  status=0
  [ "$frontend_rc" -eq 0 ] || status=$frontend_rc
  [ "$server_rc" -eq 0 ] || status=$server_rc
  exit "$status"
fi

if [ "$frontend_state" != skip ]; then
  run_frontend || exit $?
fi
if [ "$server_state" != skip ]; then
  run_server || exit $?
fi
