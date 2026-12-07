package com.konzy.evo_assist.client.features.chat;

import java.util.Locale;
import java.util.regex.Pattern;

// DiamondWorld's inline gradient syntax, independent of /chatcolor.
public final class ChatGradient {
    public static final int MAX_LENGTH = 256;
    private static final Pattern EXISTING = Pattern.compile("\\[#[0-9a-f]{6}(?:-#[0-9a-f]{6})+\\]", Pattern.CASE_INSENSITIVE);
    private static final Pattern CHAT_TAG = Pattern.compile(
            "(?<!\\S)#(?:hand|рука)(?![\\p{L}\\p{N}_])|:[\\p{L}\\p{N}_+-]*\\p{L}[\\p{L}\\p{N}_+-]*:",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern FORMATTING = Pattern.compile("§[0-9a-fk-orx]", Pattern.CASE_INSENSITIVE);
    // EvoPlus sends its formatted notices with & codes instead of § codes.
    private static final Pattern EVOPLUS_FORMATTING = Pattern.compile("&[0-9a-fk-orx]", Pattern.CASE_INSENSITIVE);
    private static final String BOSS = "[^\\r\\n]+? \\[\\d+\\](?: \\[(?:Прок|Cursed)\\])?";
    private static final Pattern BOSS_RESPAWN = Pattern.compile(BOSS
            + " (?:will respawn in \\d+ sec|возродится через \\d+ сек|has respawned|возродился)\\.?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern BOSS_HEALTH = Pattern.compile("\\[#\\d+\\] " + BOSS
            + ": \\d{1,3}% \\(\\d+❤\\)(?: \\[\\d+/\\d+\\])?",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private ChatGradient() {}

    public static boolean supportedServer(String address) {
        String host = hostname(address);
        for (String domain : new String[] {"diamondworld.ru", "diamondworld.pro", "diamondworld.gg", "diamondworld.fun"})
            if (host.equals(domain) || host.endsWith("." + domain)) return true;
        return false;
    }

    public static String hostname(String address) {
        if (address == null) return "";
        String host = address.strip().toLowerCase(Locale.ROOT).split(":", 2)[0];
        return host.endsWith(".") ? host.substring(0, host.length() - 1) : host;
    }

    public static String prefix(int start, int end) {
        return String.format(Locale.ROOT, "[#%06X-#%06X]", start & 0xFFFFFF, end & 0xFFFFFF);
    }

    public static String decorate(String message, String address, boolean enabled, boolean local, boolean global, boolean clan, boolean trade, int start, int end) {
        if (!enabled || !supportedServer(address) || message == null || message.isBlank()) return message;
        String body = message.stripLeading();
        char channel = body.charAt(0);
        boolean channelEnabled = switch (channel) {
            case '!' -> global;
            case '@', '"' -> clan;
            case '$', ';' -> trade;
            default -> local;
        };
        if (!channelEnabled) return message;
        int offset = message.length() - body.length();
        if ("!@\"$;".indexOf(body.charAt(0)) >= 0) { offset++; body = body.substring(1); }
        String content = body.stripLeading();
        if (content.isEmpty() || "/@\"$;!".indexOf(content.charAt(0)) >= 0
                || EXISTING.matcher(content).lookingAt()) return message;
        if (channel == '@' || channel == '"') {
            if (FORMATTING.matcher(content).find()) return message;
            String plain = EVOPLUS_FORMATTING.matcher(content).replaceAll("").strip();
            if (BOSS_RESPAWN.matcher(plain).matches() || BOSS_HEALTH.matcher(plain).matches()) return message;
        }

        var tags = CHAT_TAG.matcher(content);
        int lastTagEnd = -1;
        while (tags.find()) lastTagEnd = tags.end();
        if (lastTagEnd >= 0) {
            if (lastTagEnd == content.length() || !Character.isWhitespace(content.charAt(lastTagEnd))
                    || EXISTING.matcher(content).find()) return message;
            String suffix = content.substring(lastTagEnd).stripLeading();
            if (suffix.isEmpty()) return message;
            offset = message.length() - suffix.length();
        }
        // Never truncate the player's text, including surrogate pairs at the packet limit.
        String code = prefix(start, end);
        if (message.length() + code.length() > MAX_LENGTH) return message;
        return message.substring(0, offset) + code + message.substring(offset);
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
