package com.konzy.evo_assist.client.features.mine.blockPH;

import java.util.ArrayDeque;

// Rolling earnings on an active-time. Idle fading never discards that history.
final class MiningTempo {
    private static final long WINDOW = 900_000, TAIL = 5_000, RECOVERY = 5_000;
    private record Sample(long at, long blocks, long money, long shards) {}
    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private long active, updated, lastBreak;
    private boolean started;
    private long recoveryStarted;
    private double recoveryFrom = 1;

    private void advance(long now) {
        if (!started) { updated = now; return; }
        long end = Math.min(now, lastBreak + TAIL);
        active += Math.max(0, end - updated);
        updated = now;
        while (!samples.isEmpty() && samples.peekFirst().at <= active - WINDOW) samples.removeFirst();
    }

    void record(long now, long blocks, long money, long shards) {
        advance(now);
        if (started && blocks > 0 && now - lastBreak > TAIL) {
            // Resume from the faded display, retaining the full active-time history.
            recoveryFrom = displayFactor(now);
            recoveryStarted = now;
        }
        if (!started || blocks > 0) { started = true; lastBreak = now; }
        long bucket = active / 1000 * 1000;
        Sample previous = samples.peekLast();
        if (previous != null && previous.at == bucket) {
            samples.removeLast();
            blocks = add(previous.blocks, blocks); money = add(previous.money, money); shards = add(previous.shards, shards);
        }
        samples.addLast(new Sample(bucket, blocks, money, shards));
    }

    MiningStatistics.Rates rates(long now) {
        advance(now);
        long blocks = 0, money = 0, shards = 0;
        for (Sample sample : samples) {
            blocks = add(blocks, sample.blocks); money = add(money, sample.money); shards = add(shards, sample.shards);
        }
        double scale = 3_600_000.0 / Math.clamp(active, 1000, WINDOW) * displayFactor(now);
        return new MiningStatistics.Rates((long) (blocks * scale), (long) (money * scale), (long) (shards * scale));
    }

    private double displayFactor(long now) {
        double fade = Math.clamp(1.0 - Math.max(0, now - lastBreak - TAIL) / (double) WINDOW, 0, 1);
        double progress = Math.clamp((now - recoveryStarted) / (double) RECOVERY, 0, 1);
        return fade * (recoveryFrom + (1 - recoveryFrom) * progress);
    }

    private static long add(long a, long b) { return b > Long.MAX_VALUE - a ? Long.MAX_VALUE : a + b; }
}
