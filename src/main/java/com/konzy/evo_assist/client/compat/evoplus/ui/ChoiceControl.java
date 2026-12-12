package com.konzy.evo_assist.client.compat.evoplus.ui;

import com.konzy.evo_assist.client.util.Texts;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import ru.dargen.evoplus.api.ui.Align;
import ru.dargen.evoplus.api.ui.Ui;
import ru.dargen.evoplus.api.ui.UiContainer;

public final class ChoiceControl {
    private ChoiceControl() {}

    public static <T> UiContainer create(Ui ui, List<T> options, Supplier<T> get, Consumer<T> set,
                                  T initial, Function<T, String> label) {
        boolean[] syncing = {false};
        var select = ui.select(options, get.get(), value -> Texts.tr(label.apply(value))).size(100, 16);
        select.onChange(value -> { if (!syncing[0]) set.accept(value); });
        var reset = ui.iconButton("evo-plus:textures/gui/icon/setting/reset.png", 14,
                "evoassist.ui.reset", () -> set.accept(initial));
        var slot = ui.stack(14, 18).add(reset.position(0, 2));
        Runnable refresh = () -> {
            reset.tooltip(Texts.tr("evoassist.ui.reset"));
            reset.visible(!Objects.equals(get.get(), initial));
            syncing[0] = true;
            try { if (!Objects.equals(select.getValue(), get.get())) select.value(get.get()); }
            finally { syncing[0] = false; }
        };
        var row = ui.row().size(118, 18).spacing(4).align(Align.CENTER).add(slot, select);
        row.onTick(refresh);
        refresh.run();
        return row;
    }
}
