#!/usr/bin/env bash
mkdir -p "${GRADLE_USER_HOME:-$HOME/.gradle}/init.d"
cat > "${GRADLE_USER_HOME:-$HOME/.gradle}/init.d/central-mirror.gradle" <<'GRADLE'
beforeSettings { settings ->
    def mirror = "https://maven-central.storage-download.googleapis.com/maven2/"
    settings.pluginManagement.repositories {
        google()
        maven { url = mirror }
    }
    settings.dependencyResolutionManagement.repositories {
        google()
        maven { url = mirror }
    }
}
GRADLE
adb logcat -c
adb logcat -b events -c
adb shell settings put global hide_error_dialogs 1
status=0
: > device-tests.log
: > tests-ran.txt
: > logcat.txt
: > events-focus.txt
rm -f timeout-diagnostics.txt
for cls in ${1//,/ }; do
  ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class="$cls" --stacktrace > class.log 2>&1 &
  gpid=$!
  waited=0
  while kill -0 "$gpid" 2>/dev/null && [ "$waited" -lt 300 ]; do
    sleep 5
    waited=$((waited + 5))
  done
  if kill -0 "$gpid" 2>/dev/null; then
    status=1
    echo "TIMEOUT in $cls" >> tests-ran.txt
    {
      adb root
      sleep 3
      adb wait-for-device
      pid=$(adb shell pidof app.wick | tr -d '\r')
      echo "app pid: $pid"
      adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity|ResumedActivity"
      adb shell dumpsys window | grep -E "mCurrentFocus|mFocusedApp|mFocusedWindow"
      adb shell kill -3 "$pid"
      sleep 4
      latest=$(adb shell 'ls -t /data/anr 2>/dev/null | head -1' | tr -d '\r')
      echo "anr file: $latest"
      adb shell "cat /data/anr/$latest" > anr-full.txt
      awk '/^"/{keep=($0 ~ /Instr|Test|main|Espresso/)} keep && (/^"/ || /^  at /)' anr-full.txt | head -120
    } > timeout-diagnostics.txt 2>&1
    kill "$gpid" 2>/dev/null
    wait "$gpid" 2>/dev/null
  elif ! wait "$gpid"; then
    if grep -qE "status code 429|Could not resolve" class.log; then
      echo "RETRIED $cls after a dependency download failure" >> tests-ran.txt
      cat class.log >> device-tests.log
      sleep 60
      timeout 300 ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class="$cls" --stacktrace > class.log 2>&1 || status=1
    else
      status=1
    fi
  fi
  cat class.log >> device-tests.log
  find app/build/outputs/androidTest-results -name 'TEST-*.xml' 2>/dev/null | while read -r f; do
    grep -oE '<testsuite [^>]*>' "$f" | head -1 | sed -E 's/.*name="app\.tacit\.([^"]*)".*tests="([0-9]+)".*failures="([0-9]+)".*errors="([0-9]+)".*skipped="([0-9]+)".*time="([^"]*)".*/\1 tests=\2 failures=\3 errors=\4 skipped=\5 time=\6s/'
    grep -oE '<testcase [^>]*>' "$f" | sed -E 's/<testcase name="([^"]*)".*time="([0-9.]+)".*/\1 \2/' | awk '$2 >= 5 {print "  slow: " $0}'
    awk '/<testcase /{match($0,/name="[^"]*"/); name=substr($0,RSTART,RLENGTH)} /<failure/{print "FAILED " name; n=5} n>0{print; n--}' "$f" | cut -c1-260
  done >> tests-ran.txt
  adb logcat -d -v threadtime >> logcat.txt
  adb logcat -b events -d -v threadtime | grep -E "input_focus|am_anr|am_crash" >> events-focus.txt
  adb logcat -c
  adb logcat -b events -c
done
rm -rf tacit-shots
adb pull /sdcard/tacit-shots tacit-shots >/dev/null 2>&1 || true
strictmode_report() {
  awk '
    function close_block() { if (inside && has_app) in_app++; has_app = 0 }
    /StrictMode policy violation/ { close_block(); total++; inside = 1; next }
    inside && /StrictMode:/ {
      if (/at app\.tacit\./) {
        match($0, /at app\.tacit\.[^ (]+/)
        frames[substr($0, RSTART + 3, RLENGTH - 3)]++
        has_app = 1
      }
      next
    }
    { close_block(); inside = 0 }
    END {
      close_block()
      print "StrictMode policy violations: total=" total + 0 " in_app=" in_app + 0
      for (f in frames) print frames[f] " " f
    }
  ' logcat.txt
}
focus_report() {
  [ -s events-focus.txt ] || return 0
  grep -E "TestRunner: failed:" logcat.txt | head -4 | while read -r line; do
    now=$(date -d "$(date +%Y)-${line:0:14}" +%s 2>/dev/null) || continue
    lo=$(date -d "@$((now - 14))" +"%m-%d %H:%M:%S")
    hi=$(date -d "@$((now + 1))" +"%m-%d %H:%M:%S")
    echo "${line#*failed: }"
    awk -v lo="$lo" -v hi="$hi" 'substr($0, 1, 14) >= lo && substr($0, 1, 14) <= hi' events-focus.txt |
      sed -E 's/^(.{18}) +[0-9]+ +[0-9]+ [A-Z] /\1 /; s/^[0-9]+-[0-9]+ //; s/input_focus: \[//; s/ [0-9a-f]{5,8} / /; s/,reason=[^]]*\]?//; s/\]$//; s/app\.tacit\/app\.tacit\.ui\./tacit\//; s/com\.google\.android\.[a-z.]*\///; s/ \(server\)//' | cut -c1-110 | tail -18
  done
  grep -E "am_anr|am_crash" events-focus.txt | head -3 | cut -c1-170
}
strictmode_report > strictmode-raw.txt
{
  head -1 strictmode-raw.txt
  tail -n +2 strictmode-raw.txt | sort -rn | head -10
} > strictmode.txt
{
  echo "exit status: $status"
  echo "--- focus retries"
  grep -h "TacitFlake" logcat.txt | sed -E 's/^.*TacitFlake: //' | head -5
  echo "--- gradle errors"
  grep -m2 -A12 "What went wrong" device-tests.log | cut -c1-200 | head -30
  grep -h "TACIT_FILESCAN" logcat.txt | sed -E 's/^.*TACIT_FILESCAN: //' | head -c 1800
  echo
  echo "--- failures"
  grep -A6 -E "^(FAILED|TIMEOUT)" tests-ran.txt | head -c 1200
  echo
  echo "--- focus around failures"
  focus_report | head -c 1500
  echo "--- strictmode"
  head -c 1000 strictmode.txt
  echo "--- timeout diagnostics"
  head -c 1200 timeout-diagnostics.txt 2>/dev/null
  echo "--- tests that ran"
  head -c 2600 tests-ran.txt
  echo "--- crash in logcat"
  grep -n -A45 "FATAL EXCEPTION" logcat.txt | head -100
  echo "--- clipboard service lines"
  grep -iE "clipboard" logcat.txt | grep -iE "deny|denied|not focused|access" | head -6
  echo "--- instrumentation output"
  grep -nE "Process crashed|FAILED|AssertionError|Tests on|tests completed" device-tests.log | head -20
} > device-summary.txt
msg=$(head -c 30000 device-summary.txt)
msg="${msg//'%'/'%25'}"
msg="${msg//$'\r'/'%0D'}"
msg="${msg//$'\n'/'%0A'}"
if [ "$status" -eq 0 ]; then
  echo "::notice title=Device tests passed::$msg"
else
  echo "::error title=Device tests failed::$msg"
fi
exit "$status"
