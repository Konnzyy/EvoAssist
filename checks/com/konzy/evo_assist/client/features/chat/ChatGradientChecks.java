package com.konzy.evo_assist.client.features.chat;

public final class ChatGradientChecks {
    private static int checks;
    private static final int START = 0xFF0000, END = 0x0000FF;
    private static final String SERVER = "neo.diamondworld.gg";
    private static final String CODE = "[#FF0000-#0000FF]";
    private static void check(boolean value, String message) {
        checks++; if (!value) throw new AssertionError(message);
    }
    private static String decorate(String message) { return ChatGradient.decorate(message, SERVER, true, true, true, START, END); }
    public static void main(String[] args) {
        check(decorate("Привет!").equals(CODE + "Привет!"), "Regular message");
        check(decorate("!Hello").equals("!" + CODE + "Hello"), "Global channel marker remains first");
        check(decorate("! Hello").equals("!" + CODE + " Hello"), "Original spacing is preserved");
        check(decorate("  hello").equals("  " + CODE + "hello"), "Leading whitespace does not move channel checks");
        for (String message : new String[] {"", " ", "!", "!   ", "/ea", "  /chatcolor &a",  "!@clan", "!!announcement", "#hand", "#рука", "!#hand", "! #РУКА",
                "Selling #hand now", "[#123456-#abcdef] hello", "![#123456-#abcdef] hello",
                "! [#123456-#abcdef-#987654] hello"})
            check(decorate(message).equals(message), "Preserve server syntax: " + message);
        for (String channel : new String[] {"@", "\"", "$", ";", "!"}) {
            String message = channel + "Сообщение";
            check(decorate(message).equals(channel + CODE + "Сообщение"), "Gradient follows channel: " + channel);
            check(decorate(decorate(message)).equals(decorate(message)), "Channel gradient is not duplicated: " + channel);
            for (String body : new String[] {"", "   ", "#hand", " #рука", "[#123456-#abcdef]hello"}) {
                String original = channel + body;
                check(decorate(original).equals(original), "Empty, item and manual gradient channel messages are preserved");
            }
            String fitsChannel = channel + "x".repeat(ChatGradient.MAX_LENGTH - CODE.length() - channel.length());
            check(decorate(fitsChannel).length() == ChatGradient.MAX_LENGTH, "Channel exact length limit");
            check(decorate(fitsChannel + "x").equals(fitsChannel + "x"), "Channel overflow is not truncated");
        }
        for (boolean clan : new boolean[] {true, false}) {
            for (boolean trade : new boolean[] {true, false}) {
                for (String channel : new String[] {"", "!", "@", "\"", "$", ";"}) {
                    String message = channel + "hello";
                    boolean channelEnabled = channel.equals("@") || channel.equals("\"") ? clan
                            : channel.equals("$") || channel.equals(";") ? trade : true;
                    String result = ChatGradient.decorate(message, SERVER, true, clan, trade, START, END);
                    check(result.equals(channelEnabled ? channel + CODE + "hello" : message),
                            "Independent channel toggles: " + channel + "/" + clan + "/" + trade);
                    check(ChatGradient.decorate(message, SERVER, false, clan, trade, START, END).equals(message),
                            "Master toggle overrides channel toggles");
                    String manual = channel + "[#123456-#654321]hello";
                    check(ChatGradient.decorate(manual, SERVER, true, clan, trade, START, END).equals(manual),
                            "Channel toggle never modifies manually entered gradients");
                }
            }
        }
        check(decorate(null) == null, "Null is unchanged");
        check(decorate(decorate("!Hello")).equals(decorate("!Hello")), "Repeated processing is idempotent");
        check(decorate("#handbook text").equals(CODE + "#handbook text"), "Item tag requires a token boundary");
        check(ChatGradient.decorate("hello", SERVER, false, true, true, START, END).equals("hello"), "Disabled mode is transparent");
        for (String address : new String[] {"mc.diamondworld.ru", "diamondworld.pro", "NEO.DIAMONDWORLD.GG:25565"})
            check(!ChatGradient.decorate("hello", address, true, true, true, START, END).equals("hello"), "Supported host: " + address);
        for (String address : new String[] {"play.example.com", "diamondworld.gg.example.com", "notdiamondworld.gg", "", "singleplayer:test"})
            check(ChatGradient.decorate("hello", address, true, true, true, START, END).equals("hello"), "Unrelated server untouched: " + address);
        check(ChatGradient.decorate("hello", null, true, true, true, START, END).equals("hello"), "No server is transparent");
        String fits = "a".repeat(ChatGradient.MAX_LENGTH - CODE.length());
        check(decorate(fits).length() == ChatGradient.MAX_LENGTH && decorate(fits).endsWith(fits), "Exact packet-length boundary");
        String excessive = fits + "a";
        check(decorate(excessive).equals(excessive), "Never truncate text to fit a gradient");
        String global = "!" + fits;
        check(decorate(global).equals(global), "Channel marker counts towards the packet limit");
        String emoji = "a".repeat(fits.length() - 1) + "\uD83D\uDE00";
        check(decorate(emoji).equals(emoji), "No splitting of a surrogate pair at the limit");
        check(decorate("Привет \uD83D\uDE00").endsWith("Привет \uD83D\uDE00"), "Unicode body remains intact");
        check(ChatGradient.prefix(0x01020304, 0xFF000005).equals("[#020304-#000005]"), "Six-digit RGB without alpha");
        check(ChatGradient.colorAt(START, END, 0, 3) == 0xFFFF0000, "Preview begins with the first color");
        check(ChatGradient.colorAt(START, END, 2, 3) == 0xFF0000FF, "Preview ends with the last color");
        check(ChatGradient.colorAt(START, END, 1, 3) == 0xFF800080, "Preview interpolates RGB channels");
        check(ChatGradient.colorAt(0x123456, 0x123456, 8, 9) == 0xFF123456, "Identical colors give a solid preview");
        check(ChatGradient.colorAt(START, END, 0, 1) == 0xFFFF0000, "Single character needs no division");
        System.out.println("Chat gradient checks passed: " + checks);
    }
}
