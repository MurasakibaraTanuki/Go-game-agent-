#!/usr/bin/env bash
# Assemble a sideloadable offline APK with JDK 17+ and the Android SDK.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
cd "$root"
sdk=${ANDROID_HOME:?Set ANDROID_HOME}
tools="$sdk/build-tools/35.0.0"
platform="$sdk/platforms/android-35/android.jar"
if [[ ! -f "$platform" || ! -x "$tools/d8" ]]; then
  "$sdk/cmdline-tools/latest/bin/sdkmanager" "platforms;android-35" "build-tools;35.0.0"
fi
out="$root/android/out"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir -p "$out" "$work"/{assets/notices,classes,dex,lib/arm64-v8a}
cp -r android/assets/. "$work/assets/"
test -s "$work/assets/go-problems.bin"
# Fast JVM regression test; no Android runtime or neural models required.
mkdir -p "$work/tests"
javac -encoding UTF-8 --release 8 -d "$work/tests" \
  android/src/org/gomasters/mobile/GameRecord.java android/tests/GameRecordTest.java
java -cp "$work/tests" org.gomasters.mobile.GameRecordTest
javac -encoding UTF-8 --release 8 -d "$work/tests" \
  android/src/org/gomasters/mobile/CoachText.java android/tests/CoachTextTest.java
java -cp "$work/tests" org.gomasters.mobile.CoachTextTest
javac -encoding UTF-8 --release 8 -d "$work/tests" \
  android/src/org/gomasters/mobile/BoardInsights.java android/tests/BoardInsightsTest.java
java -cp "$work/tests" org.gomasters.mobile.BoardInsightsTest
javac -encoding UTF-8 --release 8 -d "$work/tests" \
  android/src/org/gomasters/mobile/SchoolDay.java android/tests/SchoolDayTest.java
java -cp "$work/tests" org.gomasters.mobile.SchoolDayTest
cp external/native/katago-android/arm64-v8a/libkatago.so "$work/lib/arm64-v8a/"
verify_args=()
if [[ -f external/native/katago-android/x86_64/libkatago.so ]]; then
  mkdir -p "$work/lib/x86_64"; cp external/native/katago-android/x86_64/libkatago.so "$work/lib/x86_64/"
  verify_args+=(--require-x86-64)
fi
# Use the same published URLs and hashes as the verified desktop pair.
python3 - "$work/assets" <<'PY'
import sys
from pathlib import Path
from shutil import copyfile
sys.path.insert(0, "scripts")
import play
play.CACHE.mkdir(exist_ok=True, parents=True)
for spec in play.MODELS:
    source = play.fetch(*spec)
    copyfile(source, Path(sys.argv[1]) / (source.name + ".model"))
PY
cp configs/gtp-cpu.cfg "$work/assets/game.cfg"
cp android/analysis.cfg "$work/assets/analysis.cfg"
cp android/licenses/* "$work/assets/notices/"
cp external/masame/src-tauri/resources/licenses/katago/* "$work/assets/notices/"
cp external/masame/src-tauri/resources/licenses/linux-engine/eigen-MPL-2.0.txt "$work/assets/notices/"
cp "$ANDROID_HOME/ndk/27.2.12479018/NOTICE" "$work/assets/notices/Android-NDK-NOTICE.txt"
"$tools/aapt2" compile --dir android/res -o "$work/resources.zip"
# Every published build needs a higher version code than the installed one.
version_args=()
if [[ -n "${ANDROID_VERSION_CODE:-}" ]]; then
  version_args=(--version-code "$ANDROID_VERSION_CODE" --version-name "0.2.$ANDROID_VERSION_CODE" --replace-version)
fi
"$tools/aapt2" link -o "$work/base.apk" -I "$platform" --manifest android/AndroidManifest.xml \
  --min-sdk-version 26 --target-sdk-version 34 "${version_args[@]}" -A "$work/assets" -0 model "$work/resources.zip"
javac -encoding UTF-8 --release 8 -cp "$platform" -d "$work/classes" android/src/org/gomasters/mobile/*.java
jar cf "$work/classes.jar" -C "$work/classes" .
"$tools/d8" --min-api 26 --lib "$platform" --output "$work/dex" "$work/classes.jar"
cp "$work/dex/classes.dex" "$work/"
(cd "$work" && zip -q -0 -r base.apk lib classes.dex)
"$tools/zipalign" -P 16 -f 4 "$work/base.apk" "$work/aligned.apk"
# Android installs an update only when it has the signature of the installed app. The permanent key comes from
# ANDROID_KEYSTORE_BASE64 or a file in ANDROID_PREVIEW_KEYSTORE. Without them the key is temporary.
key=${ANDROID_PREVIEW_KEYSTORE:-"$out/debug.p12"}
if [[ -n "${ANDROID_KEYSTORE_BASE64:-}" ]]; then
  key="$work/release.p12"
  if ! (umask 077; tr -d '[:space:]' <<<"$ANDROID_KEYSTORE_BASE64" | base64 -d > "$key") ||
     ! keytool -list -keystore "$key" -storepass android -alias androiddebugkey >/dev/null 2>&1; then
    echo "ANDROID_KEYSTORE_BASE64 is damaged. Copy the whole line of the key file into the secret again." >&2
    exit 1
  fi
fi
if [[ ! -f "$key" ]]; then
  keytool -genkeypair -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 3650 -keystore "$key" \
    -storepass android -keypass android -dname "CN=Go Masters Development"
fi
apk="$out/GoMasters-Android.apk"
"$tools/apksigner" sign --ks "$key" --ks-pass pass:android --ks-key-alias androiddebugkey --out "$apk" "$work/aligned.apk"
"$tools/apksigner" verify --verbose --print-certs "$apk"
"$tools/zipalign" -c -P 16 4 "$apk"
python3 android/verify_apk.py "$apk" "${verify_args[@]}"
"$tools/aapt2" dump badging "$apk" | head -30
(cd "$out" && sha256sum GoMasters-Android.apk > SHA256SUMS)
