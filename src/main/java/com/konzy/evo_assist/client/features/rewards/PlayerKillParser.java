package com.konzy.evo_assist.client.features.rewards;

import java.util.Optional;
import java.util.regex.Pattern;

public final class PlayerKillParser {
    private static final Pattern KILL = Pattern.compile(
            "^Вы\\s+убили\\s+игрока\\s+([A-Za-z0-9_]{1,16})\\s+и\\s+получили\\s+"
                    + "\\d+(?:[ \\u00a0\\u202f]\\d{3})*(?:[.,]\\d+)?[KMBTQ]?\\s*\\$[.!]?$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern ENGLISH_KILL = Pattern.compile(
            "^You\\s+killed\\s+player\\s+([A-Za-z0-9_]{1,16})\\s+and\\s+gained\\s+\\$"
                    + "\\d+(?:[ \\u00a0\\u202f]\\d{3})*(?:[.,]\\d+)?[KMBTQ]?[.!]?$",
            Pattern.CASE_INSENSITIVE);
    private PlayerKillParser() {}

    public static Optional<String> parse(String line) {
        String clean = line.replaceAll("§.", "").replace('\u00a0', ' ').replace('\u202f', ' ').strip();
        var match = KILL.matcher(clean);
        if (match.matches()) return Optional.of(match.group(1));
        match = ENGLISH_KILL.matcher(clean);
        return match.matches() ? Optional.of(match.group(1)) : Optional.empty();
    }
}
