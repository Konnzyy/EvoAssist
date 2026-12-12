package com.konzy.evo_assist.client.compat.evoplus.chat;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** Converts existing display formatting to styles before inserting text into local chat. */
public final class ChatComponents {
    private ChatComponents() {}

    public static MutableComponent styled(String text) {
        var result = Component.empty();
        Style style = Style.EMPTY.withColor(ChatFormatting.WHITE);
        int start = 0;
        for (int i = 0; i + 1 < text.length(); i++) {
            if (text.charAt(i) != '§') continue;
            ChatFormatting format = ChatFormatting.getByCode(text.charAt(i + 1));
            if (format == null) continue;
            if (i > start) result.append(Component.literal(text.substring(start, i)).setStyle(style));
            style = style.applyLegacyFormat(format);
            i++;
            start = i + 1;
        }
        if (start < text.length()) result.append(Component.literal(text.substring(start)).setStyle(style));
        return result;
    }
}
