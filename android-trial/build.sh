#!/usr/bin/env bash
# Build from committed sources only. Never run the release build or sign another APK.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
umask 077
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
git archive HEAD android/app/src android/app/build.gradle.kts android/build.gradle.kts \
  android/settings.gradle.kts android/gradle.properties android/gradle android/gradlew | tar -x -C "$work"
unset NEON_KEYSTORE_FILE NEON_KEYSTORE_PASSWORD NEON_KEY_ALIAS NEON_KEY_PASSWORD VERSION_CODE
export GRADLE_USER_HOME="$work/gradle-home" ANDROID_USER_HOME="$work/android-home"
export TRIAL_PASS="$(openssl rand -hex 24)"
export TRIAL_STORE="$work/trial.p12"
keytool -genkeypair -storetype PKCS12 -keystore "$TRIAL_STORE" -alias trial \
  -storepass:env TRIAL_PASS -keypass:env TRIAL_PASS -dname "CN=Neon Timer Trial" \
  -keyalg RSA -keysize 2048 -validity 3650
(
  cd "$work/android"
  python3 - <<'PY'
from pathlib import Path

def replace(text, old, new):
    if text.count(old) != 1:
        raise ValueError("Unexpected Android source layout")
    return text.replace(old, new)

gradle = Path("app/build.gradle.kts")
src = gradle.read_text()
# Remove all release signing configuration from the disposable copy.
src = src[:src.index("val releaseKeystore:")] + src[src.index("android {"):]
src = src[:src.index("    signingConfigs {")] + """
    signingConfigs.getByName("debug") {
        storeFile = file(System.getenv("TRIAL_STORE"))
        storePassword = System.getenv("TRIAL_PASS")
        keyAlias = "trial"
        keyPassword = System.getenv("TRIAL_PASS")
        storeType = "PKCS12"
    }
""" + src[src.index("    compileOptions {"):]
src = replace(src, 'applicationId = "com.tkwebse.neontimer"', 'applicationId = "com.tkwebse.neontimer.trial"')
src = replace(src, 'versionName = "1.0"', 'versionName = "1.0-trial"')
if 'NEON_KEY' in src or 'releaseKeystore' in src:
    raise ValueError("Unexpected signing configuration")
gradle.write_text(src)
manifest = Path("app/src/main/AndroidManifest.xml")
src = replace(manifest.read_text(), 'android:allowBackup="true"', 'android:allowBackup="false"')
manifest.write_text(replace(src, 'android:label="Neon Timer"', 'android:label="Neon Timer 試用版"'))
PY
  bash gradlew --no-daemon --max-workers=2 testDebugUnitTest assembleDebug
)
apk=NeonTimer-1.0-trial.apk
cp "$work/android/app/build/outputs/apk/debug/app-debug.apk" "$apk"
tools="${ANDROID_HOME:?}/build-tools/35.0.0"
"$tools/apksigner" verify --verbose --print-certs "$apk" > "$work/report"
cat "$work/report"
fingerprint=$(keytool -exportcert -keystore "$TRIAL_STORE" -storepass:env TRIAL_PASS -alias trial | sha256sum | cut -d' ' -f1)
grep -Fx "Signer #1 certificate SHA-256 digest: $fingerprint" "$work/report"
"$tools/aapt2" dump badging "$apk" > "$work/badging"
grep "^package: name='com.tkwebse.neontimer.trial' versionCode='1' versionName='1.0-trial'" "$work/badging"
grep '^application-debuggable' "$work/badging"
if grep -F "android.permission.INTERNET" "$work/badging"; then exit 1; fi
sha256sum "$apk"
