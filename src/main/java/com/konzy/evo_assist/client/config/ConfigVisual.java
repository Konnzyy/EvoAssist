package com.konzy.evo_assist.client.config;

import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigOption;

@Category("Визуал")
public final class ConfigVisual {
    @ConfigOption.Hidden
    @ConfigEntry(id = "widgetsInitializedForEvoPlus")
    public static boolean widgetsInitializedForEvoPlus;
    @ConfigOption.Hidden
    @ConfigEntry(id = "actionKeysMigrated")
    public static boolean actionKeysMigrated;
    @ConfigEntry(id = "notificationPopups", translation = "evoassist.ui.notificationPopups.title")
    public static boolean notificationPopups = true;
    @ConfigEntry(id = "updateReminders", translation = "evoassist.about.reminders")
    public static boolean updateReminders = true;
    @ConfigEntry(id = "notificationChat", translation = "evoassist.ui.notificationChat.title")
    public static boolean notificationChat = true;
    @ConfigEntry(id = "rouletteReminderChat", translation = "evoassist.ui.rouletteReminder.chat")
    public static boolean rouletteReminderChat = true;
    @ConfigEntry(id = "rouletteReminderPopup", translation = "evoassist.ui.rouletteReminder.popup")
    public static boolean rouletteReminderPopup = true;
    @ConfigEntry(id = "dailyCreditsChat", translation = "evoassist.ui.dailyCredits.chat")
    public static boolean dailyCreditsChat = true;
    @ConfigEntry(id = "dailyCreditsPopup", translation = "evoassist.ui.dailyCredits.popup")
    public static boolean dailyCreditsPopup = true;
    @ConfigEntry(id = "clanPrayerChat", translation = "evoassist.ui.clanPrayer.chat")
    public static boolean clanPrayerChat = true;
    @ConfigEntry(id = "clanPrayerPopup", translation = "evoassist.ui.clanPrayer.popup")
    public static boolean clanPrayerPopup = true;
    @ConfigOption.Range(min = 1, max = 60)
    @ConfigEntry(id = "goalNoticeDurationSeconds", translation = "evoassist.ui.goalNoticeDuration.title")
    public static int goalNoticeDurationSeconds = 5;
    public static long goalNoticeDurationMillis() {
        return Math.clamp(goalNoticeDurationSeconds, 1, 60) * 1000L;
    }
}
