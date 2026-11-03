package com.konzy.evo_assist.client.config;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
@Category("Hunting")
public final class ConfigHunting {
    @ConfigEntry(id = "world") public static World world = World.OVERWORLD;
}
