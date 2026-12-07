package com.konzy.evo_assist.client.config;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
@Category("Hunting")
public final class ConfigHunting {
    @ConfigEntry(id = "world") public static World world = World.OVERWORLD;
    @ConfigEntry(id = "goalNotifications", translation = "evoassist.ui.goalNotifications.title")
    public static boolean goalNotifications = true;
    @ConfigEntry(id = "goalChatMessages", translation = "evoassist.ui.goalChat.title")
    public static boolean goalChatMessages = true;
}
