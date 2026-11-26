package io.home.tv;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Prayer times from the standard astronomical formulas (the same ones the
 * PrayTimes.org reference and most mosque timetables use).
 * Location, method and Asr setting come from Config.java.
 */
public final class PrayerTimes {
    public static final double LAT = Config.LAT, LNG = Config.LNG;
    static final double FAJR_ANGLE = Config.FAJR_ANGLE, ISHA_ANGLE = Config.ISHA_ANGLE, ASR_FACTOR = Config.ASR_FACTOR;
    /** If above 0, Isha is this many minutes after Maghrib instead of a sun angle (Umm al-Qura, Gulf, Qatar). */
    static final int ISHA_MINUTES = Config.ISHA_MINUTES, ISHA_MINUTES_RAMADAN = Config.ISHA_MINUTES_RAMADAN;

    public static final String[] NAMES = {"Fajr", "Sunrise", "Dhuhr", "Asr", "Maghrib", "Isha"};
    /** Index into NAMES of the entries that are prayers (Sunrise is not). */
    public static final int[] PRAYERS = {0, 2, 3, 4, 5};

    /** Millisecond timestamps for the six times on the given local day. */
    public static long[] forDay(Calendar day) {
        int y = day.get(Calendar.YEAR), m = day.get(Calendar.MONTH) + 1, d = day.get(Calendar.DAY_OF_MONTH);
        TimeZone tz = day.getTimeZone();
        Calendar noon = (Calendar) day.clone();
        noon.set(Calendar.HOUR_OF_DAY, 12); noon.set(Calendar.MINUTE, 0);
        noon.set(Calendar.SECOND, 0); noon.set(Calendar.MILLISECOND, 0);
        double tzHours = tz.getOffset(noon.getTimeInMillis()) / 3600000.0;
        double jDate = julian(y, m, d) - LNG / (15 * 24.0);

        double[] t = {5, 6, 12, 13, 18, 18};
        for (int iter = 0; iter < 2; iter++) {
            double[] p = new double[6];
            for (int i = 0; i < 6; i++) p[i] = t[i] / 24.0;
            t[0] = sunAngleTime(jDate, FAJR_ANGLE, p[0], true);
            t[1] = sunAngleTime(jDate, 0.833, p[1], true);
            t[2] = midDay(jDate, p[2]);
            t[3] = asrTime(jDate, ASR_FACTOR, p[3]);
            t[4] = sunAngleTime(jDate, 0.833, p[4], false);
            t[5] = sunAngleTime(jDate, ISHA_ANGLE, p[5], false);
        }
        Calendar base = (Calendar) day.clone();
        base.set(Calendar.HOUR_OF_DAY, 0); base.set(Calendar.MINUTE, 0);
        base.set(Calendar.SECOND, 0); base.set(Calendar.MILLISECOND, 0);
        long midnight = base.getTimeInMillis();
        if (ISHA_MINUTES > 0) {
            int mins = ISHA_MINUTES;
            if (ISHA_MINUTES_RAMADAN > 0) {
                try {
                    java.time.LocalDate ld = java.time.LocalDate.of(y, m, d);
                    if (Hijri.of(ld)[1] == 9) mins = ISHA_MINUTES_RAMADAN;
                } catch (RuntimeException ignored) { }
            }
            t[5] = t[4] + mins / 60.0;
        }
        long[] out = new long[6];
        for (int i = 0; i < 6; i++) {
            double local = t[i] + tzHours - LNG / 15.0;
            // round to the nearest minute, like printed timetables, then apply the local masjid offsets
            long minutes = Math.round(local * 60.0) + Config.ADJUST_MIN[i];
            out[i] = midnight + minutes * 60000L;
        }
        return out;
    }

    // ---- astronomy ----
    static double julian(int year, int month, int day) {
        if (month <= 2) { year -= 1; month += 12; }
        double a = Math.floor(year / 100.0);
        double b = 2 - a + Math.floor(a / 4.0);
        return Math.floor(365.25 * (year + 4716)) + Math.floor(30.6001 * (month + 1)) + day + b - 1524.5;
    }

    static double[] sunPosition(double jd) {
        double D = jd - 2451545.0;
        double g = fixAngle(357.529 + 0.98560028 * D);
        double q = fixAngle(280.459 + 0.98564736 * D);
        double L = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g));
        double e = 23.439 - 0.00000036 * D;
        double RA = darctan2(dcos(e) * dsin(L), dcos(L)) / 15.0;
        double eqt = q / 15.0 - fixHour(RA);
        double decl = darcsin(dsin(e) * dsin(L));
        return new double[]{decl, eqt};
    }

    static double midDay(double jDate, double t) {
        double eqt = sunPosition(jDate + t)[1];
        return fixHour(12 - eqt);
    }

    static double sunAngleTime(double jDate, double angle, double t, boolean ccw) {
        double decl = sunPosition(jDate + t)[0];
        double noon = midDay(jDate, t);
        double x = (-dsin(angle) - dsin(decl) * dsin(LAT)) / (dcos(decl) * dcos(LAT));
        x = Math.max(-1, Math.min(1, x));
        double T = darccos(x) / 15.0;
        return noon + (ccw ? -T : T);
    }

    static double asrTime(double jDate, double factor, double t) {
        double decl = sunPosition(jDate + t)[0];
        double angle = -darccot(factor + dtan(Math.abs(LAT - decl)));
        return sunAngleTime(jDate, angle, t, false);
    }

    static double dsin(double d) { return Math.sin(Math.toRadians(d)); }
    static double dcos(double d) { return Math.cos(Math.toRadians(d)); }
    static double dtan(double d) { return Math.tan(Math.toRadians(d)); }
    static double darcsin(double x) { return Math.toDegrees(Math.asin(x)); }
    static double darccos(double x) { return Math.toDegrees(Math.acos(x)); }
    static double darctan2(double y, double x) { return Math.toDegrees(Math.atan2(y, x)); }
    static double darccot(double x) { return Math.toDegrees(Math.atan(1 / x)); }
    static double fixAngle(double a) { a = a - 360 * Math.floor(a / 360.0); return a < 0 ? a + 360 : a; }
    static double fixHour(double a) { a = a - 24 * Math.floor(a / 24.0); return a < 0 ? a + 24 : a; }
}
