#!/usr/bin/env bash
# README screenshots, taken on Kostas's real phone over adb (never an emulator).
# Usage: tools/devicetest/readme_shots.sh [raw-dir]
# Ask Kostas first: the tour takes over the phone's screen for about a minute.
#
# The debug app and the tour are signed with the release key, so they install over the installed
# release build without wiping its data; the release build is put back at the end. The tour captures
# only the app's own window and restores the settings and compare slots it changes.
set -euo pipefail
cd "$(dirname "$0")/../.."
ADB=${ADB:-$HOME/Android/Sdk/platform-tools/adb}
RAW=${1:-tools/devicetest/readme-raw}
PKG=gr.car_catalogue
RELEASE_APK=app/build/outputs/apk/release/app-release.apk

devices=$("$ADB" devices | awk 'NR>1 && $2=="device" {print $1}')
if [ "$(echo "$devices" | grep -c .)" -ne 1 ]; then
  echo "Need exactly one authorised phone (adb devices):"; "$ADB" devices; exit 2
fi
[ -f keystore.properties ] || { echo "keystore.properties is missing (needed to sign like the release build)"; exit 2; }

GUARD_CORES=2 tools/guard.sh ./gradlew --no-daemon --console=plain -q \
  -Dorg.gradle.jvmargs="-Xmx1400m -XX:MaxMetaspaceSize=512m" \
  -PcarCatalogue.signDebugWithReleaseKey=true assembleDebug assembleDebugAndroidTest
"$ADB" install -r app/build/outputs/apk/debug/app-debug.apk
"$ADB" install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

"$ADB" shell am instrument -w -r -e class "$PKG.ReadmeScreenshots" "$PKG.test/androidx.test.runner.AndroidJUnitRunner" \
  | tee /tmp/readme_shots.out | grep -E "INSTRUMENTATION_STATUS: stack=|Tests run|OK \(|FAILURES" || true

rm -rf "$RAW"; mkdir -p "$RAW"
"$ADB" pull "/sdcard/Android/data/$PKG/files/readme/." "$RAW" >/dev/null
echo "pulled $(ls "$RAW"/*.png | wc -l) screenshots into $RAW"

# Put the release build back (same key, so it installs as an update and keeps the data).
if [ -f "$RELEASE_APK" ]; then "$ADB" install -r "$RELEASE_APK"; fi
"$ADB" uninstall "$PKG.test" >/dev/null || true

python3 tools/devicetest/readme_images.py "$RAW" docs/images/screens
