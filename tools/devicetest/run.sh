#!/usr/bin/env bash
# Milestone device tests on Kostas's real phone over adb (never an emulator).
# Usage: tools/devicetest/run.sh [test-method-filter] [screenshot-dir]
#   e.g. tools/devicetest/run.sh "" /tmp/shots          all tests
#        tools/devicetest/run.sh m5 /tmp/shots          only methods starting with m5_
# Ask Kostas first: the tests take over the phone's screen for a few minutes.
set -euo pipefail
cd "$(dirname "$0")/../.."
ADB=${ADB:-$HOME/Android/Sdk/platform-tools/adb}
FILTER=${1:-}
SHOTS=${2:-tools/devicetest/shots}
PKG=gr.car_catalogue

devices=$("$ADB" devices | awk 'NR>1 && $2=="device" {print $1}')
if [ "$(echo "$devices" | grep -c .)" -ne 1 ]; then
  echo "Need exactly one authorised phone (adb devices):"; "$ADB" devices; exit 2
fi

GUARD_CORES=3 tools/guard.sh ./gradlew --no-daemon --console=plain -q installDebug installDebugAndroidTest
# (pm clear is blocked on MIUI without "USB debugging (Security settings)"; tests reset their own state)
"$ADB" logcat -c
args=(-w -r -e class "$PKG.DeviceTest")
if [ -n "$FILTER" ]; then
  # run only matching methods of DeviceTest
  methods=$(grep -oE "fun ${FILTER}[A-Za-z0-9_]*" app/src/androidTest/java/gr/car_catalogue/DeviceTest.kt | awk '{print $2}' | sed "s/^/$PKG.DeviceTest#/" | paste -sd, -)
  args=(-w -r -e class "$methods")
fi
"$ADB" shell am instrument "${args[@]}" "$PKG.test/androidx.test.runner.AndroidJUnitRunner" | tee /tmp/devicetest.out | grep -E "INSTRUMENTATION_STATUS: (test|stack)=|INSTRUMENTATION_STATUS_CODE: -2|Tests run|OK \(|FAILURES" || true
mkdir -p "$SHOTS"
"$ADB" pull "/sdcard/Android/data/$PKG/files/devicetest/." "$SHOTS" >/dev/null 2>&1 || true
"$ADB" logcat -d -s DeviceTest:I | grep -v "^-" | tail -5
