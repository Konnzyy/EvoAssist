package com.konzy.evo_assist.client.config;

import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
import java.util.Locale;
import java.util.List;
import java.util.Arrays;
import java.util.stream.Stream;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigOption;

@Category("Chat")
public final class ConfigChat {
    public enum Color {
        BLACK(0x000000, '0'), DARK_BLUE(0x0000AA, '1'), DARK_GREEN(0x00AA00, '2'),
        DARK_AQUA(0x00AAAA, '3'), DARK_RED(0xAA0000, '4'), DARK_PURPLE(0xAA00AA, '5'),
        GOLD(0xFFAA00, '6'), GRAY(0xAAAAAA, '7'), DARK_GRAY(0x555555, '8'),
        BLUE(0x5555FF, '9'), GREEN(0x55FF55, 'a'), AQUA(0x55FFFF, 'b'),
        RED(0xFF5555, 'c'), LIGHT_PURPLE(0xFF55FF, 'd'), YELLOW(0xFFFF55, 'e'),
        WHITE(0xFFFFFF, 'f'), CUSTOM(-1, ' ');
        public final int rgb;
        public final char code;
        Color(int rgb, char code) { this.rgb = rgb; this.code = code; }
        public String label() { return "evoassist.chat.color." + name().toLowerCase(Locale.ROOT); }
    }
    @ConfigEntry(id = "color") public static int rgb = 0xFFFFFF;
    @ConfigEntry(id = "preset") public static Color preset = Color.WHITE;
    @ConfigEntry(id = "bold") public static boolean bold;
    @ConfigOption.Hidden
    @ConfigEntry(id = "italic") public static boolean italic;
    @ConfigEntry(id = "underlined") public static boolean underlined;
    @ConfigOption.Hidden
    @ConfigEntry(id = "strikethrough") public static boolean strikethrough;

    @ConfigEntry(id = "gradientEnabled") public static boolean gradientEnabled = false;
    @ConfigEntry(id = "gradientLocal") public static boolean gradientLocal = true;
    @ConfigEntry(id = "gradientGlobal") public static boolean gradientGlobal = true;
    @ConfigEntry(id = "gradientClan") public static boolean gradientClan = true;
    @ConfigEntry(id = "gradientTrade") public static boolean gradientTrade = true;
    @ConfigEntry(id = "gradientStart") public static int gradientStart = 0xFF5555;
    @ConfigEntry(id = "gradientEnd") public static int gradientEnd = 0x5555FF;

    @ConfigOption.Hidden
    @ConfigEntry(id = "recentColors") public static String recentColors = "";
    @ConfigOption.Hidden
    @ConfigEntry(id = "recentGradients") public static String recentGradients = "";

    private static final Pattern HEX = Pattern.compile("#[0-9A-F]{6}");
    private static final Pattern GRADIENT = Pattern.compile("#[0-9A-F]{6}-#[0-9A-F]{6}");
    private static final int HISTORY_LIMIT = 5;

    private ConfigChat() {}

    public static String hex(int color) {
        return String.format(Locale.ROOT, "#%06X", color & 0xFFFFFF);
    }

    public static String gradientHex(int start, int end) {
        return hex(start) + "-" + hex(end);
    }

    public static void randomColor() {
        customColor(randomVisibleRgb());
    }

    public static void randomGradient() {
        gradientStart = randomVisibleRgb();
        gradientEnd = randomVisibleRgb();
    }

    private static int randomVisibleRgb() {
        var random = ThreadLocalRandom.current();
        int color;
        do {
            color = random.nextInt(0x1000000);
        } while (!visibleRandomColor(color));
        return color;
    }

    static boolean visibleRandomColor(int color) {
        int red = (color >>> 16) & 255;
        int green = (color >>> 8) & 255;
        int blue = color & 255;
        // Weighted brightness on the 0–255 scale. A low floor keeps saturated dark colors.
        int minimumBrightness = 55;
        return 299 * red * red + 587 * green * green + 114 * blue * blue
                >= 1000 * minimumBrightness * minimumBrightness;
    }

    private static void customColor(int color) {
        rgb = color;
        preset = Color.CUSTOM;
    }

    public static List<String> recentColors() {
        return history(recentColors, HEX);
    }

    public static List<String> recentGradients() {
        return history(recentGradients, GRADIENT);
    }

    public static void selectRecentColor(String value) {
        if (HEX.matcher(value).matches()) customColor(Integer.parseInt(value.substring(1), 16));
    }

    public static void selectRecentGradient(String value) {
        if (!GRADIENT.matcher(value).matches()) return;
        gradientStart = Integer.parseInt(value.substring(1, 7), 16);
        gradientEnd = Integer.parseInt(value.substring(9), 16);
    }

    public static void rememberAppliedColor() {
        if (usesHex()) recentColors = remember(recentColors(), hex(rgb));
    }

    public static boolean rememberGradient(String value) {
        if (!GRADIENT.matcher(value).matches()) return false;
        String updated = remember(recentGradients(), value);
        if (updated.equals(recentGradients)) return false;
        recentGradients = updated;
        return true;
    }

    private static List<String> history(String saved, Pattern format) {
        if (saved == null || saved.isBlank()) return List.of();
        return Arrays.stream(saved.split(",")).map(String::strip).map(value -> value.toUpperCase(Locale.ROOT))
                .filter(value -> format.matcher(value).matches()).distinct().limit(HISTORY_LIMIT).toList();
    }

    private static String remember(List<String> history, String value) {
        return String.join(",", Stream.concat(Stream.of(value), history.stream().filter(old -> !old.equals(value)))
                .limit(HISTORY_LIMIT).toList());
    }
    public static List<Color> standardColors() {
        return Arrays.stream(Color.values()).filter(color -> color != Color.CUSTOM).toList();
    }
    public static boolean normalize() {
        boolean changed = italic || strikethrough;
        italic = false;
        strikethrough = false;
        return changed;
    }
    public static void choose(Color color) {
        preset = color;
        if (color != Color.CUSTOM) rgb = color.rgb;
    }
    public static void color(int argb) {
        rgb = argb & 0xFFFFFF;
        preset = Color.CUSTOM;
        for (Color color : Color.values()) if (color.rgb == rgb) { preset = color; break; }
    }
    public static String styles(char prefix) {
        return (bold ? "" + prefix + 'l' : "") + (underlined ? "" + prefix + 'n' : "");
    }
    private static boolean usesHex() {
        return preset == null || preset == Color.CUSTOM || preset.rgb != (rgb & 0xFFFFFF);
    }

    public static String command() {
        String color = usesHex() ? hex(rgb) : "&" + preset.code;
        return "chatcolor " + color + styles('&');
    }
}
