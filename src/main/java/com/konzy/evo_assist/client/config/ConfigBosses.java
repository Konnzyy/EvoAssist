package com.konzy.evo_assist.client.config;

import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigOption;

@Category("Боссы")
public class ConfigBosses {
    @ConfigOption.Hidden
    @ConfigEntry(id = "bossWidgetEnabled", translation = "evoassist.ui.bossWidget.title")
    public static boolean widgetEnabled = false;

    @ConfigEntry(id = "bossWidgetMythicRubies", translation = "evoassist.bossKills.rubies.widget")
    public static boolean showMythicRubies;

    @ConfigOption.Hidden
    @ConfigEntry(id = "bossTokensWidgetEnabled", translation = "evoassist.ui.bossTokensWidget.title")
    public static boolean tokensWidgetEnabled = false;

    @ConfigOption.Hidden
    @ConfigEntry(id = "bossHealthWidgetInitialized")
    public static boolean healthWidgetInitialized;

    @ConfigEntry(id = "bossHealthChat", translation = "evoassist.bossHealth.chat")
    public static boolean healthChat = true;

    @ConfigEntry(id = "bossHealthClanChat", translation = "evoassist.bossHealth.clanChat")
    public static boolean healthClanChat;

    public static final int HEALTH_MIN_SECONDS = 10;
    public static final int HEALTH_MAX_SECONDS = 1200;
    public static final int HEALTH_DEFAULT_SECONDS = 60;

    @ConfigOption.Range(min = HEALTH_MIN_SECONDS, max = HEALTH_MAX_SECONDS)
    @ConfigEntry(id = "bossHealthSeconds", translation = "evoassist.bossHealth.duration")
    public static int healthSeconds = HEALTH_DEFAULT_SECONDS;

    @ConfigEntry(id = "bossHealthAutoStart", translation = "evoassist.bossHealth.autoStart")
    public static boolean healthAutoStart;

    @ConfigOption.Hidden
    @ConfigEntry(id = "bossKillWidgetInitialized")
    public static boolean killWidgetInitialized;

    @ConfigOption.Hidden
    @ConfigEntry(id = "bossDamageWidgetInitialized")
    public static boolean damageWidgetInitialized;

    @ConfigEntry(id = "bossAverageDamageChat", translation = "evoassist.bossDamage.average.chat")
    public static boolean averageDamageChat = true;

    @ConfigEntry(id = "bossKillChat", translation = "evoassist.bossKill.chat")
    public static boolean killChat = true;

    @ConfigEntry(id = "bossKillClanChat", translation = "evoassist.bossKill.clanChat")
    public static boolean killClanChat;

    @ConfigEntry(id = "bossMessageTimeFormat")
    public static com.konzy.evo_assist.client.util.TimeFormat.Style messageTimeFormat = com.konzy.evo_assist.client.util.TimeFormat.Style.UNITS;

    @ConfigEntry(id = "bossKillMessageTimeFormat")
    public static com.konzy.evo_assist.client.util.TimeFormat.Style killMessageTimeFormat = com.konzy.evo_assist.client.util.TimeFormat.Style.UNITS;

    public static int healthDuration() {
        return Math.clamp(healthSeconds, HEALTH_MIN_SECONDS, HEALTH_MAX_SECONDS);
    }
}
