#!/usr/bin/env bash
# Put the TV back how it was before the setup (needs the backup/ folder made by backup.sh).
# Usage: ./restore.sh <tv-ip>   (or <tv-ip>:<port> for Wireless debugging)
# Needs: adb, and USB debugging still on at the TV.
set -u
cd "$(dirname "$0")"
. tools/connect.sh
tv_connect "${1:-}" || exit 1
[ -d backup ] || { echo "No backup/ folder here. restore.sh needs the backup made by backup.sh."; exit 1; }

echo "1/4 Re-enabling every app this setup disabled"
while read -r p; do
  [ -z "$p" ] && continue
  printf '  %s: ' "$p"
  adb shell -n pm enable --user 0 "$p" </dev/null | sed 's/.*new state: //'
done < <(grep -v "^#" backup/disabled-by-us.txt | awk '{print $1}')

echo "2/4 Restoring animation speeds"
while IFS='=' read -r k v; do
  [ -z "$k" ] && continue
  if [ "$v" = "null" ]; then adb shell -n settings delete global "$k" </dev/null >/dev/null
  else adb shell -n settings put global "$k" "$v" </dev/null; fi
  echo "  $k=$v"
done < backup/animation-scales.txt

echo "2b/4 Putting back every setting the setup changed"
# Each key goes back to its value in the backup, or is removed if the TV didn't have it.
# changed-settings.txt is written by tools/setting.sh; the keys below are always checked as well.
restore_key() {  # <namespace> <key>
  local ns=$1 key=$2 line
  line=$(grep -m1 "^$key=" "backup/settings-$ns.txt" 2>/dev/null || true)
  if [ -n "$line" ]; then
    adb shell -n settings put "$ns" "$key" "${line#*=}" </dev/null
    echo "  $ns $key = ${line#*=}"
  else
    adb shell -n settings delete "$ns" "$key" </dev/null >/dev/null
    echo "  $ns $key removed (it wasn't set before)"
  fi
}
{
  [ -f backup/changed-settings.txt ] && grep -v '^#' backup/changed-settings.txt
  printf '%s\n' "global private_dns_mode" "global private_dns_specifier" \
    "global wifi_scan_always_enabled" "global ble_scan_always_enabled"
} | awk 'NF==2 && !seen[$0]++' | while read -r ns key; do restore_key "$ns" "$key"; done
# give back permissions that were removed
if [ -f backup/revoked-permissions.txt ]; then
  while read -r pkg perm; do [ -n "$pkg" ] && adb shell -n pm grant "$pkg" "$perm" </dev/null 2>/dev/null && echo "  granted $perm to $pkg"; done < backup/revoked-permissions.txt
fi
adb shell -n cmd notification disallow_listener io.home.tv/io.home.tv.NotifService </dev/null 2>/dev/null
# give the stock launcher its notification listener back (install.sh swapped it for ours)
L=$(grep -m1 '^enabled_notification_listeners=' backup/settings-secure.txt 2>/dev/null | cut -d= -f2- | tr ':' '\n' | grep '^com.google.android.apps.tv.launcherx/' | head -1)
[ -n "$L" ] && adb shell -n cmd notification allow_listener "$L" </dev/null 2>/dev/null
echo "  note: the deleted advertising ID can be recreated in Settings > Device Preferences > Ads (Get new advertising ID)"
[ -f my-tv/manual-changes.txt ] && { echo "  These were changed by hand in the TV menus; switch them back the same way:"; sed 's/^/    /' my-tv/manual-changes.txt; }

echo "3/4 Making the original home screen the default again"
HOME_ACT=$(grep -m1 '/' backup/home-launcher.txt 2>/dev/null | tr -d '[:space:]')
case "$HOME_ACT" in io.home.tv/*) HOME_ACT="";; esac   # backup taken after install: ignore it
if [ -z "$HOME_ACT" ]; then
  # no record: pick whichever stock launcher this TV has (Google TV, Android TV, Fire TV)
  for a in com.google.android.apps.tv.launcherx/.home.HomeActivity com.google.android.tvlauncher/.MainActivity com.amazon.tv.launcher/.ui.HomeActivity_vNext; do
    adb shell -n pm list packages </dev/null | grep -qx "package:${a%%/*}" && { HOME_ACT=$a; break; }
  done
fi
if [ -n "$HOME_ACT" ]; then
  adb shell -n pm enable --user 0 "${HOME_ACT%%/*}" </dev/null >/dev/null
  adb shell -n cmd package set-home-activity "$HOME_ACT" </dev/null 2>/dev/null || true
  echo "  home is $HOME_ACT"
fi

echo "4/4 Removing the custom home screen (if installed)"
if adb shell -n pm list packages </dev/null | grep -qx 'package:io.home.tv'; then
  adb shell -n appops set io.home.tv SYSTEM_ALERT_WINDOW default </dev/null
  adb uninstall io.home.tv
else
  echo "  not installed"
fi

adb shell -n input keyevent KEYCODE_HOME </dev/null
echo "Done. The TV is back to its original apps, settings and home screen."
