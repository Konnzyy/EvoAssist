package com.konzy.evo_assist.client.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class NumberFormats {
    private static final String[] UNITS = {"", "K", "M", "B", "T", "Q"};
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
    private NumberFormats() {}

    public static String compact(long amount) { return compact(BigDecimal.valueOf(amount)); }

    public static String compact(BigDecimal amount) {
        int unit = 0;
        BigDecimal value = amount;
        while (unit + 1 < UNITS.length && value.abs().compareTo(THOUSAND) >= 0) {
            value = value.movePointLeft(3);
            unit++;
        }
        if (unit == 0 && value.abs().setScale(2, RoundingMode.HALF_UP).compareTo(THOUSAND) < 0)
            return value.stripTrailingZeros().toPlainString();
        value = value.setScale(2, RoundingMode.HALF_UP);
        if (unit + 1 < UNITS.length && value.abs().compareTo(THOUSAND) >= 0) {
            value = value.movePointLeft(3).setScale(2, RoundingMode.HALF_UP);
            unit++;
        }
        return value.toPlainString() + UNITS[unit];
    }

    public static long parseReward(String text) {
        try {
            return GoalAmount.parse(text.replace(',', '.'), false)
                    .setScale(0, RoundingMode.HALF_UP).longValueExact();
        } catch (IllegalArgumentException | ArithmeticException invalid) {
            return 0;
        }
    }
}
