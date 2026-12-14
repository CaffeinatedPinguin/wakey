#!/usr/bin/env bash
# Run Maven or pnpm inside the development container.
#
# One container is enough when the cache volumes already belong to the target
# user: the writability probe runs inside the tool container and, when it
# passes, execs the original compose entrypoint. A failing probe runs a
# separate root container that repairs only the cache volumes, and then the
# tool container runs again.
set -euo pipefail

export MSYS_NO_PATHCONV=1

root=$(pwd -P)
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

service=${1:-}
if [ $# -gt 0 ]; then
  shift
fi
case "$service" in
  java)
    volumes='/cache'
    copy_dir=/build
    ;;
  node)
    volumes='/pnpm-store /npm-cache /workspace/frontend/node_modules /build/frontend/node_modules'
    copy_dir=/build/frontend
    ;;
  *)
    echo "Unknown service: $service" >&2
    exit 2
    ;;
esac

project="wakey-$(printf %s "$root" | cksum | cut -d' ' -f1)"
compose=(docker compose -p "$project" -f ops/dev/compose.yaml)

# The entrypoint from ops/dev/compose.yaml is executed unchanged inside the wrapper.
entrypoint_of() {
  sed -n "/^  $1:[[:space:]]*$/,/^  [^[:space:]]/p" ops/dev/compose.yaml |
    grep -m 1 '^[[:space:]]*entrypoint:' |
    sed -e 's/\r$//' -e 's/^[[:space:]]*entrypoint:[[:space:]]*//' -e 's/^\[//' -e 's/\]$//' -e 's/"//g' -e 's/, /\n/g'
}
entrypoint=()
while IFS= read -r word; do
  [ -n "$word" ] && entrypoint+=("$word")
done < <(entrypoint_of "$service")
if [ ${#entrypoint[@]} -eq 0 ]; then
  echo "Cannot read the $service entrypoint from ops/dev/compose.yaml" >&2
  exit 2
fi

probe=''
for volume in $volumes; do
  probe="$probe test -w '$volume' || exit 97; [ \"\$(stat -c %u:%g '$volume')\" = '$DEV_UID:$DEV_GID' ] || exit 97;"
done

if [ "${DEV_COPY:-}" = 1 ]; then
  case "$service" in
    java)
      copy_back='if [ -d /build/server/target/surefire-reports ]; then
  rm -rf /workspace/server/target/surefire-reports
  mkdir -p /workspace/server/target
  cp -a /build/server/target/surefire-reports /workspace/server/target/ || copy_failed=1
fi
for jar in /build/server/target/*.jar; do
  [ -f "$jar" ] || continue
  mkdir -p /workspace/server/target
  target=/workspace/server/target/${jar##*/}
  cp -f "$jar" "$target.tmp" && mv -f "$target.tmp" "$target" || copy_failed=1
done'
      ;;
    node)
      copy_back='if [ "$rc" -eq 0 ] && [ -d /build/frontend/dist ]; then
  rm -rf /workspace/frontend/dist.new
  if cp -a /build/frontend/dist /workspace/frontend/dist.new; then
    rm -rf /workspace/frontend/dist
    mv /workspace/frontend/dist.new /workspace/frontend/dist || copy_failed=1
  else
    copy_failed=1
  fi
fi'
      ;;
  esac
  wrapper="$probe
set -e
mkdir -p /build
exclude_file=/tmp/wakey-exclude.txt
: > \"\$exclude_file\"
find /workspace -mindepth 2 \\( -name node_modules -o -name dist -o -name target \\) -prune -o -name .git -prune -print 2>/dev/null | sed -e 's|^/workspace/|./|' -e 's|/\\.git\$||' >> \"\$exclude_file\"
tar --exclude=node_modules --exclude=dist --exclude=target --exclude=./.git --exclude-from=\"\$exclude_file\" -C /workspace -cf /tmp/wakey-copy.tar .
rm -f \"\$exclude_file\"
tar --no-overwrite-dir -xf /tmp/wakey-copy.tar -C /build
rm -f /tmp/wakey-copy.tar
cd $copy_dir
rc=0
\"\$@\" || rc=\$?
copy_failed=0
$copy_back
if [ \"\$rc\" -eq 0 ] && [ \"\$copy_failed\" -ne 0 ]; then exit 1; fi
exit \"\$rc\""
else
  wrapper="$probe
exec \"\$@\""
fi

options=(--rm)
if [ "$service" = node ] && [ "${1:-}" = dev ]; then
  options+=(--service-ports)
fi
if [ -n "${CI+x}" ]; then
  options+=(-e "CI=$CI")
fi

attempt=0
run_name="wakey-$service-$$-0"
cleanup() {
  trap - INT TERM
  docker rm -f "$run_name" >/dev/null 2>&1 || true
  docker rm -f "$run_name-chown" >/dev/null 2>&1 || true
  exit 130
}
trap cleanup INT TERM

run_tool() {
  attempt=$((attempt + 1))
  run_name="wakey-$service-$$-$attempt"
  "${compose[@]}" run "${options[@]}" --name "$run_name" --entrypoint sh "$service" -c "$wrapper" sh "${entrypoint[@]}" "$@"
}

rc=0
run_tool "$@" || rc=$?
if [ "$rc" -eq 97 ]; then
  "${compose[@]}" run --rm --name "$run_name-chown" --user 0:0 --entrypoint sh "$service" -c "chown -R $DEV_UID:$DEV_GID $volumes"
  rc=0
  run_tool "$@" || rc=$?
fi
exit "$rc"
