package com.konzy.evo_assist.client.util;

import java.util.Map;

public final class LocalizationChecks {
    private static void equal(String actual, String expected) {
        if (!actual.equals(expected)) throw new AssertionError("Expected '" + expected + "', got '" + actual + "'");
    }

    public static void main(String[] args) {
        // The default translator loads the same English catalog bundled for Minecraft.
        equal(Texts.tr("evoassist.ui.moneyGoal.hint"), "Amount of money to earn in the mine");
        equal(Texts.tr("evoassist.ui.goalExample", "1.5M"), "Example: 1.5M");
        equal(Texts.tr("evoassist.ui.rateMode.withIdle"), "Average rate");
        equal(Texts.tr("evoassist.ui.menuKey.title"), "Open menu key");
        equal(Texts.tr("evoassist.notice.blocks", "10K"), "10K blocks goal reached!");
        equal(NumberFormats.notification(new java.math.BigDecimal("5000000")), "5M");
        equal(NumberFormats.notification(new java.math.BigDecimal("5250000")), "5.25M");
        equal(NumberFormats.compact(5000000), "5.00M");
        equal(Texts.tr("evoassist.notice.money", "5M"), "5M mining money goal reached!");
        equal(Texts.tr("evoassist.notice.time", 30), "30-minute mining goal reached!");
        equal(Texts.tr("evoassist.fishing.complete", "100K"), "100K fishing experience goal reached!");
        equal(TimeFormat.duration(0), "0s");
        equal(TimeFormat.duration(79_000), "1min 19s");
        equal(TimeFormat.duration(7_500_000), "2h 5min");
        equal(TimeFormat.duration(93_784_000), "1d 2h 3min 4s");
        equal(TimeFormat.duration(360_000_000), "4d 4h");

        // A language switch must affect subsequent calls, without cached translated units.
        Map<String, String> russian = Map.of("evoassist.time.day", "д", "evoassist.time.hour", "ч",
                "evoassist.time.minute", "мин", "evoassist.time.second", "сек");
        Texts.useTranslator((key, parameters) -> russian.getOrDefault(key, key));
        equal(TimeFormat.duration(0), "0сек");
        equal(TimeFormat.duration(79_000), "1мин 19сек");
        equal(TimeFormat.duration(93_784_000), "1д 2ч 3мин 4сек");
        System.out.println("Localization checks passed: fallback, substitutions, live time units.");
    }
}
