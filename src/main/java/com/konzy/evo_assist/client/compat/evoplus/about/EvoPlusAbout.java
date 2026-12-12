package com.konzy.evo_assist.client.compat.evoplus.about;

import static com.konzy.evo_assist.client.util.Texts.tr;

import com.konzy.evo_assist.client.config.ConfigVisual;
import com.konzy.evo_assist.client.features.updates.AddonReleases;
import com.konzy.evo_assist.client.features.updates.AddonReleases.Release;
import com.konzy.evo_assist.client.features.updates.AddonReleases.Snapshot;
import com.konzy.evo_assist.client.features.updates.AddonReleases.Status;
import java.net.URI;
import java.time.format.DateTimeFormatter;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;
import ru.dargen.evoplus.api.setting.AddonSettings;
import ru.dargen.evoplus.api.ui.Align;
import ru.dargen.evoplus.api.ui.Anchor;
import ru.dargen.evoplus.api.ui.TextStyle;
import ru.dargen.evoplus.api.ui.Ui;
import ru.dargen.evoplus.api.ui.UiContainer;

public final class EvoPlusAbout {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM.yyyy");
    private static final String OPEN = "evoassist.bossKills.open";
    private static final int HISTORY_MAX_WIDTH = 720;
    private static final int HISTORY_MAX_HEIGHT = 420;
    private static final int HISTORY_MARGIN = 8;
    private final Ui ui;
    private final String installed;
    private final AddonReleases releases;

    public EvoPlusAbout(Ui ui, String installed) {
        this.ui = ui;
        this.installed = installed;
        releases = new AddonReleases(installed);
    }

    public void register(AddonSettings settings) {
        var page = settings.category("about", "evoassist.page.about.title");
        var version = page.section("version", "evoassist.about.section");
        version.custom("installed", "evoassist.about.version", api -> api.text(installed, TextStyle.BODY));
        version.custom("update", "evoassist.about.available", api -> {
            var number = api.text("", TextStyle.BODY);
            var button = api.button("evoassist.about.release", () -> {
                var update = releases.snapshot().update();
                if (update != null) openLink(update.url());
            }).size(116, 16);
            Runnable refresh = () -> {
                var update = releases.snapshot().update();
                number.text(update == null ? "" : update.number());
                button.enabled(update != null);
            };
            refresh.run();
            return api.row().align(Align.CENTER).spacing(8).add(number, button).onTick(refresh);
        }).visible(() -> releases.snapshot().update() != null);
        version.toggle("reminders", "evoassist.about.reminders", true)
                .description("evoassist.about.reminders.hint")
                .bind(() -> ConfigVisual.updateReminders, value -> ConfigVisual.updateReminders = value);
        version.button("history", "evoassist.about.history", OPEN, this::openHistory)
                .description("evoassist.about.history.hint");

        var links = page.section("links", "evoassist.about.links");
        links.custom("modrinth", "evoassist.about.modrinth", api ->
                api.image("evo-plus:textures/gui/icon/social/modrinth.png", 16, 16)
                .color(0xFFFFFFFF)
                .tooltip(tr("evoassist.about.modrinth"))
                .onClick(() -> openLink(AddonReleases.MODRINTH)));
    }

    public static void openLink(String url) {
        // Destinations are built from the fixed Modrinth project URL and a validated version ID.
        Util.getPlatform().openUri(URI.create(url));
    }

    public Release tick(boolean playing) {
        long now = System.nanoTime();
        if (playing) releases.refresh(now);
        return releases.reminder(now, playing, ConfigVisual.updateReminders && ConfigVisual.notificationPopups,
                releases.snapshot().update());
    }

    private void openHistory() {
        releases.refresh(System.nanoTime());
        // Match the size limits of the main EvoPlus settings window.
        var window = ui.window("evoassist.about.history.title", HISTORY_MAX_WIDTH, HISTORY_MAX_HEIGHT, false, false);
        var list = ui.scroll(0, 0)
                .widthRelative(1, -2 * HISTORY_MARGIN).heightRelative(1, -2 * HISTORY_MARGIN)
                .anchor(Anchor.TOP_LEFT).position(HISTORY_MARGIN, HISTORY_MARGIN);
        var rows = list.getContent().spacing(6);
        Runnable refresh = new Runnable() {
            private Snapshot shown;
            private double shownWidth;

            @Override public void run() {
                var snapshot = releases.snapshot();
                double width = Math.max(1, window.getBodyWidth() - 2 * HISTORY_MARGIN - 14);
                if (snapshot == shown && width == shownWidth) return;
                shown = snapshot;
                shownWidth = width;
                render(rows, width, snapshot);
            }
        };
        refresh.run();
        list.onTick(refresh);
        window.getContent().add(list);
        window.open();
    }

    private void render(UiContainer rows, double width, Snapshot snapshot) {
        rows.clear();
        if (snapshot.status() != Status.ONLINE) {
            String key = snapshot.status() == Status.LOADING ? "evoassist.about.loading" : "evoassist.about.offline";
            rows.add(ui.text(key, TextStyle.SECONDARY).maxWidth(width, true));
        }
        boolean russian = Minecraft.getInstance().getLanguageManager().getSelected().startsWith("ru");
        boolean local = installed.equals("2.0.1") && snapshot.history().stream().noneMatch(r -> installed.equals(r.number()));
        if (local) {
            card(rows, width, installed, "", tr("evoassist.about.local").lines().toList());
        }
        for (var release : snapshot.history()) {
            card(rows, width, release.number(), DATE.format(release.date()), AddonReleases.lines(release.notes(), russian));
        }
    }

    private void card(UiContainer rows, double width, String number, String date, List<String> notes) {
        var card = ui.card(false).width(width).padding(8, 7).spacing(4);
        var title = ui.row().anchor(Anchor.LEFT).align(Align.CENTER).spacing(8)
                .add(ui.text("v" + number, TextStyle.BODY).scale(1.25));
        if (number.equals(installed)) title.add(ui.text("evoassist.about.installed", TextStyle.SECONDARY));
        var header = ui.stack(Math.max(1, width - 16), 16).add(title);
        if (!date.isEmpty()) header.add(ui.text(date, TextStyle.SECONDARY).anchor(Anchor.RIGHT));
        card.add(header);
        if (notes.isEmpty()) card.add(ui.text("evoassist.about.empty", TextStyle.MUTED));
        for (String line : notes) card.add(ui.text("• " + line, TextStyle.SECONDARY).maxWidth(Math.max(1, width - 16), true));
        rows.add(card);
    }
}
