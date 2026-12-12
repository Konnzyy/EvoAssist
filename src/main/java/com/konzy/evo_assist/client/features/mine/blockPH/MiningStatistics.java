package com.konzy.evo_assist.client.features.mine.blockPH;

import com.konzy.evo_assist.client.features.statistics.DailyStatisticsReset;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.function.LongPredicate;
import java.util.function.LongSupplier;

public final class MiningStatistics {
    public static final long ACTIVE_TAIL_MS = 5_000;
    private static final long WINDOW_MS = 900_000;
    private static final long SAVE_INTERVAL_MS = 5_000;
    private static final long RATE_HOLD_MS = 60_000;
    private static final long RATE_IDLE_REARM_MS = 300_000;
    private static final long RATE_NOTICE_WINDOW_MS = 30_000;
    private static final long RATE_NOTICE_MAX_WAIT_MS = 60_000;
    private static final long[] RATE_MILESTONES = {
            10_000, 20_000, 30_000, 40_000, 45_000, 50_000, 55_000, 60_000, 62_500, 65_000, 67_500, 70_000
    };

    public static final class Totals {
        private long lastDailyResetDay = Long.MIN_VALUE;
        private long announcedRateMilestone;
        private long lastMiningBlockAt;
        private long pendingRateMilestone, rateNoticeOpenedAt, rateNoticeUpdatedAt;
        public long blocks, money, shards, activeMillis;
        public long petMoney, petShots, lifetimePetMoney, lifetimePetShots;
        public BigDecimal moneyCorrection = BigDecimal.ZERO;
    }

    public record Rates(long blocks, long money, long shards) {}

    private static final class Sample {
        final long at;
        long blocks, money, shards;
        Sample(long at) { this.at = at; }
    }

    private static final class Window {
        final ArrayDeque<Sample> samples = new ArrayDeque<>();
        long startedAt;
        boolean started;

        void trim(long now) {
            while (!samples.isEmpty() && samples.getFirst().at <= now - WINDOW_MS) samples.removeFirst();
        }

        void record(long now, long blocks, long money, long shards) {
            trim(now);
            if (!started) {
                started = true;
                startedAt = now;
            }
            // Aggregate events in one-second buckets instead of retaining every broken block.
            long bucket = Math.floorDiv(now, 1000) * 1000;
            Sample sample = samples.peekLast();
            if (sample == null || sample.at != bucket) {
                sample = new Sample(bucket);
                samples.addLast(sample);
            }
            sample.blocks = add(sample.blocks, blocks);
            sample.money = add(sample.money, money);
            sample.shards = add(sample.shards, shards);
        }

        Rates rates(long now) {
            trim(now);
            if (samples.isEmpty()) return new Rates(0, 0, 0);
            long blocks = 0, money = 0, shards = 0;
            for (Sample sample : samples) {
                blocks = add(blocks, sample.blocks);
                money = add(money, sample.money);
                shards = add(shards, sample.shards);
            }
            long elapsed = Math.clamp(now - startedAt, 1000, WINDOW_MS);
            return new Rates(perHour(blocks, elapsed), perHour(money, elapsed), perHour(shards, elapsed));
        }
    }

    private final Path file;
    private final Consumer<Exception> reportError;
    private final LongSupplier clock;
    private final LongSupplier wallClock;
    private final Map<String, Totals> servers = new HashMap<>();
    private final Map<String, Window> windows = new HashMap<>();
    private final Map<String, MiningTempo> tempos = new HashMap<>();
    private final long[] rateMilestoneSince = new long[RATE_MILESTONES.length];
    private String currentServer = "";
    private boolean connected, dirty;
    private long lastSavedAt;

    public MiningStatistics(Path file, Consumer<Exception> reportError) {
        this(file, reportError, () -> System.nanoTime() / 1_000_000);
    }

    public MiningStatistics(Path file, Consumer<Exception> reportError, LongSupplier clock) {
        this(file, reportError, clock, System::currentTimeMillis);
    }

    MiningStatistics(Path file, Consumer<Exception> reportError, LongSupplier clock, LongSupplier wallClock) {
        this.file = file;
        this.reportError = reportError;
        this.clock = clock;
        this.wallClock = wallClock;
        lastSavedAt = clock.getAsLong();
        clearRateMilestoneTimers();
        load();
    }

