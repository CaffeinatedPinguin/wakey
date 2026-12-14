# Sourced by check.sh and fast.sh: run container stacks concurrently without mixing output.
# shellcheck shell=bash

parallel_logs=""
parallel_pids=()
parallel_names=()
parallel_labels=()

parallel_setup() {
  parallel_logs=$(mktemp -d) || exit 1
  parallel_pids=()
  parallel_names=()
  parallel_labels=()
  trap 'parallel_abort' INT TERM HUP
}

# parallel_start <label> <command...>
parallel_start() {
  local label=$1 name
  shift
  name="wakey-$label-$$-$RANDOM"
  parallel_labels+=("$label")
  parallel_names+=("$name")
  DEV_CONTAINER_NAME="$name" "$@" >"$parallel_logs/$label.log" 2>&1 </dev/null &
  parallel_pids+=("$!")
}

# Wait for all stacks, print their logs in start order, fail if any failed.
parallel_wait() {
  local i rc status=0
  for i in "${!parallel_pids[@]}"; do
    rc=0
    wait "${parallel_pids[$i]}" || rc=$?
    [ "$rc" -eq 0 ] || status=1
  done
  for i in "${!parallel_labels[@]}"; do
    cat "$parallel_logs/${parallel_labels[$i]}.log"
  done
  return "$status"
}

# Remove the named containers of every started stack, including a single one.
parallel_cleanup() {
  local i
  trap - INT TERM HUP
  for i in "${!parallel_names[@]}"; do
    docker rm -f "${parallel_names[$i]}" >/dev/null 2>&1 || true
  done
  [ -n "$parallel_logs" ] && rm -rf "$parallel_logs"
}

# Ctrl+C: stop the Docker clients, remove their containers, then exit.
parallel_abort() {
  local i
  trap - INT TERM HUP
  for i in "${!parallel_pids[@]}"; do
    kill "${parallel_pids[$i]}" 2>/dev/null || true
  done
  for i in "${!parallel_pids[@]}"; do
    wait "${parallel_pids[$i]}" 2>/dev/null || true
  done
  for i in "${!parallel_names[@]}"; do
    docker rm -f "${parallel_names[$i]}" >/dev/null 2>&1 || true
  done
  [ -n "$parallel_logs" ] && rm -rf "$parallel_logs"
  exit 130
}
