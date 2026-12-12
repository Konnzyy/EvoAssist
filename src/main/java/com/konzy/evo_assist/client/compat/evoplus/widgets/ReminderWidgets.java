package com.konzy.evo_assist.client.compat.evoplus.widgets;

import com.konzy.evo_assist.client.compat.evoplus.EvoPlusWidget;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.compat.diamondworld.DiamondWorldPackets;
import com.konzy.evo_assist.client.util.TimeFormat;
import static com.konzy.evo_assist.client.util.Texts.tr;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import ru.dargen.evoplus.api.setting.SettingContainer;

public final class ReminderWidgets {
    private ReminderWidgets() {}

    public static void register(SettingContainer section, String kind) {
        String key = "evoassist.reminders." + kind + ".widget";
        new EvoPlusWidget(section, kind + "_reminder", key, key + ".hint", !com.konzy.evo_assist.client.config.ConfigVisual.widgetsInitializedForEvoPlus, false,
                () -> Minecraft.getInstance().player != null, () -> content(kind));
    }

    public static String rouletteLine(Long deadlineMillis, long nowMillis) {
        String status = deadlineMillis == null ? "§7" + tr("evoassist.reminders.roulette.unknown")
                : deadlineMillis > nowMillis ? "§b" + tr("evoassist.reminders.wait", TimeFormat.reminder(deadlineMillis - nowMillis))
                : "§a" + tr("evoassist.reminders.ready");
        return "§f" + tr("evoassist.reminders.roulette.title") + ": " + status;
    }

    public static EvoPlusWidget.Content content(String kind) {
        long now = System.currentTimeMillis();
        var lines = new ArrayList<String>();
        String texture;
        switch (kind) {
            case "roulette" -> {
                texture = "clock_00";
                lines.add(rouletteLine(DiamondWorldPackets.rouletteDeadlineMillis(), now));
            }
            case "credits" -> {
                texture = "diamond";
                var credits = EvoAssistClient.dailyCredits;
                var views = credits == null ? List.<com.konzy.evo_assist.client.features.reminders.DailyCreditsReminder.View>of() : credits.views(now);
                for (String id : List.of("vk", "telegram", "discord", "1h", "2h", "4h")) {
                    var view = views.stream().filter(v -> v.id().equals(id)).findFirst().orElse(null);
                    String status = view == null ? "unknown" : view.status();
                    if (status.equals("unlinked")) continue;
                    String value = switch (status) {
                        case "ready" -> "§a" + tr("evoassist.reminders.ready");
                        case "wait", "play" -> "§b" + tr("evoassist.reminders." + status, TimeFormat.reminder(view.remaining()));
                        case "check" -> "§e" + tr("evoassist.reminders.check");
                        default -> "§7" + tr("evoassist.reminders.credits.unknown");
                    };
                    lines.add("§f" + tr("evoassist.reminders.reward." + id) + ": " + value);
                }
            }
            default -> {
                texture = "totem_of_undying";
                var prayer = EvoAssistClient.clanPrayer;
                String status = prayer == null ? "unknown" : prayer.widgetStatus();
                lines.add("§f" + tr("evoassist.reminders.prayer.label") + ": "
                        + (status.equals("full") || status.equals("prayed") ? "§a" : "§e")
                        + tr("evoassist.reminders.prayer." + status));
                if (prayer != null && (status.equals("full") || status.equals("prayed")))
                    lines.add("§f" + tr("evoassist.reminders.reset", TimeFormat.reminder(prayer.resetRemaining())));
            }
        }
        return new EvoPlusWidget.Content("minecraft:textures/item/" + texture + ".png", 20, lines);
    }
}
