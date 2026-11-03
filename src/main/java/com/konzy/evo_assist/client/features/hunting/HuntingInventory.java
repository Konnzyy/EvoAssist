package com.konzy.evo_assist.client.features.hunting;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import com.konzy.evo_assist.client.util.Texts;
import java.util.EnumMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import ru.dargen.evoplus.api.EvoPlusApi;

public final class HuntingInventory {
    private static HuntingGoals goals;
    private static int ticks;
    private static final EnumMap<World, ItemStack> icons = new EnumMap<>(World.class);
    public static Object icon(World world) { return icons.get(world); }
    public static Object icon() {
        for (World world : World.values()) if (icons.containsKey(world)) return icons.get(world);
        return null;
    }
    private HuntingInventory() {}
    public static HuntingGoals goals() {
        if (goals == null) goals = new HuntingGoals(FabricLoader.getInstance().getConfigDir().resolve("evoassist_hunting_goals.properties"),
                goal -> Minecraft.getInstance().execute(() -> EvoPlusApi.showNotification(EvoPlusIntegration.goalNotification(
                        Texts.tr("evoassist.hunting.complete", goal.target())))),
                error -> EvoAssistClient.logger.warn("Could not update hunting goals", error));
        return goals;
    }
    public static void connect(String address) { ticks = 0; icons.clear(); goals().connect(address); }
    public static void disconnect() { icons.clear(); goals().disconnect(); }
    public static void tick(Minecraft client) {
        if (client.player == null || client.level == null || !goals().connected() || ticks++ % 4 != 0) return;
        var counts = new EnumMap<World, Long>(World.class);
        var inventory = client.player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) add(counts, inventory.getItem(slot));
        add(counts, client.player.containerMenu.getCarried());
        goals().updateInventory(counts);
    }
    private static void add(EnumMap<World, Long> counts, ItemStack stack) {
        if (stack.isEmpty()) return;
        World world = HuntingGoals.world(stack.getHoverName().getString());
        if (world != null) {
            counts.merge(world, (long) stack.getCount(), Long::sum);
            if (!icons.containsKey(world)) icons.put(world, stack.copyWithCount(1));
        }
    }
}
