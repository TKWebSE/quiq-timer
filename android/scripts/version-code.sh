#!/usr/bin/env bash
set -eu
run="${1:-}"
if [[ ! "$run" =~ ^[1-9][0-9]{0,9}$ ]] || (( run > 2099999000 )); then
  echo 'Invalid run number (expected integer 1..2099999000)' >&2
  exit 1
fi
printf '%d\n' "$((1000 + run))"
