package io.home.tv;

/** Written by configure.sh. City-level location only: it is the only thing the TV sends (for weather). */
public final class Config {
    public static final double LAT = 40.71, LNG = -74.01;
    public static final String METHOD = "ISNA";
    public static final double FAJR_ANGLE = 15.0, ISHA_ANGLE = 15.0;
    public static final double ASR_FACTOR = 1.0;
    public static final int ALERT_LEAD_MIN = 10;
    public static final String TEMP_UNIT = "fahrenheit";
    private Config() {}
}
