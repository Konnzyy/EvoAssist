package com.konzy.evo_assist.client;

import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.config.Config;
import com.konzy.evo_assist.client.config.ConfigFishing;
import com.konzy.evo_assist.client.config.ConfigMining;
import com.konzy.evo_assist.client.config.ConfigStatistics;
import com.konzy.evo_assist.client.config.EvoAssistFiles;
import com.konzy.evo_assist.client.features.statistics.DailyStatisticsReset;
import com.konzy.evo_assist.client.features.reminders.DailyCreditsReminder;
import com.konzy.evo_assist.client.compat.diamondworld.DiamondWorldPackets;
import com.konzy.evo_assist.client.features.reminders.ReminderWarp;
import com.konzy.evo_assist.client.features.mine.RuneSetStats;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.konzy.evo_assist.client.features.boss.BossDamageHistory;
import com.konzy.evo_assist.client.features.reminders.ClanPrayerReminder;
import com.konzy.evo_assist.client.features.boss.BossHealthTracker;
import com.konzy.evo_assist.client.features.boss.BossKillStatistics;
import com.konzy.evo_assist.client.features.fishing.FishingInventory;
import com.konzy.evo_assist.client.features.fishing.FishingWarp;
import com.konzy.evo_assist.client.features.hunting.HuntingInventory;
import com.konzy.evo_assist.client.features.goals.AdditionalGoals;
import com.konzy.evo_assist.client.features.mine.MiningGoals;
import com.konzy.evo_assist.client.features.mine.MiningTracker;
import com.konzy.evo_assist.client.features.mine.blockPH.MiningStatistics;
import com.konzy.evo_assist.client.features.rewards.RewardStatistics;
import com.konzy.evo_assist.client.util.Texts;
import com.konzy.evo_assist.client.config.ConfigStorage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;
import java.util.StringJoiner;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import com.konzy.evo_assist.client.config.ConfigChat;
import com.konzy.evo_assist.client.features.chat.ChatGradient;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPlayerBlockBreakEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.dargen.evoplus.api.EvoPlusApi;

public final class EvoAssistClient implements ClientModInitializer {
    public static final String MODID = "evoassist";
    public static final Logger logger = LoggerFactory.getLogger("EvoAssist");
    public static final ConfigStorage configurator = new ConfigStorage();
    public static RewardStatistics rewardStatistics;
    public static BossKillStatistics bossKillStatistics;
    public static MiningTracker mining;
    private static String connectedAddress = "";
    private static boolean diamondWorld;
    public static DailyCreditsReminder dailyCredits;
    public static ClanPrayerReminder clanPrayer;
    private static String statisticsOriginId;
    private static StatisticsScope statisticsScope;
    private static long lastDailyCheck = Long.MIN_VALUE;

    @Override
    public void onInitializeClient() {
        try {
            EvoAssistFiles.migrate(FabricLoader.getInstance().getConfigDir());
        } catch (IOException error) {
            throw new UncheckedIOException("Could not migrate EvoAssist configuration", error);
        }
        Texts.useTranslator(net.minecraft.client.resources.language.I18n::get);
        configurator.register(Config.class);
        ConfigFishing.normalize();
        if (Config.initializeGoalChatDefaults()) configurator.saveConfig(Config.class);
        if (ConfigStatistics.normalize()) configurator.saveConfig(Config.class);
        if (com.konzy.evo_assist.client.config.ConfigChat.normalize()) configurator.saveConfig(Config.class);
        if (AdditionalGoals.normalizeConfiguredTargets()) configurator.saveConfig(Config.class);
        rewardStatistics = new RewardStatistics(EvoAssistFiles.resolve(EvoAssistFiles.REWARDS),
                error -> logger.warn("Could not save rewards", error),
                reward -> AdditionalGoals.getInstance().reward(reward));
        bossKillStatistics = new BossKillStatistics(EvoAssistFiles.resolve(EvoAssistFiles.BOSS_KILLS),
                error -> logger.warn("Could not load or save boss kill statistics", error));
        MiningGoals.getInstance();
        mining = new MiningTracker(new MiningStatistics(EvoAssistFiles.resolve(EvoAssistFiles.MINING),
                error -> logger.warn("Could not save mining statistics", error)));
        dailyCredits = new DailyCreditsReminder(EvoAssistFiles.resolve(EvoAssistFiles.DAILY_CREDITS),
                error -> logger.warn("Could not save daily credit reminders", error));
        DiamondWorldPackets.setBossDamageHistory(new BossDamageHistory());
        clanPrayer = new ClanPrayerReminder(EvoAssistFiles.resolve(EvoAssistFiles.CLAN_PRAYER),
                error -> logger.warn("Could not load or save clan prayer reminders", error));
        registerEvents();
        registerCommands();
        EvoAssistKeys.register();
        logger.info("EvoAssist addon initialized");
    }

