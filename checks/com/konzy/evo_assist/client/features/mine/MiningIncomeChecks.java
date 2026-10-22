package com.konzy.evo_assist.client.features.mine;

import com.konzy.evo_assist.client.util.NumberFormats;

public final class MiningIncomeChecks {
    private static int checks;
    private static void check(boolean value) { checks++; if (!value) throw new AssertionError("Income regression " + checks); }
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
        check(NumberFormats.compact(1000).equals("1.00K"));
        check(NumberFormats.compact(25_400_000).equals("25.40M"));
        check(NumberFormats.compact(999999).equals("1.00M"));
        check(NumberFormats.compact(125).equals("125"));
        System.out.println("Mining income and number checks passed: " + checks);
    }
}
