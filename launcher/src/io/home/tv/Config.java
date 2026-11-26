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
    private Config() {}
}
