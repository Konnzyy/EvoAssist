package com.konzy.evo_assist.client.compat.evoplus.chat;

import com.konzy.evo_assist.client.config.ConfigChat;
import com.konzy.evo_assist.client.features.chat.ChatGradient;
import com.konzy.evo_assist.client.util.Texts;
import java.util.ArrayList;
import java.util.List;
import ru.dargen.evoplus.api.ui.Align;
import ru.dargen.evoplus.api.ui.TextStyle;
import ru.dargen.evoplus.api.ui.Ui;
import ru.dargen.evoplus.api.ui.UiContainer;
import ru.dargen.evoplus.api.ui.UiText;

// EvoPlus text preview.
final class GradientPreview {
    private GradientPreview() {}
    static UiContainer create(Ui ui) {
        var row = ui.row().spacing(0).align(Align.CENTER);
        List<UiText> glyphs = new ArrayList<>();
        String[] previous = {null};
        Runnable refresh = () -> {
            String sample = Texts.tr("evoassist.chat.sample");
            if (!sample.equals(previous[0])) {
                row.clear();
                glyphs.clear();
                sample.codePoints().forEach(point -> {
                    var glyph = ui.text(new String(Character.toChars(point)), TextStyle.BODY);
                    glyphs.add(glyph);
                    row.add(glyph);
                });
                previous[0] = sample;
            }
            for (int i = 0; i < glyphs.size(); i++)
                glyphs.get(i).color(ChatGradient.colorAt(ConfigChat.gradientStart, ConfigChat.gradientEnd, i, glyphs.size()));
        };
        row.onTick(refresh);
        refresh.run();
        return row;
    }
}
