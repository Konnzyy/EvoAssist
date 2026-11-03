package com.konzy.evo_assist.client.compat.evoplus;

import static com.konzy.evo_assist.client.util.Texts.tr;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.Config;
import com.konzy.evo_assist.client.config.ConfigChat;
import com.konzy.evo_assist.client.features.chat.ChatGradient;
import ru.dargen.evoplus.api.ui.Align;
import net.minecraft.client.Minecraft;
import ru.dargen.evoplus.api.setting.AddonSettings;
import ru.dargen.evoplus.api.ui.TextStyle;
import ru.dargen.evoplus.api.ui.Ui;

final class EvoPlusChatSettings {
    private EvoPlusChatSettings() {}
    private static String gradientCode() {
        return ChatGradient.prefix(ConfigChat.gradientStart, ConfigChat.gradientEnd);
    }
    private static void message(Ui ui, String key) {
        var dialog = ui.dialog();
        dialog.getContent().padding(24, 18).add(ui.text(key, TextStyle.BODY).maxWidth(300, true));
        dialog.open();
    }
    static void register(AddonSettings settings, Ui ui) {
        var chat = settings.category("chat", "evoassist.page.chat.title");
        var color = chat.section("color", "evoassist.chat.color.title");
        color.enumSelect("preset", "evoassist.chat.preset.title", ConfigChat.Color.WHITE)
                .names(ChatColorNames::label).description("evoassist.chat.preset.hint")
                .bind(() -> ConfigChat.preset, ConfigChat::choose);
        color.color("picker", "evoassist.chat.picker.title", 0xFFFFFFFF).alpha(false)
                .description("evoassist.chat.picker.hint")
                .bind(() -> 0xFF000000 | ConfigChat.rgb & 0xFFFFFF, ConfigChat::color);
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
            EvoAssistClient.configurator.saveConfig(Config.class);
            if (client.player == null || client.getCurrentServer() == null || client.getConnection() == null) {
                message(ui, "evoassist.chat.offline");
            } else {
                client.getConnection().sendCommand(ConfigChat.command());
                message(ui, "evoassist.chat.sent");
            }
        }).description("evoassist.chat.apply.hint");

        var gradient = chat.section("gradient", "evoassist.chat.gradient.title");
        gradient.toggle("enabled", "evoassist.chat.gradient.enabled.title", false)
                .description("evoassist.chat.gradient.enabled.hint")
                .bind(() -> ConfigChat.gradientEnabled, value -> ConfigChat.gradientEnabled = value);
        gradient.toggle("local", "evoassist.chat.gradient.local.title", true)
                .description("evoassist.chat.gradient.local.hint")
                .bind(() -> ConfigChat.gradientLocal, value -> ConfigChat.gradientLocal = value);
        gradient.toggle("global", "evoassist.chat.gradient.global.title", true)
                .description("evoassist.chat.gradient.global.hint")
                .bind(() -> ConfigChat.gradientGlobal, value -> ConfigChat.gradientGlobal = value);
        gradient.toggle("clan", "evoassist.chat.gradient.clan.title", true)
                .description("evoassist.chat.gradient.clan.hint")
                .bind(() -> ConfigChat.gradientClan, value -> ConfigChat.gradientClan = value);
        gradient.toggle("trade", "evoassist.chat.gradient.trade.title", true)
                .description("evoassist.chat.gradient.trade.hint")
                .bind(() -> ConfigChat.gradientTrade, value -> ConfigChat.gradientTrade = value);
        gradient.color("start", "evoassist.chat.gradient.start.title", 0xFFFF5555).alpha(false)
                .description("evoassist.chat.gradient.start.hint")
                .bind(() -> 0xFF000000 | ConfigChat.gradientStart & 0xFFFFFF,
                        value -> ConfigChat.gradientStart = value & 0xFFFFFF);
        gradient.color("end", "evoassist.chat.gradient.end.title", 0xFF5555FF).alpha(false)
                .description("evoassist.chat.gradient.end.hint")
                .bind(() -> 0xFF000000 | ConfigChat.gradientEnd & 0xFFFFFF,
                        value -> ConfigChat.gradientEnd = value & 0xFFFFFF);
        gradient.custom("preview", "evoassist.chat.preview.title", GradientPreview::create)
                .description("evoassist.chat.gradient.preview.hint");
        gradient.custom("code", "evoassist.chat.gradient.code.title", api -> {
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
}
