package com.konzy.evo_assist.client.features.mine.blockPH;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;

public final class MiningTempoChecks {
    private static int checks;
    private static void check(boolean value, String message) {
        checks++; if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        Path file = Files.createTempFile(Files.createDirectories(Path.of(args[0])), "tempo-", ".properties");
        AtomicLong now = new AtomicLong();
        var stats = new MiningStatistics(file, error -> { throw new AssertionError(error); }, now::get);
        stats.connect("a");
        for (int i = 0; i <= 900; i++) {
            now.set(i * 1000L); stats.record(5, 50, 1);
        }
        var steady = stats.rates(true);
        check(steady.blocks() == 18000 && steady.money() == 180000 && steady.shards() == 3600, "Steady active window");
        now.set(905000 + 450000);
        var half = stats.rates(true);
        check(half.blocks() > 8800 && half.blocks() < 9100, "Idle display fades gradually without an instant drop");
        now.set(905000 + 900000);
        check(stats.rates(true).blocks() == 0 && stats.rates(true).money() == 0, "Idle display reaches zero");
        stats.record(5, 50, 1);
        var resumed = stats.rates(true);
        check(resumed.blocks() == 0 && resumed.money() == 0 && resumed.shards() == 0,
                "Resuming from zero does not instantly show the preserved pace");
        now.addAndGet(2500);
        var recovering = stats.rates(true);
        check(recovering.blocks() > 8700 && recovering.blocks() < 9100
                && recovering.money() > 87000 && recovering.money() < 91000
                && recovering.shards() > 1740 && recovering.shards() < 1820,
                "All three displayed rates recover halfway after 2.5 seconds");
        check(stats.rates(true).equals(recovering), "Repeated reads do not advance the recovery clock");
        now.addAndGet(2500);
        check(stats.rates(true).blocks() > 17500, "Five-second recovery restores the preserved pace");
        check(stats.rates().blocks() == 20, "Wall-clock mode still includes the entire pause");
        check(stats.current().blocks == 4510, "Neither rate mode changes totals");
        long start = now.get();
        for (int i = 1; i <= 901; i++) { now.set(start + i * 1000L); stats.record(10, 200, 2); }
        var faster = stats.rates(true);
        check(faster.blocks() == 36000 && faster.money() == 720000 && faster.shards() == 7200, "Fifteen active minutes replace the old pace");
        stats.connect("b");
        check(stats.rates(true).blocks() == 0, "Active histories are isolated by server");
        stats.connect("a");
        check(stats.rates(true).blocks() == faster.blocks(), "Returning restores the server history");
        stats.reset();
        check(stats.rates(true).blocks() == 0 && stats.rates().blocks() == 0, "Reset clears both histories");
        stats.record(0, 100, 2);
        check(stats.rates(true).money() > 0, "Reward before block confirmation is not lost");
        stats.save();
        var loaded = new MiningStatistics(file, error -> { throw new AssertionError(error); }, now::get);
        check(loaded.current().money == 100 && loaded.rates(true).money() == 0, "Restart preserves totals without inventing a recent pace");
        var partial = new MiningTempo();
        for (int i = 0; i <= 900; i++) partial.record(i * 1000L, 5, 50, 1);
        long resumeAt = 905000 + 450000;
        var faded = partial.rates(resumeAt);
        partial.record(resumeAt, 5, 50, 1);
        var resumedPartial = partial.rates(resumeAt);
        check(Math.abs(resumedPartial.blocks() - faded.blocks()) < 30,
                "Partial fading resumes from the current display instead of jumping to full pace");
        partial.record(resumeAt + 1000, 5, 50, 1);
        check(partial.rates(resumeAt + 2500).blocks() > resumedPartial.blocks(),
                "Continued mining does not restart the five-second recovery");
        var recoveredPartial = partial.rates(resumeAt + 5000);
        check(recoveredPartial.blocks() > 17500,
                "Partial recovery reaches the full pace after five seconds");
        check(partial.rates(resumeAt + 10000).blocks() < recoveredPartial.blocks(),
                "Idle fading continues after recovery");
        Files.delete(file);
        System.out.println("Mining tempo checks passed: " + checks);
    }
}
