package com.konzy.evo_assist.client.config;

import com.teamresourceful.resourcefulconfig.api.annotations.Category;
import com.teamresourceful.resourcefulconfig.api.annotations.ConfigEntry;
import java.util.Locale;
import java.util.List;
import java.util.Arrays;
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

    private ConfigChat() {}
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
    public static String command() {
        String color = preset != null && preset != Color.CUSTOM && preset.rgb == (rgb & 0xFFFFFF)
                ? "&" + preset.code : String.format(Locale.ROOT, "#%06X", rgb & 0xFFFFFF);
        return "chatcolor " + color + styles('&');
    }
}
