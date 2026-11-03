package com.konzy.evo_assist.client.features.chat;

import java.util.Locale;
import java.util.regex.Pattern;

// DiamondWorld's inline gradient syntax, independent of /chatcolor.
public final class ChatGradient {
    public static final int MAX_LENGTH = 256;
    private static final Pattern EXISTING = Pattern.compile("^\\[#[0-9a-f]{6}(?:-#[0-9a-f]{6})+\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern ITEM = Pattern.compile("(?<!\\S)#(?:hand|рука)(?![\\p{L}\\p{N}_])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private ChatGradient() {}

    public static boolean supportedServer(String address) {
        if (address == null) return false;
        String host = address.strip().toLowerCase(Locale.ROOT).split(":", 2)[0];
        for (String domain : new String[] {"diamondworld.ru", "diamondworld.pro", "diamondworld.gg"})
            if (host.equals(domain) || host.endsWith("." + domain)) return true;
        return false;
    }

    public static String prefix(int start, int end) {
        return String.format(Locale.ROOT, "[#%06X-#%06X]", start & 0xFFFFFF, end & 0xFFFFFF);
    }

    public static String decorate(String message, String address, boolean enabled, boolean clan, boolean trade, int start, int end) {
        if (!enabled || !supportedServer(address) || message == null || message.isBlank()) return message;
        String body = message.stripLeading();
        char channel = body.charAt(0);
        if ((!clan && (channel == '@' || channel == '"'))
                || (!trade && (channel == '$' || channel == ';'))) return message;
        int offset = message.length() - body.length();
        if ("!@\"$;".indexOf(body.charAt(0)) >= 0) { offset++; body = body.substring(1); }
        String content = body.stripLeading();
        if (content.isEmpty() || "/@\"$;!".indexOf(content.charAt(0)) >= 0
                || EXISTING.matcher(content).find() || ITEM.matcher(content).find()) return message;
        // Never truncate the player's text, including surrogate pairs at the packet limit.
        String code = prefix(start, end);
        if (message.length() + code.length() > MAX_LENGTH) return message;
        return message.substring(0, offset) + code + body;
    }

    //RGB interpolation for the local preview.
    public static int colorAt(int start, int end, int index, int count) {
        double position = count <= 1 ? 0 : Math.clamp(index / (double) (count - 1), 0, 1);
        int color = 0xFF000000;
        for (int shift : new int[] {16, 8, 0}) {
            int from = (start >>> shift) & 255, to = (end >>> shift) & 255;
            color |= (int) Math.round(from + (to - from) * position) << shift;
        }
        return color;
    }
}
