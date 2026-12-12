package com.konzy.evo_assist.client.compat.evoplus.chat;

import com.konzy.evo_assist.client.config.ConfigChat;
import com.konzy.evo_assist.client.util.Texts;
import java.util.Locale;

final class ChatColorNames {
    private ChatColorNames() {}
    static String label(ConfigChat.Color color) {
        return color == ConfigChat.Color.CUSTOM
                ? Texts.tr(color.label()) + String.format(Locale.ROOT, " (#%06X)", ConfigChat.rgb & 0xFFFFFF)
                : "§" + color.code + "■§r " + Texts.tr(color.label()) + " (&" + color.code + ")";
    }
}
