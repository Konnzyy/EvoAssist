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
                case "position", "spacing", "align", "maxLength", "filter", "tooltip": break;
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
        ConfigFishing.customExperience = "";
        State customRow = states.get(FishingControls.customExperience(ui));
        State customInput = states.get(customRow.children.getFirst());
        var clicks = new java.util.concurrent.atomic.AtomicInteger();
        State setButton = states.get(FishingControls.customGoalButton(ui, clicks::incrementAndGet));
        check(!setButton.enabled, "Empty custom goal disables its button");
        customInput.change.accept("0"); setButton.tick.run();
        check(!setButton.enabled, "Zero custom goal disables its button");
        setButton.action.run();
        check(clicks.get() == 0, "An invalid draft cannot trigger goal creation even before the UI refreshes");
        customInput.change.accept("1"); setButton.tick.run();
        check(setButton.enabled, "Minimum custom goal enables its button");
        customInput.change.accept("1000000000"); customInput.submit.accept("1000000000");
        check(ConfigFishing.customExperience.equals("999999999") && customInput.value.equals("999999999"),
                "A billion is clamped to the agreed maximum in both storage and the visible field");
        customInput.change.accept("9999999999999999999");
        check(ConfigFishing.customExperience.equals("999999999"), "Overflowing pasted input is safely clamped");
        setButton.tick.run(); setButton.action.run();
        check(setButton.enabled && clicks.get() == 1, "Maximum custom goal remains actionable");
        customInput.change.accept(""); setButton.action.run();
        check(clicks.get() == 1, "Clearing the field prevents a stale enabled button from creating a goal");
        System.out.println("Fishing UI checks passed: " + checks);
    }
}
