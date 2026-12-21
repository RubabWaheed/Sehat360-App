package com.sehatscan360.app.ml;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.Test;

public class MedScheduleTest {
    static final ZoneId Z = ZoneId.of("Asia/Karachi");
    static long at(String date, int h, int m) {
        return LocalDateTime.parse(date + "T00:00").withHour(h).withMinute(m).atZone(Z).toInstant().toEpochMilli();
    }
    static long day(String d) { return LocalDate.parse(d).toEpochDay(); }

    @Test public void dailyRingsToday_orTomorrow() {
        long start = day("2026-12-20");
        assertEquals(day("2026-12-20"), MedSchedule.nextDay(20, 0, 1, start, 0, at("2026-12-20", 9, 0), Z));
        assertEquals(day("2026-12-21"), MedSchedule.nextDay(8, 0, 1, start, 0, at("2026-12-20", 9, 0), Z));
    }

    @Test public void everyThreeDaysSkipsDays() {
        long start = day("2026-12-20");
        assertEquals(day("2026-12-23"), MedSchedule.nextDay(8, 0, 3, start, 0, at("2026-12-20", 9, 0), Z));
        assertEquals(day("2026-12-23"), MedSchedule.nextDay(8, 0, 3, start, 0, at("2026-12-22", 23, 0), Z));
        assertEquals(day("2026-12-26"), MedSchedule.nextDay(8, 0, 3, start, 0, at("2026-12-23", 9, 0), Z));
    }

    @Test public void futureStartAndCourseEnd() {
        long start = day("2026-12-27");
        assertEquals(day("2026-12-27"), MedSchedule.nextDay(8, 0, 1, start, 0, at("2026-12-20", 9, 0), Z));
        // 3-day course starting 20th: doses 20,21,22 then finished
        long s = day("2026-12-20");
        assertEquals(day("2026-12-22"), MedSchedule.nextDay(8, 0, 1, s, 3, at("2026-12-21", 9, 0), Z));
        assertEquals(-1, MedSchedule.nextDay(8, 0, 1, s, 3, at("2026-12-22", 9, 0), Z));
    }

    @Test public void delayIsPositiveAndMatches() {
        long now = at("2026-12-20", 9, 0);
        long d = MedSchedule.delayMillis(10, 30, 1, day("2026-12-20"), 0, now, Z);
        assertEquals(90 * 60_000L, d);
        assertEquals(-1, MedSchedule.delayMillis(8, 0, 1, day("2026-12-20"), 1, now, Z));
    }
}
