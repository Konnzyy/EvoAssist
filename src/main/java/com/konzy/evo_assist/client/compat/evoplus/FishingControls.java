package com.konzy.evo_assist.client.compat.evoplus;

import com.konzy.evo_assist.client.config.ConfigFishing;
import com.konzy.evo_assist.client.util.Texts;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import ru.dargen.evoplus.api.ui.Align;
import ru.dargen.evoplus.api.ui.Ui;
import ru.dargen.evoplus.api.ui.UiButton;
import ru.dargen.evoplus.api.ui.UiContainer;
import ru.dargen.evoplus.api.ui.UiSelect;

final class FishingControls {
    private FishingControls() {}

    static UiContainer level(Ui ui, Supplier<List<String>> options, IntSupplier value,
                             IntConsumer set, IntSupplier minimum) {
        var row = ui.row().size(78, 18).spacing(4).align(Align.CENTER);
        var reset = ui.iconButton("evo-plus:textures/gui/icon/setting/reset.png", 14, "evoassist.ui.reset", () -> set.accept(minimum.getAsInt()));
        // A hidden button must not collapse the space before the dropdown.
        var resetSlot = ui.stack(14, 18).add(reset.position(0, 2));
        @SuppressWarnings("unchecked") UiSelect<String>[] select = new UiSelect[1];
        boolean[] syncing = {false};
        Runnable refresh = () -> {
            List<String> choices = options.get();
            String selected = Integer.toString(value.getAsInt());
            if (select[0] == null || !select[0].getOptions().equals(choices)) {
                row.clear();
                select[0] = ui.select(choices, selected, text -> text).size(60, 16);
                select[0].onChange(text -> {
                    if (!syncing[0]) set.accept(Integer.parseInt(text));
                });
                row.add(resetSlot, select[0]);
            }
            syncing[0] = true;
            try {
                if (!selected.equals(select[0].getValue())) select[0].value(selected);
            } finally { syncing[0] = false; }
            reset.visible(value.getAsInt() != minimum.getAsInt());
        };
        row.onTick(refresh);
        refresh.run();
        return row;
    }

    static UiContainer experience(Ui ui) {
        var input = ui.input(Integer.toString(ConfigFishing.currentExperience), "").size(100, 16).maxLength(7);
        input.filter(text -> text.matches("[0-9]{0,7}"));
        int[] previousBounds = {-1, -1};
        Runnable refresh = () -> {
            int min = ConfigFishing.minimumExperience(), max = ConfigFishing.maximumExperience();
            boolean changed = previousBounds[0] != min || previousBounds[1] != max;
            previousBounds[0] = min; previousBounds[1] = max;
            ConfigFishing.normalizeExperience();
            input.tooltip(Texts.tr("evoassist.fishing.experienceRange", min, max));
            if (changed || !input.isFocused()) input.value(Integer.toString(ConfigFishing.currentExperience));
        };
        input.onChange(text -> {
            if (!text.isEmpty()) ConfigFishing.currentExperience = Math.clamp(Integer.parseInt(text),
                    ConfigFishing.minimumExperience(), ConfigFishing.maximumExperience());
        });
        input.onSubmit(text -> { input.focus(false); refresh.run(); });
        input.onTick(refresh);
        return ui.row().size(100, 18).align(Align.CENTER).add(input);
    }

    static UiContainer customExperience(Ui ui) {
        var input = ui.input(ConfigFishing.customExperience, "0").size(100, 16).maxLength(19);
        input.filter(text -> text.matches("[0-9]{0,19}"));
        Runnable refresh = () -> {
            ConfigFishing.setCustomExperience(ConfigFishing.customExperience);
            input.tooltip(Texts.tr("evoassist.fishing.experienceRange", 1,
                    com.konzy.evo_assist.client.features.fishing.FishingGoals.MAX_CUSTOM_EXPERIENCE));
            if (!input.isFocused()) input.value(ConfigFishing.customExperience);
        };
        input.onChange(text -> {
            ConfigFishing.setCustomExperience(text);
            // Accept incomplete input, but snap an excessive number to the cap immediately.
            if (text.replaceFirst("^0+", "").length() > 9) input.value(ConfigFishing.customExperience);
        });
        input.onSubmit(text -> { input.focus(false); refresh.run(); });
        input.onTick(refresh);
        refresh.run();
        return ui.row().size(100, 18).align(Align.CENTER).add(input);
    }

    static UiButton customGoalButton(Ui ui, Runnable apply) {
        var button = ui.button("evoassist.fishing.setCustom", () -> {
            if (ConfigFishing.customGoalReady()) apply.run();
        });
        Runnable refresh = () -> button.enabled(ConfigFishing.customGoalReady());
        button.onTick(refresh);
        refresh.run();
        return button;
    }
}
