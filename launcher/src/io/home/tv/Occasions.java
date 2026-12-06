package io.home.tv;

import java.time.LocalDate;

/**
 * Well-known Islamic dates, from the Umm al-Qura calendar. Local moon-sighting can put the real
 * day one day either side, most of all for Ramadan and the two Eids: treat these as "expected".
 */
final class Occasions {
    private Occasions() {}

    /** {Hijri month, Hijri day, name} */
    static final Object[][] LIST = {
            {1, 1, "Islamic New Year"},
            {1, 10, "Day of Ashura"},
            {3, 12, "Mawlid al-Nabi"},
            {7, 27, "Isra and Mi'raj"},
            {8, 15, "Mid-Shaban"},
            {9, 1, "Ramadan begins"},
            {9, 27, "Night of 27 Ramadan"},
            {10, 1, "Eid al-Fitr"},
            {12, 9, "Day of Arafah"},
            {12, 10, "Eid al-Adha"},
    };

    /** The occasion on this day, or null. */
    static String on(LocalDate d) {
        int[] h = Hijri.of(d);
        for (Object[] o : LIST) if ((int) o[0] == h[1] && (int) o[1] == h[0]) return (String) o[2];
        return null;
    }

    /** "Isra and Mi'raj · 27 Rajab · in 31 days" for the next occasion (today counts), or null. */
    static String nextLine(LocalDate today) {
        for (int i = 0; i <= 400; i++) {
            LocalDate d = today.plusDays(i);
            String name = on(d);
            if (name == null) continue;
            int[] h = Hijri.of(d);
            String when = i == 0 ? "today" : i == 1 ? "tomorrow" : "in " + i + " days";
            return name + "  ·  " + h[0] + " " + Hijri.monthName(h[1]) + "  ·  " + when;
        }
        return null;
    }
}
