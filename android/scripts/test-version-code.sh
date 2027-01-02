#!/usr/bin/env bash
set -eu
script="$(dirname "$0")/version-code.sh"
code() { bash "$script" "$1"; }
[[ "$(code 1)" = 1001 ]]
[[ "$(code 22)" = 1022 ]]
[[ "$(code 22)" = "$(code 22)" ]]
(( $(code 23) > $(code 22) ))
[[ "$(code 2099999000)" = 2100000000 ]]
for bad in "" 0 -1 01 1.2 1e2 abc 2099999001 999999999999999999999; do
  if code "$bad" >/dev/null 2>&1; then
    echo "Unexpected accepted run number: $bad" >&2
    exit 1
  fi
done
echo 'Version code tests passed.'
