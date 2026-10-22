package com.konzy.evo_assist.client.config;

import com.konzy.evo_assist.client.features.fishing.FishingData;
import com.konzy.evo_assist.client.features.fishing.FishingGoals;
import com.konzy.evo_assist.client.features.fishing.FishingData.Rarity;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;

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
    @ConfigEntry(id = "includeBuckets")
    public static boolean includeBuckets = true;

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

    public static boolean customGoalReady() {
        if (customExperience == null || !customExperience.matches("[0-9]{1,9}")) return false;
        long value = Long.parseLong(customExperience);
        return value >= 1 && value <= FishingGoals.MAX_CUSTOM_EXPERIENCE;
    }
}
