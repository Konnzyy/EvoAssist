package com.konzy.evo_assist.client.compat.evoplus.goals;

import com.konzy.evo_assist.client.util.GoalAmount;
import com.konzy.evo_assist.client.util.NumberFormats;
import com.konzy.evo_assist.client.util.Texts;
import java.math.BigDecimal;

public final class GoalInputs {
    public static final int MAX_BLOCKS = 99_999_999;
    private GoalInputs() {}

    public static int blocks(String value) {
        int blocks = GoalAmount.parse(value, true).intValueExact();
        if (blocks < 0 || blocks > MAX_BLOCKS) throw new IllegalArgumentException("Block goal out of range");
        return blocks;
    }

    public static String tooltip(BigDecimal maximum, String example) {
        return Texts.tr("evoassist.ui.goalRange", NumberFormats.limit(maximum)) + "\n"
                + Texts.tr("evoassist.ui.goalExample", example);
    }
}
