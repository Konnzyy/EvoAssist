package com.konzy.evo_assist.client.compat.evoplus;

import com.konzy.evo_assist.client.features.fishing.FishingGoals;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import com.konzy.evo_assist.client.features.fishing.FishingData.Rarity;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

public final class FishingGoalDraftChecks {
    private static int checks;
    private static void check(boolean value, String message) { checks++; if (!value) throw new AssertionError(message); }
    public static void main(String[] args) throws Exception {
        Path file = Files.createTempFile(Files.createDirectories(Path.of(args[0])), "fishing-draft-", ".properties");
        var store = new FishingGoals(file, goal -> {}, error -> { throw new AssertionError(error); });
        store.connect("a"); store.setGoal(FishingGoals.Goal.custom(World.OVERWORLD, 100));
        store.updateInventory(Map.of(World.OVERWORLD, 20L));
        var changes = new GoalChanges(); var draft = new FishingGoalDraft(changes, () -> store);
        var pending = new AtomicReference<Runnable>();
        draft.target("1.5M");
        check(store.goal().targetExperience() == 100 && draft.target().equals("1500000"), "Typing only changes a normalized draft");
        changes.save((list, apply) -> pending.set(apply), () -> {});
        check(pending.get() != null && store.goal().targetExperience() == 100, "Closing requests confirmation before replacement");
        check(draft.target().equals("100"), "Cancelling returns to the active target");
        pending.get().run();
        check(store.goal().targetExperience() == 1500000 && store.progress() == 20, "Apply keeps inventory experience");
        draft.world(World.END);
        changes.save((list, apply) -> pending.set(apply), () -> {});
        check(store.goal().world() == World.OVERWORLD, "World changes are also staged");
        pending.get().run();
        check(store.goal().world() == World.END, "Confirm replaces both world and target");
        store.updateInventory(Map.of(World.END, 10L));
        draft.target("0"); changes.save((list, apply) -> pending.set(apply), () -> {});
        check(store.goal() != null, "Zero with progress requires confirmation");
        pending.get().run();
        check(store.goal() == null && draft.target().equals("0"), "Zero removes the goal and hides its live widget");
        store.setGoal(FishingGoals.Goal.level(World.OVERWORLD, Rarity.COMMON, 1, 2, 0));
        draft.target("0"); changes.save((list, apply) -> { throw new AssertionError("Unchanged custom zero"); }, () -> {});
        check(store.goal().mode() == FishingGoals.Mode.LEVEL, "Untouched custom zero does not remove a pet goal");
        draft.target("999999999"); changes.save((list, apply) -> pending.set(apply), () -> {});
        if (store.goal().mode() != FishingGoals.Mode.CUSTOM) pending.get().run();
        check(store.goal().targetExperience() == 999999999, "Exact maximum is accepted");
        boolean invalid = false;
        try { draft.target("1B"); } catch (IllegalArgumentException e) { invalid = true; }
        check(invalid && store.goal().targetExperience() == 999999999, "Excess input never overwrites the current goal");
        draft.target("500"); store.connect("b"); draft.prepareSave();
        changes.save((list, apply) -> { throw new AssertionError("Old server draft"); }, () -> {});
        check(store.goal() == null, "Leaving the server discards a pending edit");
        store.connect("a"); draft.target("0"); draft.reset();
        changes.save((list, apply) -> { throw new AssertionError("Reset draft came back"); }, () -> {});
        check(store.goal() == null, "Reset stays cleared on settings close");
        Files.delete(file);
        System.out.println("Fishing draft checks passed: " + checks);
    }
}
