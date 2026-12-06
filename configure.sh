#!/usr/bin/env bash
# Writes launcher/src/io/home/tv/Config.java from your answers.
# Usage: ./configure.sh <lat> <lng> [method] [asr] [lead-minutes] [temp-unit] [adjust]
#   lat, lng      city-level, e.g. 40.71 -74.01 (rounded to 2 decimals; never your exact address)
#   method        ISNA (default) | MWL | Egypt | Karachi | Tehran | UmmAlQura | Gulf | Kuwait |
#                 Qatar | Singapore | Turkey | France | Moonsighting | UAE
#   asr           standard (default, Shafi'i/Maliki/Hanbali) | hanafi
#   lead-minutes  alert card this many minutes before each prayer, 0 to turn off (default 10)
#   temp-unit     fahrenheit (default) | celsius
#   adjust        minutes to add to Fajr,Sunrise,Dhuhr,Asr,Maghrib,Isha to match your masjid,
#                 e.g. "0,0,2,0,3,0" (default all 0)
# Example: ./configure.sh 51.51 -0.13 MWL hanafi 15 celsius "0,0,0,0,2,0"
set -euo pipefail
cd "$(dirname "$0")"
[ $# -ge 2 ] || { sed -n 2,12p "$0"; exit 1; }
LAT=$(printf '%.2f' "$1"); LNG=$(printf '%.2f' "$2")
METHOD=${3:-ISNA}; ASR=${4:-standard}; LEAD=${5:-10}; UNIT=${6:-fahrenheit}; ADJ=${7:-0,0,0,0,0,0}
IM=0; IMR=0   # Isha as minutes after Maghrib (0 = use the Isha angle)
case "$METHOD" in
  ISNA)         F=15.0; I=15.0;;
  MWL)          F=18.0; I=17.0;;
  Egypt)        F=19.5; I=17.5;;
  Karachi)      F=18.0; I=18.0;;
  Tehran)       F=17.7; I=14.0;;
  UmmAlQura)    F=18.5; I=18.0; IM=90; IMR=120;;
  Gulf)         F=19.5; I=18.0; IM=90;;
  Kuwait)       F=18.0; I=17.5;;
  Qatar)        F=18.0; I=18.0; IM=90;;
  UAE)          F=18.2; I=18.2;;   # UAE (GAKC / Dubai): 18.2 degrees for Fajr and Isha
  Singapore)    F=20.0; I=18.0;;
  Turkey)       F=18.0; I=17.0;;
  France)       F=12.0; I=12.0;;
  Moonsighting) F=18.0; I=18.0;;   # 18/18 without the committee's seasonal adjustment
  *) echo "Unknown method $METHOD. Use one of: ISNA MWL Egypt Karachi Tehran UmmAlQura Gulf Kuwait Qatar Singapore Turkey France Moonsighting UAE"; exit 1;;
esac
case "$ASR" in standard) A=1.0;; hanafi) A=2.0;; *) echo "asr must be standard or hanafi"; exit 1;; esac
case "$UNIT" in fahrenheit|celsius) ;; *) echo "temp-unit must be fahrenheit or celsius"; exit 1;; esac
[[ "$LEAD" =~ ^[0-9]+$ ]] || { echo "lead-minutes must be a whole number"; exit 1; }
[[ "$ADJ" =~ ^-?[0-9]+(,-?[0-9]+){5}$ ]] || { echo "adjust must be 6 whole numbers, e.g. 0,0,2,0,3,0"; exit 1; }
# Optional extras, set as environment variables:
#   JUMUAH_REMIND  "HH:MM" Friday reminder card (default 12:30, "off" to disable)
#   JUMUAH_LABEL   Friday prayer time shown on the card, e.g. "1:15 pm" (default: none shown)
#   NIGHT_FROM     hour (0-23) when the warm, dim night mode starts; it ends at Fajr (default 21, -1 = off)
#   INPUT_NOTES    names for HDMI inputs, e.g. "HDMI 1=PlayStation 5;HDMI 3=Cable box"
#   DOCK           the dock order, comma separated: app package names plus livetv, inputs, apps, settings
#                  (default: com.google.android.youtube.tv,livetv,apps,settings)
DOCK_ORDER=${DOCK:-com.google.android.youtube.tv,livetv,apps,settings}
JREM=${JUMUAH_REMIND:-12:30}; JLAB=${JUMUAH_LABEL:-}; NFROM=${NIGHT_FROM:-21}; INOTES=${INPUT_NOTES:-}
if [ "$JREM" = off ]; then JMIN=-1; else [[ "$JREM" =~ ^[0-9]{1,2}:[0-9]{2}$ ]] || { echo "JUMUAH_REMIND must be HH:MM or off"; exit 1; }; JMIN=$(( 10#${JREM%%:*} * 60 + 10#${JREM##*:} )); fi
[[ "$NFROM" =~ ^-?[0-9]+$ ]] || { echo "NIGHT_FROM must be a whole number"; exit 1; }
case "$JLAB$INOTES$DOCK_ORDER" in *\"*|*\\*) echo "JUMUAH_LABEL and INPUT_NOTES cannot contain quotes or backslashes"; exit 1;; esac
F_OUT=launcher/src/io/home/tv/Config.java
cat > "$F_OUT" <<JAVA
package io.home.tv;

/** Written by configure.sh. City-level location only: it is the only thing the TV sends (for weather). */
public final class Config {
    public static final double LAT = $LAT, LNG = $LNG;
    public static final String METHOD = "$METHOD";
    public static final double FAJR_ANGLE = $F, ISHA_ANGLE = $I;
    /** Isha this many minutes after Maghrib (0 = use ISHA_ANGLE); the Ramadan value applies in Ramadan. */
    public static final int ISHA_MINUTES = $IM, ISHA_MINUTES_RAMADAN = $IMR;
    public static final double ASR_FACTOR = $A;
    /** Minutes added to Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha to match the local masjid. */
    public static final int[] ADJUST_MIN = {$ADJ};
    public static final int ALERT_LEAD_MIN = $LEAD;
    public static final String TEMP_UNIT = "$UNIT";
    /** Friday reminder, in minutes after midnight (-1 = off), and the Friday prayer time shown on it. */
    public static final int JUMUAH_REMIND_MIN = $JMIN;
    public static final String JUMUAH_LABEL = "$JLAB";
    /** Night mode (warmer, dimmer) from this hour until Fajr; -1 = off. */
    public static final int NIGHT_FROM_HOUR = $NFROM;
    /** "HDMI 1=PlayStation 5;HDMI 3=Cable box": names shown under the inputs in the Inputs list. */
    public static final String INPUT_NOTES = "$INOTES";
    /** Dock order: app package names plus livetv, inputs, apps, settings. */
    public static final String DOCK = "$DOCK_ORDER";
    private Config() {}
}
JAVA
echo "Wrote $F_OUT: $LAT,$LNG $METHOD asr=$ASR lead=${LEAD}min $UNIT adjust=$ADJ jumuah=$JREM night=$NFROM"
echo "Next: ./launcher/build.sh, then ./install.sh <tv-ip>"
