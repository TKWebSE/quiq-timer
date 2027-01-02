#!/usr/bin/env bash
set -eu
script="$(dirname "$0")/release-policy.sh"
cert=457a6d42ebe4be7e1b317d6a6016a07beb6711bbb33c2dcb554ace04d68bb2c7
pkg=com.tkwebse.neontimer
a="$(printf 'a%.0s' {1..64})"
b="$(printf 'b%.0s' {1..64})"
run() { bash "$script" "$@"; }
reject() { if run "$@" >/dev/null 2>&1; then echo "Unexpected acceptance: $*" >&2; exit 1; fi; }
run validate "$pkg" false "$cert" 1000 ''
run validate "$pkg" false "$cert" 1022 1022
reject validate "$pkg" true "$cert" 1022 1022
reject validate other false "$cert" 1022 1022
reject validate "$pkg" false "$a" 1022 1022
reject validate "$pkg" false "$cert"$'\n'"$a" 1022 1022
reject validate "$pkg" false "$cert" 1000 1000
reject validate "$pkg" false "$cert" 1022 1023
reject validate "$pkg" false "$cert" 999 ''
reject validate "$pkg" false "$cert" 0210 0210
[[ "$(run compare 1000 1022 "$a" "$b")" = publish ]]
[[ "$(run compare 1022 1022 "$a" "$a")" = unchanged ]]
reject compare 1023 1022 "$a" "$b"
reject compare 1022 1022 "$a" "$b"
reject compare 1022 1023 invalid "$b"
echo 'Official release policy tests passed.'
