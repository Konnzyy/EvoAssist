package com.konzy.evo_assist.client.util;

import java.util.ArrayList;
import java.util.List;

public final class TimeFormat {
    private static final long[] SECONDS = {86400, 3600, 60, 1};
    private static final String[] KEYS = {"day", "hour", "minute", "second"};
    private TimeFormat() {}

    public enum Style {
        UNITS, COMPACT;
        public String label() { return "evoassist.timeFormat." + name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static String seconds(long seconds, Style style) {
        seconds = Math.max(0, seconds);
        if (style != Style.COMPACT) return duration(seconds * 1000);
        return seconds >= 3600
                ? String.format(java.util.Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    /** Minute precision for reminders; other timers keep their seconds. */
    public static String reminder(long millis) {
        if (millis < 60_000) return Texts.tr("evoassist.time.lessMinute");
        return duration(millis / 60_000 * 60_000);
    }

    public static String duration(long millis) {
        long remaining = Math.max(0, millis / 1000);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < SECONDS.length; i++) {
            long count = remaining / SECONDS[i];
            remaining %= SECONDS[i];
            if (count != 0 || (i == SECONDS.length - 1 && parts.isEmpty()))
                parts.add(count + " " + Texts.tr("evoassist.time." + KEYS[i]));
        }
        return String.join(" ", parts);
    }
}
