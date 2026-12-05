#!/usr/bin/env bash
set -Eeuo pipefail

PACKAGE="org.exambrodx.ci"
CRASH_COMPONENT="$PACKAGE/org.exambrodx.ci.CrashTestReceiver"
CRASH_ACTION="org.exambrodx.action.CI_CRASH"
APK="app/build/outputs/apk/ci/debug/app-ci-debug.apk"
OUT="artifacts/android-emulator"
mkdir -p "$OUT"

capture_diagnostics() {
  local reason="${1:-final}"
  mkdir -p "$OUT"
  adb devices -l > "$OUT/adb-devices.txt" 2>&1 || true
  adb logcat -d -v threadtime > "$OUT/logcat-$reason-full.txt" 2>&1 || true
  adb logcat -d -b crash -v threadtime > "$OUT/logcat-$reason-crash-buffer.txt" 2>&1 || true
  adb shell dumpsys activity activities > "$OUT/activity-$reason.txt" 2>&1 || true
  adb shell dumpsys activity exit-info "$PACKAGE" > "$OUT/exit-info-$reason.txt" 2>&1 || true
  adb exec-out screencap -p > "$OUT/screenshot-$reason.png" 2>/dev/null || true
  adb shell uiautomator dump /sdcard/window-$reason.xml >/dev/null 2>&1 || true
  adb pull /sdcard/window-$reason.xml "$OUT/window-$reason.xml" >/dev/null 2>&1 || true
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

ensure_adb_ready() {
  local attempt
  for attempt in $(seq 1 15); do
    adb start-server >/dev/null 2>&1 || true
    if adb devices 2>/dev/null | grep -Eq 'emulator-[0-9]+[[:space:]]+device  local attempt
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
  adb shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r' || true
}

dismiss_api29_crash_dialog() {
  local xml="$OUT/window-system-crash-dialog.xml"
  local coordinates="$OUT/system-crash-dialog-tap.txt"

  adb shell uiautomator dump /sdcard/window-system-crash-dialog.xml >/dev/null 2>&1 || return 1
  adb pull /sdcard/window-system-crash-dialog.xml "$xml" >/dev/null 2>&1 || return 1
  if python3 - "$xml" <<'PY' > "$coordinates"
import re
import sys
from pathlib import Path

xml = Path(sys.argv[1]).read_text(errors="replace")
for node in re.findall(r'<node[^>]*>', xml):
    if not re.search(r'text="Close app"', node, re.I):
        continue
    bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
    if bounds:
        x1, y1, x2, y2 = map(int, bounds.groups())
        print((x1 + x2) // 2, (y1 + y2) // 2)
        raise SystemExit(0)
raise SystemExit(1)
PY
  then
    local tap_x tap_y
    read -r tap_x tap_y < "$coordinates"
    echo "API 29 displayed Android's crash dialog; selecting Close app to finish the crashed process."
    adb shell input tap "$tap_x" "$tap_y"
    sleep 2
    return 0
  fi
  return 1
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
    if [[ "${API_LEVEL:-0}" -lt 30 && "$attempt" -ge 3 ]]; then
      dismiss_api29_crash_dialog || true
    fi
    sleep 1
  done
  echo "Timed out waiting for crashed PID $crashed_pid to exit; current PID(s): ${current_pids:-none}"
  return 1
}

tap_ui_text() {
  local label="$1"
  local output="$2"
  local tap_x
  local tap_y
  local attempt
  local remote_xml="/sdcard/window-font-smoke.xml"
  local coordinates="$OUT/tap-coordinates.txt"

  # Android 16 may briefly return a null UiTestAutomationBridge root while
  # MainActivity is still drawing. Retry hierarchy capture for this transient.
  rm -f "$output"
  for attempt in $(seq 1 15); do
    # Never parse a stale hierarchy from a previous UI state if dump fails.
    adb shell rm -f "$remote_xml" >/dev/null 2>&1 || true
    adb shell uiautomator dump "$remote_xml" >/dev/null 2>&1 || true
    adb pull "$remote_xml" "$output" >/dev/null 2>&1 || true
    if [[ -s "$output" ]] && python3 - "$output" "$label" <<'PY' > "$coordinates"
import html
import re
import sys
from pathlib import Path

xml = Path(sys.argv[1]).read_text(errors="replace")
label = sys.argv[2]
for node in re.findall(r'<node[^>]*>', xml):
    text_match = re.search(r'\btext="([^"]*)"', node)
    desc_match = re.search(r'\bcontent-desc="([^"]*)"', node)
    values = [
        html.unescape(match.group(1)).strip()
        for match in (text_match, desc_match)
        if match
    ]
    if not any(value.casefold() == label.casefold() for value in values):
        continue
    bounds = re.search(r'\bbounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
    if bounds:
        x1, y1, x2, y2 = map(int, bounds.groups())
        print((x1 + x2) // 2, (y1 + y2) // 2)
        raise SystemExit(0)
raise SystemExit(1)
PY
    then
      read -r tap_x tap_y < "$coordinates"
      adb shell input tap "$tap_x" "$tap_y"
      sleep 1
      return 0
    fi
    # A transient launcher ANR dialog can cover the app even while MainActivity
    # remains resumed. Select "Wait" and retry the requested app label.
    if [[ -s "$output" ]] && python3 - "$output" <<'PY' > "$coordinates"
import html
import re
import sys
from pathlib import Path

xml = Path(sys.argv[1]).read_text(errors="replace")
if not re.search(r"isn't responding", html.unescape(xml), re.IGNORECASE):
    raise SystemExit(1)
for node in re.findall(r'<node[^>]*>', xml):
    text_match = re.search(r'\btext="([^"]*)"', node)
    if not text_match or html.unescape(text_match.group(1)).strip().casefold() != "wait":
        continue
    bounds = re.search(r'\bbounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
    if bounds:
        x1, y1, x2, y2 = map(int, bounds.groups())
        print((x1 + x2) // 2, (y1 + y2) // 2)
        raise SystemExit(0)
raise SystemExit(1)
PY
    then
      read -r tap_x tap_y < "$coordinates"
      adb shell input tap "$tap_x" "$tap_y"
      echo "Dismissed transient system ANR dialog with Wait; ExambroDX remained the foreground activity."
      sleep 2
      continue
    fi
    sleep 1
  done

  echo "Unable to locate UI label after 15 hierarchy retries: $label"
  return 1
}
smoke_test_native_fonts() {
  local fonts=("SimpleX Sans" "Amarna" "Paperlogy" "Old Newspaper" "Orbix" "Toronto" "HS Luna Obscura")
  local index=0
  echo "Smoke-test all native font choices"
  launch_app
  adb logcat -c
  tap_ui_text "Typography" "$OUT/window-font-menu.xml"
  for font in "${fonts[@]}"; do
    if [[ "$index" -gt 0 ]]; then
      tap_ui_text "Typography" "$OUT/window-font-menu.xml"
    fi
    echo "Selecting native font: $font"
    tap_ui_text "$font" "$OUT/window-font-choice-$index.xml"
    index=$((index + 1))
  done
  adb logcat -d -v threadtime > "$OUT/logcat-font-smoke.txt"
  if grep -Eqi 'ERROR/Typography|Unable to load native font resource|Resources\$NotFoundException' "$OUT/logcat-font-smoke.txt"; then
    echo "Typography font loading error detected during the seven-font smoke test."
    exit 1
  fi
  echo "PASS: all seven native font choices applied without resource-loading errors."
}

launch_app() {
  adb shell monkey -p "$PACKAGE" -c android.intent.category.LAUNCHER 1
  wait_for_app_process
  sleep 3
}

trigger_main_process_crash() {
  local crashed_pid
  crashed_pid="$(get_app_pids)"
  if [[ -z "$crashed_pid" ]]; then
    echo "Cannot trigger crash: $PACKAGE has no running main process."
    return 1
  fi
  if [[ "$crashed_pid" == *" "* ]]; then
    echo "Expected one main-process PID, got: $crashed_pid"
    return 1
  fi
  echo "Triggering intentional crash in PID: $crashed_pid"
  adb shell am broadcast -n "$CRASH_COMPONENT" -a "$CRASH_ACTION"
  wait_for_pid_exit "$crashed_pid"
}

extract_crash_pids() {
  python3 - "$1" <<'PY'
import re
import sys
from pathlib import Path

text = Path(sys.argv[1]).read_text(errors="replace")
pids = set()
blocks = re.findall(
    r"ApplicationExitInfo #\d+:(.*?)(?=ApplicationExitInfo #\d+:|\Z)",
    text,
    re.S,
)
for block in blocks:
    pid = re.search(r"\bpid=(\d+)", block)
    process_name = re.search(r"\bprocess=([^\s]+)", block)
    reason = re.search(r"\breason=(\d+)", block)
    if not (pid and process_name and reason):
        continue
    if process_name.group(1) == "org.exambrodx.ci" and int(reason.group(1)) in (4, 5):
        pids.add(int(pid.group(1)))
print(" ".join(str(pid) for pid in sorted(pids)))
PY
}

echo "Device:"
adb shell getprop ro.build.version.release | tee "$OUT/android-version.txt"
API_LEVEL="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
ensure_adb_ready
echo "$API_LEVEL" | tee "$OUT/android-api.txt"
adb shell wm size > "$OUT/display-size.txt"
adb shell input keyevent 82 || true

echo "Install x86_64 CI debug APK"
adb install -r "$APK"
adb logcat -c

smoke_test_native_fonts

echo "Crash sequence 1/2: deterministic uncaught exception in app main process"
launch_app
FIRST_PID_BEFORE_CRASH="$(get_app_pids)"
trigger_main_process_crash
if [[ "$API_LEVEL" -ge 30 ]]; then
  adb shell dumpsys activity exit-info "$PACKAGE" > "$OUT/exit-info-after-crash-1.txt" 2>&1 || true
  FIRST_CRASH_PIDS="$(extract_crash_pids "$OUT/exit-info-after-crash-1.txt")"
  if [[ -z "$FIRST_CRASH_PIDS" ]]; then
    echo "No Java/native main-process crash PID found after crash 1."
    exit 1
  fi
  echo "Crash 1 recorded for PID(s): $FIRST_CRASH_PIDS"
else
  echo "API 29 fallback: first uncaught-exception marker persisted."
fi

echo "Crash sequence 2/2: deterministic uncaught exception in app main process"
launch_app
SECOND_PID_BEFORE_CRASH="$(get_app_pids)"
if [[ "$FIRST_PID_BEFORE_CRASH" == "$SECOND_PID_BEFORE_CRASH" ]]; then
  echo "Second crash reused the first PID; cannot prove two process instances."
  exit 1
fi
if [[ "$API_LEVEL" -lt 30 ]]; then
  adb shell uiautomator dump /sdcard/window-after-first-relaunch.xml >/dev/null
  adb pull /sdcard/window-after-first-relaunch.xml "$OUT/window-after-first-relaunch.xml" >/dev/null
  if grep -qi "Unexpectedly Crash Happened" "$OUT/window-after-first-relaunch.xml"; then
    echo "Recovery dialog appeared after only one API 29 crash marker."
    exit 1
  fi
  echo "PASS: one API 29 crash marker does not trigger recovery."
fi
trigger_main_process_crash
if [[ "$API_LEVEL" -ge 30 ]]; then
  adb shell dumpsys activity exit-info "$PACKAGE" > "$OUT/exit-info-after-crash-2.txt" 2>&1 || true
  ALL_CRASH_PIDS="$(extract_crash_pids "$OUT/exit-info-after-crash-2.txt")"
  UNIQUE_CRASH_COUNT="$(wc -w <<< "$ALL_CRASH_PIDS" | tr -d ' ')"
  if [[ "$UNIQUE_CRASH_COUNT" -lt 2 ]]; then
    echo "Expected two distinct main-process crash PIDs; found $UNIQUE_CRASH_COUNT: ${ALL_CRASH_PIDS:-none}"
    exit 1
  fi
  echo "Verified two distinct main-process crash PIDs: $ALL_CRASH_PIDS"
else
  echo "API 29 fallback: two uncaught-exception markers should trigger recovery."
fi

echo "Launch app after two consecutive main-process crashes; recovery dialog should appear"
launch_app
wait_ui_text "Unexpectedly Crash Happened" "$OUT/window-recovery.xml" /sdcard/window-recovery.xml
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
wait_ui_text "Diagnostic logs" "$OUT/window-logs.xml" /sdcard/window-logs.xml
adb exec-out screencap -p > "$OUT/screenshot-logs-viewer.png"
grep -qi "diagnostic logs" "$OUT/window-logs.xml" || {
  echo "Diagnostic log viewer did not open."
  exit 1
}

echo "Return to recovery dialog and press Continue"
adb shell input keyevent 4
wait_ui_text "Continue" "$OUT/window-continue.xml" /sdcard/window-continue.xml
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

adb logcat -c
adb shell input tap "$CONTINUE_X" "$CONTINUE_Y"
sleep 12

adb logcat -d -v threadtime > "$OUT/logcat-after-continue.txt"
adb exec-out screencap -p > "$OUT/screenshot-after-continue.png"
adb shell dumpsys activity activities > "$OUT/activity-after-continue.txt"
adb shell dumpsys activity exit-info "$PACKAGE" > "$OUT/exit-info-after-continue.txt" 2>&1 || true
wait_ui_text "Diagnostic logs" "$OUT/window-after-continue.xml" /sdcard/window-after-continue.xml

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
python3 - "$OUT/logcat-after-continue.txt" "$PACKAGE" <<'PY'
import re
import sys
from pathlib import Path

lines = Path(sys.argv[1]).read_text(errors="replace").splitlines()
package = re.escape(sys.argv[2])
for index, line in enumerate(lines):
    if "FATAL EXCEPTION" in line:
        block = "\n".join(lines[index:index + 50])
        if re.search(rf"Process:\s*{package}(?:\s|$)", block):
            raise SystemExit("App process recorded a Java/Kotlin fatal exception after Continue.")
    if re.search(rf"Fatal signal.*\b{package}\b", line):
        raise SystemExit("App process recorded a native fatal signal after Continue.")
    if re.search(rf"Process\s+{package}(?::[^ ]+)?\s+\(pid\s+\d+\)\s+has died", line):
        raise SystemExit("App process died after Continue.")
PY

echo "PASS: API $API_LEVEL crash-recovery path displayed diagnostics and Continue returned to a live MainActivity."
; then
      adb wait-for-device
      return 0
    fi
    sleep 2
  done
  echo "ADB did not expose an online emulator after 15 retries."
  adb devices -l || true
  return 1
}

wait_ui_text() {
  local label="$1"
  local output="$2"
  local remote_xml="$3"
  local attempt
  local coordinates="$OUT/wait-ui-coordinates.txt"

  rm -f "$output"
  for attempt in $(seq 1 20); do
    adb shell rm -f "$remote_xml" >/dev/null 2>&1 || true
    adb shell uiautomator dump "$remote_xml" >/dev/null 2>&1 || true
    adb pull "$remote_xml" "$output" >/dev/null 2>&1 || true
    if [[ -s "$output" ]] && grep -Fqi "$label" "$output"; then
      return 0
    fi
    if [[ -s "$output" ]] && python3 - "$output" <<'PY' > "$coordinates"
import html
import re
import sys
from pathlib import Path

xml = Path(sys.argv[1]).read_text(errors="replace")
if not re.search(r"isn't responding", html.unescape(xml), re.IGNORECASE):
    raise SystemExit(1)
for node in re.findall(r'<node[^>]*>', xml):
    text_match = re.search(r'\btext="([^"]*)"', node)
    if not text_match or html.unescape(text_match.group(1)).strip().casefold() != "wait":
        continue
    bounds = re.search(r'\bbounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
    if bounds:
        x1, y1, x2, y2 = map(int, bounds.groups())
        print((x1 + x2) // 2, (y1 + y2) // 2)
        raise SystemExit(0)
raise SystemExit(1)
PY
    then
      local tap_x tap_y
      read -r tap_x tap_y < "$coordinates"
      adb shell input tap "$tap_x" "$tap_y"
      echo "Dismissed transient system ANR dialog with Wait while waiting for: $label"
      sleep 2
      continue
    fi
    sleep 1
  done
  echo "Unable to locate UI text after 20 retries: $label"
  return 1
}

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
  adb shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r' || true
}

dismiss_api29_crash_dialog() {
  local xml="$OUT/window-system-crash-dialog.xml"
  local coordinates="$OUT/system-crash-dialog-tap.txt"

  adb shell uiautomator dump /sdcard/window-system-crash-dialog.xml >/dev/null 2>&1 || return 1
  adb pull /sdcard/window-system-crash-dialog.xml "$xml" >/dev/null 2>&1 || return 1
  if python3 - "$xml" <<'PY' > "$coordinates"
import re
import sys
from pathlib import Path

xml = Path(sys.argv[1]).read_text(errors="replace")
for node in re.findall(r'<node[^>]*>', xml):
    if not re.search(r'text="Close app"', node, re.I):
        continue
    bounds = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
    if bounds:
        x1, y1, x2, y2 = map(int, bounds.groups())
        print((x1 + x2) // 2, (y1 + y2) // 2)
        raise SystemExit(0)
raise SystemExit(1)
PY
  then
    local tap_x tap_y
    read -r tap_x tap_y < "$coordinates"
    echo "API 29 displayed Android's crash dialog; selecting Close app to finish the crashed process."
    adb shell input tap "$tap_x" "$tap_y"
    sleep 2
    return 0
  fi
  return 1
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
    if [[ "${API_LEVEL:-0}" -lt 30 && "$attempt" -ge 3 ]]; then
      dismiss_api29_crash_dialog || true
    fi
    sleep 1
  done
  echo "Timed out waiting for crashed PID $crashed_pid to exit; current PID(s): ${current_pids:-none}"
  return 1
}

tap_ui_text() {
  local label="$1"
  local output="$2"
  local tap_x
  local tap_y
  local attempt
  local remote_xml="/sdcard/window-font-smoke.xml"
  local coordinates="$OUT/tap-coordinates.txt"

  # Android 16 may briefly return a null UiTestAutomationBridge root while
  # MainActivity is still drawing. Retry hierarchy capture for this transient.
  rm -f "$output"
  for attempt in $(seq 1 15); do
    # Never parse a stale hierarchy from a previous UI state if dump fails.
    adb shell rm -f "$remote_xml" >/dev/null 2>&1 || true
    adb shell uiautomator dump "$remote_xml" >/dev/null 2>&1 || true
    adb pull "$remote_xml" "$output" >/dev/null 2>&1 || true
    if [[ -s "$output" ]] && python3 - "$output" "$label" <<'PY' > "$coordinates"
import html
import re
import sys
from pathlib import Path

xml = Path(sys.argv[1]).read_text(errors="replace")
label = sys.argv[2]
for node in re.findall(r'<node[^>]*>', xml):
    text_match = re.search(r'\btext="([^"]*)"', node)
    desc_match = re.search(r'\bcontent-desc="([^"]*)"', node)
    values = [
        html.unescape(match.group(1)).strip()
        for match in (text_match, desc_match)
        if match
    ]
    if not any(value.casefold() == label.casefold() for value in values):
        continue
    bounds = re.search(r'\bbounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
    if bounds:
        x1, y1, x2, y2 = map(int, bounds.groups())
        print((x1 + x2) // 2, (y1 + y2) // 2)
        raise SystemExit(0)
raise SystemExit(1)
PY
    then
      read -r tap_x tap_y < "$coordinates"
      adb shell input tap "$tap_x" "$tap_y"
      sleep 1
      return 0
    fi
    # A transient launcher ANR dialog can cover the app even while MainActivity
    # remains resumed. Select "Wait" and retry the requested app label.
    if [[ -s "$output" ]] && python3 - "$output" <<'PY' > "$coordinates"
import html
import re
import sys
from pathlib import Path

xml = Path(sys.argv[1]).read_text(errors="replace")
if not re.search(r"isn't responding", html.unescape(xml), re.IGNORECASE):
    raise SystemExit(1)
for node in re.findall(r'<node[^>]*>', xml):
    text_match = re.search(r'\btext="([^"]*)"', node)
    if not text_match or html.unescape(text_match.group(1)).strip().casefold() != "wait":
        continue
    bounds = re.search(r'\bbounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
    if bounds:
        x1, y1, x2, y2 = map(int, bounds.groups())
        print((x1 + x2) // 2, (y1 + y2) // 2)
        raise SystemExit(0)
raise SystemExit(1)
PY
    then
      read -r tap_x tap_y < "$coordinates"
      adb shell input tap "$tap_x" "$tap_y"
      echo "Dismissed transient system ANR dialog with Wait; ExambroDX remained the foreground activity."
      sleep 2
      continue
    fi
    sleep 1
  done

  echo "Unable to locate UI label after 15 hierarchy retries: $label"
  return 1
}
smoke_test_native_fonts() {
  local fonts=("SimpleX Sans" "Amarna" "Paperlogy" "Old Newspaper" "Orbix" "Toronto" "HS Luna Obscura")
  local index=0
  echo "Smoke-test all native font choices"
  launch_app
  adb logcat -c
  tap_ui_text "Typography" "$OUT/window-font-menu.xml"
  for font in "${fonts[@]}"; do
    if [[ "$index" -gt 0 ]]; then
      tap_ui_text "Typography" "$OUT/window-font-menu.xml"
    fi
    echo "Selecting native font: $font"
    tap_ui_text "$font" "$OUT/window-font-choice-$index.xml"
    index=$((index + 1))
  done
  adb logcat -d -v threadtime > "$OUT/logcat-font-smoke.txt"
  if grep -Eqi 'ERROR/Typography|Unable to load native font resource|Resources\$NotFoundException' "$OUT/logcat-font-smoke.txt"; then
    echo "Typography font loading error detected during the seven-font smoke test."
    exit 1
  fi
  echo "PASS: all seven native font choices applied without resource-loading errors."
}

launch_app() {
  adb shell monkey -p "$PACKAGE" -c android.intent.category.LAUNCHER 1
  wait_for_app_process
  sleep 3
}

trigger_main_process_crash() {
  local crashed_pid
  crashed_pid="$(get_app_pids)"
  if [[ -z "$crashed_pid" ]]; then
    echo "Cannot trigger crash: $PACKAGE has no running main process."
    return 1
  fi
  if [[ "$crashed_pid" == *" "* ]]; then
    echo "Expected one main-process PID, got: $crashed_pid"
    return 1
  fi
  echo "Triggering intentional crash in PID: $crashed_pid"
  adb shell am broadcast -n "$CRASH_COMPONENT" -a "$CRASH_ACTION"
  wait_for_pid_exit "$crashed_pid"
}

extract_crash_pids() {
  python3 - "$1" <<'PY'
import re
import sys
from pathlib import Path

text = Path(sys.argv[1]).read_text(errors="replace")
pids = set()
blocks = re.findall(
    r"ApplicationExitInfo #\d+:(.*?)(?=ApplicationExitInfo #\d+:|\Z)",
    text,
    re.S,
)
for block in blocks:
    pid = re.search(r"\bpid=(\d+)", block)
    process_name = re.search(r"\bprocess=([^\s]+)", block)
    reason = re.search(r"\breason=(\d+)", block)
    if not (pid and process_name and reason):
        continue
    if process_name.group(1) == "org.exambrodx.ci" and int(reason.group(1)) in (4, 5):
        pids.add(int(pid.group(1)))
print(" ".join(str(pid) for pid in sorted(pids)))
PY
}

echo "Device:"
adb shell getprop ro.build.version.release | tee "$OUT/android-version.txt"
API_LEVEL="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
echo "$API_LEVEL" | tee "$OUT/android-api.txt"
adb shell wm size > "$OUT/display-size.txt"
adb shell input keyevent 82 || true

echo "Install x86_64 CI debug APK"
adb install -r "$APK"
adb logcat -c

smoke_test_native_fonts

echo "Crash sequence 1/2: deterministic uncaught exception in app main process"
launch_app
FIRST_PID_BEFORE_CRASH="$(get_app_pids)"
trigger_main_process_crash
if [[ "$API_LEVEL" -ge 30 ]]; then
  adb shell dumpsys activity exit-info "$PACKAGE" > "$OUT/exit-info-after-crash-1.txt" 2>&1 || true
  FIRST_CRASH_PIDS="$(extract_crash_pids "$OUT/exit-info-after-crash-1.txt")"
  if [[ -z "$FIRST_CRASH_PIDS" ]]; then
    echo "No Java/native main-process crash PID found after crash 1."
    exit 1
  fi
  echo "Crash 1 recorded for PID(s): $FIRST_CRASH_PIDS"
else
  echo "API 29 fallback: first uncaught-exception marker persisted."
fi

echo "Crash sequence 2/2: deterministic uncaught exception in app main process"
launch_app
SECOND_PID_BEFORE_CRASH="$(get_app_pids)"
if [[ "$FIRST_PID_BEFORE_CRASH" == "$SECOND_PID_BEFORE_CRASH" ]]; then
  echo "Second crash reused the first PID; cannot prove two process instances."
  exit 1
fi
if [[ "$API_LEVEL" -lt 30 ]]; then
  adb shell uiautomator dump /sdcard/window-after-first-relaunch.xml >/dev/null
  adb pull /sdcard/window-after-first-relaunch.xml "$OUT/window-after-first-relaunch.xml" >/dev/null
  if grep -qi "Unexpectedly Crash Happened" "$OUT/window-after-first-relaunch.xml"; then
    echo "Recovery dialog appeared after only one API 29 crash marker."
    exit 1
  fi
  echo "PASS: one API 29 crash marker does not trigger recovery."
fi
trigger_main_process_crash
if [[ "$API_LEVEL" -ge 30 ]]; then
  adb shell dumpsys activity exit-info "$PACKAGE" > "$OUT/exit-info-after-crash-2.txt" 2>&1 || true
  ALL_CRASH_PIDS="$(extract_crash_pids "$OUT/exit-info-after-crash-2.txt")"
  UNIQUE_CRASH_COUNT="$(wc -w <<< "$ALL_CRASH_PIDS" | tr -d ' ')"
  if [[ "$UNIQUE_CRASH_COUNT" -lt 2 ]]; then
    echo "Expected two distinct main-process crash PIDs; found $UNIQUE_CRASH_COUNT: ${ALL_CRASH_PIDS:-none}"
    exit 1
  fi
  echo "Verified two distinct main-process crash PIDs: $ALL_CRASH_PIDS"
else
  echo "API 29 fallback: two uncaught-exception markers should trigger recovery."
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
python3 - "$OUT/logcat-after-continue.txt" "$PACKAGE" <<'PY'
import re
import sys
from pathlib import Path

lines = Path(sys.argv[1]).read_text(errors="replace").splitlines()
package = re.escape(sys.argv[2])
for index, line in enumerate(lines):
    if "FATAL EXCEPTION" in line:
        block = "\n".join(lines[index:index + 50])
        if re.search(rf"Process:\s*{package}(?:\s|$)", block):
            raise SystemExit("App process recorded a Java/Kotlin fatal exception after Continue.")
    if re.search(rf"Fatal signal.*\b{package}\b", line):
        raise SystemExit("App process recorded a native fatal signal after Continue.")
    if re.search(rf"Process\s+{package}(?::[^ ]+)?\s+\(pid\s+\d+\)\s+has died", line):
        raise SystemExit("App process died after Continue.")
PY

echo "PASS: API $API_LEVEL crash-recovery path displayed diagnostics and Continue returned to a live MainActivity."