    private static void registerEvents() {
        record PendingGradient(String message, String colors) {}
        PendingGradient[] pending = new PendingGradient[1];
        ClientSendMessageEvents.MODIFY_CHAT.register(message -> {
            pending[0] = null;
            if (com.konzy.evo_assist.client.compat.evoplus.boss.BossClanMessages.isSending()) return message;
            var server = Minecraft.getInstance().getCurrentServer();
            int start = ConfigChat.gradientStart;
            int end = ConfigChat.gradientEnd;
            String formatted = ChatGradient.decorate(message, server == null ? null : server.ip,
                    ConfigChat.gradientEnabled, ConfigChat.gradientLocal, ConfigChat.gradientGlobal,
                    ConfigChat.gradientClan, ConfigChat.gradientTrade, start, end);
            if (!message.equals(formatted)) pending[0] = new PendingGradient(formatted, ConfigChat.gradientHex(start, end));
            return formatted;
        });
        ClientSendMessageEvents.CHAT.register(message -> {
            var gradient = pending[0];
            pending[0] = null;
            if (gradient != null && gradient.message().equals(message) && ConfigChat.rememberGradient(gradient.colors())) {
                configurator.saveConfig(Config.class);
            }
        });
        ClientPlayerBlockBreakEvents.AFTER.register((level, player, pos, state) -> {
            refreshStatisticsScope();
            mining.localBlockBreak(pos);
        });
        ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
            if (overlay) return true;
            refreshStatisticsScope();
            String text = message.getString();
            if (diamondWorld) {
                rewardStatistics.receiveDungeonCompletions(text);
                rewardStatistics.receiveConsumedPotions(text);
                var player = Minecraft.getInstance().player;
                if (player != null) clanPrayer.connect(player.getUUID(), statisticsScope);
                clanPrayer.observeMessage(text);
                BossHealthTracker.INSTANCE.observeSystemChat(text);
                EvoPlusIntegration.observeBossResultChat(text);
                DiamondWorldPackets.observeFishingBoostChat(text, statisticsOriginId, statisticsScope);
            }
            boolean creditedShards = false;
            var otherLines = new StringJoiner("\n");
            for (String line : text.split("\\R")) {
                if (mining.message(line)) creditedShards = true;
                else if (!line.isBlank()) otherLines.add(line);
            }
            if (otherLines.length() > 0) rewardStatistics.receive(otherLines.toString());
            // Keep the entire component visible when it also contains another message.
            return !ConfigMining.hideShardMessages || !creditedShards || otherLines.length() > 0;
        });
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            var server = client.getCurrentServer();
            String address = server != null ? server.ip : client.getSingleplayerServer() == null ? ""
                    : "singleplayer:" + client.getSingleplayerServer().getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            connectedAddress = address;
            diamondWorld = ChatGradient.supportedServer(address);
            statisticsOriginId = null;
            if (diamondWorld) {
                dailyCredits.join(handler.getConnection());
                DiamondWorldPackets.join(handler.getConnection());
            } else changeStatisticsScope(StatisticsScope.resolve(address, null));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            rewardStatistics.clearDungeonSession();
            dailyCredits.disconnect();
            clanPrayer.disconnect();
            EvoPlusIntegration.clearBossResults();
            BossHealthTracker.INSTANCE.disconnect();
            DiamondWorldPackets.disconnect();
            connectedAddress = "";
            diamondWorld = false;
            statisticsOriginId = null;
            changeStatisticsScope(null);
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            bossKillStatistics.save();
            mining.disconnect();
            dailyCredits.disconnect();
            clanPrayer.save();
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            refreshStatisticsScope();
            EvoPlusIntegration.tickUpdates(diamondWorld && client.player != null && client.level != null);
            if (diamondWorld) {
                if (client.player != null) clanPrayer.connect(client.player.getUUID(), statisticsScope);
                String currentOrigin = client.player != null && client.level != null ? statisticsOriginId : null;
                DiamondWorldPackets.tick(currentOrigin, statisticsScope, Instant.now().getEpochSecond(),
                        EvoPlusIntegration::notifyRouletteReady);
                RuneSetStats.observeMenus(client, statisticsScope);
                EvoPlusIntegration.refreshFishingLocations();
                dailyCredits.tick(client, connectedAddress, currentOrigin, EvoPlusIntegration::notifyDailyCredits);
                BossHealthTracker.INSTANCE.tick();
                EvoPlusIntegration.flushBossResults();
                clanPrayer.tick(client, currentOrigin, EvoPlusIntegration::notifyClanPrayer);
            }
            mining.tick();
            FishingInventory.tick(client);
            HuntingInventory.tick(client);
            EvoPlusIntegration.savePendingWidgetMigration();
            EvoAssistKeys.tick(client);
        });
    }

    public static StatisticsScope statisticsScope() { return statisticsScope; }

    public static void refreshStatisticsScope() {
        if (!diamondWorld) return;
        var server = EvoPlusApi.getServer();
        String originId = server == null ? null : server.getOriginId();
        if (!Objects.equals(statisticsOriginId, originId)) {
            statisticsOriginId = originId;
            changeStatisticsScope(StatisticsScope.resolve(connectedAddress, originId));
        }
        applyDailyStatisticsReset();
    }

    private static void applyDailyStatisticsReset() {
        var scope = statisticsScope;
        if (!ConfigStatistics.dailyReset() || scope == null || !StatisticsScope.isModeKey(scope.key())) return;
        boolean fast = scope.isFastMode();
        if (!ConfigStatistics.modeReset(fast)) return;
        long now = System.currentTimeMillis();
        long second = Math.floorDiv(now, 1000);
        if (second == lastDailyCheck) return;
        lastDailyCheck = second;
        var instant = Instant.ofEpochMilli(now);
        var zone = ZoneId.systemDefault();
        var time = ConfigStatistics.resetTime();
        long day = DailyStatisticsReset.dueDay(instant, zone, time, Instant.ofEpochMilli(ConfigStatistics.scheduleStartedAt(fast)));
        if (day == Long.MIN_VALUE) return;
        boolean miningReset = mining.resetDaily(day, ConfigStatistics.resetMining, ConfigStatistics.resetPetShots);
        boolean rewardsReset = rewardStatistics.resetDaily(day, ConfigStatistics.resetBossRewards, ConfigStatistics.resetBossTokens, ConfigStatistics.resetKills, ConfigStatistics.resetClan);
        long goalDay = ConfigStatistics.resetGoalProgress
                ? DailyStatisticsReset.dueDay(instant, zone, time, Instant.ofEpochMilli(ConfigStatistics.goalResetStartedAt(fast)))
                : Long.MIN_VALUE;
        boolean goalsReset = goalDay != Long.MIN_VALUE
                && (MiningGoals.getInstance().resetDaily(goalDay) | AdditionalGoals.getInstance().resetDaily(goalDay));
        if (miningReset || rewardsReset || goalsReset) EvoPlusIntegration.notifyStatisticsReset(scope.mode());
    }

    private static void changeStatisticsScope(StatisticsScope next) {
        if (Objects.equals(statisticsScope, next)) return;
        if (bossKillStatistics != null) bossKillStatistics.clearPendingReward();
        statisticsScope = next;
        lastDailyCheck = Long.MIN_VALUE;
        if (next == null) {
            mining.disconnect();
            rewardStatistics.disconnect();
            FishingInventory.disconnect();
            HuntingInventory.disconnect();
            AdditionalGoals.getInstance().disconnect();
            MiningGoals.getInstance().disconnect();
        } else {
            MiningGoals.getInstance().selectScope(next.key());
            AdditionalGoals.getInstance().connect(next.key());
            FishingInventory.connect(next.key(), connectedAddress);
            HuntingInventory.connect(next.key(), connectedAddress);
            mining.connect(next.key());
            rewardStatistics.connect(next.key());
            rewardStatistics.initializeMythicRubies(bossKillStatistics == null ? 0 : bossKillStatistics.mythicRubies(next));
        }
        EvoPlusIntegration.statisticsScopeChanged();
    }

    private static void registerCommands() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> {
            for (String alias : new String[]{"ea", "eaw", "evoassist"})
                dispatcher.register(ClientCommands.literal(alias).executes(context -> {
                    Minecraft.getInstance().schedule(EvoPlusIntegration::openWidgetSettings);
                    return 1;
                }));
            // Route chat clicks through the same mode check as HUD clicks and shortcuts.
            var fishingWarp = ClientCommands.literal(FishingWarp.CHAT_ACTION);
            for (var warp : FishingWarp.values()) {
                fishingWarp.then(ClientCommands.literal(warp.destination()).executes(context -> warp.teleport() ? 1 : 0));
            }
            dispatcher.register(fishingWarp);
            var reminderWarp = ClientCommands.literal(ReminderWarp.CHAT_ACTION);
            for (var warp : ReminderWarp.values()) {
                reminderWarp.then(ClientCommands.literal(warp.destination()).executes(context -> warp.teleport() ? 1 : 0));
            }
            dispatcher.register(reminderWarp);
        });
    }
}
