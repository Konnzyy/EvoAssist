package com.konzy.evo_assist.client.compat.evoplus.chat;

import static com.konzy.evo_assist.client.util.Texts.tr;
import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.compat.evoplus.EvoPlusSettings;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.Config;
import com.konzy.evo_assist.client.config.ConfigChat;
import com.konzy.evo_assist.client.features.chat.ChatGradient;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import ru.dargen.evoplus.api.ui.Align;
import ru.dargen.evoplus.api.ui.UiContainer;
import ru.dargen.evoplus.api.ui.UiSelect;
import net.minecraft.client.Minecraft;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import ru.dargen.evoplus.api.setting.AddonSettings;
import ru.dargen.evoplus.api.ui.TextStyle;
import ru.dargen.evoplus.api.ui.Ui;

public final class EvoPlusChatSettings {
    private EvoPlusChatSettings() {}
    private static String gradientCode() {
        return ChatGradient.prefix(ConfigChat.gradientStart, ConfigChat.gradientEnd);
    }
    private static void message(Ui ui, String key) {
        var dialog = ui.dialog();
        dialog.getContent().padding(24, 18).add(ui.text(key, TextStyle.BODY).maxWidth(300, true));
        dialog.open();
    }
    public static void register(AddonSettings settings, Ui ui) {
        var chat = settings.category("chat", "evoassist.page.chat.title");
        var color = chat.section("color", "evoassist.chat.color.title");
        color.enumSelect("preset", "evoassist.chat.preset.title", ConfigChat.Color.WHITE)
                .names(ChatColorNames::label).description("evoassist.chat.preset.hint")
                .bind(() -> ConfigChat.preset, ConfigChat::choose);
        color.color("picker", "evoassist.chat.picker.title", 0xFFFFFFFF).alpha(false)
                .description("evoassist.chat.picker.hint")
                .bind(() -> 0xFF000000 | ConfigChat.rgb & 0xFFFFFF, ConfigChat::color);
        color.button("random", "evoassist.chat.random.title", "evoassist.chat.random.button", ConfigChat::randomColor)
                .description("evoassist.chat.random.hint");
        color.custom("recent", "evoassist.chat.recent.title", api -> historyControl(api, ConfigChat::recentColors,
                () -> ConfigChat.preset == ConfigChat.Color.CUSTOM ? ConfigChat.hex(ConfigChat.rgb) : "",
                ConfigChat::selectRecentColor)).description("evoassist.chat.recent.hint");
        var styles = chat.section("styles", "evoassist.chat.styles.title");
        styles.toggle("bold", "evoassist.chat.bold.title", false).description("evoassist.chat.bold.hint")
                .bind(() -> ConfigChat.bold, value -> ConfigChat.bold = value);
        styles.toggle("underlined", "evoassist.chat.underlined.title", false).description("evoassist.chat.underlined.hint")
                .bind(() -> ConfigChat.underlined, value -> ConfigChat.underlined = value);
        var preview = chat.section("preview", "evoassist.chat.preview.title");
        preview.custom("message", "evoassist.chat.preview.title", api -> {
            var text = api.text(ConfigChat.styles('§') + tr("evoassist.chat.sample"), TextStyle.BODY)
                    .color(0xFF000000 | ConfigChat.rgb & 0xFFFFFF);
            text.onTick(() -> text.text(ConfigChat.styles('§') + tr("evoassist.chat.sample"))
                    .color(0xFF000000 | ConfigChat.rgb & 0xFFFFFF));
            return text;
        }).description("evoassist.chat.preview.hint");
        preview.button("apply", "evoassist.chat.apply.title", "evoassist.chat.apply.button", () -> {
            var client = Minecraft.getInstance();
            boolean online = client.player != null && client.getCurrentServer() != null && client.getConnection() != null;
            if (online) {
                client.getConnection().sendCommand(ConfigChat.command());
                ConfigChat.rememberAppliedColor();
            }
            EvoAssistClient.configurator.saveConfig(Config.class);
            message(ui, online ? "evoassist.chat.sent" : "evoassist.chat.offline");
        }).description("evoassist.chat.apply.hint");

        var gradient = chat.section("gradient", "evoassist.chat.gradient.title");
        gradient.toggle("enabled", "evoassist.chat.gradient.enabled.title", false)
                .description("evoassist.chat.gradient.enabled.hint")
                .bind(() -> ConfigChat.gradientEnabled, value -> ConfigChat.gradientEnabled = value);
        EvoPlusSettings.actionKey(gradient, "toggle_key", "evoassist.chat.gradient.key.title",
                "evoassist.chat.gradient.key.hint", "toggleGradient", () -> {
                    ConfigChat.gradientEnabled = !ConfigChat.gradientEnabled;
                    EvoAssistClient.configurator.saveConfig(Config.class);
                    boolean enabled = ConfigChat.gradientEnabled;
                    EvoPlusIntegration.postChatNotice(Component.translatable("evoassist.chat.gradient.status",
                            Component.translatable(enabled ? "evoassist.chat.gradient.on" : "evoassist.chat.gradient.off")
                                    .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED)));
                });

