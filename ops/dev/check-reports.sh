#!/usr/bin/env bash
# Check surefire reports for the given test classes.
# Usage: check-reports.sh <report-directory> <Class>...
set -uo pipefail

usage() {
  echo "usage: check-reports.sh <report-directory> <Class>..." >&2
  exit 2
}

[ "$#" -ge 2 ] || usage
dir=${1%/}
shift
[ -n "$dir" ] || usage

shopt -s nullglob
status=0
for class in "$@"; do
  files=("$dir"/TEST-*."$class".xml "$dir"/TEST-*."$class"\$*.xml)
  if [ "${#files[@]}" -eq 0 ]; then
    echo "missing test report for $class in $dir" >&2
    status=1
    continue
  fi

  total=0
  for report in "${files[@]}"; do
    for attr in tests failures errors skipped; do
      count=0
      while IFS= read -r value; do
        count=$((count + value))
      done < <(grep -oE "[^a-zA-Z]$attr=\"[0-9]+\"" "$report" | sed 's/[^0-9]//g')
      if [ "$attr" = tests ]; then
        total=$((total + count))
      elif [ "$count" -ne 0 ]; then
        echo "$report: $class has $count $attr" >&2
        status=1
      fi
    done
  done

  if [ "$total" -eq 0 ]; then
    echo "no tests ran for $class in $dir" >&2
    status=1
  fi
done

exit "$status"
