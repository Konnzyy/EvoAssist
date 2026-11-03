package com.konzy.evo_assist.client.features.chat;

public final class ChatGradientChecks {
    private static int checks;
    private static final int START = 0xFF0000, END = 0x0000FF;
    private static final String SERVER = "neo.diamondworld.gg";
    private static final String CODE = "[#FF0000-#0000FF]";
    private static void check(boolean value, String message) {
        checks++; if (!value) throw new AssertionError(message);
    }
    private static String decorate(String message) { return ChatGradient.decorate(message, SERVER, true, true, true, true, true, START, END); }
    public static void main(String[] args) {
        check(decorate("Привет!").equals(CODE + "Привет!"), "Regular message");
        check(decorate("!Hello").equals("!" + CODE + "Hello"), "Global channel marker remains first");
        check(decorate("! Hello").equals("!" + CODE + " Hello"), "Original spacing is preserved");
        check(decorate("  hello").equals("  " + CODE + "hello"), "Leading whitespace does not move channel checks");
        for (String message : new String[] {"", " ", "!", "!   ", "/ea", "  /chatcolor &a",  "!@clan", "!!announcement", "#hand", "#рука", "!#hand", "! #РУКА",
                "Selling #hand", "[#123456-#abcdef] hello", "![#123456-#abcdef] hello",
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
                    String result = ChatGradient.decorate(message, SERVER, true, true, true, clan, trade, START, END);
                    check(result.equals(channelEnabled ? channel + CODE + "hello" : message),
                            "Independent channel toggles: " + channel + "/" + clan + "/" + trade);
                    check(ChatGradient.decorate(message, SERVER, false, true, true, clan, trade, START, END).equals(message),
                            "Master toggle overrides channel toggles");
                    String manual = channel + "[#123456-#654321]hello";
                    check(ChatGradient.decorate(manual, SERVER, true, true, true, clan, trade, START, END).equals(manual),
                            "Channel toggle never modifies manually entered gradients");
                }
            }
        }
        check(decorate("#hand 1234").equals("#hand " + CODE + "1234"), "Gradient follows leading item tag");
        check(decorate("$Продаю #hand пишите в ЛС").equals("$Продаю #hand " + CODE + "пишите в ЛС"),
                "Trade message preserves item tag and colors the suffix");
        check(decorate("!#hand и #рука  пример").equals("!#hand и #рука  " + CODE + "пример"),
                "Gradient follows the last item tag and preserves spacing");
        for (String message : new String[] {"$Продаю #hand", "#hand   ", "#hand " + CODE + "1234",
                "@§6Повелитель бурана §fвозродится через §630 сек.", "\"§8[§e#3§8] §e49%"}) {
            check(decorate(message).equals(message), "Preserve item-only, manual gradient or styled clan message");
        }
        String longItem = "$#hand " + "x".repeat(ChatGradient.MAX_LENGTH - CODE.length());
        check(decorate(longItem).equals(longItem), "Item suffix gradient respects packet limit");
        for (String notice : new String[] {"Безумныи алхимик [140] will respawn in 30 sec.",
                "Дух леса [310] has respawned", "Дух леса [310] возродится через 30 сек.",
                "Дух леса [310] возродился", "[#3] Дух леса [310]: 50% (15248❤)",
                "[#2] Бафомет [375] [Прок]: 19% (5776❤)", "[#2] Всадник [220] [Cursed]: 1% (152❤) [2/2]"}) {
            for (String marker : new String[] {"@", "\""}) {
                check(decorate(marker + notice).equals(marker + notice), "Preserve clan boss notice");
            }
        }
        for (String notice : new String[] {"&8[&e#3&8] &6Королева пиглинов &8[&b390&8]&8: &e85% &8(&c55648❤&8)",
                "&6Дух леса &8[&6310&8] &fwill respawn in &630 sec."}) {
            for (String marker : new String[] {"@", "\""}) {
                String outgoing = marker + notice;
                check(decorate(outgoing).equals(outgoing), "Preserve EvoPlus notice with outgoing ampersand codes");
            }
        }
        check(decorate("@&aПривет").equals("@" + CODE + "&aПривет"),
                "Ampersand codes alone do not classify ordinary clan messages as boss notices");
        check(decorate("@Дух леса [310] уже здесь?").equals("@" + CODE + "Дух леса [310] уже здесь?"),
                "Ordinary clan messages about bosses still receive gradients");
        check(decorate("!Дух леса [310] has respawned").equals("!" + CODE + "Дух леса [310] has respawned"),
                "Boss notice exception applies only to clan chat");
        check(ChatGradient.decorate("Hello", SERVER, true, false, true, true, true, START, END).equals("Hello"),
                "Local chat can be disabled");
        check(ChatGradient.decorate("!Hello", SERVER, true, false, true, true, true, START, END).equals("!" + CODE + "Hello"),
                "Global chat remains enabled when local chat is disabled");
        check(ChatGradient.decorate("!Hello", SERVER, true, true, false, true, true, START, END).equals("!Hello"),
                "Global chat can be disabled");
        check(ChatGradient.decorate("Hello", SERVER, true, true, false, true, true, START, END).equals(CODE + "Hello"),
                "Local chat remains enabled when global chat is disabled");
        check(decorate(null) == null, "Null is unchanged");
        check(decorate(decorate("!Hello")).equals(decorate("!Hello")), "Repeated processing is idempotent");
        check(decorate("#handbook text").equals(CODE + "#handbook text"), "Item tag requires a token boundary");
        check(ChatGradient.decorate("hello", SERVER, false, true, true, true, true, START, END).equals("hello"), "Disabled mode is transparent");
        for (String address : new String[] {"mc.diamondworld.ru", "diamondworld.pro", "NEO.DIAMONDWORLD.GG:25565"})
            check(!ChatGradient.decorate("hello", address, true, true, true, true, true, START, END).equals("hello"), "Supported host: " + address);
        for (String address : new String[] {"play.example.com", "diamondworld.gg.example.com", "notdiamondworld.gg", "", "singleplayer:test"})
            check(ChatGradient.decorate("hello", address, true, true, true, true, true, START, END).equals("hello"), "Unrelated server untouched: " + address);
        check(ChatGradient.decorate("hello", null, true, true, true, true, true, START, END).equals("hello"), "No server is transparent");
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
