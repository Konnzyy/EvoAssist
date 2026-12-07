package com.konzy.evo_assist.client.features.hunting;

import com.konzy.evo_assist.client.features.fishing.FishingGoals;
import com.konzy.evo_assist.client.features.fishing.FishingData;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import java.nio.file.Path;
import java.util.Map;
import java.util.function.Consumer;

public final class HuntingGoals {
    public static final int MAX = 10_000;
    public record Goal(World world, int target) {
        public Goal { if (world == null || target < 1 || target > MAX) throw new IllegalArgumentException("Invalid soul goal"); }
    }
    private final FishingGoals store;
    public HuntingGoals(Path file, Consumer<Goal> completed, Consumer<Exception> errors) {
        store = new FishingGoals(file, goal -> completed.accept(new Goal(goal.world(), (int) goal.targetExperience())), errors);
    }
    public void connect(String address) {
        connect(address, null);
    }
    public void connect(String address, String previousAddress) {
        store.connect(address, previousAddress);
        if (store.goal() != null && store.goal().targetExperience() > MAX)
            store.setGoal(FishingGoals.Goal.custom(store.goal().world(), MAX));
    }
    public void disconnect() { store.disconnect(); }
    public boolean connected() { return store.connected(); }
    public boolean ready() { return store.ready(); }
    public String serverId() { return store.serverId(); }
    public Goal goal() {
        var goal = store.goal();
        return goal == null ? null : new Goal(goal.world(), (int) Math.min(MAX, goal.targetExperience()));
    }
    public long count(World world) { return store.experience(world); }
    public long progress() { return goal() == null ? 0 : count(goal().world()); }
    public long remaining() { return goal() == null ? 0 : Math.max(0, goal().target() - progress()); }
    public void setGoal(Goal goal) { store.setGoal(FishingGoals.Goal.custom(goal.world(), goal.target())); }
    public void reset() { store.reset(); }
    public void updateInventory(Map<World, Long> counts) { store.updateInventory(counts); }
    public static World world(String name) {
        return switch (FishingData.normalize(name)) {
            case "душа", "soul" -> World.OVERWORLD;
            case "душа ада", "nether soul" -> World.NETHER;
            case "душа энда", "ender soul" -> World.END;
            default -> null;
        };
    }
}
