#!/usr/bin/env bash
# Change one Android setting and record it, so restore.sh can put the original value back.
# Usage: tools/setting.sh <tv-ip> <global|secure|system> <key> <value>
#    or: tools/setting.sh <tv-ip> <global|secure|system> <key> --delete
# Run ./backup.sh first: the original values come from backup/settings-<namespace>.txt.
set -euo pipefail
cd "$(dirname "$0")/.."
. tools/connect.sh
tv_connect "${1:-}" || exit 1
NS="${2:?namespace: global, secure or system}"; KEY="${3:?setting key}"; VAL="${4:?value, or --delete}"
case "$NS" in global|secure|system) ;; *) echo "namespace must be global, secure or system"; exit 1;; esac
[ -f "backup/settings-$NS.txt" ] || { echo "Run ./backup.sh first, so the original value is saved."; exit 1; }
touch backup/changed-settings.txt
grep -qx "$NS $KEY" backup/changed-settings.txt || echo "$NS $KEY" >> backup/changed-settings.txt
if [ "$VAL" = "--delete" ]; then adb shell -n settings delete "$NS" "$KEY" </dev/null >/dev/null
else adb shell -n settings put "$NS" "$KEY" "$VAL" </dev/null; fi
echo "$NS $KEY: was '$(grep -m1 "^$KEY=" "backup/settings-$NS.txt" | cut -d= -f2- || true)', now '$(adb shell -n settings get "$NS" "$KEY" </dev/null | tr -d '\r')'"
