package com.konzy.evo_assist.client.features.mine;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.config.ConfigMining;
import com.konzy.evo_assist.client.features.mine.blockPH.ConfirmedBlockRewards;
import com.konzy.evo_assist.client.features.mine.blockPH.MiningStatistics;
import com.konzy.evo_assist.client.features.mine.blockPH.ServerConfirmedBlockBreaks;
import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

public final class MiningTracker {
    private static final long ACTIVE_TAIL_NANOS = TimeUnit.MILLISECONDS.toNanos(MiningStatistics.ACTIVE_TAIL_MS);
    private static final long BOMB_SHARD_WINDOW_NANOS = TimeUnit.SECONDS.toNanos(1);
    private final MiningStatistics statistics;
    private final ServerConfirmedBlockBreaks breaks;
    private final ConfirmedBlockRewards rewards;
    private long lastBreak = Long.MIN_VALUE;
    private long lastBombMessage = Long.MIN_VALUE;
    private long lastTick = System.nanoTime();
    private long lastRateRefresh;
    private ConfigMining.RateMode milestoneRateMode;
    private Long serverBlockBase;
    private long localBlockBase;
    private long latestServerBlocks;
    private BigDecimal serverShaftBase;
    private BigDecimal lastServerShaftMoney;
    private BigDecimal shaftCorrectionBase;
    private long localShaftBase;
    public long totalBrokenBlocks, uptime, totalMoney, totalShards;
    public long BlocksPerHour, MoneyPerHour, ShardsPerHour;

    public MiningTracker(MiningStatistics statistics) {
        this.statistics = statistics;
        breaks = new ServerConfirmedBlockBreaks(() -> {
            long now = System.nanoTime();
            if (lastBreak != Long.MIN_VALUE && now - lastBreak > ACTIVE_TAIL_NANOS) {
                statistics.clearRateMilestoneTimers();
            }
            lastBreak = now;
            statistics.record(1, 0, 0);
            MiningGoals.getInstance().blockBroken();
            refresh();
        });
        rewards = new ConfirmedBlockRewards(amount -> {
            if (ConfigMining.includes(IncomeSource.BLOCKS)) credit(amount, 0);
        });
        refresh();
    }

    public static MiningTracker getInstance() { return EvoAssistClient.mining; }
    public boolean isConnected() { return statistics.isConnected(); }
    public void connect(String address) { stopActivity(); clearServerBaseline(); statistics.connect(address); refresh(); }
    public void disconnect() { stopActivity(); statistics.disconnect(); refresh(); }
    public void reset() { stopActivity(); clearServerBaseline(); statistics.reset(); refresh(); }
    public void resetSelected(boolean mining, boolean pets) {
        statistics.resetSelected(mining, pets);
        if (mining) { stopActivity(); clearServerBaseline(); }
        refresh();
    }
    public boolean resetDaily(long day, boolean mining, boolean pets) {
        if (!statistics.resetDaily(day, mining, pets)) return false;
        if (mining) { stopActivity(); clearServerBaseline(); }
        refresh(); return true;
    }
    public boolean resetDaily(long day, boolean selected) {
        if (!selected) return statistics.resetDaily(day, false);
        return resetDaily(day);
    }
    public void resetLifetimePet() { statistics.resetLifetimePet(); }
    public boolean hasLifetimePet() { return petStatistics().lifetimePetMoney != 0 || petStatistics().lifetimePetShots != 0; }
    public boolean resetDaily(long day) {
        if (!statistics.resetDaily(day)) return false;
        stopActivity();
        clearServerBaseline();
        refresh();
        return true;
    }

    public long lastDailyResetDay(String key) { return statistics.lastDailyResetDay(key); }

    public MiningStatistics.Totals petStatistics() { return statistics.current(); }
    public boolean hasPetStatistics() { return statistics.hasPetStatistics(); }
    public void resetPetStatistics() {
        statistics.resetPet();
    }

    private void stopActivity() {
        breaks.clear();
        lastBreak = Long.MIN_VALUE;
        lastBombMessage = Long.MIN_VALUE;
        lastTick = System.nanoTime();
    }

    public boolean hasStatistics() {
        return totalBrokenBlocks != 0 || uptime != 0 || totalMoney != 0 || totalShards != 0
                || accumulatedMoney().signum() > 0 || hasPetStatistics();
    }

    public BigDecimal accumulatedMoney() {
        var totals = statistics.current();
        var local = BigDecimal.valueOf(totals.money);
        return ConfigMining.includesAllIncomeSources() ? local.add(totals.moneyCorrection).max(BigDecimal.ZERO) : local;
    }

    private void clearServerBaseline() {
        serverBlockBase = null;
        serverShaftBase = null;
    }

