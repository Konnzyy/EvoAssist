package com.konzy.evo_assist.client.config;

public final class ChatAppearanceChecks {
    private static int checks;
    private static void check(boolean value, String message) {
        checks++; if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) {
        for (var color : ConfigChat.Color.values()) {
            if (color == ConfigChat.Color.CUSTOM) continue;
            ConfigChat.choose(color);
            check(ConfigChat.command().equals("chatcolor &" + color.code), "Minecraft code " + color);
            check(ConfigChat.rgb == color.rgb, "Preset RGB " + color);
            ConfigChat.color(0xFF000000 | color.rgb);
            check(ConfigChat.preset == color, "RGB recognizes standard color " + color);
        }
        ConfigChat.color(0x12345678);
        check(ConfigChat.rgb == 0x345678 && ConfigChat.preset == ConfigChat.Color.CUSTOM, "Alpha discarded");
        check(ConfigChat.command().equals("chatcolor #345678"), "RGB is padded to six HEX digits");
        ConfigChat.choose(ConfigChat.Color.CUSTOM);
        check(ConfigChat.rgb == 0x345678, "Choosing custom preserves the current shade");
        ConfigChat.bold = ConfigChat.italic = ConfigChat.underlined = ConfigChat.strikethrough = true;
        check(ConfigChat.command().equals("chatcolor #345678&l&n"), "Combined styles follow custom color");
        check(ConfigChat.styles('§').equals("§l§n"), "Preview uses the same style order");
        ConfigChat.choose(ConfigChat.Color.GREEN);
        check(ConfigChat.command().equals("chatcolor &a&l&n"), "Combined styles follow standard code");
        check(ConfigChat.normalize() && !ConfigChat.italic && !ConfigChat.strikethrough,
                "Previously saved forbidden styles are cleared");
        check(!ConfigChat.normalize(), "Migration is idempotent");
        check(ConfigChat.standardColors().size() == 16 && !ConfigChat.standardColors().contains(ConfigChat.Color.CUSTOM),
                "Popup contains exactly sixteen standard colors");
        ConfigChat.bold = ConfigChat.italic = ConfigChat.underlined = ConfigChat.strikethrough = false;
        ConfigChat.color(0x000001);
        check(ConfigChat.command().equals("chatcolor #000001"), "Leading HEX zeroes and disabling all styles");
        System.out.println("Chat appearance checks passed: " + checks);
    }
}
