package com.konzy.evo_assist.client.compat.evoplus;

import com.konzy.evo_assist.client.config.ConfigFishing;
import com.konzy.evo_assist.client.features.fishing.FishingData;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import ru.dargen.evoplus.api.ui.*;

/** Exercises changing world/level while the settings row is already open. */
public final class FishingControlsChecks {
    private static final Map<Object, State> states = new IdentityHashMap<>();
    private static int checks;
    private static void check(boolean result, String message) {
        checks++;
        if (!result) throw new AssertionError(message);
    }
    private static final class State {
        boolean visible = true, focused, enabled = true;
        double width, height;
        Object value;
        List<?> options = List.of();
        List<String> tooltips = List.of();
        final List<Object> children = new ArrayList<>();
        Runnable tick = () -> {}, action = () -> {};
        Consumer<String> change, submit;
    }
    @SuppressWarnings("unchecked")
    private static <T> T element(Class<T> type, State state) {
        Object proxy = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, method, args) -> {
            switch (method.getName()) {
                case "isVisible": return state.visible;
                case "visible": state.visible = (boolean) args[0]; break;
                case "enabled": state.enabled = (boolean) args[0]; break;
                case "isEnabled": return state.enabled;
                case "getWidth": return state.width;
                case "getHeight": return state.height;
                case "isFocused": return state.focused;
                case "focus": state.focused = (boolean) args[0]; break;
                case "getOptions": return state.options;
                case "getValue": return state.value;
                case "value": state.value = args[0]; break;
                case "onTick": state.tick = (Runnable) args[0]; break;
                case "onChange": state.change = (Consumer<String>) args[0]; break;
                case "onSubmit": state.submit = (Consumer<String>) args[0]; break;
                case "getChildren": return state.children;
                case "clear": state.children.clear(); break;
                case "add": state.children.addAll(List.of((Object[]) args[0])); break;
                case "size": state.width = ((Number) args[0]).doubleValue(); state.height = ((Number) args[1]).doubleValue(); break;
                case "tooltip": state.tooltips = List.of((String[]) args[0]); break;
                case "position", "spacing", "align", "maxLength", "filter": break;
                default: throw new AssertionError(method);
            }
            return self;
        });
        states.put(proxy, state);
        return type.cast(proxy);
    }
    public static void main(String[] args) {
        Ui ui = (Ui) Proxy.newProxyInstance(Ui.class.getClassLoader(), new Class<?>[]{Ui.class}, (self, method, values) -> {
            var state = new State();
            return switch (method.getName()) {
                case "row" -> element(UiContainer.class, state);
                case "stack" -> { state.width = ((Number) values[0]).doubleValue(); state.height = ((Number) values[1]).doubleValue(); yield element(UiContainer.class, state); }
                case "select" -> { state.options = (List<?>) values[0]; state.value = values[1]; yield element(UiSelect.class, state); }
                case "input" -> { state.value = values[0]; yield element(UiInput.class, state); }
                case "iconButton" -> { state.action = (Runnable) values[3]; yield element(UiButton.class, state); }
                case "button" -> { state.action = (Runnable) values[values.length - 1]; yield element(UiButton.class, state); }
                default -> throw new AssertionError(method);
            };
        });
        ConfigFishing.world = FishingData.World.OVERWORLD;
        ConfigFishing.rarity = FishingData.Rarity.RARE;
        ConfigFishing.currentLevel = 1; ConfigFishing.targetLevel = 2;
        State row = states.get(FishingControls.level(ui,
                () -> java.util.stream.IntStream.range(ConfigFishing.world.firstLevel(), ConfigFishing.world.maxLevel()).mapToObj(Integer::toString).toList(),
                () -> ConfigFishing.currentLevel, ConfigFishing::selectCurrentLevel, () -> ConfigFishing.world.firstLevel()));
        State resetSlot = states.get(row.children.getFirst());
        State reset = states.get(resetSlot.children.getFirst());
        check(!reset.visible, "No current-level reset button at the world's minimum");
        ConfigFishing.selectCurrentLevel(8); row.tick.run();
        check(reset.visible, "Reset appears above the minimum");
        reset.action.run(); row.tick.run();
        check(ConfigFishing.currentLevel == 1 && !reset.visible, "Reset returns to the current world's minimum");
        check(resetSlot.visible && resetSlot.width == 14,
                "Hidden reset retains its fixed-width slot so the dropdown cannot shift");
        ConfigFishing.selectWorld(FishingData.World.END); row.tick.run();
        check(ConfigFishing.currentLevel == 16 && ConfigFishing.targetLevel == 17 && !reset.visible,
                "Changing world resets both levels without leaving an invalid target");
        check(states.get(row.children.getLast()).options.equals(List.of("16", "17", "18", "19", "20")),
                "An open dropdown refreshes its options after changing world");
        ConfigFishing.selectWorld(FishingData.World.NETHER); ConfigFishing.selectCurrentLevel(13);
        check(ConfigFishing.currentExperience == 102400, "Selecting Rare level 13 sets its minimum experience");
        State experienceRow = states.get(FishingControls.experience(ui));
        State input = states.get(experienceRow.children.getFirst()); input.tick.run();
        check(input.tooltips.getFirst().contains("102400–204799"), "Pet experience bounds are exact, not abbreviated");
        check(reset.tooltips.equals(List.of("Reset")), "Level reset has an explicit localized tooltip");
        input.change.accept("9999999");
        check(ConfigFishing.currentExperience == 204799, "Experience above the level is clamped");
        input.change.accept("1"); input.submit.accept("1");
        check(ConfigFishing.currentExperience == 102400 && input.value.equals("102400"), "Submitting a value below the level restores its minimum");
        State targetRow = states.get(FishingControls.level(ui,
                () -> java.util.stream.IntStream.rangeClosed(ConfigFishing.currentLevel + 1, ConfigFishing.world.maxLevel()).mapToObj(Integer::toString).toList(),
                () -> ConfigFishing.targetLevel, value -> ConfigFishing.targetLevel = value, () -> ConfigFishing.currentLevel + 1));
        State targetSlot = states.get(targetRow.children.getFirst());
        State targetReset = states.get(targetSlot.children.getFirst());
        check(!targetReset.visible, "No target reset at current level plus one");
        ConfigFishing.targetLevel = 16; targetRow.tick.run();
        check(targetReset.visible, "Higher target has a reset button");
        targetReset.action.run(); targetRow.tick.run();
        check(ConfigFishing.targetLevel == 14 && !targetReset.visible, "Target reset uses the selected current level");
        check(targetSlot.visible && targetSlot.width == 14, "Target dropdown also reserves reset space");
        var amount = new java.util.concurrent.atomic.AtomicReference<>("0");
        State goalRow = states.get(GoalTargetControl.create(ui, "reset", true, amount::get, amount::set,
                value -> { try { GoalInputs.blocks(value); return true; } catch (RuntimeException e) { return false; } },
                () -> amount.set("0"), () -> GoalInputs.tooltip(new java.math.BigDecimal("99999999"), "1.5M")));
        State goalInput = states.get(goalRow.children.getLast());
        check(goalInput.tooltips.equals(List.of("Allowed: 1–99.99M", "Example: 1.5M")),
                "Goal tooltip starts at one and contains a single example");
        check(states.get(goalRow.children.getFirst()).tooltips.equals(List.of("Reset")), "Goal reset has a localized tooltip");
        goalInput.change.accept("1.5M");
        check(amount.get().equals("1.5M"), "Block field accepts compact input");
        goalInput.change.accept("100M"); goalInput.submit.accept("100M");
        check(amount.get().equals("1.5M") && goalInput.value.equals("1.5M"), "Excess input restores the previous accepted draft");
        check(GoalInputs.blocks("99999999") == 99999999 && GoalInputs.blocks("5K") == 5000, "Exact block limit and shorthand");
        check(GoalInputs.blocks("0") == 0, "Zero still disables a goal despite the tooltip's lower bound");
        boolean fraction = false;
        try { GoalInputs.blocks("1.5"); } catch (IllegalArgumentException e) { fraction = true; }
        check(fraction, "Fractional blocks are rejected");
        check(com.konzy.evo_assist.client.util.NumberFormats.limit(new java.math.BigDecimal("99999999")).equals("99.99M")
                && com.konzy.evo_assist.client.util.NumberFormats.limit(new java.math.BigDecimal("999999999")).equals("999.99M"),
                "Limits are truncated without rounding beyond their exact maximum");
        check(com.konzy.evo_assist.client.util.NumberFormats.limit(new java.math.BigDecimal("999000000000000000")).equals("999Q")
                && com.konzy.evo_assist.client.util.NumberFormats.limit(new java.math.BigDecimal("1000000")).equals("1M"),
                "Whole limits omit decimal zeros");
        check(com.konzy.evo_assist.client.util.NumberFormats.compact(1000000).equals("1.00M"),
                "Widget number formatting is unchanged");
        var world = new java.util.concurrent.atomic.AtomicReference<>(FishingData.World.END);
        State worldRow = states.get(ChoiceControl.create(ui, List.of(FishingData.World.values()), world::get, world::set,
                FishingData.World.OVERWORLD, FishingData.World::label));
        State worldSlot = states.get(worldRow.children.getFirst());
        State worldReset = states.get(worldSlot.children.getFirst());
        check(worldReset.visible && worldReset.tooltips.equals(List.of("Reset")), "World choice reset is visible with a localized tooltip");
        worldReset.action.run(); worldRow.tick.run();
        check(world.get() == FishingData.World.OVERWORLD && !worldReset.visible && worldSlot.width == 14 && worldSlot.visible,
                "Reset restores Overworld without collapsing the reserved slot");
        check(states.get(worldRow.children.getLast()).value == FishingData.World.OVERWORLD, "Choice value refreshes after reset");
        var rarity = new java.util.concurrent.atomic.AtomicReference<>(FishingData.Rarity.LEGENDARY);
        State rarityRow = states.get(ChoiceControl.create(ui, List.of(FishingData.Rarity.values()), rarity::get, rarity::set,
                FishingData.Rarity.COMMON, FishingData.Rarity::label));
        State rarityReset = states.get(states.get(rarityRow.children.getFirst()).children.getFirst());
        check(rarityReset.tooltips.equals(List.of("Reset")), "Rarity reset has its own tooltip");
        rarityReset.action.run(); rarityRow.tick.run();
        check(rarity.get() == FishingData.Rarity.COMMON && !rarityReset.visible, "Rarity reset restores Common");
        System.out.println("Fishing UI checks passed: " + checks);
    }
}