    public Totals current() { return servers.computeIfAbsent(currentServer, _ -> new Totals()); }
    public boolean isConnected() { return connected; }

    public void connect(String address) {
        saveBeforeLeaving();
        clearRateMilestoneTimers();
        currentServer = address.strip().toLowerCase(Locale.ROOT);
        if (currentServer.endsWith(":25565")) currentServer = currentServer.substring(0, currentServer.length() - 6);
        connected = !currentServer.isEmpty();
        current();
        dirty = true;
        save();
    }

    public void disconnect() {
        saveBeforeLeaving();
        clearRateMilestoneTimers();
        connected = false;
    }

    private void saveBeforeLeaving() {
        if (connected && tempos.containsKey(currentServer)) dirty = true;
        save();
    }

    public void record(long blocks, long money, long shards) {
        if (!connected) return;
        if (blocks < 0 || money < 0 || shards < 0) throw new IllegalArgumentException("Negative mining reward");
        if (blocks == 0 && money == 0 && shards == 0) return;
        Totals totals = current();
        if (blocks > 0) recordMiningBlockTime(totals);
        totals.blocks = add(totals.blocks, blocks);
        totals.money = add(totals.money, money);
        totals.shards = add(totals.shards, shards);
        long now = clock.getAsLong();
        windows.computeIfAbsent(currentServer, _ -> new Window()).record(now, blocks, money, shards);
        tempos.computeIfAbsent(currentServer, _ -> new MiningTempo()).record(now, blocks, money, shards);
        dirty = true;
    }

    private void recordMiningBlockTime(Totals totals) {
        // Use a persisted timestamp so time away from the mode counts towards its idle break.
        long now = wallClock.getAsLong();
        if (totals.lastMiningBlockAt > 0 && now - totals.lastMiningBlockAt >= ACTIVE_TAIL_MS + RATE_IDLE_REARM_MS) {
            totals.announcedRateMilestone = 0;
            totals.pendingRateMilestone = 0;
            clearRateMilestoneTimers();
        }
        totals.lastMiningBlockAt = now;
    }

    public void activeSecond() {
        activeMillis(1000);
    }

    public void petShot(long money) {
        if (!connected) return;
        if (money < 0) throw new IllegalArgumentException("Negative pet reward");
        var totals = current();
        totals.petMoney = add(totals.petMoney, money);
        totals.petShots = add(totals.petShots, 1);
        totals.lifetimePetMoney = add(totals.lifetimePetMoney, money);
        totals.lifetimePetShots = add(totals.lifetimePetShots, 1);
        dirty = true;
        save();
    }

    public boolean hasPetStatistics() {
        var totals = current();
        return totals.petMoney != 0 || totals.petShots != 0;
    }

    public void resetLifetimePet() {
        current().lifetimePetMoney = current().lifetimePetShots = 0;
        dirty = true;
        save();
    }

    public void resetPet() {
        var totals = current();
        totals.petMoney = totals.petShots = 0;
        dirty = true;
        save();
    }

    public void reconcileBlocks(long missing) {
        if (!connected || missing <= 0) return;
        current().blocks = add(current().blocks, missing);
        long now = clock.getAsLong();
        Window window = windows.get(currentServer);
        if (window != null) {
            window.trim(now);
            Sample recent = window.samples.peekLast();
            if (recent != null) recent.blocks = add(recent.blocks, missing);
        }
        MiningTempo tempo = tempos.get(currentServer);
        if (tempo != null) tempo.reconcileBlocks(now, missing);
        dirty = true;
    }

    public void reconcileMoney(BigDecimal correction) {
        if (!connected || current().moneyCorrection.compareTo(correction) == 0) return;
        current().moneyCorrection = correction;
        dirty = true;
    }

    public void activeMillis(long millis) {
        if (!connected || millis <= 0) return;
        current().activeMillis = add(current().activeMillis, millis);
        dirty = true;
    }

    public Rates rates() {
        Window window = windows.get(currentServer);
        return window == null ? new Rates(0, 0, 0) : window.rates(clock.getAsLong());
    }

    public Rates rates(boolean activeTime) {
        if (!activeTime) return rates();
        MiningTempo tempo = tempos.get(currentServer);
        return tempo == null ? new Rates(0, 0, 0) : tempo.rates(clock.getAsLong());
    }

