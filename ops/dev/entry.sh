#!/bin/sh
# The single entrypoint of both development services. It repairs the ownership of the cache volumes,
# provides the pinned pnpm shim, and then either runs the command in the checkout or in a private
# copy of it. The host scripts only decide what runs; everything that touches the container layout
# stays here.
set -u

workspace=${DEV_WORKSPACE:-/workspace}
build=${DEV_BUILD:-/work}
stack=${DEV_STACK:-java}
copy=${DEV_COPY:-0}
uid=${DEV_UID:-0}
gid=${DEV_GID:-0}
docker_gid=${DEV_DOCKER_GID:-0}

if [ "$#" -eq 0 ]; then
  echo "usage: entry.sh <command...>" >&2
  exit 2
fi

# Cache volumes are repaired recursively only when their owner differs. The copy directories get a
# plain chown: a recursive pass over /work would walk the whole mounted node_modules volume on every
# run, because a fresh /work belongs to root.
fix_owner() {
  target=$1
  recursive=${2:-0}
  [ -e "$target" ] || return 0
  [ "$(stat -c %u "$target")" = "$uid" ] && return 0
  if [ "$recursive" = 1 ]; then
    chown -R "$uid:$gid" "$target" || exit 1
  else
    chown "$uid:$gid" "$target" || exit 1
  fi
}

# Cache volumes and the working directories are the only root-owned places. The bind mounted sources
# belong to the host user and are never chowned.
if [ "$(id -u)" = 0 ] && [ "$uid" != 0 ]; then
  case "$stack" in
    node)
      mkdir -p /pnpm-store /npm-cache
      fix_owner /pnpm-store 1
      fix_owner /npm-cache 1
      if [ "$copy" = 1 ]; then
        mkdir -p "$build" "$build/frontend" "$build/frontend/node_modules"
        fix_owner "$build" 0
        fix_owner "$build/frontend" 0
        fix_owner "$build/frontend/node_modules" 1
      else
        mkdir -p "$workspace/frontend/node_modules"
        fix_owner "$workspace/frontend/node_modules" 1
      fi
      ;;
    *)
      mkdir -p /cache
      fix_owner /cache 1
      if [ "$copy" = 1 ]; then
        mkdir -p "$build"
        fix_owner "$build" 0
      fi
      ;;
  esac
  if ! command -v setpriv >/dev/null 2>&1; then
    echo "entry.sh: setpriv is missing" >&2
    exit 1
  fi
  exec setpriv --reuid="$uid" --regid="$gid" --groups="$docker_gid" sh "$0" "$@"
fi

# The pnpm version lives only in package.json. Without node (a host test) no shim is needed.
if [ "$stack" = node ]; then
  manager=
  if command -v node >/dev/null 2>&1; then
    manager=$(cd "$workspace/frontend" 2>/dev/null &&
      node -p 'require("./package.json").packageManager || ""' 2>/dev/null) || manager=
  fi
  if [ -n "$manager" ]; then
    shims=$(mktemp -d 2>/dev/null) || shims=
    if [ -n "$shims" ]; then
      printf '%s\n' '#!/bin/sh' "exec npx --yes $manager --store-dir /pnpm-store \"\$@\"" \
        >"$shims/pnpm" || exit 1
      chmod +x "$shims/pnpm" || exit 1
      PATH="$shims:$PATH"
      export PATH
    fi
  fi
fi

if [ "$copy" != 1 ]; then
  exec "$@"
fi

mkdir -p "$build" || exit 1
staging=$(mktemp -d 2>/dev/null) || exit 1
archive=$staging/files.tar
list=$staging/list
dir_new=""
dir_old=""
dir_dst=""
cleanup() {
  rm -rf "$staging"
  # A jar copy lives beside its target so the last step is a rename; drop the leftovers of an
  # interrupted run.
  rm -f "$workspace/server/target"/.*.new.$$ 2>/dev/null
  [ -z "$dir_new" ] || rm -rf "$dir_new"
  # The previous result goes away only once the new one is in place; an interrupted swap puts it back.
  if [ -n "$dir_old" ] && [ -e "$dir_old" ]; then
    if [ -e "$dir_dst" ]; then
      rm -rf "$dir_old"
    else
      mv "$dir_old" "$dir_dst"
    fi
  fi
}
trap cleanup EXIT
# An interrupted copy must not leave its temporary files behind.
trap 'cleanup; exit 130' INT TERM HUP

