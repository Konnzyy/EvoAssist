package com.konzy.evo_assist.client.features.fishing;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import net.minecraft.client.Minecraft;

public enum FishingWarp {
    OVERWORLD("fish"),
    AZURE_POND("azurepond"), CITY_CANALS("fish_2"), SWAMP("swamp"), AMBER_GROT("ambergrot"),
    NETHER("fish_nether"),
    END("fish_end");

    public static final String CHAT_ACTION = "eafishwarp";
    private final String destination;

    FishingWarp(String destination) {
        this.destination = destination;
    }

    public String destination() { return destination; }
    public String command() { return "warp " + destination; }

    public static FishingWarp forSpot(String id) {
        return switch (id) {
            case "bay" -> OVERWORLD;
            case "azurepond" -> AZURE_POND;
            case "citycanal" -> CITY_CANALS;
            case "swamp" -> SWAMP;
            case "ambergrot" -> AMBER_GROT;
            case "basalt", "netherval", "magma" -> NETHER;
            case "endwharf", "silence", "crystal" -> END;
            default -> null;
        };
    }

    public boolean teleport() {
        var client = Minecraft.getInstance();
        if (client == null || client.player == null || client.getConnection() == null) return false;
        EvoAssistClient.refreshStatisticsScope();
        var scope = EvoAssistClient.statisticsScope();
        if (scope == null || !StatisticsScope.isModeKey(scope.key())) return false;
        client.getConnection().sendCommand(command());
        return true;
    }
}
