package com.konzy.evo_assist.client.compat.evoplus.boss;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.ConfigBosses;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import net.minecraft.client.Minecraft;

public final class BossClanMessages {
    private static boolean sending;

    private BossClanMessages() {}

    public static boolean isSending() { return sending; }

    public static void send(String formatted) {
        send(formatted, ConfigBosses.healthClanChat);
    }

    public static void sendBattle(String formatted) { send(formatted, ConfigBosses.killClanChat); }

    private static void send(String formatted, boolean enabled) {
        if (!enabled) return;
        var client = Minecraft.getInstance();
        var scope = EvoAssistClient.statisticsScope();
        if (client == null || client.player == null || client.getConnection() == null
                || scope == null || !StatisticsScope.isModeKey(scope.key())) return;
        String message = "@" + formatted.replace('§', '&');
        if (message.length() > 256 || message.indexOf('\n') >= 0 || message.indexOf('\r') >= 0) return;
        // The client-thread send passes through Fabric's outgoing chat event.
        // Preserve this message's explicit colors instead of adding our gradient.
        sending = true;
        try { client.getConnection().sendChat(message); }
        finally { sending = false; }
    }
}