# stdin is the NUL separated list of paths relative to the workspace: exactly the files git knows.
cat >"$list"
if [ -s "$list" ]; then
  if ! (cd "$workspace" && tar --null -T - -cf "$archive" <"$list"); then
    echo "entry.sh: cannot archive the file list" >&2
    exit 1
  fi
  if ! tar -xf "$archive" -C "$build"; then
    echo "entry.sh: cannot unpack the copy" >&2
    exit 1
  fi
fi

directory=$build
if [ "$stack" = node ]; then
  directory=$build/frontend
fi
mkdir -p "$directory" || exit 1
cd "$directory" || exit 1

# Two node copies share the mounted node_modules volume, so they run one at a time.
if [ "$stack" = node ] && command -v flock >/dev/null 2>&1; then
  lock=$build/frontend/node_modules
  mkdir -p "$lock" 2>/dev/null || true
  if (: >"$lock/.lock") 2>/dev/null; then
    exec 9>"$lock/.lock"
    flock 9
  fi
fi

rc=0
"$@" || rc=$?

# Reports are evidence of the run and come back even when it failed; a build result only after a
# successful command, and never at the cost of the previous one.
replace_dir() { # replace_dir <source> <target>
  src=$1
  dst=$2
  [ -d "$src" ] || return 0
  mkdir -p "${dst%/*}" || return 1
  new=$dst.new.$$
  rm -rf "$new"
  dir_new=$new
  if ! cp -R "$src" "$new"; then
    rm -rf "$new"
    dir_new=""
    return 1
  fi
  dir_old=""
  if [ -e "$dst" ]; then
    old=$dst.old.$$
    rm -rf "$old"
    dir_old=$old
    dir_dst=$dst
    if ! mv "$dst" "$old"; then
      dir_old=""
      return 1
    fi
  fi
  if ! mv "$new" "$dst"; then
    if [ -n "$dir_old" ]; then
      mv "$dir_old" "$dst" || true
    fi
    # A failed restore keeps the old directory beside the target for the next look.
    dir_old=""
    rm -rf "$new"
    dir_new=""
    return 1
  fi
  dir_new=""
  [ -z "$dir_old" ] || rm -rf "$dir_old"
  dir_old=""
  return 0
}

copy_jars() {
  src=$build/server/target
  [ -d "$src" ] || return 0
  dst=$workspace/server/target
  mkdir -p "$dst" || return 1
  for file in "$src"/*.jar; do
    [ -f "$file" ] || continue
    name=${file##*/}
    new=$dst/.$name.new.$$
    if ! cp "$file" "$new"; then
      rm -f "$new"
      return 1
    fi
    if ! mv "$new" "$dst/$name"; then
      rm -f "$new"
      return 1
    fi
  done
  return 0
}

if ! replace_dir "$build/server/target/surefire-reports" \
  "$workspace/server/target/surefire-reports"; then
  [ "$rc" -eq 0 ] && rc=1
fi

# The reports are checked in the copy, before anything comes back, so a parallel run cannot swap them.
if [ "$rc" -eq 0 ] && [ -n "${DEV_REPORT_CLASSES:-}" ]; then
  if ! bash "$workspace/ops/dev/check-reports.sh" \
    "$build/server/target/surefire-reports" $DEV_REPORT_CLASSES; then
    rc=1
  fi
fi

if [ "$rc" -eq 0 ]; then
  if ! copy_jars; then
    rc=1
  fi
  if [ "$rc" -eq 0 ] && ! replace_dir "$build/frontend/dist" "$workspace/frontend/dist"; then
    rc=1
  fi
fi

exit "$rc"
