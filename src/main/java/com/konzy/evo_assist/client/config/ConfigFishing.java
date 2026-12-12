package com.konzy.evo_assist.client.config;

import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.konzy.evo_assist.client.features.fishing.FishingData;
import com.konzy.evo_assist.client.features.fishing.FishingGoals;
import com.konzy.evo_assist.client.features.fishing.FishingData.Rarity;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
import java.util.Arrays;
import java.util.LinkedHashSet;

@Category("Рыбалка")
public final class ConfigFishing {
    @ConfigEntry(id = "world")
    public static World world = World.OVERWORLD;
    @ConfigEntry(id = "rarity")
    public static Rarity rarity = Rarity.COMMON;
    @ConfigEntry(id = "currentLevel")
    public static int currentLevel = 1;
    @ConfigEntry(id = "targetLevel")
    public static int targetLevel = 2;
    @ConfigEntry(id = "currentExperience")
    public static int currentExperience = 0;
    @ConfigEntry(id = "customExperience")
    public static String customExperience = "0";
    @ConfigEntry(id = "customWorld")
    public static World customWorld = World.OVERWORLD;
    @ConfigEntry(id = "goalNotifications")
    public static boolean goalNotifications = true;
    @ConfigEntry(id = "goalChatMessages", translation = "evoassist.ui.goalChat.title")
    public static boolean goalChatMessages = true;
    @ConfigEntry(id = "includeBuckets")
    public static boolean includeBuckets = true;
    @ConfigEntry(id = "experienceWidgetBuckets")
    public static boolean experienceWidgetBuckets = true;
    @ConfigEntry(id = "disabledSpots")
    public static String disabledSpots = "";
    @ConfigEntry(id = "disabledSpotsByMode")
    public static String[] disabledSpotsByMode = {};
    @ConfigEntry(id = "biteRecoveryChat")
    public static boolean biteRecoveryChat = true;
    @ConfigEntry(id = "biteRecoveryPopup")
    public static boolean biteRecoveryPopup = true;
    @ConfigEntry(id = "biteBoostChat", translation = "evoassist.fishing.biteBoost.chat")
    public static boolean biteBoostChat;
    @ConfigEntry(id = "biteBoostPopup", translation = "evoassist.fishing.biteBoost.popup")
    public static boolean biteBoostPopup;

    public static boolean spotEnabled(StatisticsScope scope, String id) {
        if (scope == null || !StatisticsScope.isModeKey(scope.key())) return false;
        String prefix = scope.key() + "=";
        String[] profiles = spotProfiles();
        return !("," + disabledSpots(profiles, profileIndex(profiles, prefix), prefix) + ",").contains("," + id + ",");
    }

    public static boolean setSpotEnabled(StatisticsScope scope, String id, boolean enabled) {
        if (scope == null || !StatisticsScope.isModeKey(scope.key())) return false;
        String prefix = scope.key() + "=";
        String[] profiles = spotProfiles();
        int index = profileIndex(profiles, prefix);
        var disabled = new LinkedHashSet<>(Arrays.asList(disabledSpots(profiles, index, prefix).split(",")));
        disabled.remove("");
        if (!(enabled ? disabled.remove(id) : disabled.add(id))) return false;

        disabledSpotsByMode = Arrays.copyOf(profiles, index < 0 ? profiles.length + 1 : profiles.length);
        disabledSpotsByMode[index < 0 ? profiles.length : index] = prefix + String.join(",", disabled);
        return true;
    }

    private static String[] spotProfiles() {
        return disabledSpotsByMode == null ? new String[0] : disabledSpotsByMode;
    }

    private static int profileIndex(String[] profiles, String prefix) {
        for (int i = 0; i < profiles.length; i++) {
            if (profiles[i] != null && profiles[i].startsWith(prefix)) return i;
        }
        return -1;
    }

    private static String disabledSpots(String[] profiles, int index, String prefix) {
        // Profiles without an override inherit the old shared selection. An empty override enables all spots.
        if (index >= 0) return profiles[index].substring(prefix.length());
        return disabledSpots == null ? "" : disabledSpots;
    }

    public static void normalize() {
        normalizeLevels();
        if (customWorld == null) customWorld = World.OVERWORLD;
        if (rarity == null) rarity = Rarity.COMMON;
        normalizeExperience();
        setCustomExperience(customExperience);
    }

    public static void normalizeLevels() {
        if (world == null) world = World.OVERWORLD;
        currentLevel = Math.clamp(currentLevel, world.firstLevel(), world.maxLevel() - 1);
        targetLevel = Math.clamp(targetLevel, currentLevel + 1, world.maxLevel());
    }

    public static int minimumExperience() { return (int) FishingData.minimumExperience(world, rarity, currentLevel); }
    public static int maximumExperience() { return (int) FishingData.maximumExperience(world, rarity, currentLevel); }
    public static void normalizeExperience() {
        if (rarity == null) rarity = Rarity.COMMON;
        currentExperience = (int) FishingData.clampExperience(world, rarity, currentLevel, currentExperience);
    }
    public static void selectWorld(World selected) {
        if (world == selected) return;
        world = selected;
        currentLevel = world.firstLevel();
        targetLevel = currentLevel + 1;
        currentExperience = minimumExperience();
    }
    public static void selectCurrentLevel(int selected) {
        currentLevel = selected;
        normalizeLevels();
        currentExperience = minimumExperience();
    }
    public static void selectRarity(Rarity selected) {
        rarity = selected;
        normalizeExperience();
    }

    public static void setCustomExperience(String value) {
        if (value == null || !value.matches("[0-9]*")) {
            customExperience = "0";
            return;
        }
        if (value.isEmpty()) {
            customExperience = "";
            return;
        }
        String digits = value.replaceFirst("^0+(?!$)", "");
        customExperience = digits.length() > 9 ? Long.toString(FishingGoals.MAX_CUSTOM_EXPERIENCE) : digits;
    }

}
