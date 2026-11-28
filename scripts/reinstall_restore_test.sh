#!/bin/bash
# End-to-end check: save a car, uninstall CarGo, install it again, log in with the same
# account and verify that level/XP, cars and photos come back from the cloud.
# Runs on the connected emulator/phone so you can watch it.
#
# usage: scripts/reinstall_restore_test.sh <email> <password>
# run from the project root (Git Bash on Windows). Use a TEST account: step 1 adds a car,
# XP and a map spot to it.
set -e
EMAIL="$1"; PASSWORD="$2"
if [ -z "$EMAIL" ] || [ -z "$PASSWORD" ]; then echo "usage: $0 <email> <password>"; exit 2; fi
export MSYS_NO_PATHCONV=1
export PATH="$PATH:$LOCALAPPDATA/Android/Sdk/platform-tools"
APP=com.example.cargo
RUNNER=$APP.test/androidx.test.runner.AndroidJUnitRunner

run_test() { # $1 = test method; prints the result, fails the script if the test fails
    local out
    out=$(adb shell am instrument -w -e class "$APP.CloudRestoreTest#$1" \
        -e email "$EMAIL" -e password "$PASSWORD" $RUNNER)
    echo "$out" | grep -E "AssertionError|^OK|FAILURES|Tests run" || echo "$out"
    echo "$out" | grep -q "^OK (1 test)"
}
install_app() {
    adb install -r app/build/outputs/apk/debug/app-debug.apk >/dev/null
    adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
    for p in CAMERA ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION; do
        adb shell pm grant $APP android.permission.$p
    done
}

echo "== Building app + test APKs"
./gradlew -q :app:assembleDebug :app:assembleDebugAndroidTest

echo "== 1/4 Install, log in and save a car with a photo"
install_app
run_test seed_saveCarWithPhoto

echo "== 2/4 Remove the app (local database and photos are deleted)"
adb uninstall $APP >/dev/null
adb uninstall $APP.test >/dev/null 2>&1 || true
if adb shell pm list packages | grep -q "$APP$"; then echo "uninstall failed"; exit 1; fi

echo "== 3/4 Install it again"
install_app

echo "== 4/4 Log in with the same account and check the restored data"
run_test loginAfterReinstall_restoresPlayerAndCars
adb logcat -d -s System.out:I | grep -E "RESTORE OK" | tail -1

echo "== Opening the app on the device"
adb shell am start -n $APP/.ui.activity.LoginActivity >/dev/null
echo "PASSED"
