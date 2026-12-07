package com.konzy.evo_assist.client.features.rewards;

import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class DungeonCompletions {
    public enum Dungeon {
        PYRAMID("pyramid", "пирамида", 120),
        CATACOMBS("catacombs", "катакомбы", 200),
        FOREST("forest", "дремучий лес", 280),
        NETHER_DEPTHS("nether_depths", "адские недра", 380);

        private final String id;
        private final String serverName;
        private final int level;

        Dungeon(String id, String serverName, int level) {
            this.id = id;
            this.serverName = serverName;
            this.level = level;
        }

        public String id() { return id; }
        public int level() { return level; }

        private static Dungeon fromServerName(String name) {
            String normalized = name.strip().toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("\\s+", " ");
            for (var dungeon : values()) {
                if (dungeon.serverName.equals(normalized)) return dungeon;
            }
            return null;
        }
    }

    private static final long EXPERIENCE_WINDOW = TimeUnit.SECONDS.toNanos(5);
    private static final int IGNORE_CASE = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;
    private static final Pattern NAMED_SUCCESS = Pattern.compile("^Поздравляем! Вы прошли данж (.+?) за .+!$", IGNORE_CASE);
    private static final Pattern EXPERIENCE = Pattern.compile("^(?:\\[Клан]\\s*)?\\+\\s*\\d+ опыта данжа (.+)$", IGNORE_CASE);
    private static final Pattern RUN_BOUNDARY = Pattern.compile(
            "^(?:(?:\\[Клан]\\s*)?Игрок \\S+ открыл данж .+|(?:Все игроки умерли,|Игроков в данже не осталось:) данж был заверш[её]н[.!]?)$",
            IGNORE_CASE);
    private Dungeon pendingDungeon;
    private long experienceAt;

    Dungeon observe(String raw, long now) {
        String line = raw.replaceAll("§.", "").replace('\u00a0', ' ').replace('\u202f', ' ').strip();
        var named = NAMED_SUCCESS.matcher(line);
        if (named.matches()) {
            clear();
            return Dungeon.fromServerName(named.group(1));
        }
        if (line.equalsIgnoreCase("Вы успешно прошли данж!")) {
            Dungeon result = now - experienceAt <= EXPERIENCE_WINDOW ? pendingDungeon : null;
            clear();
            return result;
        }
        var experience = EXPERIENCE.matcher(line);
        if (experience.matches()) {
            pendingDungeon = Dungeon.fromServerName(experience.group(1));
            experienceAt = now;
        } else if (RUN_BOUNDARY.matcher(line).matches()) {
            clear();
        }
        return null;
    }

    void clear() { pendingDungeon = null; }
}
