package com.konzy.evo_assist.client.features.hunting;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import com.konzy.evo_assist.client.compat.evoplus.GoalChanges;
import com.konzy.evo_assist.client.compat.evoplus.HuntingGoalDraft;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.*;
public final class HuntingChecks {
    private static int checks;
    private static void check(boolean v, String m) { checks++; if (!v) throw new AssertionError(m); }
    public static void main(String[] args) throws Exception {
        check(HuntingGoals.world("§bДуша") == World.OVERWORLD, "Russian normal soul");
        check(HuntingGoals.world("Душа ада") == World.NETHER && HuntingGoals.world("Душа энда") == World.END, "Russian worlds");
        check(HuntingGoals.world("Soul") == World.OVERWORLD && HuntingGoals.world("Nether Soul") == World.NETHER
                && HuntingGoals.world("Ender Soul") == World.END, "English worlds");
        check(HuntingGoals.world("Soul Sand") == null && HuntingGoals.world("Soul Lantern") == null, "Unrelated items ignored");
        var file = Files.createTempFile(Files.createDirectories(Path.of(args[0])), "hunting-", ".properties");
        AtomicInteger notices = new AtomicInteger();
        var goals = new HuntingGoals(file, goal -> notices.incrementAndGet(), error -> { throw new AssertionError(error); });
        goals.connect("A:25565");
        goals.updateInventory(Map.of(World.NETHER, 120L, World.END, 900L));
        goals.setGoal(new HuntingGoals.Goal(World.NETHER, 1000));
        check(goals.progress() == 120 && goals.remaining() == 880, "Only selected world contributes");
        var changes = new GoalChanges(); var draft = new HuntingGoalDraft(changes, () -> goals);
        draft.target("1.5K");
        AtomicReference<Runnable> apply = new AtomicReference<>();
        changes.save((list, callback) -> apply.set(callback), () -> {});
        check(goals.goal().target() == 1000 && apply.get() != null, "Progress changes require confirmation");
        apply.get().run();
        check(goals.goal().target() == 1500 && goals.progress() == 120, "Confirmed goal preserves inventory");
        goals.updateInventory(Map.of(World.NETHER, 1500L));
        check(notices.get() == 1 && goals.remaining() == 0, "Completion notifies once");
        goals.updateInventory(Map.of(World.NETHER, 100L)); goals.updateInventory(Map.of(World.NETHER, 1600L));
        check(notices.get() == 1, "Moving souls cannot repeat completion");
        var loaded = new HuntingGoals(file, goal -> notices.incrementAndGet(), error -> { throw new AssertionError(error); });
        loaded.connect("a"); loaded.updateInventory(Map.of(World.NETHER, 2000L));
        check(loaded.goal().target() == 1500 && notices.get() == 1, "Goal and notification state persist");
        goals.connect("b");
        check(goals.goal() == null && !goals.ready(), "Server isolation clears inventory");
        goals.connect("a");
        draft.target("10K"); changes.save((list, callback) -> callback.run(), () -> {});
        check(goals.goal().target() == 10000, "Exact maximum accepts shorthand");
        boolean invalid = false; try { draft.target("10.001K"); } catch (IllegalArgumentException ex) { invalid = true; }
        check(invalid && goals.goal().target() == 10000, "Above-limit target rejected");
        draft.target("0"); changes.save((list, callback) -> callback.run(), () -> {});
        check(goals.goal() == null, "Zero disables the goal");
        draft.target("500"); goals.connect("c"); draft.prepareSave(); changes.save((list, callback) -> callback.run(), () -> {});
        check(goals.goal() == null, "A stale server edit is discarded");
        Files.delete(file);
        System.out.println("Hunting checks passed: " + checks);
    }
}
