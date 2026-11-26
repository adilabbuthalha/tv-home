#!/usr/bin/env bash
# Installs the home screen you built (launcher/build/Home.apk) and turns on what it needs.
# Usage: ./install.sh <tv-ip>   (or <tv-ip>:<port> for Wireless debugging)
# Android TV / Google TV: it becomes the home screen (the Home button opens it).
# Fire TV: Amazon doesn't let any app replace its home screen, so it installs as an app you open
#          from Your Apps; the prayer alert cards still pop up over whatever is playing.
set -euo pipefail
cd "$(dirname "$0")"
. tools/connect.sh
tv_connect "${1:-}" || exit 1
APK=launcher/build/Home.apk
[ -f "$APK" ] || { echo "No $APK yet. Run ./configure.sh and ./launcher/build.sh first."; exit 1; }
[ -d backup ] || { echo "Run ./backup.sh first, so restore.sh can undo this."; exit 1; }

SDK_TV=$(adb shell -n getprop ro.build.version.sdk </dev/null | tr -d '\r')
[ "${SDK_TV:-0}" -ge 26 ] || { echo "This TV runs Android API $SDK_TV. The home screen needs Android 8 (API 26) or later."; exit 1; }

echo "Installing $APK"
adb install -r "$APK"
echo "Allowing the alert cards to show over other apps"
adb shell -n appops set io.home.tv SYSTEM_ALERT_WINDOW allow </dev/null
echo "Allowing the notification panel to read notifications"
adb shell -n cmd notification allow_listener io.home.tv/io.home.tv.NotifService </dev/null 2>/dev/null || echo "  (this TV doesn't allow it; the panel will stay empty)"

if [ "$(tv_kind)" = firetv ]; then
  echo "Fire TV: Amazon keeps its own home screen. Open 'Home' from Your Apps (you can move it to the front row)."
  adb shell -n am start -n io.home.tv/.MainActivity </dev/null >/dev/null
else
  echo "Making it the home screen"
  adb shell -n cmd package set-home-activity io.home.tv/.MainActivity </dev/null
  adb shell -n input keyevent KEYCODE_HOME </dev/null
fi
echo "Done. To undo everything: ./restore.sh ${1}"
