package com.konzy.evo_assist.client.features.boss;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class BossResultQueue {
    public enum Kind { PHASE, VICTORY, MEASUREMENT, AVERAGE }
    private static final long TIMEOUT = TimeUnit.SECONDS.toNanos(3);
    private static final Pattern PERCENT = Pattern.compile(
            "^(?:Вы нанесли урона больше, чем [0-9]+(?:[.,][0-9]+)?% игроков!"
                    + "|You dealt more damage than [0-9]+(?:[.,][0-9]+)?% of players!)$");
    private record Key(String context, String boss) {}
    private static final class Pending {
        final long started;
        final Map<Kind, Runnable> actions = new TreeMap<>();
        boolean ready;
        Pending(long started) { this.started = started; }
    }
    private final Map<Key, Pending> pending = new LinkedHashMap<>();
    private Key reward;

    public void expect(String context, String boss, long now) {
        reward = new Key(context, boss);
        pending.computeIfAbsent(reward, ignored -> new Pending(now));
    }

    public void add(String context, String boss, Kind kind, Runnable action, long now) {
        pending.computeIfAbsent(new Key(context, boss), ignored -> new Pending(now)).actions.putIfAbsent(kind, action);
    }

    public void observe(String context, String text) {
        if (reward == null || !reward.context().equals(context) || !PERCENT.matcher(text).matches()) return;
        var result = pending.get(reward);
        if (result != null) result.ready = true;
    }

    public void flush(long now) {
        var ready = new java.util.ArrayList<Pending>();
        pending.entrySet().removeIf(entry -> {
            var result = entry.getValue();
            if (!result.ready && now - result.started < TIMEOUT) return false;
            ready.add(result);
            return true;
        });
        for (var result : ready) result.actions.values().forEach(Runnable::run);
    }

    public void clear() { pending.clear(); reward = null; }
}
