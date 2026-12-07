package com.konzy.evo_assist.client.features.boss;

import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** Session-only suppression for the ten-minute clan arena challenge. */
final class ClanArenaGuard {
    static final long DURATION = TimeUnit.MINUTES.toNanos(10);
    private static final Pattern START = Pattern.compile("[A-Za-z0-9_]{1,16} начал испытание вызова на клановой арене!");
    private boolean active;
    private long started;

    boolean observe(String text, long now) {
        if (START.matcher(text).matches()) {
            if (!blocked(now)) { active = true; started = now; }
            return true;
        }
        if (text.equals("Вы завершили испытание. Награду можно забрать в библиотеке")) clear();
        return false;
    }
    boolean blocked(long now) {
        if (active && now - started >= DURATION) clear();
        return active;
    }
    void clear() { active = false; }
}
