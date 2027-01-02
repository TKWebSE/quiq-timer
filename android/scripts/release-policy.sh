#!/usr/bin/env bash
set -eu
certificate=457a6d42ebe4be7e1b317d6a6016a07beb6711bbb33c2dcb554ace04d68bb2c7
die() { echo "Official APK verification failed: $1" >&2; exit 1; }
version_valid() { [[ "$1" =~ ^[1-9][0-9]{0,9}$ ]] && (( $1 <= 2100000000 )); }
case "${1:-}" in
  validate)
    [[ $# = 6 ]] || die arguments
    [[ "$2" = com.tkwebse.neontimer ]] || die package
    [[ "$3" = false ]] || die debuggable
    [[ "$4" = "$certificate" ]] || die certificate
    version_valid "$5" || die version
    if [[ -n "$6" ]]; then
      [[ "$5" = "$6" ]] && (( $5 > 1000 )) || die expected-version
    else
      (( $5 >= 1000 )) || die previous-version
    fi
    ;;
  compare)
    [[ $# = 5 ]] || die arguments
    version_valid "$2" && version_valid "$3" || die version
    [[ "$4" =~ ^[0-9a-f]{64}$ && "$5" =~ ^[0-9a-f]{64}$ ]] || die sha256
    (( $3 > 1000 )) || die new-version
    if (( $3 < $2 )); then
      die version-regression
    elif (( $3 == $2 )); then
      [[ "$4" = "$5" ]] || die same-version-different-bytes
      echo unchanged
    else
      echo publish
    fi
    ;;
  *) die command ;;
esac
