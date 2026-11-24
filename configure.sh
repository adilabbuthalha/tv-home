#!/usr/bin/env bash
# Writes launcher/src/io/home/tv/Config.java from your answers.
# Usage: ./configure.sh <lat> <lng> [method] [asr] [lead-minutes] [temp-unit]
#   lat, lng      city-level, e.g. 40.71 -74.01 (round to 2 decimals; don't use your exact address)
#   method        ISNA (default) | MWL | Egypt | Karachi | Tehran
#   asr           standard (default) | hanafi
#   lead-minutes  alert card this many minutes before each prayer, 0 to turn off (default 10)
#   temp-unit     fahrenheit (default) | celsius
set -euo pipefail
cd "$(dirname "$0")"
[ $# -ge 2 ] || { sed -n 2,9p "$0"; exit 1; }
LAT=$(printf '%.2f' "$1"); LNG=$(printf '%.2f' "$2")
METHOD=${3:-ISNA}; ASR=${4:-standard}; LEAD=${5:-10}; UNIT=${6:-fahrenheit}
case "$METHOD" in
  ISNA) F=15.0; I=15.0;; MWL) F=18.0; I=17.0;; Egypt) F=19.5; I=17.5;;
  Karachi) F=18.0; I=18.0;; Tehran) F=17.7; I=14.0;;
  *) echo "Unknown method $METHOD (use ISNA, MWL, Egypt, Karachi or Tehran)"; exit 1;;
esac
case "$ASR" in standard) A=1.0;; hanafi) A=2.0;; *) echo "asr must be standard or hanafi"; exit 1;; esac
case "$UNIT" in fahrenheit|celsius) ;; *) echo "temp-unit must be fahrenheit or celsius"; exit 1;; esac
[[ "$LEAD" =~ ^[0-9]+$ ]] || { echo "lead-minutes must be a whole number"; exit 1; }
F_OUT=launcher/src/io/home/tv/Config.java
cat > "$F_OUT" <<JAVA
package io.home.tv;

/** Written by configure.sh. City-level location only: it is the only thing the TV sends (for weather). */
public final class Config {
    public static final double LAT = $LAT, LNG = $LNG;
    public static final String METHOD = "$METHOD";
    public static final double FAJR_ANGLE = $F, ISHA_ANGLE = $I;
    public static final double ASR_FACTOR = $A;
    public static final int ALERT_LEAD_MIN = $LEAD;
    public static final String TEMP_UNIT = "$UNIT";
    private Config() {}
}
JAVA
echo "Wrote $F_OUT: $LAT,$LNG $METHOD asr=$ASR lead=${LEAD}min $UNIT"
echo "Next: ./launcher/build.sh && adb -s <tv-ip>:5555 install -r launcher/build/Home.apk"
