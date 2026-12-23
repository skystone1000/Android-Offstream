#!/bin/sh
# Pictures of every page and sheet, compared by ScreenPicturesTest. Needs the running emulator "Medium Phone" with Android 16.
#   tools/screens.sh check    compares; pictures that differ go to tools/out/screens
#   tools/screens.sh record   makes new pictures, after an intended change. Look at them before you commit them.
set -eu
cd "$(dirname "$0")/.."
app=com.skystone1000.offstream
case "${1:-}" in
    check) out=tools/out/screens; record=false ;;
    record) out=app/src/androidTest/assets/screens; record=true ;;
    *) sed -n '2,4p' "$0"; exit 1 ;;
esac

./gradlew -q :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
adb shell run-as $app rm -rf files/screens
# Not connectedDebugAndroidTest: that removes the app, and the pictures with it.
result=$(adb shell am instrument -w -e record $record -e class $app.ScreenPicturesTest $app.test/androidx.test.runner.AndroidJUnitRunner)
echo "$result"

# A crash leaves none, and the old ones should stay then.
case "$result" in *"Process crashed"*|*"INSTRUMENTATION_FAILED"*) exit 1 ;; esac
rm -rf "$out"
mkdir -p "$out"
adb exec-out run-as $app tar c -C files/screens . | tar x -C "$out"
echo "$(ls "$out" | wc -l | tr -d ' ') pictures in $out"
case "$result" in *"OK ("*) ;; *) exit 1 ;; esac