    public void reconcile(Long serverBlocks, BigDecimal serverShaftMoney) {
        if (!statistics.isConnected()) return;
        if (serverBlocks != null) {
            long local = statistics.current().blocks;
            if (serverBlockBase == null || serverBlocks < latestServerBlocks) {
                serverBlockBase = serverBlocks;
                localBlockBase = local;
            } else {
                long missing = (serverBlocks - serverBlockBase) - (local - localBlockBase);
                statistics.reconcileBlocks(missing);
            }
            latestServerBlocks = serverBlocks;
        }
        reconcileShaftMoney(serverShaftMoney);
        refresh();
    }

    private void reconcileShaftMoney(BigDecimal serverMoney) {
        if (!ConfigMining.includesAllIncomeSources()) {
            serverShaftBase = null;
            return;
        }
        if (serverMoney == null) return;
        var totals = statistics.current();
        if (serverShaftBase == null || serverMoney.compareTo(lastServerShaftMoney) < 0) {
            serverShaftBase = serverMoney;
            localShaftBase = totals.money;
            shaftCorrectionBase = totals.moneyCorrection;
        } else {
            // Replace the provisional income for this interval without touching the local rate history.
            var localDelta = BigDecimal.valueOf(totals.money - localShaftBase);
            var serverDelta = serverMoney.subtract(serverShaftBase);
            statistics.reconcileMoney(shaftCorrectionBase.add(serverDelta).subtract(localDelta));
        }
        lastServerShaftMoney = serverMoney;
    }

    public void localBlockBreak(BlockPos pos) {
        if (statistics.isConnected()) breaks.localBreak(pos);
    }

    public void serverBlockUpdate(BlockPos pos, BlockState state) {
        if (statistics.isConnected()) breaks.serverUpdate(pos, state.isAir());
    }

    public void updateActionBar(Component message) {
        if (statistics.isConnected()) rewards.actionBar(message.getString());
    }

    /** Returns true when this system chat line was counted as a mining shard drop. */
    public boolean message(String line) {
        if (!statistics.isConnected() || line.isBlank()) return false;
        long now = System.nanoTime();
        long bombMessage = lastBombMessage;
        boolean afterBomb = bombMessage != Long.MIN_VALUE && now - bombMessage <= BOMB_SHARD_WINDOW_NANOS;
        lastBombMessage = Long.MIN_VALUE;
        if (afterBomb) {
            long shards = MiningIncomeParser.bombShards(line);
            if (shards > 0) {
                credit(0, shards);
                return true;
            }
        }
        MiningIncomeParser.petShot(line).ifPresent(shot -> statistics.petShot(shot.money()));
        var parsed = MiningIncomeParser.parse(line);
        if (parsed.isEmpty()) return false;
        var income = parsed.get();
        if (income.source() == IncomeSource.BOMBS) lastBombMessage = now;
        if (income.money() > 0 && ConfigMining.includes(income.source())) credit(income.money(), 0);
        if (income.shards() > 0) {
            // Individual shard drops may precede the bomb bonus within the same window.
            if (afterBomb) lastBombMessage = bombMessage;
            credit(0, income.shards());
            return true;
        }
        return false;
    }

    private void credit(long money, long shards) {
        if (money > 0 && !ConfigMining.includesAllIncomeSources()) serverShaftBase = null;
        statistics.record(0, money, shards);
        if (money > 0) MiningGoals.getInstance().moneyEarned(money);
        if (shards > 0) MiningGoals.getInstance().shardsEarned(shards);
        refresh();
    }

    public void tick() {
        if (!ConfigMining.includesAllIncomeSources()) serverShaftBase = null;
        long now = System.nanoTime();
        breaks.expirePending();
        if (statistics.isConnected() && lastBreak != Long.MIN_VALUE) {
            long end = Math.min(now, lastBreak + ACTIVE_TAIL_NANOS);
            long millis = Math.max(0, end - lastTick) / 1_000_000;
            if (millis > 0) {
                statistics.activeMillis(millis);
                MiningGoals.getInstance().activeMillis(millis);
            }
        }
        lastTick = now;
        statistics.tick();
        if (now - lastRateRefresh >= 1_000_000_000L) {
            lastRateRefresh = now;
            refresh();
            if (milestoneRateMode != ConfigMining.rateMode) {
                milestoneRateMode = ConfigMining.rateMode;
                statistics.clearRateMilestoneTimers();
            }
            boolean active = lastBreak != Long.MIN_VALUE && now - lastBreak <= ACTIVE_TAIL_NANOS;
            statistics.trackRateMilestones(BlocksPerHour, active, EvoPlusIntegration::notifyMiningRateMilestone);
        }
    }

    private void refresh() {
        var totals = statistics.current();
        totalBrokenBlocks = totals.blocks;
        totalMoney = totals.money;
        totalShards = totals.shards;
        uptime = totals.activeMillis;
        var rates = statistics.rates(ConfigMining.rateMode == ConfigMining.RateMode.ACTIVE);
        BlocksPerHour = rates.blocks();
        MoneyPerHour = rates.money();
        ShardsPerHour = rates.shards();
    }
}
