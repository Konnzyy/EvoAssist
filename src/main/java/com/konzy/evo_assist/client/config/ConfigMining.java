package com.konzy.evo_assist.client.config;

import com.konzy.evo_assist.client.features.mine.IncomeSource;
import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigOption;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;

@Category("Шахта")
public final class ConfigMining {
    public enum RateMode {
        ACTIVE("evoassist.ui.rateMode.active"), WITH_IDLE("evoassist.ui.rateMode.withIdle");
        private final String label;
        RateMode(String label) { this.label = label; }
        public String label() { return label; }
    }
    @ConfigEntry(id = "rateMode", translation = "evoassist.ui.rateMode.title")
    public static RateMode rateMode = RateMode.ACTIVE;
    @ConfigEntry(id = "rateMilestoneChat", translation = "evoassist.ui.rateMilestone.chat")
    public static boolean rateMilestoneChat = true;
    @ConfigEntry(id = "rateMilestonePopup", translation = "evoassist.ui.rateMilestone.popup")
    public static boolean rateMilestonePopup = true;
    @ConfigEntry(id = "showRuneSetPower") public static boolean showRuneSetPower = true;
    @ConfigOption.Hidden
    @ConfigEntry(id = "miningLuckBonuses") public static String[] miningLuckBonuses = {};
    @ConfigOption.Hidden
    @ConfigEntry(id = "runeTorchBonuses") public static String[] runeTorchBonuses = {};
    @ConfigOption.Hidden
    @ConfigEntry(id = "runeSetSnapshots") public static String[] runeSetSnapshots = {};

    public static BigDecimal torchBonus(String profile) {
        String value = profileValue(runeTorchBonuses, profile);
        if (value == null) return null;
        try {
            BigDecimal bonus = new BigDecimal(value);
            return bonus.signum() >= 0 ? bonus : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public static void rememberTorchBonus(String profile, BigDecimal bonus) {
        runeTorchBonuses = withProfileValue(runeTorchBonuses, profile, bonus.toPlainString());
    }

    public static String runeSetSnapshot(String profile) {
        return profileValue(runeSetSnapshots, profile);
    }

    public static void rememberRuneSet(String profile, String snapshot) {
        runeSetSnapshots = withProfileValue(runeSetSnapshots, profile, snapshot);
    }

    private static String profileValue(String[] entries, String profile) {
        String prefix = profile + "=";
        for (String entry : entries) {
            if (entry != null && entry.startsWith(prefix)) return entry.substring(prefix.length());
        }
        return null;
    }

    private static String[] withProfileValue(String[] entries, String profile, String value) {
        String prefix = profile + "=";
        var saved = new ArrayList<>(Arrays.asList(entries));
        saved.removeIf(entry -> entry == null || entry.startsWith(prefix));
        saved.add(prefix + value);
        return saved.toArray(String[]::new);
    }

    @ConfigEntry(id = "showMiningMoney", translation = "evoassist.ui.showMiningMoney.title")
    public static boolean showMoney = true;
    @ConfigEntry(id = "showMiningShards", translation = "evoassist.ui.showMiningShards.title")
    public static boolean showShards = true;
    @ConfigEntry(id = "hideShardMessages", translation = "evoassist.ui.hideShardMessages.title")
    public static boolean hideShardMessages = false;

    @ConfigEntry(id = "bphWidgetAllowed", translation = "evoassist.ui.allowed.title")
    public static IncomeSource[] incomeSources = IncomeSource.values();
    public static boolean includes(IncomeSource source) {
        return true;
    }

    public static boolean includesAllIncomeSources() {
        return true;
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
    @ConfigEntry(id = "goalChatMessages", translation = "evoassist.ui.goalChat.title")
    public static boolean goalChatMessages = true;
}
