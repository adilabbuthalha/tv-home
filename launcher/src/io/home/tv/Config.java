package io.home.tv;

/** Written by configure.sh. City-level location only: it is the only thing the TV sends (for weather). */
public final class Config {
    public static final double LAT = 40.71, LNG = -74.01;
    public static final String METHOD = "ISNA";
    public static final double FAJR_ANGLE = 15.0, ISHA_ANGLE = 15.0;
    /** Isha this many minutes after Maghrib (0 = use ISHA_ANGLE); the Ramadan value applies in Ramadan. */
    public static final int ISHA_MINUTES = 0, ISHA_MINUTES_RAMADAN = 0;
    public static final double ASR_FACTOR = 1.0;
    /** Minutes added to Fajr, Sunrise, Dhuhr, Asr, Maghrib, Isha to match the local masjid. */
    public static final int[] ADJUST_MIN = {0,0,0,0,0,0};
    public static final int ALERT_LEAD_MIN = 10;
    public static final String TEMP_UNIT = "fahrenheit";
    /** Friday reminder, in minutes after midnight (-1 = off), and the Friday prayer time shown on it. */
    public static final int JUMUAH_REMIND_MIN = 750;
    public static final String JUMUAH_LABEL = "";
    /** Night mode (warmer, dimmer) from this hour until Fajr; -1 = off. */
    public static final int NIGHT_FROM_HOUR = 21;
    /** "HDMI 1=PlayStation 5;HDMI 3=Cable box": names shown under the inputs in the Inputs list. */
    public static final String INPUT_NOTES = "";
    /** Dock order: app package names plus livetv, inputs, apps, settings. */
    public static final String DOCK = "com.google.android.youtube.tv,livetv,apps,settings";
    private Config() {}
}
