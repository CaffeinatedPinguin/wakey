#!/usr/bin/env bash
# Run one tool in the development container.
# Usage: run.sh <java|node> <args...>
#        run.sh <java|node> --sh <command> [args...]
# By default the container works on the mounted checkout, so a command that writes files (a code
# generator, spotless:apply, add) changes them on the host. check.sh and fast.sh set DEV_COPY=1 to
# work on a private copy instead.
set -uo pipefail

usage() {
  echo "usage: run.sh <java|node> <args...>" >&2
  echo "       run.sh <java|node> --sh <command> [args...]" >&2
  exit 2
}

[ "$#" -ge 1 ] || usage
service=$1
shift
case "$service" in
  java) tool=./mvnw ;;
  node) tool=pnpm ;;
  *) usage ;;
esac

command_mode=0
if [ "${1:-}" = --sh ]; then
  command_mode=1
  shift
fi

root=$(git rev-parse --show-toplevel 2>/dev/null) || {
  echo "run.sh: not a git repository" >&2
  exit 2
}
cd "$root" || exit 2

copy=${DEV_COPY:-0}
ports=0
if [ "$service" = node ] && [ "$command_mode" = 0 ] && [ "${1:-}" = dev ]; then
  ports=1
fi

export MSYS_NO_PATHCONV=1
project="wakey-$(printf %s "$root" | cksum | cut -d' ' -f1)"

DEV_UID=0
DEV_GID=0
DEV_DOCKER_GID=0
if [ "$(uname -s)" = Linux ]; then
  DEV_UID=$(id -u)
  DEV_GID=$(id -g)
  if [ -S /var/run/docker.sock ]; then
    DEV_DOCKER_GID=$(stat -c '%g' /var/run/docker.sock)
  fi
fi
export DEV_UID DEV_GID DEV_DOCKER_GID
export DEV_COPY=$copy
if [ "$copy" = 1 ] && [ "$service" = java ] && [ -z "${CI:-}" ]; then
  # A check compares the formatting instead of rewriting the copy; it never touches the host.
  export CI=true
fi

command=()
if [ "$command_mode" = 0 ]; then
  command=("$tool")
fi
command+=("$@")

compose=(docker compose -p "$project" -f ops/dev/compose.yaml run --rm)
if [ "$copy" = 1 ]; then
  # The file list travels on stdin, so the container gets no pseudo terminal.
  compose+=(-T)
fi
if [ -n "${DEV_CONTAINER_NAME:-}" ]; then
  compose+=(--name "$DEV_CONTAINER_NAME")
fi
if [ "$ports" = 1 ]; then
  compose+=(--service-ports)
fi
if [ -n "${CI:-}" ]; then
  compose+=(-e "CI=$CI")
fi
compose+=("$service" "${command[@]}")

if [ "$copy" = 1 ]; then
  files=$(mktemp) || exit 1
  raw=$(mktemp) || exit 1
  cleanup() {
    rm -f "$files" "$raw"
  }
  trap cleanup EXIT
  # The copy holds exactly the files git knows: ignored results stay out, and a deleted file or a
  # submodule entry is not a file.
  if ! git ls-files -z --cached --others --exclude-standard >"$raw"; then
    echo "run.sh: git ls-files failed" >&2
    exit 1
  fi
  while IFS= read -r -d '' path; do
    case "$path" in
      */) continue ;;
    esac
    [ -f "$path" ] || continue
    printf '%s\0' "$path" >>"$files"
  done <"$raw"
  "${compose[@]}" <"$files"
else
  "${compose[@]}"
fi
