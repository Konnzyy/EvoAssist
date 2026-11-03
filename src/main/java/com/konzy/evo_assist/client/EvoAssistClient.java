package com.konzy.evo_assist.client;

import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.config.Config;
import com.konzy.evo_assist.client.config.ConfigFishing;
import com.konzy.evo_assist.client.features.fishing.FishingInventory;
import com.konzy.evo_assist.client.features.hunting.HuntingInventory;
import com.konzy.evo_assist.client.features.goals.AdditionalGoals;
import com.konzy.evo_assist.client.features.mine.MiningGoals;
import com.konzy.evo_assist.client.features.mine.MiningTracker;
import com.konzy.evo_assist.client.features.mine.blockPH.MiningStatistics;
import com.konzy.evo_assist.client.features.rewards.RewardStatistics;
import com.konzy.evo_assist.client.util.Texts;
import com.konzy.evo_assist.client.config.ConfigStorage;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import com.konzy.evo_assist.client.config.ConfigChat;
import com.konzy.evo_assist.client.features.chat.ChatGradient;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.LevelResource;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class EvoAssistClient implements ClientModInitializer {
    public static final String MODID = "evoassist";
    public static final Logger logger = LoggerFactory.getLogger("EvoAssist");
    public static final ConfigStorage configurator = new ConfigStorage();
    private static final KeyMapping MENU = new KeyMapping("key.evoassist.open_menu", GLFW.GLFW_KEY_RIGHT_CONTROL,
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MODID, "controls")));
    public static RewardStatistics rewardStatistics;
    public static MiningTracker mining;

    public static KeyMapping menuKey() { return MENU; }

    @Override
    public void onInitializeClient() {
        Texts.useTranslator(net.minecraft.client.resources.language.I18n::get);
        configurator.register(Config.class);
        ConfigFishing.normalize();
        if (com.konzy.evo_assist.client.config.ConfigChat.normalize()) configurator.saveConfig(Config.class);
        if (AdditionalGoals.normalizeConfiguredTargets()) configurator.saveConfig(Config.class);
        var config = FabricLoader.getInstance().getConfigDir();
        rewardStatistics = new RewardStatistics(config.resolve("evoassist_rewards.properties"),
                error -> logger.warn("Could not save rewards", error),
                reward -> AdditionalGoals.getInstance().reward(reward));
        MiningGoals.getInstance();
        mining = new MiningTracker(new MiningStatistics(config.resolve("evoassist_mining.properties"),
                error -> logger.warn("Could not save mining statistics", error)));
        registerEvents();
        registerCommands();
        KeyMappingHelper.registerKeyMapping(MENU);
        logger.info("EvoAssist addon initialized");
    }

    private static void registerEvents() {
        ClientSendMessageEvents.MODIFY_CHAT.register(message -> {
            var server = Minecraft.getInstance().getCurrentServer();
            return ChatGradient.decorate(message, server == null ? null : server.ip,
                    ConfigChat.gradientEnabled, ConfigChat.gradientLocal, ConfigChat.gradientGlobal,
                    ConfigChat.gradientClan, ConfigChat.gradientTrade,
                    ConfigChat.gradientStart, ConfigChat.gradientEnd);
        });
        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> mining.localBlockBreak(pos));
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (overlay) return;
            mining.message(message);
            rewardStatistics.receive(message.getString());
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            var server = client.getCurrentServer();
            String address = server != null ? server.ip : client.getSingleplayerServer() == null ? ""
                    : "singleplayer:" + client.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            mining.connect(address);
            FishingInventory.connect(address);
            HuntingInventory.connect(address);
            rewardStatistics.connect(address);
            AdditionalGoals.getInstance().connect(address);
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            mining.disconnect();
            FishingInventory.disconnect();
            HuntingInventory.disconnect();
            rewardStatistics.disconnect();
            AdditionalGoals.getInstance().disconnect();
            MiningGoals.getInstance().save();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            mining.tick();
            FishingInventory.tick(client);
            HuntingInventory.tick(client);
            EvoPlusIntegration.savePendingWidgetMigration();
            while (MENU.consumeClick()) EvoPlusIntegration.openWidgetSettings();
        });
    }

    private static void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
            for (String alias : new String[]{"ea", "eaw", "evoassist"})
                dispatcher.register(ClientCommands.literal(alias).executes(context -> {
                    Minecraft.getInstance().schedule(EvoPlusIntegration::openWidgetSettings);
                    return 1;
                }));
        });
    }
}
