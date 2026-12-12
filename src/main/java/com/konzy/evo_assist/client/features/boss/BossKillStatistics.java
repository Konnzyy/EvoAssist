package com.konzy.evo_assist.client.features.boss;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;

public final class BossKillStatistics {
    private static final Gson JSON = new Gson();
    private static final long REWARD_WINDOW = TimeUnit.SECONDS.toNanos(3);
    private static final Comparator<Entry> BY_LEVEL = Comparator
            .comparingInt((Entry entry) -> entry.level() > 0 ? entry.level() : Integer.MAX_VALUE)
            .thenComparing(Entry::name, String.CASE_INSENSITIVE_ORDER);

    public record Entry(String name, int level, long wins, Boolean raid) {}
    private record SavedEntry(String scope, Entry entry, Long mythicRubies) {}

    private final Path file;
    private final Consumer<Exception> reportError;
    private final Map<String, Map<String, Entry>> scopes = new HashMap<>();
    private final Map<String, Long> rubies = new HashMap<>();
    private StatisticsScope rewardScope;
    private long rewardStartedAt;
    private boolean dirty;

    public BossKillStatistics(Path file, Consumer<Exception> reportError) {
        this.file = file;
        this.reportError = reportError;
        load();
    }

    public void record(StatisticsScope scope, String name, int level, Boolean raid) {
        if (scope == null || !StatisticsScope.isModeKey(scope.key())) return;
        String normalized = BossHealthTracker.normalized(name);
        if (normalized.isEmpty()) return;
        scopes.computeIfAbsent(scope.key(), ignored -> new HashMap<>()).compute(normalized, (key, previous) ->
                new Entry(name.strip(), level > 0 || previous == null ? level : previous.level(),
                        previous == null ? 1 : previous.wins() + 1,
                        raid != null || previous == null ? raid : previous.raid()));
        dirty = true;
        save();
    }

    public List<Entry> entries(StatisticsScope scope) {
        if (scope == null) return List.of();
        return scopes.getOrDefault(scope.key(), Map.of()).values().stream().sorted(BY_LEVEL).toList();
    }

    public boolean hasEntries(StatisticsScope scope) {
        return scope != null && (scopes.containsKey(scope.key()) || mythicRubies(scope) > 0);
    }

    public long mythicRubies(StatisticsScope scope) {
        return scope == null ? 0 : rubies.getOrDefault(scope.key(), 0L);
    }

    public void clearPendingReward() {
        rewardScope = null;
    }

    public int observeRubyRewards(StatisticsScope scope, String message, long now) {
        if (scope == null || !StatisticsScope.isModeKey(scope.key())) {
            clearPendingReward();
            return 0;
        }
        int received = 0;
        if (!scope.equals(rewardScope) || now - rewardStartedAt > REWARD_WINDOW) clearPendingReward();
        for (String raw : ChatFormatting.stripFormatting(message).split("\\R")) {
            String line = raw.strip();
            if (line.startsWith("Ваша награда за убийство босса")) {
                rewardScope = BossHealthTracker.parseRewardBoss(line) == null ? null : scope;
                rewardStartedAt = now;
            } else if (rewardScope != null && line.equals("+ Мифический рубин")) {
                clearPendingReward();
                received++;
                long count = mythicRubies(scope);
                if (count < Long.MAX_VALUE) {
                    rubies.put(scope.key(), count + 1);
                    dirty = true;
                    save();
                }
            } else if (!line.isEmpty() && !line.startsWith("+ ")
                    && !line.equals("Вы нашли коллекционный предмет!")
                    && !line.startsWith("На ваш счёт зачислено ")
                    && !line.equals("Задание DP выполнено!")) {
                clearPendingReward();
            }
        }
        return received;
    }

    public void reset(StatisticsScope scope) {
        if (!hasEntries(scope)) return;
        scopes.remove(scope.key());
        rubies.remove(scope.key());
        if (scope.equals(rewardScope)) clearPendingReward();
        dirty = true;
        save();
    }

    private void load() {
        if (!Files.isRegularFile(file)) return;
        try (var reader = Files.newBufferedReader(file)) {
            var entries = JSON.fromJson(reader, SavedEntry[].class);
            if (entries == null) return;
            for (var saved : entries) {
                if (saved == null || !StatisticsScope.isModeKey(saved.scope())) continue;
                if (saved.mythicRubies() != null && saved.mythicRubies() > 0) {
                    rubies.put(saved.scope(), saved.mythicRubies());
                }
                var entry = saved.entry();
                if (entry == null || entry.name() == null || entry.wins() <= 0 || entry.level() < 0) continue;
                String name = BossHealthTracker.normalized(entry.name());
                if (!name.isEmpty()) scopes.computeIfAbsent(saved.scope(), ignored -> new HashMap<>()).put(name, entry);
            }
        } catch (IOException | JsonParseException error) {
            reportError.accept(error);
        }
    }

    public void save() {
        if (!dirty) return;
        var entries = new ArrayList<SavedEntry>();
        scopes.forEach((scope, bosses) -> bosses.values().forEach(entry -> entries.add(new SavedEntry(scope, entry, null))));
        rubies.forEach((scope, count) -> entries.add(new SavedEntry(scope, null, count)));
        try {
            Files.createDirectories(file.getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (var writer = Files.newBufferedWriter(temporary)) {
                JSON.toJson(entries, writer);
            }
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            dirty = false;
        } catch (IOException | JsonParseException error) {
            reportError.accept(error);
        }
    }
}