        var channels = chat.section("gradient_channels", "evoassist.chat.gradient.channels.title");
        channels.toggle("local", "evoassist.chat.gradient.local.title", true)
                .description("evoassist.chat.gradient.local.hint")
                .bind(() -> ConfigChat.gradientLocal, value -> ConfigChat.gradientLocal = value);
        channels.toggle("global", "evoassist.chat.gradient.global.title", true)
                .description("evoassist.chat.gradient.global.hint")
                .bind(() -> ConfigChat.gradientGlobal, value -> ConfigChat.gradientGlobal = value);
        channels.toggle("clan", "evoassist.chat.gradient.clan.title", true)
                .description("evoassist.chat.gradient.clan.hint")
                .bind(() -> ConfigChat.gradientClan, value -> ConfigChat.gradientClan = value);
        channels.toggle("trade", "evoassist.chat.gradient.trade.title", true)
                .description("evoassist.chat.gradient.trade.hint")
                .bind(() -> ConfigChat.gradientTrade, value -> ConfigChat.gradientTrade = value);

        var gradientColors = chat.section("gradient_colors", "evoassist.chat.gradient.colors.title");
        gradientColors.color("start", "evoassist.chat.gradient.start.title", 0xFFFF5555).alpha(false)
                .description("evoassist.chat.gradient.start.hint")
                .bind(() -> 0xFF000000 | ConfigChat.gradientStart & 0xFFFFFF,
                        value -> ConfigChat.gradientStart = value & 0xFFFFFF);
        gradientColors.color("end", "evoassist.chat.gradient.end.title", 0xFF5555FF).alpha(false)
                .description("evoassist.chat.gradient.end.hint")
                .bind(() -> 0xFF000000 | ConfigChat.gradientEnd & 0xFFFFFF,
                        value -> ConfigChat.gradientEnd = value & 0xFFFFFF);
        gradientColors.button("swap", "evoassist.chat.gradient.swap.title", "evoassist.chat.gradient.swap.button", () -> {
            int start = ConfigChat.gradientStart;
            ConfigChat.gradientStart = ConfigChat.gradientEnd;
            ConfigChat.gradientEnd = start;
        }).description("evoassist.chat.gradient.swap.hint");
        gradientColors.button("random", "evoassist.chat.gradient.random.title", "evoassist.chat.random.button", ConfigChat::randomGradient)
                .description("evoassist.chat.gradient.random.hint");
        gradientColors.custom("recent", "evoassist.chat.gradient.recent.title", api -> historyControl(api, ConfigChat::recentGradients,
                () -> ConfigChat.gradientHex(ConfigChat.gradientStart, ConfigChat.gradientEnd), ConfigChat::selectRecentGradient))
                .description("evoassist.chat.gradient.recent.hint");
        gradientColors.custom("preview", "evoassist.chat.preview.title", GradientPreview::create)
                .description("evoassist.chat.gradient.preview.hint");
        gradientColors.custom("code", "evoassist.chat.gradient.code.title", api -> {
            var code = api.text(gradientCode(), TextStyle.BODY);
            code.onTick(() -> code.text(gradientCode()));
            var field = api.row().height(16).padding(6, 0).align(Align.CENTER).add(code);
            Runnable theme = () -> field.background(api.getTheme().surface0()).outline(api.getTheme().border());
            field.onTick(theme);
            theme.run();
            var copy = api.button("evoassist.chat.gradient.copy", () -> {
                api.copyToClipboard(gradientCode());
                message(api, "evoassist.chat.gradient.copied");
            }).size(96, 16);
            return api.row().spacing(6).align(Align.CENTER).add(field, copy);
        }).description("evoassist.chat.gradient.code.hint");
    }
    private static UiContainer historyControl(Ui ui, Supplier<List<String>> history,
                                              Supplier<String> current, Consumer<String> choose) {
        var column = ui.column().size(136, 18).align(Align.END);
        @SuppressWarnings("unchecked") UiSelect<String>[] select = new UiSelect[1];
        var empty = ui.row().height(18).align(Align.CENTER)
                .add(ui.text("evoassist.chat.recent.empty", TextStyle.BODY));
        column.add(empty);
        Runnable refresh = () -> {
            var recent = history.get();
            if (recent.isEmpty()) {
                if (select[0] != null) {
                    column.clear();
                    column.add(empty);
                    select[0] = null;
                }
                return;
            }
            var options = new ArrayList<>(recent);
            String currentValue = current.get();
            String selected = recent.contains(currentValue) ? currentValue : "";
            if (selected.isEmpty()) options.addFirst("");
            if (select[0] == null || !options.equals(select[0].getOptions())) {
                column.clear();
                select[0] = ui.select(options, selected, value -> value.isEmpty()
                        ? tr("evoassist.chat.recent.choose") : value).size(136, 16);
                select[0].onChange(value -> {
                    if (value != null && !value.isEmpty()) choose.accept(value);
                });
                column.add(ui.row().height(18).align(Align.CENTER).add(select[0]));
            } else if (!selected.equals(select[0].getValue())) {
                select[0].value(selected);
            }
        };
        column.onTick(refresh);
        refresh.run();
        return column;
    }
}
