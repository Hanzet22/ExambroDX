#!/usr/bin/env bash
set -Eeuo pipefail

PACKAGE="org.exambrodx"
CRASH_COMPONENT="$PACKAGE/.ci.CrashTestReceiver"
CRASH_ACTION="org.exambrodx.action.CI_CRASH"
APK="app/build/outputs/apk/debug/app-debug.apk"
OUT="artifacts/android-emulator"
mkdir -p "$OUT"

capture_diagnostics() {
  local reason="${1:-final}"
  mkdir -p "$OUT"
  adb devices -l > "$OUT/adb-devices.txt" 2>&1 || true
  adb logcat -d -v threadtime > "$OUT/logcat-${reason}-full.txt" 2>&1 || true
  adb logcat -d -b crash -v threadtime > "$OUT/logcat-${reason}-crash-buffer.txt" 2>&1 || true
  adb shell dumpsys activity activities > "$OUT/activity-${reason}.txt" 2>&1 || true
  adb shell dumpsys activity exit-info "$PACKAGE" > "$OUT/exit-info-${reason}.txt" 2>&1 || true
  adb exec-out screencap -p > "$OUT/screenshot-${reason}.png" 2>/dev/null || true
  adb shell uiautomator dump /sdcard/window-${reason}.xml >/dev/null 2>&1 || true
  adb pull /sdcard/window-${reason}.xml "$OUT/window-${reason}.xml" >/dev/null 2>&1 || true
}

on_exit() {
  local status=$?
  if [[ $status -ne 0 ]]; then
    echo "Emulator test failed with exit code $status; collecting failure diagnostics."
    capture_diagnostics failure
  else
    capture_diagnostics success
  fi
  exit "$status"
}
trap on_exit EXIT

wait_for_app_process() {
  local attempt
  for attempt in $(seq 1 30); do
    if adb shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r' | grep -q '[0-9]'; then
      return 0
    fi
    sleep 1
  done
  echo "Timed out waiting for $PACKAGE process."
  return 1
}

get_app_pids() {
  adb shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r'
}

wait_for_pid_exit() {
  local crashed_pid="$1"
  local current_pids
  local attempt
  for attempt in $(seq 1 30); do
    current_pids="$(get_app_pids)"
    if [[ " $current_pids " != *" $crashed_pid "* ]]; then
      echo "Confirmed crashed process PID $crashed_pid has exited; current PID(s): ${current_pids:-none}"
      sleep 2
      return 0
    fi
    sleep 1
  done
  echo "Timed out waiting for crashed PID $crashed_pid to exit; current PID(s): ${current_pids:-none}"
  return 1
}

launch_app() {
  adb shell monkey -p "$PACKAGE" -c android.intent.category.LAUNCHER 1
  wait_for_app_process
  sleep 3
}

trigger_main_process_crash() {
  # Explicitly target the debug-only receiver in the app's main process.
  # "adb shell am crash <package>" can hit an isolated WebView renderer instead.
  local crashed_pid
  crashed_pid="$(get_app_pids)"
  if [[ -z "$crashed_pid" ]]; then
    echo "Cannot trigger crash: $PACKAGE has no running main process."
    return 1
  fi
  echo "Triggering intentional crash in PID(s): $crashed_pid"
  adb shell am broadcast -n "$CRASH_COMPONENT" -a "$CRASH_ACTION"
  wait_for_pid_exit "$crashed_pid"
}

echo "Device:"
adb shell getprop ro.build.version.release | tee "$OUT/android-version.txt"
adb shell getprop ro.build.version.sdk | tee "$OUT/android-api.txt"
adb shell wm size > "$OUT/display-size.txt"
adb shell input keyevent 82 || true

echo "Install debug APK"
adb install -r "$APK"
adb logcat -c

echo "Crash sequence 1/2: deterministic uncaught exception in app main process"
launch_app
trigger_main_process_crash
adb shell dumpsys activity exit-info "$PACKAGE" > "$OUT/exit-info-after-crash-1.txt" 2>&1 || true

echo "Crash sequence 2/2: deterministic uncaught exception in app main process"
launch_app
trigger_main_process_crash
adb shell dumpsys activity exit-info "$PACKAGE" > "$OUT/exit-info-after-crash-2.txt" 2>&1 || true
adb logcat -d -v threadtime > "$OUT/logcat-induced-crashes.txt"

CRASH_COUNT=$(grep -c "EXAMBRODX_CI_INTENTIONAL_CRASH" "$OUT/logcat-induced-crashes.txt" || true)
if [[ "$CRASH_COUNT" -lt 2 ]]; then
  echo "Expected two intentional app-process crash records; found $CRASH_COUNT."
  exit 1
