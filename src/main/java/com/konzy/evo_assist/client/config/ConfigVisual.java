package com.konzy.evo_assist.client.config;

import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigOption;

@Category("Визуал")
public final class ConfigVisual {
    @ConfigOption.Hidden
    @ConfigEntry(id = "widgetsInitializedForEvoPlus")
    public static boolean widgetsInitializedForEvoPlus;
    @ConfigOption.Range(min = 1, max = 60)
    @ConfigEntry(id = "goalNoticeDurationSeconds", translation = "evoassist.ui.goalNoticeDuration.title")
    public static int goalNoticeDurationSeconds = 5;
    public static long goalNoticeDurationMillis() {
        return Math.clamp(goalNoticeDurationSeconds, 1, 60) * 1000L;
    }
}
