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

    // Notification amounts use the usual rounding without insignificant decimal zeros.
    public static String notification(BigDecimal amount) {
        String formatted = compact(amount);
        char last = formatted.charAt(formatted.length() - 1);
        boolean unit = Character.isLetter(last);
        String value = unit ? formatted.substring(0, formatted.length() - 1) : formatted;
        return new BigDecimal(value).stripTrailingZeros().toPlainString() + (unit ? String.valueOf(last) : "");
    }

    // Upper bounds must never round up beyond the actual accepted maximum.
    public static String limit(BigDecimal amount) {
        int unit = 0;
        while (unit + 1 < UNITS.length && amount.abs().compareTo(THOUSAND) >= 0) {
            amount = amount.movePointLeft(3); unit++;
        }
        return (unit == 0 ? amount : amount.setScale(2, RoundingMode.DOWN)).stripTrailingZeros().toPlainString() + UNITS[unit];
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
