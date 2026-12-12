package com.konzy.evo_assist.client.compat.evoplus.fishing;

import com.konzy.evo_assist.client.compat.evoplus.goals.GoalChanges;
import com.konzy.evo_assist.client.config.ConfigFishing;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import com.konzy.evo_assist.client.features.fishing.FishingGoals;
import com.konzy.evo_assist.client.features.fishing.FishingGoals.Goal;
import com.konzy.evo_assist.client.util.GoalAmount;
import java.util.function.Supplier;

public final class FishingGoalDraft {
    public static final String ID = "fishingGoal";
    private final GoalChanges changes;
    private final Supplier<FishingGoals> store;
    private String editedServer;

    public FishingGoalDraft(GoalChanges changes, Supplier<FishingGoals> store) {
        this.changes = changes; this.store = store;
        changes.register(ID, this::current, this::apply, this::normalize, value -> {
            var goals = store.get(); var old = goals.goal();
            if (old == null || goals.progress() == 0) return false;
            long amount = amount(value);
            if (amount == 0) return old.mode() == FishingGoals.Mode.CUSTOM;
            return !old.equals(Goal.custom(world(value), amount));
        });
    }

    private String current() {
        Goal goal = store.get().goal();
        return goal != null && goal.mode() == FishingGoals.Mode.CUSTOM
                ? goal.world().name() + ":" + goal.targetExperience() : ConfigFishing.customWorld.name() + ":0";
    }

    public String target() { return Long.toString(amount(changes.get(ID))); }
    boolean hasTarget() { return amount(changes.get(ID)) > 0 || amount(current()) > 0; }
    public World world() { return world(changes.get(ID)); }
    public void target(String value) { edit(world(), value); }
    public void world(World world) { edit(world, target()); }

    private void edit(World world, String value) {
        String server = store.get().serverId();
        if (editedServer == null || !editedServer.equals(server)) {
            changes.discard(ID); editedServer = server;
        }
        changes.edit(ID, world.name() + ":" + value);
    }

    public void prepareSave() {
        if (editedServer != null && !editedServer.equals(store.get().serverId())) changes.discard(ID);
    }

    public void reset() {
        editedServer = store.get().serverId();
        changes.reset(ID);
    }

    public void discard() { changes.discard(ID); }

    private String normalize(String value) {
        if (value.equals("0")) return world().name() + ":0";
        World world = world(value);
        String raw = value.substring(value.indexOf(':') + 1);
        long amount = GoalAmount.parse(raw, true).longValueExact();
        if (amount > FishingGoals.MAX_CUSTOM_EXPERIENCE) throw new IllegalArgumentException("Fishing goal out of range");
        return world.name() + ":" + amount;
    }

    private void apply(String value) {
        var goals = store.get();
        if (!goals.connected() || !goals.serverId().equals(editedServer)) return;
        long amount = amount(value);
        ConfigFishing.customWorld = world(value);
        ConfigFishing.customExperience = Long.toString(amount);
        if (amount > 0) goals.setGoal(Goal.custom(world(value), amount));
        else if (goals.goal() != null && goals.goal().mode() == FishingGoals.Mode.CUSTOM) goals.reset();
    }

    private static World world(String value) { return World.valueOf(value.substring(0, value.indexOf(':'))); }
    private static long amount(String value) { return Long.parseLong(value.substring(value.indexOf(':') + 1)); }

    public static String display(String value) {
        return com.konzy.evo_assist.client.util.Texts.tr(world(value).label()) + ": " + amount(value);
    }
}
