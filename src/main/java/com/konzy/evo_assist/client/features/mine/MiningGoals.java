package com.konzy.evo_assist.client.features.mine;

import static com.konzy.evo_assist.client.util.Texts.tr;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.config.ConfigMining;
import com.konzy.evo_assist.client.features.goals.AdditionalGoals;
import com.konzy.evo_assist.client.config.EvoAssistFiles;
import com.konzy.evo_assist.client.features.statistics.DailyStatisticsReset;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.konzy.evo_assist.client.features.rewards.RewardMessageParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.AtomicMoveNotSupportedException;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

public final class MiningGoals {
    public static final class Goal {
        public long blocks;
        public long activeMillis;
        public long money;
        public long shards;
        public boolean complete;
        private int target;

        private void reset(int newTarget) {
            blocks = 0;
            activeMillis = 0;
            money = 0;
            shards = 0;
            complete = false;
            target = newTarget;
        }

        public int target() { return target; }
        public boolean active() { return target > 0; }
        public boolean hasProgress() {
            return blocks != 0 || activeMillis != 0 || money != 0 || shards != 0
                    || complete;
        }
        public boolean wouldResetProgress(int newTarget) {
            return active() && !complete && hasProgress() && target != newTarget;
        }
    }

    private static MiningGoals instance;
    private final Path file;
    private final IntSupplier blockTarget;
    private final IntSupplier timeTarget;
    private final AdditionalGoals additionalGoals;
    private final Consumer<String> notify;
    private final Consumer<Exception> reportError;
    private record Progress(Goal blocks, Goal time) {
        Progress() { this(new Goal(), new Goal()); }
    }

    private final Progress legacy = new Progress();
    private final Map<String, Progress> modes = new HashMap<>();
    private final Map<String, Long> dailyResetDays = new HashMap<>();
    private String mode = "";
    private Progress progress = legacy;
    private long lastSave;

    public MiningGoals(Path file, IntSupplier blockTarget, IntSupplier timeTarget, AdditionalGoals additionalGoals,
                       Consumer<String> notify, Consumer<Exception> reportError) {
        this.file = file;
        this.blockTarget = blockTarget;
        this.timeTarget = timeTarget;
        this.additionalGoals = additionalGoals;
        this.notify = notify;
        this.reportError = reportError;
        load();
        syncTargets();
    }

    public static MiningGoals getInstance() {
        if (instance == null) instance = new MiningGoals(
                EvoAssistFiles.resolve(EvoAssistFiles.MINING_GOALS),
                () -> ConfigMining.blockGoalTarget, () -> ConfigMining.timeGoalMinutes,
                AdditionalGoals.getInstance(), message -> EvoPlusIntegration.notifyGoal(message, false),
                error -> EvoAssistClient.logger.warn("Could not update mining goals", error));
        return instance;
    }

    public Goal blockGoal() { return progress.blocks(); }
    public Goal timeGoal() { return progress.time(); }
    public boolean hasProgress() { return blockGoal().hasProgress() || timeGoal().hasProgress(); }

    public void selectScope(String key) {
        String next = StatisticsScope.isModeKey(key) ? key : "";
        if (mode.equals(next)) return;
        mode = next;
        progress = mode.isEmpty() ? legacy : modes.computeIfAbsent(mode, ignored -> {
            var initial = new Progress();
            initial.blocks().target = Math.max(0, blockTarget.getAsInt());
            initial.time().target = Math.max(0, timeTarget.getAsInt());
            return initial;
        });
        if (mode.isEmpty()) applyTargets();
        save();
    }

    public void disconnect() {
        if (mode.isEmpty()) save();
        else selectScope(null);
    }

    private static String blockNotice(int target) {
        return tr("evoassist.notice.blocks", RewardMessageParser.whole(target));
    }

    private static String timeNotice(int minutes) {
        return tr("evoassist.notice.time", minutes);
    }

    public void syncTargets() {
        if (mode.isEmpty() && applyTargets()) save();
    }

    public void setTarget(boolean blocks, int target) {
        Goal goal = blocks ? blockGoal() : timeGoal();
        if (goal.target() == target) return;
        goal.reset(target);
        save();
    }

    private boolean applyTargets() {
        Goal blocks = blockGoal();
        Goal time = timeGoal();
        int blockTarget = Math.max(0, this.blockTarget.getAsInt());
        int timeTarget = Math.max(0, this.timeTarget.getAsInt());
        boolean changed = false;
        if (blocks.target != blockTarget) {
            blocks.reset(blockTarget);
            changed = true;
        }
        if (time.target != timeTarget) {
            time.reset(timeTarget);
            changed = true;
        }
        return changed;
    }

    public void resetAll() {
        if (mode.isEmpty()) applyTargets();
        clearProgress();
        additionalGoals.reset(false);
        save();
    }

    private void clearProgress() {
        blockGoal().reset(blockGoal().target());
        timeGoal().reset(timeGoal().target());
    }

    public long lastDailyResetDay(String key) { return dailyResetDays.getOrDefault(key, Long.MIN_VALUE); }

    public boolean resetDaily(long day) {
        if (mode.isEmpty() || day <= lastDailyResetDay(mode)) return false;
        boolean hadProgress = hasProgress();
        clearProgress();
        dailyResetDays.put(mode, day);
        save();
        return hadProgress;
    }

    public void resetProgress(boolean blocks) {
        Goal goal = blocks ? blockGoal() : timeGoal();
        goal.reset(goal.target());
        save();
    }

    // Count a block only after its removal is confirmed by the server.
    public void blockBroken() {
        syncTargets();
        additionalGoals.blockBroken();
        Goal blocks = blockGoal();
        Goal time = timeGoal();
        if (blocks.active() && !blocks.complete) {
            blocks.blocks++;
            if (blocks.blocks >= blocks.target) finish(blocks, blockNotice(blocks.target));
        }
        if (time.active() && !time.complete) {
            time.blocks++;
        }
        savePeriodically();
    }

