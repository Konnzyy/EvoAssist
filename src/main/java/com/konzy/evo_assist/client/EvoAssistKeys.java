package com.konzy.evo_assist.client;

import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.config.Config;
import com.konzy.evo_assist.client.config.ConfigVisual;
import com.konzy.evo_assist.client.features.boss.BossHealthTracker;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;
import ru.dargen.evoplus.api.setting.type.KeyBind;
import ru.dargen.evoplus.api.setting.type.KeySetting;

public final class EvoAssistKeys {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(EvoAssistClient.MODID, "controls"));
    private static final KeyMapping MENU = new KeyMapping("key.evoassist.open_menu", GLFW.GLFW_KEY_RIGHT_CONTROL, CATEGORY);
    private static final Map<String, KeyMapping> KEYS = new LinkedHashMap<>();
    private static final Map<KeyMapping, Action> ACTIONS = new LinkedHashMap<>();
    private static final Map<KeyMapping, InputConstants.Key> LEGACY_KEYS = new LinkedHashMap<>();

    static {
        for (String id : List.of("resetMining", "resetPetShots", "resetBossRewards", "resetBossTokens", "resetKills", "resetClan",
                "blockGoal", "timeGoal", "moneyGoal", "shardGoal", "clanPointsGoal", "clanGoldGoal",
                "clanExperienceGoal", "toggleGradient", BossHealthTracker.KEY)) {
            KEYS.put(id, new KeyMapping("key.evoassist." + id, InputConstants.UNKNOWN.getValue(), CATEGORY));
        }
    }

    private EvoAssistKeys() {}

    static void register() {
        KeyMappingHelper.registerKeyMapping(MENU);
        KEYS.values().forEach(KeyMappingHelper::registerKeyMapping);
    }

    public static void bindMenu(KeySetting setting) {
        bind(setting, MENU);
    }

    public static void bindAction(KeySetting setting, String id, Runnable action) {
        var mapping = KEYS.get(id);
        if (mapping == null) throw new IllegalArgumentException("Unknown EvoAssist key: " + id);
        if (!ConfigVisual.actionKeysMigrated) {
            var previous = setting.get();
            if (previous != null && !previous.isUnbound()) LEGACY_KEYS.put(mapping, minecraftKey(previous));
        }
        ACTIONS.put(mapping, new Action(action));
        bind(setting, mapping);
    }

    private static void bind(KeySetting setting, KeyMapping mapping) {
        setting.bind(() -> {
            var key = InputConstants.getKey(mapping.saveString());
            if (key.getType() == InputConstants.Type.MOUSE) return KeyBind.mouse(key.getValue());
            return key.getType() == InputConstants.Type.KEYSYM ? KeyBind.keyboard(key.getValue()) : KeyBind.NONE;
        }, binding -> {
            var key = minecraftKey(binding);
            if (mapping.matches(key)) return;
            mapping.setKey(key);
            KeyMapping.resetMapping();
            Minecraft.getInstance().options.save();
        });
    }

    private static InputConstants.Key minecraftKey(KeyBind binding) {
        if (binding.isUnbound()) return InputConstants.UNKNOWN;
        var type = binding.getType() == KeyBind.Type.MOUSE ? InputConstants.Type.MOUSE : InputConstants.Type.KEYSYM;
        return type.getOrCreate(binding.getCode());
    }

    static void tick(Minecraft client) {
        migrate(client.options::save);
        while (MENU.consumeClick()) EvoPlusIntegration.openWidgetSettings();
        ACTIONS.forEach((mapping, action) -> action.tick(mapping, client));
    }

    private static final class Action {
        private final Runnable callback;
        private boolean held;

        private Action(Runnable callback) { this.callback = callback; }

        private void tick(KeyMapping mapping, Minecraft client) {
            if (pressed(mapping) && client.player != null && client.gui.screen() == null) callback.run();
        }

        private boolean pressed(KeyMapping mapping) {
            boolean clicked = mapping.consumeClick();
            while (mapping.consumeClick()) {
            }
            boolean pressed = clicked && !held && !mapping.isUnbound();
            held = mapping.isDown();
            return pressed;
        }
    }

    private static void migrate(Runnable saveOptions) {
        if (ConfigVisual.actionKeysMigrated || ACTIONS.size() != KEYS.size()) return;
        boolean changed = false;
        for (var entry : LEGACY_KEYS.entrySet()) {
            var mapping = entry.getKey();
            if (mapping.isUnbound()) {
                mapping.setKey(entry.getValue());
                changed = true;
            }
        }
        if (changed) {
            KeyMapping.resetMapping();
            saveOptions.run();
        }
        LEGACY_KEYS.clear();
        ConfigVisual.actionKeysMigrated = true;
        EvoAssistClient.configurator.saveConfig(Config.class);
    }
}
