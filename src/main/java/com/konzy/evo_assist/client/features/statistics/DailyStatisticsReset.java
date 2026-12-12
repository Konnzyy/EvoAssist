package com.konzy.evo_assist.client.features.statistics;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

public final class DailyStatisticsReset {
    private DailyStatisticsReset() {}

    // The most recent local day whose scheduled time has passed since activation
    public static long dueDay(Instant now, ZoneId zone, LocalTime time, Instant scheduleStarted) {
        var day = now.atZone(zone).toLocalDate();
        var scheduled = day.atTime(time).atZone(zone).toInstant();
        if (scheduled.isAfter(now)) {
            day = day.minusDays(1);
            scheduled = day.atTime(time).atZone(zone).toInstant();
        }
        return !scheduled.isAfter(now) && scheduled.isAfter(scheduleStarted) ? day.toEpochDay() : Long.MIN_VALUE;
    }

    public static long savedDay(String value) {
        if (value == null) return Long.MIN_VALUE;
        try {
            long day = Long.parseLong(value);
            return day >= LocalDate.MIN.toEpochDay() && day < LocalDate.MAX.toEpochDay() ? day : Long.MIN_VALUE;
        }
        catch (NumberFormatException invalid) { return Long.MIN_VALUE; }
    }

    public static ZonedDateTime nextTime(Instant now, ZoneId zone, LocalTime time, Instant scheduleStarted, long lastResetDay) {
        Instant after = now.isAfter(scheduleStarted) ? now : scheduleStarted;
        var day = after.atZone(zone).toLocalDate();
        if (lastResetDay >= day.toEpochDay()) day = LocalDate.ofEpochDay(lastResetDay).plusDays(1);
        var next = day.atTime(time).atZone(zone);
        return next.toInstant().isAfter(after) ? next : day.plusDays(1).atTime(time).atZone(zone);
    }
}
