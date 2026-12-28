#!/usr/bin/env bash
set -euo pipefail

RELEASE_APK="app/build/outputs/apk/release/app-release.apk"
DEBUG_APK="app/build/outputs/apk/debug/app-debug.apk"
PACKAGE="com.rider.smartphoneaudit"
ACTIVITY="$PACKAGE/.MainActivity"

test -s "$RELEASE_APK"
test -s "$DEBUG_APK"
adb wait-for-device

verify_launch() {
  local variant="$1"
  echo "Installing $variant APK"
  adb install "$2"
  echo "Launching $variant APK"
  adb shell am start -W -n "$ACTIVITY"
  sleep 3
  if ! adb shell pidof "$PACKAGE"; then
    echo "$variant app process did not remain alive; recent crash log follows"
    adb logcat -d -t 500 -s AndroidRuntime:E
    exit 1
  fi
  adb uninstall "$PACKAGE"
}

verify_launch "Release" "$RELEASE_APK"
verify_launch "Debug" "$DEBUG_APK"