fi

echo "Launch app after two consecutive main-process crashes; recovery dialog should appear"
launch_app
sleep 2
adb shell uiautomator dump /sdcard/window-recovery.xml >/dev/null
adb pull /sdcard/window-recovery.xml "$OUT/window-recovery.xml" >/dev/null
adb exec-out screencap -p > "$OUT/screenshot-recovery-dialog.png"

python3 - "$OUT/window-recovery.xml" <<'PY'
import sys
from pathlib import Path
xml = Path(sys.argv[1]).read_text(errors="replace")
required = ("Unexpectedly Crash Happened", "View logs", "Continue")
missing = [item for item in required if item.lower() not in xml.lower()]
if missing:
    raise SystemExit("Recovery dialog missing expected UI text: " + ", ".join(missing))
print("Recovery dialog verified: title, View logs, Continue")
PY

echo "Verify View logs opens the diagnostic viewer"
python3 - "$OUT/window-recovery.xml" <<'PY' > "$OUT/view-logs-tap.txt"
import re, sys
xml = open(sys.argv[1], encoding="utf-8", errors="replace").read()
for node in re.findall(r'<node[^>]*>', xml):
    if re.search(r'text="View logs"', node, re.I):
        match = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
        if match:
            x1,y1,x2,y2 = map(int, match.groups())
            print((x1+x2)//2, (y1+y2)//2)
            break
else:
    raise SystemExit("View logs button bounds not found")
PY
read -r LOG_X LOG_Y < "$OUT/view-logs-tap.txt"
adb shell input tap "$LOG_X" "$LOG_Y"
sleep 2
adb shell uiautomator dump /sdcard/window-logs.xml >/dev/null
adb pull /sdcard/window-logs.xml "$OUT/window-logs.xml" >/dev/null
adb exec-out screencap -p > "$OUT/screenshot-logs-viewer.png"
grep -qi "diagnostic logs" "$OUT/window-logs.xml" || {
  echo "Diagnostic log viewer did not open."
  exit 1
}

echo "Return to recovery dialog and press Continue"
adb shell input keyevent 4
sleep 1
adb shell uiautomator dump /sdcard/window-continue.xml >/dev/null
adb pull /sdcard/window-continue.xml "$OUT/window-continue.xml" >/dev/null
python3 - "$OUT/window-continue.xml" <<'PY' > "$OUT/continue-tap.txt"
import re, sys
xml = open(sys.argv[1], encoding="utf-8", errors="replace").read()
for node in re.findall(r'<node[^>]*>', xml):
    if re.search(r'text="Continue"', node, re.I):
        match = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
        if match:
            x1,y1,x2,y2 = map(int, match.groups())
            print((x1+x2)//2, (y1+y2)//2)
            break
else:
    raise SystemExit("Continue button bounds not found")
PY
read -r CONTINUE_X CONTINUE_Y < "$OUT/continue-tap.txt"

# Clear intentional-crash entries so any fatal exception below belongs to CONTINUE/MainActivity.
adb logcat -c
adb shell input tap "$CONTINUE_X" "$CONTINUE_Y"
sleep 12

adb logcat -d -v threadtime > "$OUT/logcat-after-continue.txt"
adb exec-out screencap -p > "$OUT/screenshot-after-continue.png"
adb shell dumpsys activity activities > "$OUT/activity-after-continue.txt"
adb shell dumpsys activity exit-info "$PACKAGE" > "$OUT/exit-info-after-continue.txt" 2>&1 || true
adb shell uiautomator dump /sdcard/window-after-continue.xml >/dev/null
adb pull /sdcard/window-after-continue.xml "$OUT/window-after-continue.xml" >/dev/null

if ! adb shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r' | grep -q '[0-9]'; then
  echo "App process is not alive after pressing Continue."
  exit 1
fi

if ! grep -qi "Diagnostic logs" "$OUT/window-after-continue.xml"; then
  echo "MainActivity did not open its Logs tab after Continue."
  exit 1
fi

if ! grep -qi "MainActivity" "$OUT/activity-after-continue.txt"; then
  echo "MainActivity is not visible in the activity task dump after Continue."
  exit 1
fi

if grep -Eqi 'FATAL EXCEPTION|Fatal signal|Process .* has died' "$OUT/logcat-after-continue.txt"; then
  echo "Crash signature detected after pressing Continue."
  exit 1
fi

echo "PASS: two main-process crashes recorded, recovery dialog displayed, diagnostic viewer opened, and Continue returned to a live MainActivity."
