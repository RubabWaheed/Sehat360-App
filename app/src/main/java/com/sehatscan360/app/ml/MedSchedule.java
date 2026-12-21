package com.sehatscan360.app.ml;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Pure schedule maths for medicine reminders: every day, every N days (skip days in between),
 * optional course length, or a one-time reminder some days from now. No Android classes.
 */
public final class MedSchedule {
    private MedSchedule() {}

    /** True if {@code day} is a dose day. */
    public static boolean isDue(long day, long startDay, int intervalDays, int courseDays) {
        int step = Math.max(1, intervalDays);
        if (day < startDay) return false;
        if (courseDays > 0 && day >= startDay + courseDays) return false;
        return (day - startDay) % step == 0;
    }

    /**
     * Epoch-day of the next dose whose time is at least one minute after {@code now}, or -1 when
     * the course is finished.
     */
    public static long nextDay(int hour, int minute, int intervalDays, long startDay, int courseDays,
                               long nowMillis, ZoneId zone) {
        ZonedDateTime now = ZonedDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMillis), zone);
        long today = now.toLocalDate().toEpochDay();
        long limit = Math.max(1, intervalDays) + 2;
        for (long d = today; d <= today + limit + (startDay > today ? startDay - today : 0); d++) {
            if (!isDue(d, startDay, intervalDays, courseDays)) continue;
            ZonedDateTime t = LocalDateTime.of(LocalDate.ofEpochDay(d), java.time.LocalTime.of(hour, minute)).atZone(zone);
            if (t.toInstant().toEpochMilli() > nowMillis + 60_000L) return d;
        }
        return -1;
    }

    /** Milliseconds until the next dose, or -1 if there is none. */
    public static long delayMillis(int hour, int minute, int intervalDays, long startDay, int courseDays,
                                   long nowMillis, ZoneId zone) {
        long d = nextDay(hour, minute, intervalDays, startDay, courseDays, nowMillis, zone);
        if (d < 0) return -1;
        long at = LocalDateTime.of(LocalDate.ofEpochDay(d), java.time.LocalTime.of(hour, minute))
                .atZone(zone).toInstant().toEpochMilli();
        return at - nowMillis;
    }
}
