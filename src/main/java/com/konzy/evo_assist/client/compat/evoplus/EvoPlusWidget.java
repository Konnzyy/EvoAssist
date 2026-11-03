package com.konzy.evo_assist.client.compat.evoplus;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import ru.dargen.evoplus.api.render.RenderContext;
import ru.dargen.evoplus.api.render.WidgetRenderer;
import ru.dargen.evoplus.api.setting.SettingContainer;
import ru.dargen.evoplus.api.setting.type.WidgetElement;

public final class EvoPlusWidget implements WidgetRenderer {
    public record Content(String texture, int iconSize, List<String> lines, Object item) {
        public Content(String texture, int iconSize, List<String> lines) { this(texture, iconSize, lines, null); }
        public Content { lines = List.copyOf(lines); }
        public Content withItem(Object item) { return new Content(texture, iconSize, lines, item); }
    }

    private final Supplier<Content> content;
    private final BooleanSupplier available;
    private final WidgetElement element;

    public EvoPlusWidget(SettingContainer category, String id, String name, String description,
                         boolean initializeVisibility, boolean enabled,
                         BooleanSupplier available, Supplier<Content> content) {
        this.content = content;
        this.available = available;
        element = category.widget(id, name, 230, 31, this).description(description);
        // Migrate visibility once; later sessions use EvoPlus's saved value.
        if (initializeVisibility) element.setEnabled(enabled);
    }

    @Override
    public void render(RenderContext context) {
        if (!context.isEditing() && !available.getAsBoolean()) return;
        Content value = content.get();
        int textX = value.iconSize() + 3;
        int lineStep = context.lineHeight() + 1;
        int textWidth = value.lines().stream().mapToInt(context::textWidth).max().orElse(0);
        int textHeight = Math.max(0, value.lines().size() * lineStep - 1);
        int height = Math.max(value.iconSize(), textHeight) + 2;
        double textY = (height - textHeight) / 2.0;
        element.size(textX + textWidth + 2, height);
        if (value.item() == null) {
            context.texture(value.texture(), 0, Math.max(0, (height - value.iconSize()) / 2.0),
                    value.iconSize(), value.iconSize());
        } else {
            context.push();
            try {
                context.translate(0, Math.max(0, (height - value.iconSize()) / 2.0));
                context.scale(value.iconSize() / 16.0, value.iconSize() / 16.0);
                context.item(value.item(), 0, 0);
            } finally { context.pop(); }
        }
        for (int i = 0; i < value.lines().size(); i++) {
            context.text(value.lines().get(i), textX, textY + i * lineStep, 0xFFFFFFFF, true);
        }
    }
}
