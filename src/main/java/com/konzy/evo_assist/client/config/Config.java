package com.konzy.evo_assist.client.config;

import com.teamresourceful.resourcefulconfig.api.annotations.ConfigInfo;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;

@com.teamresourceful.resourcefulconfig.api.annotations.Config(value = EvoAssistFiles.SETTINGS_ID,
        categories = {ConfigMining.class, ConfigFishing.class, ConfigBosses.class, ConfigClan.class, ConfigVisual.class, ConfigChat.class, ConfigHunting.class, ConfigStatistics.class})
@ConfigInfo(icon = "fish", title = "EvoAssist", descriptionTranslation = "evoassist.config.info")
public final class Config {
    @ConfigEntry(id = "goalChatDefaultsInitialized")
    public static boolean goalChatDefaultsInitialized;

    public static boolean initializeGoalChatDefaults() {
        if (goalChatDefaultsInitialized) return false;
        ConfigMining.goalChatMessages = ConfigMining.goalNotifications;
        ConfigClan.goalChatMessages = ConfigClan.goalNotifications;
        ConfigFishing.goalChatMessages = ConfigFishing.goalNotifications;
        goalChatDefaultsInitialized = true;
        return true;
    }
}