    public void clearRateMilestoneTimers() {
        Arrays.fill(rateMilestoneSince, Long.MIN_VALUE);
    }

    public void trackRateMilestones(long blocksPerHour, boolean active, LongPredicate notify) {
        if (!connected) return;

        var totals = current();
        long now = clock.getAsLong();
        // Flush an expired window before considering a later milestone. At the deadline itself it can still join.
        if (totals.pendingRateMilestone > 0 && now > rateNoticeDeadline(totals)) {
            sendRateMilestone(totals, notify);
        }
        if (active) {
            long reached = heldRateMilestone(blocksPerHour, totals.announcedRateMilestone, now);
            if (reached > totals.pendingRateMilestone) {
                if (totals.pendingRateMilestone == 0) totals.rateNoticeOpenedAt = now;
                totals.pendingRateMilestone = reached;
                totals.rateNoticeUpdatedAt = now;
            }
        } else {
            clearRateMilestoneTimers();
        }
        if (totals.pendingRateMilestone > 0 && now >= rateNoticeDeadline(totals)) {
            sendRateMilestone(totals, notify);
        }
    }

    private static long rateNoticeDeadline(Totals totals) {
        return Math.min(totals.rateNoticeUpdatedAt + RATE_NOTICE_WINDOW_MS,
                totals.rateNoticeOpenedAt + RATE_NOTICE_MAX_WAIT_MS);
    }

    private long heldRateMilestone(long blocksPerHour, long announced, long now) {
        long reached = 0;
        for (int i = 0; i < RATE_MILESTONES.length; i++) {
            long milestone = RATE_MILESTONES[i];
            if (milestone <= announced) continue;
            if (blocksPerHour < milestone) rateMilestoneSince[i] = Long.MIN_VALUE;
            else if (rateMilestoneSince[i] == Long.MIN_VALUE) rateMilestoneSince[i] = now;
            else if (now - rateMilestoneSince[i] >= RATE_HOLD_MS) reached = milestone;
        }
        return reached;
    }

    private void sendRateMilestone(Totals totals, LongPredicate notify) {
        long reached = totals.pendingRateMilestone;
        totals.pendingRateMilestone = 0;
        if (!notify.test(reached)) return;
        totals.announcedRateMilestone = reached;
        dirty = true;
        save();
    }

    public void tick() {
        if (dirty && clock.getAsLong() - lastSavedAt >= SAVE_INTERVAL_MS) save();
    }

    public void reset() {
        reset(current().lastDailyResetDay);
    }

    public boolean resetDaily(long day, boolean mining, boolean pets) {
        if (!connected || day <= current().lastDailyResetDay) return false;
        resetSelected(mining, pets);
        current().lastDailyResetDay = day; dirty = true; save();
        return mining || pets;
    }
    public void resetSelected(boolean mining, boolean pets) {
        long money = current().petMoney, shots = current().petShots;
        if (mining) {
            reset();
            if (!pets) { current().petMoney = money; current().petShots = shots; dirty = true; save(); }
        } else if (pets) resetPet();
    }
    public boolean resetDaily(long day, boolean selected) {
        return resetDaily(day, selected, selected);
    }

    public boolean resetDaily(long day) {
        return resetDaily(day, true, true);
    }

    public long lastDailyResetDay(String key) {
        var totals = servers.get(key);
        return totals == null ? Long.MIN_VALUE : totals.lastDailyResetDay;
    }

    private void reset(long lastDailyResetDay) {
        Totals cleared = new Totals();
        cleared.lifetimePetMoney = current().lifetimePetMoney;
        cleared.lifetimePetShots = current().lifetimePetShots;
        cleared.lastDailyResetDay = lastDailyResetDay;
        servers.put(currentServer, cleared);
        windows.remove(currentServer);
        tempos.remove(currentServer);
        clearRateMilestoneTimers();
        dirty = true;
        save();
    }

