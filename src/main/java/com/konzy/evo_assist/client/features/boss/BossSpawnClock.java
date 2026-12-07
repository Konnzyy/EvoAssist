package com.konzy.evo_assist.client.features.boss;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;

public final class BossSpawnClock {
    private static final Pattern SERVER = Pattern.compile("^Босс ([^\\r\\n]+) появился\\.$");
    private static final Pattern EVO = Pattern.compile("^\\[EvoPlus] ([^\\r\\n]+?) \\[[0-9]+] (?:возродился|has respawned)\\.?$");
    private record Key(String scope, String name) {}
    private static final class Spawn {
        final long at;
        final java.util.Set<String> defeated = new java.util.HashSet<>();
        Spawn(long at) { this.at = at; }
    }
    private final Map<Key, Spawn> starts = new LinkedHashMap<>();

    public static String parse(String text) {
        text = ChatFormatting.stripFormatting(text).strip();
        var match = SERVER.matcher(text);
        if (match.matches()) return match.group(1);
        match = EVO.matcher(text);
        return match.matches() ? match.group(1) : null;
    }

    public boolean observe(String scope, String origin, String text, long now) {
        String name = parse(text);
        if (name == null || scope == null || origin == null || origin.isBlank()) return false;
        var key = new Key(scope, BossHealthTracker.normalized(name));
        Spawn previous = starts.get(key);
        if (previous != null && now >= previous.at && now - previous.at <= TimeUnit.SECONDS.toNanos(10)) return false;
        starts.put(key, new Spawn(now));
        if (starts.size() > 256) starts.remove(starts.keySet().iterator().next());
        return true;
    }

    public long startedAt(String scope, String origin, String name, long now) {
        Spawn spawn = starts.get(new Key(scope, BossHealthTracker.normalized(name)));
        // Without an announcement, the health bar remains the starting point.
        return spawn != null && spawn.at <= now && now - spawn.at <= TimeUnit.MINUTES.toNanos(30) && !spawn.defeated.contains(origin)
                ? spawn.at + TimeUnit.SECONDS.toNanos(4) : now;
    }

    public void defeated(String scope, String origin, String name) {
        Spawn spawn = starts.get(new Key(scope, BossHealthTracker.normalized(name)));
        if (spawn != null && origin != null) spawn.defeated.add(origin);
    }

    public void clear() { starts.clear(); }
}
