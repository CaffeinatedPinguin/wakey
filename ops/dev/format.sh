#!/usr/bin/env bash
# Format only the frontend and Java files changed since BASE.
#
# Usage: format.sh <base>
# Prettier rewrites the changed frontend files, then spotless:apply is narrowed
# with -DspotlessFiles to the changed Java files. The whole repository is never
# formatted, and the last step prints git diff --stat.
set -euo pipefail

base=${1:-}
if [ -z "$base" ]; then
  echo "usage: format.sh <base>" >&2
  exit 2
fi

frontend_files=()
java_files=()
while IFS= read -r -d '' path; do
  case "$path" in
    frontend/*)
      [ -f "$path" ] || continue
      relative=${path#frontend/}
      case "$relative" in
        dist/* | node_modules/* | pnpm-lock.yaml | src/shared/api/generated/*) continue ;;
      esac
      case "$relative" in
        *.ts | *.tsx | *.js | *.jsx | *.mjs | *.cjs | *.mts | *.cts | *.json | *.jsonc | *.css | *.scss | *.less | *.html | *.md | *.yml | *.yaml)
          frontend_files+=("$relative")
          ;;
      esac
      ;;
    server/src/*.java)
      [ -f "$path" ] && java_files+=("$path")
      ;;
  esac
done < <(
  git diff --no-renames --name-only -z "$base" --
  git ls-files --others --exclude-standard -z
)

if [ ${#frontend_files[@]} -gt 0 ]; then
  bash ops/dev/run.sh node exec prettier --write --ignore-unknown "${frontend_files[@]}"
fi

if [ ${#java_files[@]} -gt 0 ]; then
  patterns=""
  for file in "${java_files[@]}"; do
    escaped=$(printf '%s' "$file" | sed 's/[^A-Za-z0-9_.\/-]/\\&/g')
    patterns="${patterns:+$patterns,}.*/$escaped"
  done
  bash ops/dev/run.sh java -pl server "-DspotlessFiles=$patterns" spotless:apply
fi

git diff --stat
