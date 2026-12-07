package com.konzy.evo_assist.client.features.mine.blockPH;

import java.util.ArrayDeque;

// Rolling earnings on an active-time. Idle fading never discards that history.
final class MiningTempo {
    private static final long WINDOW = 900_000, TAIL = 5_000, RECOVERY = 5_000, BUCKET = 1000;
    private record Sample(long at, long blocks, long money, long shards) {}
    private final ArrayDeque<Sample> samples = new ArrayDeque<>();
    private long active, updated, lastBreak;
    private boolean started, awaitingBreak;
    private long recoveryStarted;
    private double recoveryFrom = 1;

    void advance(long now) {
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
        if (awaitingBreak && blocks > 0) {
            awaitingBreak = false;
            recoveryFrom = 0;
            recoveryStarted = now;
        }
        if (!awaitingBreak && (!started || blocks > 0)) { started = true; lastBreak = now; }
        long bucket = active / BUCKET * BUCKET;
        Sample previous = samples.peekLast();
        if (previous != null && previous.at == bucket) {
            samples.removeLast();
            blocks = add(previous.blocks, blocks); money = add(previous.money, money); shards = add(previous.shards, shards);
        }
        samples.addLast(new Sample(bucket, blocks, money, shards));
    }

    MiningStatistics.Rates rates(long now) {
        if (awaitingBreak) return new MiningStatistics.Rates(0, 0, 0);
        advance(now);
        long blocks = 0, money = 0, shards = 0;
        for (Sample sample : samples) {
            blocks = add(blocks, sample.blocks); money = add(money, sample.money); shards = add(shards, sample.shards);
        }
        double scale = 3_600_000.0 / Math.clamp(active, BUCKET, WINDOW) * displayFactor(now);
        return new MiningStatistics.Rates((long) (blocks * scale), (long) (money * scale), (long) (shards * scale));
    }

    void reconcileBlocks(long now, long missing) {
        if (awaitingBreak) return;
        advance(now);
        Sample sample = samples.pollLast();
        if (sample != null) {
            samples.addLast(new Sample(sample.at, add(sample.blocks, missing), sample.money, sample.shards));
        }
    }

    String snapshot() {
        if (samples.isEmpty()) return null;
        // Rebase the active timeline while retaining its position within the current second.
        long offset = Math.max(0, active / BUCKET * BUCKET - WINDOW);
        var encoded = new StringBuilder().append(active - offset);
        for (Sample sample : samples) {
            encoded.append(';').append(sample.at - offset)
                    .append(',').append(sample.blocks).append(',').append(sample.money).append(',').append(sample.shards);
        }
        return encoded.toString();
    }

    static MiningTempo restore(String snapshot) {
        if (snapshot == null) return null;
        String[] rows = snapshot.split(";", -1);
        if (rows.length < 2 || rows.length > WINDOW / BUCKET + 1) return null;
        var tempo = new MiningTempo();
        try {
            tempo.active = Long.parseLong(rows[0]);
            if (tempo.active < 0 || tempo.active >= WINDOW + BUCKET) return null;
            long previous = -1;
            for (int i = 1; i < rows.length; i++) {
                String[] values = rows[i].split(",", -1);
                if (values.length != 4) return null;
                long at = Long.parseLong(values[0]);
                long blocks = Long.parseLong(values[1]);
                long money = Long.parseLong(values[2]);
                long shards = Long.parseLong(values[3]);
                if (at <= previous || at % BUCKET != 0 || at > tempo.active || at <= tempo.active - WINDOW
                        || blocks < 0 || money < 0 || shards < 0) return null;
                tempo.samples.addLast(new Sample(at, blocks, money, shards));
                previous = at;
            }
        } catch (NumberFormatException invalid) {
            return null;
        }
        tempo.awaitingBreak = true;
        return tempo;
    }

    private double displayFactor(long now) {
        double fade = Math.clamp(1.0 - Math.max(0, now - lastBreak - TAIL) / (double) WINDOW, 0, 1);
        double progress = Math.clamp((now - recoveryStarted) / (double) RECOVERY, 0, 1);
        return fade * (recoveryFrom + (1 - recoveryFrom) * progress);
    }

    private static long add(long a, long b) { return b > Long.MAX_VALUE - a ? Long.MAX_VALUE : a + b; }
}