    // Combined callback retained for integrations that provide break and reward together.
    public void confirmedBlock(long money) {
        syncTargets();
        additionalGoals.confirmedBlock(money);
        Goal blocks = blockGoal();
        Goal time = timeGoal();
        if (blocks.active() && !blocks.complete) {
            blocks.blocks++;
            blocks.money = add(blocks.money, money);
            if (blocks.blocks >= blocks.target) finish(blocks, blockNotice(blocks.target));
        }
        if (time.active() && !time.complete) {
            time.blocks++;
            time.money = add(time.money, money);
        }
        savePeriodically();
    }

    private static long add(long total, long amount) {
        return amount > Long.MAX_VALUE - total ? Long.MAX_VALUE : total + amount;
    }

    public void moneyEarned(long amount) {
        if (amount <= 0) return;
        additionalGoals.moneyEarned(amount);
        syncTargets();
        Goal blocks = blockGoal();
        Goal time = timeGoal();
        if (blocks.active() && !blocks.complete) blocks.money = add(blocks.money, amount);
        if (time.active() && !time.complete) time.money = add(time.money, amount);
        savePeriodically();
    }

    public void shardsEarned(long amount) {
        if (amount <= 0) return;
        additionalGoals.shardsEarned(amount);
        syncTargets();
        Goal blocks = blockGoal();
        Goal time = timeGoal();
        if (blocks.active() && !blocks.complete) blocks.shards += amount;
        if (time.active() && !time.complete) time.shards += amount;
        savePeriodically();
    }

    public void activeSecond() { activeMillis(1000); }

    public void activeMillis(long millis) {
        if (millis <= 0) return;
        additionalGoals.activeMillis(millis);
        syncTargets();
        Goal blocks = blockGoal();
        Goal time = timeGoal();
        if (blocks.active() && !blocks.complete) blocks.activeMillis += millis;
        if (time.active() && !time.complete) {
            time.activeMillis = Math.min(time.target * 60_000L, time.activeMillis + millis);
            if (time.activeMillis >= time.target * 60_000L) finish(time, timeNotice(time.target));
        }
        savePeriodically();
    }

    private void finish(Goal goal, String message) {
        goal.complete = true;
        notify.accept(message);
        save();
    }

    private void savePeriodically() {
        if (System.currentTimeMillis() - lastSave >= 5_000) save();
    }

    public void save() {
        Properties values = new Properties();
        values.setProperty("lastMode", mode);
        storeGoal(values, "blocks", legacy.blocks());
        storeGoal(values, "time", legacy.time());
        modes.forEach((key, state) -> {
            String prefix = "mode." + key + ".";
            storeGoal(values, prefix + "blocks", state.blocks());
            storeGoal(values, prefix + "time", state.time());
            Long day = dailyResetDays.get(key);
            if (day != null) values.setProperty(prefix + "dailyResetDay", day.toString());
        });
        try {
            Files.createDirectories(file.getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (OutputStream out = Files.newOutputStream(temporary)) {
                values.store(out, "EvoAssist mining goals");
            }
            try { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING); }
            lastSave = System.currentTimeMillis();
        } catch (IOException error) {
            reportError.accept(error);
        }
    }

    private void load() {
        if (!Files.isRegularFile(file)) return;
        Properties values = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            values.load(in);
            loadGoal(values, "blocks", legacy.blocks());
            loadGoal(values, "time", legacy.time());
            for (String property : values.stringPropertyNames()) {
                if (!property.startsWith("mode.") || !property.endsWith(".blocks.target")) continue;
                String key = property.substring("mode.".length(), property.length() - ".blocks.target".length());
                if (!StatisticsScope.isModeKey(key)) continue;
                String prefix = "mode." + key + ".";
                var state = new Progress();
                loadGoal(values, prefix + "blocks", state.blocks());
                loadGoal(values, prefix + "time", state.time());
                modes.put(key, state);
                long day = DailyStatisticsReset.savedDay(values.getProperty(prefix + "dailyResetDay"));
                if (day != Long.MIN_VALUE) dailyResetDays.put(key, day);
            }
        } catch (IOException error) {
            reportError.accept(error);
        }
    }

    private static void storeGoal(Properties values, String prefix, Goal goal) {
        values.setProperty(prefix + ".target", Integer.toString(goal.target));
        values.setProperty(prefix + ".blocks", Long.toString(goal.blocks));
        values.setProperty(prefix + ".activeMillis", Long.toString(goal.activeMillis));
        values.setProperty(prefix + ".money", Long.toString(goal.money));
        values.setProperty(prefix + ".shards", Long.toString(goal.shards));
        values.setProperty(prefix + ".complete", Boolean.toString(goal.complete));
    }

    private void loadGoal(Properties values, String prefix, Goal goal) {
        try {
            goal.target = Math.max(0, Integer.parseInt(values.getProperty(prefix + ".target", "0")));
            goal.blocks = Math.max(0, Long.parseLong(values.getProperty(prefix + ".blocks", "0")));
            goal.activeMillis = Math.max(0, Long.parseLong(values.getProperty(prefix + ".activeMillis", "0")));
            goal.money = Math.max(0, Long.parseLong(values.getProperty(prefix + ".money", "0")));
            goal.shards = Math.max(0, Long.parseLong(values.getProperty(prefix + ".shards", "0")));
            goal.complete = Boolean.parseBoolean(values.getProperty(prefix + ".complete", "false"));
        } catch (NumberFormatException error) {
            goal.reset(0);
            reportError.accept(error);
        }
    }
}
