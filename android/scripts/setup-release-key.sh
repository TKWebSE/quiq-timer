#!/usr/bin/env bash
# Neon Timer の固定リリース鍵を一度だけ作り、GitHub の非公開シークレットに登録する。
# 必要なもの: keytool(JDK / Android Studio 付属), openssl, gh(gh auth login 済み)
# 鍵とパスワードの控えは ~/neon-timer-release-key/ に残す(画面には出さない)。
set -euo pipefail
REPO="${REPO:-TKWebSE/quiq-timer}"
DIR="${HOME}/neon-timer-release-key"
JKS="$DIR/neon-timer-release.jks"
ALIAS="neon-timer"

if [ -e "$JKS" ]; then
  echo "すでに鍵があります: $JKS (作り直すと上書き更新できなくなるため中止します)" >&2
  exit 1
fi
umask 077
mkdir -p "$DIR"
export NEON_PASS="$(openssl rand -hex 24)"
keytool -genkeypair -keystore "$JKS" -storetype PKCS12 -alias "$ALIAS" -keyalg RSA -keysize 4096 \
  -validity 10000 -dname "CN=Neon Timer" -storepass:env NEON_PASS -keypass:env NEON_PASS >/dev/null
printf '%s\n' "$NEON_PASS" > "$DIR/password.txt"

base64 < "$JKS" | tr -d '\n' | gh secret set NEON_KEYSTORE_BASE64 --repo "$REPO"
printf '%s' "$NEON_PASS" | gh secret set NEON_KEYSTORE_PASSWORD --repo "$REPO"
printf '%s' "$NEON_PASS" | gh secret set NEON_KEY_PASSWORD --repo "$REPO"
printf '%s' "$ALIAS" | gh secret set NEON_KEY_ALIAS --repo "$REPO"
unset NEON_PASS

echo "登録しました。鍵の控え: $DIR (このフォルダは消さないでください)"
keytool -list -v -keystore "$JKS" -storepass:file "$DIR/password.txt" -alias "$ALIAS" | grep -m1 'SHA256:'
gh workflow run build-apk.yml --repo "$REPO" --ref main && echo "リリース版のビルドを開始しました。"
