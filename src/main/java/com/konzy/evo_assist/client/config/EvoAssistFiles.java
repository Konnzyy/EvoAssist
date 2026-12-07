package com.konzy.evo_assist.client.config;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;

public final class EvoAssistFiles {
    public static final String SETTINGS_ID = "evoassist/evoassist";
    public static final String MINING = "evoassist_mining.properties";
    public static final String REWARDS = "evoassist_rewards.properties";
    public static final String BOSS_KILLS = "evoassist_boss_kills.json";
    public static final String MINING_GOALS = "evoassist_mining_goals.properties";
    public static final String ADDITIONAL_GOALS = "evoassist_additional_goals.properties";
    public static final String FISHING_GOALS = "evoassist_fishing_goals.properties";
    public static final String HUNTING_GOALS = "evoassist_hunting_goals.properties";
    public static final String DAILY_CREDITS = "evoassist_daily_credits.properties";
    public static final String CLAN_PRAYER = "evoassist_clan_prayer.properties";
    private static final String FOLDER = "evoassist";
    private static final String JSON = "evoassist.json";
    private static final String JSONC = "evoassist.jsonc";

    private EvoAssistFiles() {}

    public static Path resolve(String file) {
        return FabricLoader.getInstance().getConfigDir().resolve(FOLDER).resolve(file);
    }

    public static void migrate(Path root) throws IOException {
        Path folder = Files.createDirectories(root.resolve(FOLDER));
        moveIfMissing(folder.resolve("evoassist_boss_kills_test.json"), folder.resolve(BOSS_KILLS));
        // Resourceful Config used to prefer a legacy .json over .jsonc when both existed.
        if (!exists(folder.resolve(JSON)) && !exists(folder.resolve(JSONC))) {
            Path legacy = exists(root.resolve(JSON)) ? root.resolve(JSON) : root.resolve(JSONC);
            moveIfMissing(legacy, folder.resolve(JSONC));
        }
        for (String file : List.of(MINING, REWARDS, MINING_GOALS, ADDITIONAL_GOALS, FISHING_GOALS, HUNTING_GOALS)) {
            moveIfMissing(root.resolve(file), folder.resolve(file));
        }
    }

    private static void moveIfMissing(Path source, Path target) throws IOException {
        if (exists(target) || !exists(source)) return;
        if (!Files.isRegularFile(source)) throw new IOException("Expected a regular EvoAssist file: " + source);
        try {
            Files.move(source, target);
        } catch (FileAlreadyExistsException ignored) {
            // A destination created during migration takes precedence as well.
        }
    }

    private static boolean exists(Path path) {
        return Files.exists(path, LinkOption.NOFOLLOW_LINKS);
    }
}
