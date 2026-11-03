package com.konzy.evo_assist.client.features.mine;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.ConfigMining;
import com.konzy.evo_assist.client.features.mine.blockPH.ConfirmedBlockRewards;
import com.konzy.evo_assist.client.features.mine.blockPH.MiningStatistics;
import com.konzy.evo_assist.client.features.mine.blockPH.ServerConfirmedBlockBreaks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;

public final class MiningTracker {
    private static final long ACTIVE_TAIL_NANOS = 5_000_000_000L;
    private final MiningStatistics statistics;
    private final ServerConfirmedBlockBreaks breaks;
    private final ConfirmedBlockRewards rewards;
    private long lastBreak = Long.MIN_VALUE;
    private long lastTick = System.nanoTime();
    private long lastRateRefresh;
    public long totalBrokenBlocks, uptime, totalMoney, totalShards;
    public long BlocksPerHour, MoneyPerHour, ShardsPerHour;

    public MiningTracker(MiningStatistics statistics) {
        this.statistics = statistics;
        breaks = new ServerConfirmedBlockBreaks(() -> {
            lastBreak = System.nanoTime();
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
    public void connect(String address) { stopActivity(); statistics.connect(address); refresh(); }
    public void disconnect() { stopActivity(); statistics.disconnect(); refresh(); }
    public void reset() { stopActivity(); statistics.reset(); refresh(); }

    private void stopActivity() {
        breaks.clear();
        lastBreak = Long.MIN_VALUE;
        lastTick = System.nanoTime();
    }

    public boolean hasStatistics() {
        return totalBrokenBlocks != 0 || uptime != 0 || totalMoney != 0 || totalShards != 0;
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

    public void message(Component message) {
        if (!statistics.isConnected()) return;
        for (String line : message.getString().split("\\R")) {
            MiningIncomeParser.parse(line).ifPresent(income -> {
                if (income.shards() > 0) credit(0, income.shards());
                if (income.money() > 0 && ConfigMining.includes(income.source())) credit(income.money(), 0);
            });
        }
    }

    private void credit(long money, long shards) {
        statistics.record(0, money, shards);
        if (money > 0) MiningGoals.getInstance().moneyEarned(money);
        if (shards > 0) MiningGoals.getInstance().shardsEarned(shards);
        refresh();
    }

    public void tick() {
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
