package com.konzy.evo_assist.client.compat.evoplus.statistics;

import static com.konzy.evo_assist.client.util.Texts.tr;

import com.konzy.evo_assist.client.features.goals.AdditionalGoals;
import com.konzy.evo_assist.client.features.mine.MiningGoals;
import com.konzy.evo_assist.client.util.NumberFormats;
import com.konzy.evo_assist.client.util.TimeFormat;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.stream.Collectors;

public final class ResetDetails {
    private ResetDetails() {}

    public static String amount(BigDecimal value) {
        String[] parts = value.stripTrailingZeros().toPlainString().split("\\.", 2);
        return parts[0].replaceAll("(?<=\\d)(?=(\\d{3})+$)", " ")
                + (parts.length > 1 ? "." + parts[1] : "");
    }

    public static String value(String key, long value) { return value(key, BigDecimal.valueOf(value)); }

    public static String value(String key, BigDecimal value) { return value.signum() == 0 ? "" : tr(key) + amount(value); }

    public static String lines(String... rows) {
        return Arrays.stream(rows).filter(row -> !row.isEmpty()).collect(Collectors.joining("\n"));
    }

    private static String time(long millis) {
        return millis > 0 && millis < 1000 ? tr("evoassist.time.lessSecond") : TimeFormat.duration(millis);
    }

    public static String money(BigDecimal value) {
        return value.signum() == 0 ? ""
                : tr("evoassist.hud.money") + NumberFormats.compact(value).replace(".", tr("evoassist.number.decimalSeparator"));
    }

    public static String mining(long blocks, long millis, BigDecimal money, long shards) {
        return lines(value("evoassist.hud.blocks", blocks),
                millis == 0 ? "" : tr("evoassist.hud.time") + time(millis),
                money(money), value("evoassist.hud.shards", shards));
    }

    public static String goal(MiningGoals.Goal goal, boolean blocks) {
        String progress = blocks ? amount(BigDecimal.valueOf(goal.blocks)) : time(goal.activeMillis);
        String target = blocks ? amount(BigDecimal.valueOf(goal.target())) : time(goal.target() * 60_000L);
        return lines(tr(blocks ? "evoassist.hud.blocks" : "evoassist.hud.time") + progress + " / " + target,
                mining(blocks ? 0 : goal.blocks, blocks ? goal.activeMillis : 0, BigDecimal.valueOf(goal.money), goal.shards));
    }

    public static String goal(AdditionalGoals.Goal goal, AdditionalGoals.Type type) {
        String result = tr("evoassist.ui.currentProgress") + " " + amount(goal.progress) + " / " + amount(goal.target);
        return type.clan ? result : lines(result, mining(goal.blocks, goal.activeMillis, goal.money, goal.shards));
    }
}
