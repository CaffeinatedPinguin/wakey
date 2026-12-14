#!/usr/bin/env bash
# Run the documentation, frontend and backend checks.
#
# The two stacks run in parallel on a fresh copy of the tree inside their
# containers (see ops/dev/run.sh). Each stack buffers its output, so the logs
# never interleave, and only ignored results are copied back to the checkout.
set -uo pipefail

frontend() {
  exec env DEV_COPY=1 bash ops/dev/run.sh node exec sh /workspace/ops/dev/frontend-check.sh full
}

server() {
  exec env CI=true DEV_COPY=1 bash ops/dev/run.sh java verify
}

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

bash scripts/ci.sh
docs=$?
if [ "$docs" -ne 0 ]; then
  rm -rf "$logs"
  exit "$docs"
fi

rm -rf server/target/surefire-reports || exit 1

frontend >"$logs/frontend.log" 2>&1 &
frontend_pid=$!
server >"$logs/server.log" 2>&1 &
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
