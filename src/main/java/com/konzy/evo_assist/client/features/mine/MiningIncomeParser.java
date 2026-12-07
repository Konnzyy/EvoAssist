package com.konzy.evo_assist.client.features.mine;

import com.konzy.evo_assist.client.util.NumberFormats;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

public final class MiningIncomeParser {
    public record Income(IncomeSource source, long money, long shards) {}
    public record PetShot(long money) {}
    private record Rule(IncomeSource source, Pattern message) {}
    private static final List<Rule> RULES = List.of(
            rule(IncomeSource.PETS, "^Вы сломали всю шахту(?:\\s|[!:.]|$)"),
            rule(IncomeSource.BARRELS, "^(?:Фиолетовая|Красная) бочка(?:\\s|[!:.]|$)"),
            rule(IncomeSource.BOMBS, "^Вы взорвали(?:\\s|[!:.]|$)"),
            rule(IncomeSource.RUNES, "^(?:Руна(?:\\s|[!:.]|$)|Вы сломали.*руны)"),
            rule(IncomeSource.MULTITOOL, "^(?:Сокрушающий меч разрубил|Залп стрел|Пожиратель блоков прокатился|Ч[её]рная дыра поглотила)"),
            rule(IncomeSource.WANDS, "^Вы сломали(?:\\s|[!:.]|$)")
    );
    private static final String VALUE = "\\d+(?:[.,]\\d+)?[KMBTQ]?";
    private static final Pattern PET_SHOT_RU = Pattern.compile(
            "^Вы сломали всю шахту \\(\\d+ блоков\\) с помощью питомца!\\s*\\(\\+(" + VALUE + ")\\$\\)[.!]?$");
    private static final Pattern PET_SHOT_EN = Pattern.compile(
            "^You destroyed a mine completely \\(\\d+ blocks\\) using your pet!\\s*\\(\\+\\$(" + VALUE + ")\\)[.!]?$");
    private static final String PAYOUT = "\\s*\\(\\+\\$(" + VALUE + ")\\)[.!]?$";
    private static final List<Rule> ENGLISH_RULES = List.of(
            rule(IncomeSource.PETS, "^You destroyed a mine completely \\(\\d+ blocks\\) using your pet!" + PAYOUT),
            rule(IncomeSource.BARRELS, "^(?:Red|Purple) Barrel!" + PAYOUT),
            rule(IncomeSource.BOMBS, "^You blew up \\d+ blocks with (?:an? )?(?:[A-Za-z]+ )*Bomb!" + PAYOUT),
            rule(IncomeSource.RUNES, "^The Miner Rune was activated, earning you \\$(" + VALUE + ")!$"),
            // Provisional Destroyer wording; confirm against a live EU server message.
            rule(IncomeSource.RUNES, "^You broke(?: down)? \\d+ blocks (?:using|with) (?:the )?Destroyer Rune!" + PAYOUT),
            rule(IncomeSource.MULTITOOL, "^(?:Volley of Arrows destroyed|Block Devourer rolled through) \\d+ blocks, yielding \\$(" + VALUE + ")!$"),
            // Names are confirmed; the verbs are provisional. Require the exact payout structure.
            rule(IncomeSource.MULTITOOL, "^(?:Sword of Destruction|Black Hole) [A-Za-z]+(?: [A-Za-z]+)* \\d+ blocks, yielding \\$(" + VALUE + ")!$"),
            rule(IncomeSource.WANDS, "^You broke down \\d+ blocks with the Miner Staff!" + PAYOUT)
    );
    private static final Pattern SHARDS = Pattern.compile(
            "^(?:Вы нашли шард|You have found a Shard)!?(?:\\s*[xх×]?\\s*(\\d+))?\\s*[.!]?$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern BOMB_SHARDS = Pattern.compile("^\\+\\s*(\\d+(?: \\d{3})*)\\s*\\uE365$");
    private static final Pattern AMOUNT = Pattern.compile("(?<![\\d.,])\\d+(?:[.,]\\d+)?[KMBTQ](?![\\p{L}\\d.,])|(?<![\\d.,])\\d+(?:[.,]\\d+)?(?=\\s*(?:\\$|\uE135))", Pattern.CASE_INSENSITIVE);
    private MiningIncomeParser() {}

    public static Optional<PetShot> petShot(String raw) {
        String text = clean(raw);
        for (var pattern : List.of(PET_SHOT_RU, PET_SHOT_EN)) {
            var match = pattern.matcher(text);
            if (match.matches()) return Optional.of(new PetShot(NumberFormats.parseReward(match.group(1))));
        }
        return Optional.empty();
    }

    private static Rule rule(IncomeSource source, String expression) {
        return new Rule(source, Pattern.compile(expression));
    }

    public static Optional<Income> parse(String raw) {
        String text = clean(raw);
        var shard = SHARDS.matcher(text);
        if (shard.matches()) {
            try {
                long count = shard.group(1) == null ? 1 : Long.parseLong(shard.group(1));
                return count > 0 ? Optional.of(new Income(IncomeSource.BLOCKS, 0, count)) : Optional.empty();
            } catch (NumberFormatException invalid) { return Optional.empty(); }
        }
        for (Rule rule : ENGLISH_RULES) {
            var match = rule.message().matcher(text);
            if (!match.matches()) continue;
            long money = NumberFormats.parseReward(match.group(1));
            return money > 0 ? Optional.of(new Income(rule.source(), money, 0)) : Optional.empty();
        }
        for (Rule rule : RULES) {
            if (!rule.message().matcher(text).find()) continue;
            var amount = AMOUNT.matcher(text);
            if (!amount.find()) return Optional.empty();
            long money = NumberFormats.parseReward(amount.group());
            return money > 0 ? Optional.of(new Income(rule.source(), money, 0)) : Optional.empty();
        }
        return Optional.empty();
    }

    static long bombShards(String raw) {
        var match = BOMB_SHARDS.matcher(clean(raw));
        if (!match.matches()) return 0;
        try {
            return Long.parseLong(match.group(1).replace(" ", ""));
        } catch (NumberFormatException invalid) {
            return 0;
        }
    }

    private static String clean(String raw) {
        return raw.replaceAll("§.", "").replace('\u00a0', ' ').replace('\u202f', ' ').strip();
    }
}
