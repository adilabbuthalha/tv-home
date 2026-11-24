package io.home.tv;

import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;

/** Hijri date from the platform's Umm al-Qura calendar (no network). */
public final class Hijri {
    static final String[] MONTHS = {"Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani",
            "Jumada al-Ula", "Jumada al-Akhirah", "Rajab", "Shaban", "Ramadan", "Shawwal",
            "Dhu al-Qadah", "Dhu al-Hijjah"};

    public static int[] of(LocalDate d) {
        HijrahDate h = HijrahDate.from(d);
        return new int[]{h.get(ChronoField.DAY_OF_MONTH), h.get(ChronoField.MONTH_OF_YEAR), h.get(ChronoField.YEAR)};
    }

    public static String format(LocalDate d) {
        int[] h = of(d);
        return h[0] + " " + MONTHS[h[1] - 1] + " " + h[2] + " AH";
    }

    public static String monthName(int m) { return MONTHS[m - 1]; }
}
