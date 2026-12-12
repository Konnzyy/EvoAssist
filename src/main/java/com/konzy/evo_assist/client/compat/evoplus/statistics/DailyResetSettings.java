package com.konzy.evo_assist.client.compat.evoplus.statistics;

import static com.konzy.evo_assist.client.util.Texts.tr;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.ConfigStatistics;
import com.konzy.evo_assist.client.features.statistics.DailyStatisticsReset;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.konzy.evo_assist.client.features.goals.AdditionalGoals;
import com.konzy.evo_assist.client.features.mine.MiningGoals;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import ru.dargen.evoplus.api.setting.SettingCategory;
import ru.dargen.evoplus.api.setting.SettingContainer;
import ru.dargen.evoplus.api.ui.TextStyle;
import ru.dargen.evoplus.api.ui.Ui;
import ru.dargen.evoplus.api.ui.UiElement;

public final class DailyResetSettings {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ROOT);
    private final Runnable persist;
    private LocalTime draft;

    public DailyResetSettings(Runnable persist) { this.persist = persist; }

    public void register(SettingCategory statistics) {
        var automatic = statistics.section("automatic", "evoassist.section.dailyReset");
        automatic.toggle("daily_reset", "evoassist.ui.dailyReset.title", false)
                .description("evoassist.ui.dailyReset.hint")
                .bind(ConfigStatistics::dailyReset, ConfigStatistics::dailyReset);
        modeToggle(automatic, "prison_evo", "evoassist.ui.dailyResetMode.normal", false);
        modeToggle(automatic, "prison_evo_fast", "evoassist.ui.dailyResetMode.fast", true);

        var newTime = statistics.section("new_time", "evoassist.section.dailyResetNewTime");
        newTime.intSlider("daily_reset_hour", "evoassist.ui.dailyResetHour.title", ConfigStatistics.DEFAULT_TIME.getHour(), 0, 23)
                .description("evoassist.ui.dailyResetHour.hint")
                .bind(() -> selectedTime().getHour(), hour -> draft = selectedTime().withHour(hour));
        newTime.intSlider("daily_reset_minute", "evoassist.ui.dailyResetMinute.title", ConfigStatistics.DEFAULT_TIME.getMinute(), 0, 59)
                .description("evoassist.ui.dailyResetMinute.hint")
                .bind(() -> selectedTime().getMinute(), minute -> draft = selectedTime().withMinute(minute));
        newTime.custom("selected_time", "evoassist.ui.dailyResetSelectedTime.title",
                ui -> liveText(ui, () -> selectedTime().format(TIME)));
        newTime.custom("save_time", "evoassist.ui.dailyResetSaveTime.title", this::saveTimeControl)
                .description("evoassist.ui.dailyResetSaveTime.hint");

        var schedule = statistics.section("schedule", "evoassist.section.dailyResetSchedule");
        schedule.custom("saved_time", "evoassist.ui.dailyResetSavedTime.title",
                        ui -> liveText(ui, () -> ConfigStatistics.resetTime().format(TIME)))
                .description("evoassist.ui.dailyResetSchedule.hint");
        schedule.custom("prison_evo_status", "evoassist.ui.dailyResetMode.normal",
                ui -> liveText(ui, () -> modeStatus(false)));
        schedule.custom("prison_evo_fast_status", "evoassist.ui.dailyResetMode.fast",
                ui -> liveText(ui, () -> modeStatus(true)));

        var notices = statistics.section("notices", "evoassist.section.dailyResetNotices");
        notices.toggle("chat", "evoassist.ui.dailyResetChat.title", true)
                .description("evoassist.ui.dailyResetChat.hint")
                .bind(() -> ConfigStatistics.dailyResetChat, value -> ConfigStatistics.dailyResetChat = value);
        notices.toggle("popup", "evoassist.ui.dailyResetPopup.title", true)
                .description("evoassist.ui.dailyResetPopup.hint")
                .bind(() -> ConfigStatistics.dailyResetPopup, value -> ConfigStatistics.dailyResetPopup = value);
    }

    private static void modeToggle(SettingContainer container, String id, String name, boolean fast) {
        container.toggle(id, name, true)
                .description("evoassist.ui.dailyResetMode.hint")
                .bind(() -> ConfigStatistics.modeReset(fast), value -> ConfigStatistics.modeReset(fast, value));
    }

    public LocalTime selectedTime() { return draft == null ? ConfigStatistics.resetTime() : draft; }

    public void saveTime() {
        if (selectedTime().equals(ConfigStatistics.resetTime())) return;
        ConfigStatistics.dailyResetTime(selectedTime().format(TIME));
        draft = null;
        persist.run();
    }

    private UiElement<?> saveTimeControl(Ui ui) {
        var save = ui.button("evoassist.ui.dailyReset.save", this::saveTime).size(122, 18);
        Runnable update = () -> save.enabled(!selectedTime().equals(ConfigStatistics.resetTime()));
        update.run();
        return save.onTick(update);
    }

    private static UiElement<?> liveText(Ui ui, Supplier<String> value) {
        var text = ui.text(value.get(), TextStyle.BODY).maxWidth(240, true);
        return text.onTick(() -> {
            String current = value.get();
            if (!current.equals(text.getText())) text.text(current);
        });
    }

    private static String modeStatus(boolean fast) {
        if (!ConfigStatistics.dailyReset() || !ConfigStatistics.modeReset(fast)) return tr("evoassist.ui.dailyReset.disabled");
        var now = Instant.now();
        var zone = ZoneId.systemDefault();
        var time = ConfigStatistics.resetTime();
        var scope = EvoAssistClient.statisticsScope();
        var modes = scope == null ? List.<StatisticsScope>of() : scope.modesInGroup();
        boolean countersSelected = ConfigStatistics.countersSelected();
        var activated = Instant.ofEpochMilli(countersSelected
                ? ConfigStatistics.scheduleStartedAt(fast) : ConfigStatistics.goalResetStartedAt(fast));
        long last = Long.MIN_VALUE;
        if (!modes.isEmpty()) {
            var mode = fast ? modes.getLast() : modes.getFirst();
            if (countersSelected) {
                last = Math.min(EvoAssistClient.mining.lastDailyResetDay(mode.key()),
                        EvoAssistClient.rewardStatistics.lastDailyResetDay(mode.key()));
                if (DailyStatisticsReset.dueDay(now, zone, time, activated) > last) return tr("evoassist.ui.dailyReset.pending");
            }
            if (ConfigStatistics.resetGoalProgress) {
                long goalsLast = Math.min(MiningGoals.getInstance().lastDailyResetDay(mode.key()),
                        AdditionalGoals.getInstance().lastDailyResetDay(mode.key()));
                var goalsActivated = Instant.ofEpochMilli(ConfigStatistics.goalResetStartedAt(fast));
                if (DailyStatisticsReset.dueDay(now, zone, time, goalsActivated) > goalsLast) return tr("evoassist.ui.dailyReset.pending");
                if (!countersSelected) last = goalsLast;
            }
        }
        return nextReset(now, zone, time, activated, last);
    }

    private static String nextReset(Instant now, ZoneId zone, LocalTime time, Instant activated, long lastResetDay) {
        var next = DailyStatisticsReset.nextTime(now, zone, time, activated, lastResetDay);
        var today = now.atZone(zone).toLocalDate();
        var date = next.toLocalDate();
        if (date.equals(today)) return tr("evoassist.ui.dailyReset.today", next.format(TIME));
        if (date.equals(today.plusDays(1))) return tr("evoassist.ui.dailyReset.tomorrow", next.format(TIME));
        return tr("evoassist.ui.dailyReset.date", next.format(DATE), next.format(TIME));
    }
}
