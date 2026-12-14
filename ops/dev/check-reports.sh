#!/usr/bin/env bash
# Verify the surefire reports of the given test classes.
#
# Usage: check-reports.sh <directory> <Class>...
# Every class needs at least one TEST-<package>.<Class>.xml (or an inner class
# file TEST-<package>.<Class>$*.xml), with more than zero tests and no failures,
# errors or skipped tests. A missing class is an error that names the class.
set -uo pipefail

if [ $# -lt 2 ]; then
  echo "usage: check-reports.sh <directory> <Class>..." >&2
  exit 2
fi

directory=${1%/}
shift

status=0
for class in "$@"; do
  reports=()
  for report in "$directory"/TEST-*."$class".xml "$directory"/TEST-*."$class"\$*.xml \
    "$directory"/TEST-"$class".xml "$directory"/TEST-"$class"\$*.xml; do
    [ -f "$report" ] && reports+=("$report")
  done
  if [ ${#reports[@]} -eq 0 ]; then
    echo "missing surefire report for $class" >&2
    status=1
    continue
  fi

  tests=0
  problems=0
  for report in "${reports[@]}"; do
    count=$(grep -o -m 1 'tests="[0-9]*"' "$report" | sed 's/.*="\([0-9]*\)"/\1/')
    failed=$(grep -o -m 1 'failures="[0-9]*"' "$report" | sed 's/.*="\([0-9]*\)"/\1/')
    errors=$(grep -o -m 1 'errors="[0-9]*"' "$report" | sed 's/.*="\([0-9]*\)"/\1/')
    skipped=$(grep -o -m 1 'skipped="[0-9]*"' "$report" | sed 's/.*="\([0-9]*\)"/\1/')
    tests=$((tests + ${count:-0}))
    if [ "${failed:-0}" -ne 0 ] || [ "${errors:-0}" -ne 0 ] || [ "${skipped:-0}" -ne 0 ]; then
      echo "failed surefire report for $class: $report" >&2
      problems=1
    fi
  done
  if [ "$tests" -eq 0 ]; then
    echo "no tests ran for $class" >&2
    problems=1
  fi
  [ "$problems" -eq 0 ] || status=1
done

exit "$status"
