package com.konzy.evo_assist.client.features.mine;

import com.konzy.evo_assist.client.util.NumberFormats;

public final class MiningIncomeChecks {
    private static int checks;
    private static void check(boolean value) { checks++; if (!value) throw new AssertionError("Income regression " + checks); }
    private static void income(String message, IncomeSource source, long amount) {
        var parsed = MiningIncomeParser.parse(message).orElseThrow(() -> new AssertionError(message));
        check(parsed.source() == source && parsed.money() == amount && parsed.shards() == 0);
    }
    public static void main(String[] args) {
        check(MiningIncomeParser.parse("Вы сломали всю шахту и получили 2.50B$").orElseThrow().source() == IncomeSource.PETS);
        check(MiningIncomeParser.parse("Вы сломали 500 блоков посохом и получили 1.00M$").orElseThrow().source() == IncomeSource.WANDS);
        check(MiningIncomeParser.parse("Вы сломали 500 блоков с помощью руны и получили 1M$").orElseThrow().source() == IncomeSource.RUNES);
        check(MiningIncomeParser.parse("Фиолетовая бочка: +2,5B").orElseThrow().money() == 2_500_000_000L);
        check(MiningIncomeParser.parse("Фиолетовая бочка: +500$").orElseThrow().money() == 500);
        check(MiningIncomeParser.parse("§7Вы нашли шард! x5").orElseThrow().shards() == 5);
        check(MiningIncomeParser.parse("Вы нашли шард!").orElseThrow().shards() == 1);
        check(MiningIncomeParser.parse("Игрок: Фиолетовая бочка: +1B").isEmpty());
        check(MiningIncomeParser.parse("Вы нашли шард! x999999999999999999999999").isEmpty());
        income("You destroyed a mine completely (8396 blocks) using your pet! (+$41.41B)", IncomeSource.PETS, 41_410_000_000L);
        income("§eYou destroyed a mine completely (8187 blocks) using your pet! (+$46.1B)", IncomeSource.PETS, 46_100_000_000L);
        income("Red Barrel! (+$50.9B)", IncomeSource.BARRELS, 50_900_000_000L);
        income("Purple Barrel! (+$50.9B)", IncomeSource.BARRELS, 50_900_000_000L);
        income("You blew up 882 blocks with an Elite Bomb! (+$1.2B)", IncomeSource.BOMBS, 1_200_000_000L);
        income("You blew up 299 blocks with a Magic Bomb! (+$248.15M)", IncomeSource.BOMBS, 248_150_000L);
        income("You blew up 440 blocks with a Demolition Bomb! (+$474.45M)", IncomeSource.BOMBS, 474_450_000L);
        income("You broke down 882 blocks with the Miner Staff! (+$10.01B)", IncomeSource.WANDS, 10_010_000_000L);
        income("The Miner Rune was activated, earning you $83.08M!", IncomeSource.RUNES, 83_080_000L);
        income("The Miner Rune was activated, earning you $500!", IncomeSource.RUNES, 500);
        income("Volley of Arrows destroyed 698 blocks, yielding $3.98B!", IncomeSource.MULTITOOL, 3_980_000_000L);
        income("Block Devourer rolled through 336 blocks, yielding $6.4B!", IncomeSource.MULTITOOL, 6_400_000_000L);
        // Assumed formats deliberately kept here so they can be replaced once confirmed.
        income("Sword of Destruction destroyed 882 blocks, yielding $10.01B!", IncomeSource.MULTITOOL, 10_010_000_000L);
        income("Sword of Destruction slashed through 882 blocks, yielding $10.01B!", IncomeSource.MULTITOOL, 10_010_000_000L);
        income("Black Hole absorbed 440 blocks, yielding $6.4B!", IncomeSource.MULTITOOL, 6_400_000_000L);
        income("Black Hole consumed 440 blocks, yielding $6.4B!", IncomeSource.MULTITOOL, 6_400_000_000L);
        income("You broke 198 blocks using the Destroyer Rune! (+$10.83B)", IncomeSource.RUNES, 10_830_000_000L);
        income("You broke 198 blocks with the Destroyer Rune! (+$10.83B)", IncomeSource.RUNES, 10_830_000_000L);
        income("Вы сломали 198 блоков с помощью руны Разрушитель! (+10.83B$)", IncomeSource.RUNES, 10_830_000_000L);
        check(MiningIncomeParser.parse("You have found a Shard!").orElseThrow().shards() == 1);
        check(MiningIncomeParser.parse("You have found a Shard! x2").orElseThrow().shards() == 2);
        for (String rejected : new String[] {
                "[Clan] [Adv.] Player [lvl 330]: You destroyed a mine completely (8396 blocks) using your pet! (+$41.41B)",
                "Player: Red Barrel! (+$50.9B)", "You have already received the reward for this Shard",
                "You have found a Shard! x0", "You have found a Shard! x999999999999999999999999",
                "You killed player Player and gained $111.15K", "+ 130.28B(36% bonus)",
                "Player LoshK contributed 3.07T to the Clan Storage!",
                " > You have received $600B from Player (commission 0%).",
                "Black Hole absorbed 440 blocks, yielding $6.4B! Player: +$1B",
                "You blew up 440 blocks with a Demolition Bomb! (+$-1B)",
                "You blew up 440 blocks with a Demolition Bomb! (+$1.2.3B)"})
            check(MiningIncomeParser.parse(rejected).isEmpty());
        check(NumberFormats.compact(1000).equals("1.00K"));
        check(NumberFormats.compact(25_400_000).equals("25.40M"));
        check(NumberFormats.compact(999999).equals("1.00M"));
        check(NumberFormats.compact(125).equals("125"));
        System.out.println("Mining income and number checks passed: " + checks);
    }
}
