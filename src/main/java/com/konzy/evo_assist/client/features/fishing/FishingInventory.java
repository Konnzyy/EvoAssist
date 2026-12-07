package com.konzy.evo_assist.client.features.fishing;

import static com.konzy.evo_assist.client.util.Texts.tr;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.config.ConfigFishing;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import java.util.EnumMap;
import java.math.BigDecimal;
import com.konzy.evo_assist.client.util.NumberFormats;
import java.util.List;
import com.konzy.evo_assist.client.config.EvoAssistFiles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

public final class FishingInventory {
    private static FishingGoals goals;
    private static final EnumMap<World, Long> fish = new EnumMap<>(World.class);
    private static final EnumMap<World, Long> buckets = new EnumMap<>(World.class);
    private static int ticks;
    private FishingInventory() {}
    public static FishingGoals goals() {
        if (goals == null) goals = new FishingGoals(EvoAssistFiles.resolve(EvoAssistFiles.FISHING_GOALS),
                goal -> EvoPlusIntegration.notifyFishingGoal(tr("evoassist.fishing.complete", NumberFormats.notification(BigDecimal.valueOf(goal.targetExperience())))),
                error -> EvoAssistClient.logger.warn("Could not update fishing goals", error));
        return goals;
    }
    public static void connect(String address, String previousAddress) {
        ticks = 0;
        clearExperience();
        goals().connect(address, previousAddress);
    }
    public static void disconnect() {
        clearExperience();
        goals().disconnect();
    }
    private static void clearExperience() {
        fish.clear();
        buckets.clear();
    }
    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null || !goals().connected()
                || (goals().goal() == null && !EvoPlusIntegration.fishExperienceWidgetEnabled())) return;
        if (ticks++ % 4 == 0) refresh(client);
    }
    public static void refresh(Minecraft client) {
        if (client.player == null || client.level == null || !goals().connected()) return;
        clearExperience();
        var inventory = client.player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) add(inventory.getItem(slot));
        // A stack carried by the mouse is no longer in its slot, but is still held by the player.
        add(client.player.containerMenu.getCarried());
        var values = new EnumMap<World, Long>(World.class);
        for (World world : World.values()) values.put(world, experience(world, ConfigFishing.includeBuckets));
        goals().updateInventory(values);
    }

    public static long experience(World world, boolean includeBuckets) {
        long loose = fish.getOrDefault(world, 0L);
        return includeBuckets ? addExperience(loose, buckets.getOrDefault(world, 0L)) : loose;
    }

    private static void add(ItemStack stack) {
        if (stack.isEmpty()) return;
        var lore = stack.get(DataComponents.LORE);
        var experience = FishingData.itemExperience(stack.getHoverName().getString(), stack.getCount(),
                lore == null ? List.of() : lore.lines().stream().map(line -> line.getString()).toList(), true);
        if (experience == null) return;
        var values = experience.bucket() ? buckets : fish;
        values.merge(experience.world(), experience.experience(), FishingInventory::addExperience);
    }

    private static long addExperience(long first, long second) {
        return second > Long.MAX_VALUE - first ? Long.MAX_VALUE : first + second;
    }
}
