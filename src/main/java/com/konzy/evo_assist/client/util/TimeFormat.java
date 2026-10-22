package com.konzy.evo_assist.client.util;

import java.util.ArrayList;
import java.util.List;

public final class TimeFormat {
    private static final long[] SECONDS = {86400, 3600, 60, 1};
    private static final String[] KEYS = {"day", "hour", "minute", "second"};
    private TimeFormat() {}

    public static String duration(long millis) {
        long remaining = Math.max(0, millis / 1000);
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < SECONDS.length; i++) {
            long count = remaining / SECONDS[i];
            remaining %= SECONDS[i];
            if (count != 0 || (i == SECONDS.length - 1 && parts.isEmpty()))
                parts.add(count + Texts.tr("evoassist.time." + KEYS[i]));
        }
        return String.join(" ", parts);
    }
}
