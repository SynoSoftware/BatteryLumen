#!/bin/bash
# Runs one part of the device tests on the emulator that pictures.yml started. The
# part `tests` runs the tests and pictures every step of the first use. Any other
# part, such as `de-fr-dark`, pictures every state of the screens in those
# languages, and `dark` in the dark theme.
part=$1
app=com.synosoftware.battery
device=/data/local/tmp/pictures
failed=0

# Runs the test classes that the instrument options name. `am instrument` ends
# with 0 when a test fails too, so the result is read from its last line.
run_tests() {
  local result
  result=$(adb shell am instrument -w "$@" $app.test/androidx.test.runner.AndroidJUnitRunner)
  echo "$result"
  grep -q '^OK (' <<< "$result" || failed=1
}

adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell mkdir -p $device
adb shell settings put secure show_ime_with_hard_keyboard 1
adb shell wm size
adb shell wm density

if [ "$part" = tests ]; then
  run_tests -e notPackage $app.pictures
  adb shell pm clear $app
  run_tests -e class $app.pictures.FlowPicturesTest
else
  run_tests -e class $app.pictures.StatePicturesTest -e scenes "$part"
fi

adb logcat -d -b crash > crashes.txt
adb pull $device pictures
exit $failed
