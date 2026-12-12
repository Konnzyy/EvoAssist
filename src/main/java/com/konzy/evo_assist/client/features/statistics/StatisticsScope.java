package com.konzy.evo_assist.client.features.statistics;

import com.konzy.evo_assist.client.features.chat.ChatGradient;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public record StatisticsScope(String key, String server, String mode) {
    public static final String PRISON_EVO_KEY = "diamondworld/prisonevo-1";
    public static final String PRISON_EVO_FAST_KEY = "diamondworld/prisonevo-2";
    public static final String PRISON_EVO_NAME = "PrisonEvo";
    public static final String PRISON_EVO_FAST_NAME = "PrisonEvo Fast";
    private static final Pattern PRISON_EVO = Pattern.compile("PRISONEVO-([12])-(\\d+)");
    private static final Pattern PACKET_MODE = Pattern.compile("PRISONEVO-?([12])", Pattern.CASE_INSENSITIVE);
    private static final Pattern MODE_KEY = Pattern.compile("diamondworld/(?:[a-z0-9.:-]+/)?prisonevo-[12]");

    public static StatisticsScope resolve(String address, String originId) {
        if (address == null || address.isBlank()) return null;
        String host = address.strip().toLowerCase(Locale.ROOT);
        if (host.endsWith(":25565")) host = host.substring(0, host.length() - 6);
        if (!ChatGradient.supportedServer(host)) return new StatisticsScope(host, address, "");
        String domain = ChatGradient.hostname(host);
        String firstLabel = domain.split("\\.", 2)[0];
        int portStart = host.indexOf(':');
        String group = portStart < 0 ? domain : domain + host.substring(portStart);
        if (!firstLabel.startsWith("test")) {
            if (domain.equals("diamondworld.pro") || domain.endsWith(".diamondworld.pro")
                    || domain.equals("diamondworld.fun") || domain.endsWith(".diamondworld.fun")) group = "cis";
            if (domain.equals("diamondworld.gg") || domain.endsWith(".diamondworld.gg")) group = "eu";
        }
        if (originId == null) return null;
        var match = PRISON_EVO.matcher(originId.strip().toUpperCase(Locale.ROOT));
        if (!match.matches()) return null;
        // Region keys deliberately differ from the pre-beta.4 shared records.
        return prisonEvo("diamondworld/" + group + "/", match.group(1).equals("2"));
    }

    public static String spawnNumber(String originId) {
        if (originId == null) return null;
        var match = PRISON_EVO.matcher(originId.strip().toUpperCase(Locale.ROOT));
        return match.matches() ? match.group(2) : null;
    }

    public static boolean isModeKey(String key) {
        return key != null && MODE_KEY.matcher(key).matches();
    }

    public static String packetOrigin(String mode, int spawn) {
        var match = PACKET_MODE.matcher(mode.strip());
        return spawn >= 0 && match.matches() ? "PRISONEVO-" + match.group(1) + "-" + spawn : null;
    }

    public boolean isFastMode() { return key.endsWith("/prisonevo-2"); }

    public List<StatisticsScope> modesInGroup() {
        if (!isModeKey(key)) return List.of();
        String group = key.substring(0, key.lastIndexOf('/') + 1);
        return List.of(prisonEvo(group, false), prisonEvo(group, true));
    }

    public static String previousSharedKey(String key) {
        if (!isModeKey(key) || !(key.startsWith("diamondworld/cis/") || key.startsWith("diamondworld/eu/"))) return "";
        return key.endsWith("-2") ? PRISON_EVO_FAST_KEY : PRISON_EVO_KEY;
    }

    private static StatisticsScope prisonEvo(String group, boolean fast) {
        return new StatisticsScope(group + (fast ? "prisonevo-2" : "prisonevo-1"),
                "DiamondWorld", fast ? PRISON_EVO_FAST_NAME : PRISON_EVO_NAME);
    }
}
