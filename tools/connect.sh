#!/usr/bin/env bash
# Shared by the other scripts: connect to the TV and set ANDROID_SERIAL.
# Accepts "192.168.1.50" (uses port 5555) or "192.168.1.50:37123" (the port shown under
# Wireless debugging on newer TVs, after you ran: adb pair <ip>:<pairing-port> <code>).
# A device serial from `adb devices` (USB cable or emulator) also works.
tv_connect() {
  local target="${1:?Give the TV IP address, e.g. 192.168.1.50 or 192.168.1.50:37123}"
  if [[ "$target" =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]]; then target="$target:5555"; fi
  export ANDROID_SERIAL="$target"
  if [[ "$target" == *:* ]]; then
    # adb connect can hang for minutes on a wrong IP: give it 15 seconds
    adb connect "$ANDROID_SERIAL" >/dev/null 2>&1 & local pid=$!
    for _ in $(seq 15); do kill -0 "$pid" 2>/dev/null || break; sleep 1; done
    kill "$pid" 2>/dev/null || true
  fi
  if [ "$(adb get-state 2>/dev/null)" != "device" ]; then
    echo "Can't reach the TV at $ANDROID_SERIAL."
    echo "  - Is the TV on, and on the same Wi-Fi as this computer?"
    echo "  - Is USB debugging (or Wireless debugging) on? Did you press OK on the TV's 'Allow debugging?' prompt?"
    echo "  - Newer TVs with Wireless debugging: run 'adb pair <ip>:<pairing-port> <code>' first, then use <ip>:<port>."
    return 1
  fi
}
# Prints "firetv" on Amazon Fire TV (Fire OS), otherwise "android".
tv_kind() {
  if [ "$(adb shell -n getprop ro.product.manufacturer </dev/null | tr -d '\r')" = "Amazon" ]; then echo firetv; else echo android; fi
}
