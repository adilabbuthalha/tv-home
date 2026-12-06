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
  # Some TVs (Google TV, many Android TVs) rank their own home above any app we install, so the Home button
  # would still open the stock home. Say so, and offer the fix: turn those stock home apps off (reversible).
  home_now() { adb shell -n cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME </dev/null | tail -1 | tr -d '\r'; }
  if [ "$(home_now)" != "io.home.tv/.MainActivity" ]; then
    if [ "${DISABLE_STOCK_HOME:-}" = 1 ]; then
      for _ in 1 2 3; do
        cur=$(home_now); pkg=${cur%%/*}
        [ "$cur" = "io.home.tv/.MainActivity" ] && break
        case "$pkg" in
          com.google.android.apps.tv.launcherx|com.google.android.tvlauncher|com.google.android.tungsten.setupwraith) ;;
          *) echo "  $pkg is the home now and isn't one of the stock launchers we know: not touching it."; break;;
        esac
        echo "  turning off $pkg so the new home can take over (restore.sh turns it back on)"
        grep -qx "$pkg" backup/disabled-by-us.txt 2>/dev/null || echo "$pkg" >> backup/disabled-by-us.txt
        adb shell -n pm disable-user --user 0 "$pkg" </dev/null
        adb shell -n cmd package set-home-activity io.home.tv/.MainActivity </dev/null
      done
    else
      echo "  The Home button still opens: $(home_now)"
      echo "  This TV's own home outranks any app. To turn it off (reversible), run:  DISABLE_STOCK_HOME=1 ./install.sh ${1}"
    fi
  fi
  adb shell -n input keyevent KEYCODE_HOME </dev/null
fi
echo "Done. To undo everything: ./restore.sh ${1}"
