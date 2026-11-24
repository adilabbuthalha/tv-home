#!/usr/bin/env bash
# Saves the TV's current state to backup/ BEFORE any change, so restore.sh can undo everything.
# Usage: ./backup.sh <tv-ip>
# backup/ holds your TV's serial number and device IDs: it is in .gitignore, never publish it.
set -euo pipefail
cd "$(dirname "$0")"
IP="${1:?Usage: ./backup.sh <tv-ip>}"
export ANDROID_SERIAL="$IP:5555"
adb connect "$ANDROID_SERIAL" >/dev/null
[ "$(adb get-state 2>/dev/null)" = "device" ] || { echo "Can't reach the TV at $ANDROID_SERIAL"; exit 1; }
if [ -d backup ] && [ -n "$(ls -A backup 2>/dev/null)" ]; then
  echo "backup/ already has files. Keep the first backup (taken before any change): move it aside first if you really want a new one."; exit 1
fi
mkdir -p backup
s() { adb shell -n "$@" </dev/null; }
s pm list packages -f            > backup/packages-all.txt
s pm list packages -d            > backup/packages-disabled-before.txt
s pm list packages -3            > backup/packages-user.txt
s settings list global           > backup/settings-global.txt
s settings list secure           > backup/settings-secure.txt
s settings list system           > backup/settings-system.txt
s cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME > backup/home-launcher.txt
s dumpsys package preferred-activities > backup/preferred-activities.txt
s getprop                        > backup/getprop.txt
s df -h /data                    > backup/storage-before.txt
for k in window_animation_scale transition_animation_scale animator_duration_scale; do
  echo "$k=$(s settings get global $k)"
done > backup/animation-scales.txt
: > backup/disabled-by-us.txt          # add each package you disable here (one per line)
: > backup/revoked-permissions.txt     # add "<package> <permission>" for each permission you remove
echo "Backed up to backup/ ($(ls backup | wc -l | tr -d ' ') files). Keep this folder: restore.sh needs it."
