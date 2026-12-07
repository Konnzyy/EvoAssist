package com.konzy.evo_assist.client.config;

import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
import java.time.LocalTime;
import java.util.regex.Pattern;

@Category("Statistics")
public final class ConfigStatistics {
    public static final LocalTime DEFAULT_TIME = LocalTime.of(4, 0);
    private static final Pattern TIME = Pattern.compile("(?:[01][0-9]|2[0-3]):[0-5][0-9]");
    @ConfigEntry(id = "dailyReset")
    public static boolean dailyReset;
    @ConfigEntry(id = "dailyResetTime")
    public static String dailyResetTime = DEFAULT_TIME.toString();
    @ConfigEntry(id = "scheduleStartedAt")
    public static long scheduleStartedAt;
    @ConfigEntry(id = "prisonEvoReset")
    public static boolean prisonEvoReset = true;
    @ConfigEntry(id = "prisonEvoFastReset")
    public static boolean prisonEvoFastReset = true;
    @ConfigEntry(id = "prisonEvoStartedAt")
    public static long prisonEvoStartedAt;
    @ConfigEntry(id = "prisonEvoFastStartedAt")
    public static long prisonEvoFastStartedAt;
    @ConfigEntry(id = "dailyResetChat")
    public static boolean dailyResetChat = true;
    @ConfigEntry(id = "dailyResetPopup")
    public static boolean dailyResetPopup = true;

    @ConfigEntry(id = "resetMining") public static boolean resetMining = true;
    @ConfigEntry(id = "resetBossRewards") public static boolean resetBossRewards = true;
    @ConfigEntry(id = "resetBossTokens") public static boolean resetBossTokens = true;
    @ConfigEntry(id = "resetKills") public static boolean resetKills = true;
    @ConfigEntry(id = "resetClan") public static boolean resetClan = true;
    @ConfigEntry(id = "resetGoalProgress") public static boolean resetGoalProgress;
    @ConfigEntry(id = "goalResetStartedAt") public static long goalResetStartedAt;
    @ConfigEntry(id = "petLifetime") public static boolean petLifetime;
    @ConfigEntry(id = "clanLifetime") public static boolean clanLifetime;
    public static boolean countersSelected() {
        return resetPetShots || resetMining || resetBossRewards || resetBossTokens || resetKills || resetClan;
    }
    @ConfigEntry(id = "resetPetShots") public static boolean resetPetShots = true;
    private ConfigStatistics() {}

    public static boolean dailyReset() { return dailyReset && (countersSelected() || resetGoalProgress); }

    public static void resetGoalProgress(boolean enabled) {
        if (resetGoalProgress == enabled) return;
        resetGoalProgress = enabled;
        goalResetStartedAt = enabled ? System.currentTimeMillis() : 0;
    }

    public static long goalResetStartedAt(boolean fast) {
        return Math.max(scheduleStartedAt(fast), goalResetStartedAt);
    }
    public static String dailyResetTime() { return dailyResetTime; }
    public static LocalTime resetTime() { return LocalTime.parse(dailyResetTime); }
    public static boolean validTime(String value) { return value != null && TIME.matcher(value).matches(); }

    public static boolean modeReset(boolean fast) { return fast ? prisonEvoFastReset : prisonEvoReset; }

    public static long scheduleStartedAt(boolean fast) {
        return Math.max(scheduleStartedAt, fast ? prisonEvoFastStartedAt : prisonEvoStartedAt);
    }

    public static void modeReset(boolean fast, boolean enabled) {
        if (modeReset(fast) == enabled) return;
        long startedAt = enabled ? System.currentTimeMillis() : 0;
        if (fast) {
            prisonEvoFastReset = enabled;
            prisonEvoFastStartedAt = startedAt;
        } else {
            prisonEvoReset = enabled;
            prisonEvoStartedAt = startedAt;
        }
    }

    public static void dailyReset(boolean enabled) {
        if (dailyReset == enabled) return;
        dailyReset = enabled;
        scheduleStartedAt = enabled ? System.currentTimeMillis() : 0;
    }

    public static void dailyResetTime(String time) {
        if (!validTime(time) || dailyResetTime.equals(time)) return;
        dailyResetTime = time;
        if (dailyReset) scheduleStartedAt = System.currentTimeMillis();
    }

    public static boolean normalize() {
        boolean changed = !validTime(dailyResetTime);
        if (changed) dailyResetTime = DEFAULT_TIME.toString();
        if (dailyReset && (changed || scheduleStartedAt <= 0)) {
            scheduleStartedAt = System.currentTimeMillis();
            changed = true;
        }
        if (resetGoalProgress && goalResetStartedAt <= 0) {
            goalResetStartedAt = System.currentTimeMillis();
            changed = true;
        }
        return changed;
    }
}