    public void save() {
        if (!dirty) return;
        long now = clock.getAsLong();
        MiningTempo currentTempo = connected ? tempos.get(currentServer) : null;
        if (currentTempo != null) currentTempo.advance(now);
        Properties values = new Properties();
        values.setProperty("lastServer", currentServer);
        for (var entry : servers.entrySet()) {
            if (entry.getKey().isEmpty()) continue;
            String prefix = "server." + Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(entry.getKey().getBytes(StandardCharsets.UTF_8)) + ".";
            Totals totals = entry.getValue();
            values.setProperty(prefix + "address", entry.getKey());
            values.setProperty(prefix + "blocks", Long.toString(totals.blocks));
            values.setProperty(prefix + "money", Long.toString(totals.money));
            values.setProperty(prefix + "moneyCorrection", totals.moneyCorrection.toString());
            values.setProperty(prefix + "shards", Long.toString(totals.shards));
            values.setProperty(prefix + "activeMillis", Long.toString(totals.activeMillis));
            values.setProperty(prefix + "petMoney", Long.toString(totals.petMoney));
            values.setProperty(prefix + "petShots", Long.toString(totals.petShots));
            values.setProperty(prefix + "lifetimePetMoney", Long.toString(totals.lifetimePetMoney));
            values.setProperty(prefix + "lifetimePetShots", Long.toString(totals.lifetimePetShots));
            if (totals.announcedRateMilestone > 0)
                values.setProperty(prefix + "announcedRateMilestone", Long.toString(totals.announcedRateMilestone));
            if (totals.lastMiningBlockAt > 0)
                values.setProperty(prefix + "lastMiningBlockAt", Long.toString(totals.lastMiningBlockAt));
            if (totals.lastDailyResetDay != Long.MIN_VALUE)
                values.setProperty(prefix + "dailyResetDay", Long.toString(totals.lastDailyResetDay));
            MiningTempo tempo = tempos.get(entry.getKey());
            String snapshot = tempo == null ? null : tempo.snapshot();
            if (snapshot != null) values.setProperty(prefix + "activeTempo", snapshot);
        }
        lastSavedAt = now;
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (OutputStream out = Files.newOutputStream(temporary)) {
                values.store(out, "EvoAssist mining statistics by server");
            }
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            dirty = false;
        } catch (IOException error) {
            reportError.accept(error);
        }
    }

    private void load() {
        if (!Files.isRegularFile(file)) return;
        Properties values = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            values.load(in);
            currentServer = values.getProperty("lastServer", "");
            for (String key : values.stringPropertyNames()) {
                if (!key.startsWith("server.") || !key.endsWith(".address")) continue;
                String prefix = key.substring(0, key.length() - "address".length());
                try {
                    Totals totals = new Totals();
                    totals.blocks = nonnegative(values, prefix + "blocks");
                    totals.money = nonnegative(values, prefix + "money");
                    totals.moneyCorrection = new BigDecimal(values.getProperty(prefix + "moneyCorrection", "0"));
                    totals.shards = nonnegative(values, prefix + "shards");
                    totals.activeMillis = nonnegative(values, prefix + "activeMillis");
                    totals.petMoney = nonnegative(values, prefix + "petMoney");
                    totals.petShots = nonnegative(values, prefix + "petShots");
                    totals.lifetimePetMoney = values.containsKey(prefix + "lifetimePetMoney") ? nonnegative(values, prefix + "lifetimePetMoney") : totals.petMoney;
                    totals.lifetimePetShots = values.containsKey(prefix + "lifetimePetShots") ? nonnegative(values, prefix + "lifetimePetShots") : totals.petShots;
                    totals.announcedRateMilestone = nonnegative(values, prefix + "announcedRateMilestone");
                    totals.lastMiningBlockAt = nonnegative(values, prefix + "lastMiningBlockAt");
                    totals.lastDailyResetDay = DailyStatisticsReset.savedDay(values.getProperty(prefix + "dailyResetDay"));
                    String server = values.getProperty(key);
                    servers.put(server, totals);
                    MiningTempo tempo = MiningTempo.restore(values.getProperty(prefix + "activeTempo"));
                    if (tempo != null) tempos.put(server, tempo);
                } catch (NumberFormatException error) {
                    reportError.accept(error);
                }
            }
        } catch (IOException error) {
            reportError.accept(error);
        }
    }

    private static long nonnegative(Properties values, String key) {
        return Math.max(0, Long.parseLong(values.getProperty(key, "0")));
    }

    private static long add(long total, long amount) {
        return amount > Long.MAX_VALUE - total ? Long.MAX_VALUE : total + amount;
    }

    private static long perHour(long amount, long elapsed) {
        return (long) Math.floor(amount * (3_600_000.0 / elapsed));
    }
}
