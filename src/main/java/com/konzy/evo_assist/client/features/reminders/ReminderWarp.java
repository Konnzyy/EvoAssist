package com.konzy.evo_assist.client.features.reminders;

import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.features.chat.ChatGradient;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import ru.dargen.evoplus.api.EvoPlusApi;

public enum ReminderWarp {
    SPAWN("spawn", "evoassist.ui.rouletteReminder.warp"),
    HUB("hub", "evoassist.ui.dailyCredits.warp"),
    CLAN_BASE("c base", "evoassist.ui.clanPrayer.warp");

    public static final String CHAT_ACTION = "eareminderwarp";
    private final String command;
    private final String hoverKey;

    ReminderWarp(String command, String hoverKey) {
        this.command = command;
        this.hoverKey = hoverKey;
    }

    public String command() { return command; }
    public String destination() { return name().toLowerCase(Locale.ROOT); }
    public String hoverKey() { return hoverKey; }

    static boolean isHub(String origin) {
        return origin != null && origin.toUpperCase(Locale.ROOT).startsWith("HUB-");
    }

    public boolean teleport() {
        var client = Minecraft.getInstance();
        if (client == null || client.player == null || client.getConnection() == null) return false;
        var server = client.getCurrentServer();
        if (server == null || !ChatGradient.supportedServer(server.ip)) return false;
        if (this != HUB) {
            EvoAssistClient.refreshStatisticsScope();
            var scope = EvoAssistClient.statisticsScope();
            if (scope == null || !StatisticsScope.isModeKey(scope.key())) return false;
        } else {
            var backend = EvoPlusApi.getServer();
            String origin = backend == null ? null : backend.getOriginId();
            if (isHub(origin)) return true;
        }
        client.getConnection().sendCommand(command);
        return true;
    }
}
