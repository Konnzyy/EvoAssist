package com.konzy.evo_assist.client.compat.evoplus.widgets;

import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.compat.evoplus.EvoPlusWidget;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.ConfigMining;
import com.konzy.evo_assist.client.features.mine.RuneSetStats;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import java.util.ArrayList;
import ru.dargen.evoplus.api.setting.SettingContainer;

import static com.konzy.evo_assist.client.util.Texts.tr;

public final class RuneSetWidget {
    private RuneSetWidget() {}

    public static void register(SettingContainer section, boolean initializeVisibility) {
        new EvoPlusWidget(section, "mining_runes", "evoassist.runes.widget", "evoassist.runes.widget.hint",
                initializeVisibility, false, RuneSetWidget::available, RuneSetWidget::content);
        section.toggle("show_power", "evoassist.runes.power.toggle", true)
                .description("evoassist.runes.power.hint")
                .bind(() -> ConfigMining.showRuneSetPower, value -> ConfigMining.showRuneSetPower = value);
    }

    private static boolean available() {
        var scope = EvoAssistClient.statisticsScope();
        return EvoPlusIntegration.inWorld() && scope != null && StatisticsScope.isModeKey(scope.key());
    }

    private static EvoPlusWidget.Content content() {
        var lines = new ArrayList<String>();
        if (!RuneSetStats.hasPanel()) {
            lines.add("§e" + tr("evoassist.runes.openBag"));
        } else if (!RuneSetStats.hasChances()) {
            lines.add("§c" + tr("evoassist.runes.empty"));
        } else if (!RuneSetStats.hasActiveList()) {
            lines.add("§e" + tr("evoassist.runes.openBag"));
        } else {
            var entries = RuneSetStats.entries();
            if (entries.stream().noneMatch(rune -> rune.denominator() != null)) {
                lines.add("§c" + tr("evoassist.runes.empty"));
            } else {
                for (var rune : entries) {
                    String chance = rune.denominator() == null ? "§7—" : "§6" + tr("evoassist.runes.chance", rune.denominator());
                    lines.add("§a" + rune.name() + "§7: " + chance);
                }
            }
        }
        String power = RuneSetStats.power();
        if (ConfigMining.showRuneSetPower && power != null) lines.add("§f" + tr("evoassist.runes.power") + " §3" + power);
        if (RuneSetStats.hasChances() && RuneSetStats.needsPotionBonus()) {
            lines.add("§e" + tr("evoassist.runes.openEffects"));
        }
        return new EvoPlusWidget.Content("", 0, lines);
    }
}
