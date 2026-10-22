package com.konzy.evo_assist.client.config;

import com.konzy.evo_assist.client.features.mine.IncomeSource;
import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigOption;
import java.util.Arrays;

@Category("Шахта")
public final class ConfigMining {
    @ConfigEntry(id = "bphWidgetAllowed", translation = "evoassist.ui.allowed.title")
    public static IncomeSource[] incomeSources = IncomeSource.values();
    public static boolean includes(IncomeSource source) {
        return incomeSources != null && Arrays.asList(incomeSources).contains(source);
    }
    @ConfigEntry(id = "blockGoalTarget", translation = "evoassist.ui.blockGoal.title")
    public static int blockGoalTarget;
    @ConfigEntry(id = "timeGoalMinutes", translation = "evoassist.ui.timeGoal.title")
    public static int timeGoalMinutes;
    @ConfigOption.Hidden
    @ConfigEntry(id = "blockGoalWidgetEnabled")
    public static boolean blockGoalWidgetEnabled = true;
    @ConfigOption.Hidden
    @ConfigEntry(id = "timeGoalWidgetEnabled")
    public static boolean timeGoalWidgetEnabled = true;
    @ConfigEntry(id = "moneyGoalTarget", translation = "evoassist.ui.moneyGoal.title")
    public static String moneyGoalTarget = "0";
    @ConfigEntry(id = "shardGoalTarget", translation = "evoassist.ui.shardGoal.title")
    public static String shardGoalTarget = "0";
    @ConfigOption.Hidden
    @ConfigEntry(id = "moneyGoalWidgetEnabled")
    public static boolean moneyGoalWidgetEnabled = true;
    @ConfigOption.Hidden
    @ConfigEntry(id = "shardGoalWidgetEnabled")
    public static boolean shardGoalWidgetEnabled = true;
    @ConfigEntry(id = "goalNotifications", translation = "evoassist.ui.goalNotifications.title")
    public static boolean goalNotifications = true;
}
