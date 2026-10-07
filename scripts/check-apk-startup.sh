#!/usr/bin/env bash
set -euo pipefail

# Only disposable emulators: replacing the instrumented debug app clears its data.
if [ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" != "1" ]; then
  echo 'Startup checks require a disposable Android emulator.' >&2
  exit 1
fi

apk=${1:?Pass the APK to check}
adb uninstall com.jarzeckil.dontforget >/dev/null || true
adb install "$apk"
for attempt in 1 2; do
  adb shell am force-stop com.jarzeckil.dontforget
  adb logcat -b crash -c
  adb shell am start -W -n com.jarzeckil.dontforget/.MainActivity
  sleep 10
  adb logcat -b crash -d
  if ! adb shell pidof com.jarzeckil.dontforget; then
    echo "App exited after startup attempt $attempt." >&2
    exit 1
  fi
  if adb logcat -b crash -d | grep -Fq 'com.jarzeckil.dontforget'; then
    echo "App crashed after startup attempt $attempt." >&2
    exit 1
  fi
done
