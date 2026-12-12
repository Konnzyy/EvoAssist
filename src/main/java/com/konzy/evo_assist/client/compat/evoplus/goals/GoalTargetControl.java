package com.konzy.evo_assist.client.compat.evoplus.goals;

import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import ru.dargen.evoplus.api.ui.Align;
import ru.dargen.evoplus.api.ui.Ui;
import ru.dargen.evoplus.api.ui.UiContainer;

public final class GoalTargetControl {
    private GoalTargetControl() {}

    public static UiContainer create(Ui ui, String resetTooltip, boolean amount,
                                     Supplier<String> get, Consumer<String> edit,
                                     Predicate<String> valid, BooleanSupplier canReset, Runnable reset, Supplier<String> tooltip) {
        return create(ui, resetTooltip, amount, get, edit, valid, canReset, reset, tooltip, () -> null);
    }

    public static UiContainer create(Ui ui, String resetTooltip, boolean amount,
                              Supplier<String> get, Consumer<String> edit, Predicate<String> valid,
                              BooleanSupplier canReset, Runnable reset, Supplier<String> tooltip, Supplier<?> scope) {
        var input = ui.input(get.get(), "0").size(amount ? 100 : 60, 16).maxLength(amount ? 32 : 9);
        // Allow incomplete input while typing a decimal; only complete valid values become drafts.
        input.filter(value -> amount ? value.matches("\\d*(?:\\.\\d*)?[KMBTQkmbtq]?")
                : value.chars().allMatch(Character::isDigit));
        boolean[] refreshing = {false};
        Object[] displayedScope = {scope.get()};
        BooleanSupplier sameScope = () -> Objects.equals(displayedScope[0], scope.get());
        Runnable refresh = () -> {
            input.tooltip(tooltip.get().split("\\n"));
            boolean changedScope = !sameScope.getAsBoolean();
            if (!changedScope && input.isFocused()) return;
            String value = get.get();
            if (!changedScope && value.equals(input.getValue())) return;
            refreshing[0] = true;
            try {
                displayedScope[0] = scope.get();
                if (changedScope) input.focus(false);
                input.value(value);
            }
            finally { refreshing[0] = false; }
        };
        input.onChange(value -> {
            if (!refreshing[0] && sameScope.getAsBoolean() && valid.test(value)) edit.accept(value);
        });
        input.onSubmit(value -> {
            if (refreshing[0] || !sameScope.getAsBoolean()) return;
            if (valid.test(value)) edit.accept(value);
            input.focus(false);
            refresh.run();
        });
        input.onTick(refresh);
        refresh.run();
        var button = ui.iconButton("evo-plus:textures/gui/icon/setting/reset.png", 14, resetTooltip, () -> {
            if (!sameScope.getAsBoolean() || !canReset.getAsBoolean()) return;
            input.focus(false);
            reset.run();
            refresh.run();
        });
        Runnable refreshReset = () -> {
            button.tooltip(com.konzy.evo_assist.client.util.Texts.tr("evoassist.ui.reset"));
            button.visible(canReset.getAsBoolean());
        };
        var resetSlot = ui.stack(14, 18).add(button.position(0, 2)).onTick(refreshReset);
        refreshReset.run();
        return ui.row().size((amount ? 100 : 60) + 18, 18).spacing(4).align(Align.CENTER).add(resetSlot, input);
    }
}
