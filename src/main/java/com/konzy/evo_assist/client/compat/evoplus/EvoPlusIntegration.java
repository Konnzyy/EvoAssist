package com.konzy.evo_assist.client.compat.evoplus;

import static com.konzy.evo_assist.client.util.Texts.tr;

import com.konzy.evo_assist.client.compat.evoplus.about.EvoPlusAbout;
import com.konzy.evo_assist.client.compat.evoplus.boss.BossClanMessages;
import com.konzy.evo_assist.client.compat.evoplus.boss.BossIcons;
import com.konzy.evo_assist.client.compat.evoplus.chat.ChatComponents;
import com.konzy.evo_assist.client.compat.evoplus.fishing.EvoPlusFishingPage;
import com.konzy.evo_assist.client.compat.evoplus.statistics.ResetDetails;
import com.konzy.evo_assist.client.compat.evoplus.widgets.PetIcons;
import com.konzy.evo_assist.client.compat.evoplus.widgets.RuneSetWidget;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.Config;
import com.konzy.evo_assist.client.config.ConfigBosses;
import com.konzy.evo_assist.client.config.ConfigClan;
import com.konzy.evo_assist.client.config.ConfigMining;
import com.konzy.evo_assist.client.config.ConfigStatistics;
import com.konzy.evo_assist.client.config.ConfigVisual;
import com.konzy.evo_assist.client.config.ConfigFishing;
import com.konzy.evo_assist.client.config.ConfigHunting;
import com.konzy.evo_assist.client.compat.diamondworld.DiamondWorldPackets;
import com.konzy.evo_assist.client.features.reminders.ReminderWarp;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.konzy.evo_assist.client.features.boss.BossDamageHistory;
import com.konzy.evo_assist.client.features.boss.BossResultQueue;
import com.konzy.evo_assist.client.features.boss.BossResultQueue.Kind;
import com.konzy.evo_assist.client.compat.diamondworld.DiamondWorldPackets.BossAverage;
import com.konzy.evo_assist.client.features.boss.BossHealthMeasurement.Health;
import com.konzy.evo_assist.client.features.boss.BossHealthMeasurement.Phase;
import com.konzy.evo_assist.client.features.boss.BossHealthMeasurement.View;
import com.konzy.evo_assist.client.features.boss.BossHealthTracker;
import com.konzy.evo_assist.client.features.boss.BossHealthTracker.Mode;
import com.konzy.evo_assist.client.features.fishing.FishingData;
import com.konzy.evo_assist.client.features.fishing.FishingGoals;
import com.konzy.evo_assist.client.features.fishing.FishingInventory;
import com.konzy.evo_assist.client.features.fishing.FishingSpots.Spot;
import com.konzy.evo_assist.client.features.fishing.FishingWarp;
import com.konzy.evo_assist.client.features.hunting.HuntingInventory;
import com.konzy.evo_assist.client.features.hunting.HuntingGoals;
import com.konzy.evo_assist.client.features.goals.AdditionalGoals;
import com.konzy.evo_assist.client.features.goals.AdditionalGoals.Type;
import com.konzy.evo_assist.client.features.mine.MiningGoals;
import com.konzy.evo_assist.client.features.mine.MiningTracker;
import com.konzy.evo_assist.client.features.rewards.RewardMessageParser;
import com.konzy.evo_assist.client.features.rewards.RewardStatistics;
import com.konzy.evo_assist.client.util.GoalAmount;
import com.konzy.evo_assist.client.util.NumberFormats;
import com.konzy.evo_assist.client.util.TimeFormat;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import org.slf4j.LoggerFactory;
import ru.dargen.evoplus.api.EvoPlusApi;
import ru.dargen.evoplus.api.addon.Addon;
import ru.dargen.evoplus.api.addon.EvoPlusAddon;
import ru.dargen.evoplus.api.data.Notification;
import ru.dargen.evoplus.api.setting.AddonSettings;
import ru.dargen.evoplus.api.setting.SettingContainer;

public final class EvoPlusIntegration implements EvoPlusAddon {
    private static final Pattern GOAL_AMOUNT = Pattern.compile("\\d+(?:[ .,'\\u00a0\\u202f]\\d+)*[KMBTQ]?");
    private static AddonSettings settings;
    private static EvoPlusSettings settingsUi;
    private static EvoPlusAbout about;
    private static EvoPlusWidget bossKillWidget;
    private static final BossResultQueue bossResults = new BossResultQueue();
    private static boolean widgetMigrationNeedsSave;

    @Override
    public void onInitialize(Addon addon) {
        settings = addon.getSettings();
        // EvoPlus loads each widget's saved state when it is registered.
        boolean initializeVisibility = !Files.isRegularFile(settings.getFile())
                || !ConfigVisual.widgetsInitializedForEvoPlus;
        boolean initializeBossHealth = initializeVisibility || !ConfigBosses.healthWidgetInitialized;
        boolean initializeBossKill = initializeVisibility || !ConfigBosses.killWidgetInitialized;
        boolean initializeBossDamage = initializeVisibility || !ConfigBosses.damageWidgetInitialized;
        registerWidgets(settings, initializeVisibility);
        settingsUi = new EvoPlusSettings(addon);
        settingsUi.register(initializeBossHealth, initializeBossKill, initializeBossDamage);
        about = new EvoPlusAbout(addon.getUi(), addon.getVersion());
        about.register(settings);
        if (initializeVisibility || initializeBossHealth || initializeBossKill || initializeBossDamage) {
            settings.save();
            ConfigVisual.widgetsInitializedForEvoPlus = true;
            ConfigBosses.healthWidgetInitialized = true;
            ConfigBosses.killWidgetInitialized = true;
            ConfigBosses.damageWidgetInitialized = true;
            widgetMigrationNeedsSave = true;
        }
        LoggerFactory.getLogger("EvoAssist").info(
                "Registered EvoAssist widgets in EvoPlus; initialized disabled visibility: {}", initializeVisibility);
    }

    public static void tickUpdates(boolean playing) {
        if (about == null) return;
        var update = about.tick(playing);
        if (update != null) {
            EvoPlusApi.showNotification(notification(tr("evoassist.about.notice", update.number()),
                    () -> EvoPlusAbout.openLink(update.url())));
        }
    }

    public static void openWidgetSettings() {
        if (settings == null) return;
        refreshFishingLocations();
        settings.open();
    }

    public static void refreshFishingLocations() { EvoPlusFishingPage.refreshLocations(); }

    public static void statisticsScopeChanged() {
        if (settingsUi != null) settingsUi.statisticsScopeChanged();
    }

    public static void savePendingWidgetMigration() {
        if (!widgetMigrationNeedsSave) return;
        ConfigVisual.widgetsInitializedForEvoPlus = true;
        EvoAssistClient.configurator.saveConfig(Config.class);
        widgetMigrationNeedsSave = false;
    }

    public static void notifyGoal(String message, boolean clan) {
        showGoalNotification(message, clan ? ConfigClan.goalNotifications : ConfigMining.goalNotifications,
                clan ? ConfigClan.goalChatMessages : ConfigMining.goalChatMessages);
    }

    public static Notification goalNotification(String message) {
        String body = GOAL_AMOUNT.matcher(message).replaceFirst(ChatFormatting.AQUA + "$0" + ChatFormatting.WHITE);
        return notification(body);
    }

    private static Notification notification(String body) {
        return notification(body, null);
    }

    private static Notification notification(String body, Runnable action) {
        String title = ChatFormatting.LIGHT_PURPLE + "Evo" + ChatFormatting.GOLD + "Assist";
        return Notification.builder().title(title).message(body).action(action)
                .duration(Duration.ofMillis(ConfigVisual.goalNoticeDurationMillis())).build();
    }

    public static void notifyStatisticsReset(String mode) {
        String key = "evoassist.ui.dailyReset.done";
        if (ConfigVisual.notificationChat && ConfigStatistics.dailyResetChat) {
            postChatNotice(Component.translatable(key, Component.literal(mode).withStyle(ChatFormatting.AQUA)));
        }
        if (ConfigVisual.notificationPopups && ConfigStatistics.dailyResetPopup) {
            EvoPlusApi.showNotification(notification(tr(key, ChatFormatting.AQUA + mode + ChatFormatting.WHITE)));
        }
    }

    public static boolean notifyMiningRateMilestone(long rate) {
        boolean chat = ConfigVisual.notificationChat && ConfigMining.rateMilestoneChat;
        boolean popup = ConfigVisual.notificationPopups && ConfigMining.rateMilestonePopup;
        if ((!chat && !popup) || !inWorld()) return false;
        String key = "evoassist.ui.rateMilestone.reached";
        String amount = ResetDetails.amount(BigDecimal.valueOf(rate));
        ChatFormatting color = miningRateColor(rate);
        if (chat) postChatNotice(Component.translatable(key, Component.literal(amount).withStyle(color)));
        if (popup) EvoPlusApi.showNotification(notification(tr(key, color + amount + ChatFormatting.WHITE)));
        return true;
    }

    public static boolean notifyRouletteReady() {
        boolean chat = ConfigVisual.notificationChat && ConfigVisual.rouletteReminderChat;
        boolean popup = ConfigVisual.notificationPopups && ConfigVisual.rouletteReminderPopup;
        String key = "evoassist.ui.rouletteReminder.ready";
        return showReminder(key, ReminderWarp.SPAWN, chat, popup);
    }

    public static void notifyFishingGoal(String message) {
        showGoalNotification(message, ConfigFishing.goalNotifications, ConfigFishing.goalChatMessages);
    }

    public static boolean notifyDailyCredits(String reward) {
        boolean chat = ConfigVisual.notificationChat && ConfigVisual.dailyCreditsChat;
        boolean popup = ConfigVisual.notificationPopups && ConfigVisual.dailyCreditsPopup;
        return showReminder("evoassist.ui.dailyCredits.check", ReminderWarp.HUB, chat, popup, reward);
    }

    public static boolean notifyClanPrayer() {
        if (!inWorld()) return false;
        boolean chat = ConfigVisual.notificationChat && ConfigVisual.clanPrayerChat;
        boolean popup = ConfigVisual.notificationPopups && ConfigVisual.clanPrayerPopup;
        String key = "evoassist.ui.clanPrayer.ready";
        return showReminder(key, ReminderWarp.CLAN_BASE, chat, popup);
    }

    private static boolean showReminder(String key, ReminderWarp warp, boolean chat, boolean popup, Object... args) {
        if (chat) Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(reminderChat(key, warp, args));
        if (popup) EvoPlusApi.showNotification(reminderPopup(key, warp, args));
        return chat || popup;
    }

    static Component reminderChat(String key, ReminderWarp warp, Object... args) {
        return clickableChat(Component.translatable(key, args), "/" + ReminderWarp.CHAT_ACTION + " " + warp.destination(),
                warp.hoverKey());
    }

    static Notification reminderPopup(String key, ReminderWarp warp, Object... args) {
        return notification(tr(key, args), warp::teleport);
    }

    public static boolean fishExperienceWidgetEnabled() { return EvoPlusFishingPage.experienceWidgetEnabled(); }

    public static void notifyFishingRecovery(Spot spot) {
        boolean chat = ConfigVisual.notificationChat && ConfigFishing.biteRecoveryChat;
        boolean popup = ConfigVisual.notificationPopups && ConfigFishing.biteRecoveryPopup;
        if (!chat && !popup) return;
        if (!inWorld() || EvoPlusFishingPage.availableLocations().isEmpty()) return;
        if (chat) {
            Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(fishingRecoveryChat(spot));
        }
        if (popup) {
            EvoPlusApi.showNotification(fishingRecoveryPopup(spot));
        }
    }

    static Component fishingRecoveryChat(Spot spot) {
        var body = Component.translatable("evoassist.fishing.biteNotices.message",
                Component.literal(spot.name()).withStyle(ChatFormatting.YELLOW),
                Component.translatable("evoassist.fishing.biteNotices.restored").withStyle(ChatFormatting.GREEN));
        return fishingWarpChat(spot, body);
    }

    public static boolean notifyFishingBoost(Spot spot) {
        if (!inWorld()) return false;
        boolean chat = ConfigVisual.notificationChat && ConfigFishing.biteBoostChat;
        boolean popup = ConfigVisual.notificationPopups && ConfigFishing.biteBoostPopup;
        String key = "evoassist.fishing.biteBoost.message";
        if (chat) {
            var body = Component.translatable(key, Component.literal(spot.name()).withStyle(ChatFormatting.YELLOW));
            Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(fishingWarpChat(spot, body));
        }
        if (popup) {
            var warp = FishingWarp.forSpot(spot.id());
            EvoPlusApi.showNotification(notification(tr(key, ChatFormatting.YELLOW + spot.name() + ChatFormatting.WHITE),
                    warp == null ? null : warp::teleport));
        }
        return chat || popup;
    }

    private static Component fishingWarpChat(Spot spot, MutableComponent body) {
        var warp = FishingWarp.forSpot(spot.id());
        if (warp == null) return chatPrefix().append(body.withStyle(ChatFormatting.WHITE));
        return clickableChat(body, "/" + FishingWarp.CHAT_ACTION + " " + warp.destination(), "evoassist.fishing.warp.hover");
    }

    private static Component clickableChat(MutableComponent body, String command, String hoverKey) {
        return chatPrefix().append(body.withStyle(ChatFormatting.WHITE)).withStyle(style -> style
                .withClickEvent(new ClickEvent.RunCommand(command))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable(hoverKey).withStyle(ChatFormatting.GREEN))));
    }

    static Notification fishingRecoveryPopup(Spot spot) {
        var warp = FishingWarp.forSpot(spot.id());
        return notification(tr("evoassist.fishing.biteNotices.message", ChatFormatting.YELLOW + spot.name() + ChatFormatting.WHITE,
                ChatFormatting.GREEN + tr("evoassist.fishing.biteNotices.restored") + ChatFormatting.WHITE),
                warp == null ? null : warp::teleport);
    }

    public static void notifyHuntingGoal(String message) {
        showGoalNotification(message, ConfigHunting.goalNotifications, ConfigHunting.goalChatMessages);
    }

    private static void showGoalNotification(String message, boolean popup, boolean chat) {
        if (!(popup && ConfigVisual.notificationPopups) && !(chat && ConfigVisual.notificationChat)) return;
        var client = Minecraft.getInstance();
        client.execute(() -> {
            if (chat && ConfigVisual.notificationChat) client.gui.hud.getChat().addClientSystemMessage(goalChatMessage(message));
            if (popup && ConfigVisual.notificationPopups) EvoPlusApi.showNotification(goalNotification(message));
        });
    }

    private static MutableComponent chatPrefix() {
        return Component.empty()
                .append(Component.literal("[").withStyle(ChatFormatting.GRAY))
                .append(Component.literal("Evo").withStyle(ChatFormatting.LIGHT_PURPLE))
                .append(Component.literal("Assist").withStyle(ChatFormatting.GOLD))
                .append(Component.literal("] ").withStyle(ChatFormatting.GRAY));
    }

    public static void postChatNotice(Component message) {
        Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(
                chatPrefix().append(message.copy().withStyle(ChatFormatting.WHITE)));
    }

    private static boolean bossChatEnabled(Mode mode) {
        return ConfigVisual.notificationChat && (mode == Mode.TIMED ? ConfigBosses.healthChat : ConfigBosses.killChat);
    }

    public static boolean bossKillTrackingEnabled() {
        return ConfigBosses.killClanChat || bossChatEnabled(Mode.KILL_TIME) || bossKillWidget != null && bossKillWidget.enabled();
    }

    public static void postBossHealthChat(Mode mode, String key, Object... args) {
        if (bossChatEnabled(mode) && inWorld()) postChatNotice(bossChatComponent(key, args));
    }

    static Component bossChatComponent(String key, Object... args) {
        return ChatComponents.styled(tr(key, args));
    }

    public static void postBossHealthStarted(Health health, int seconds) {
        postBossHealthChat(Mode.TIMED, "evoassist.bossHealth.started", bossHealthLine(health),
                ChatFormatting.AQUA + formatBossMessageTime(seconds) + ChatFormatting.WHITE);
        BossClanMessages.send(bossStartText(health, seconds));
    }

    static String bossStartText(Health health, int seconds) {
        return tr("evoassist.bossHealth.started", bossHealthLine(health),
                ChatFormatting.AQUA + formatBossMessageTime(seconds) + ChatFormatting.WHITE);
    }

    static String bossResultText(View result, boolean interrupted) {
        return bossResultText(Mode.TIMED, result, interrupted);
    }

    static String bossResultText(Mode mode, View result, boolean interrupted) {
        String text = tr("evoassist.bossHealth.result", bossName(result.current()), bossHealthChange(result),
                ChatFormatting.AQUA + formatBossMessageTime(mode, result.seconds()) + ChatFormatting.WHITE);
        return interrupted ? text + " " + ChatFormatting.RED + tr("evoassist.bossHealth.interruptedStatus") : text;
    }

    public static void postBossMidpoint(View result) {
        String text = bossResultText(result, false);
        if (bossChatEnabled(Mode.TIMED) && inWorld()) postChatNotice(ChatComponents.styled(text));
        BossClanMessages.send(text);
    }

    public static void postBossHealthInterrupted(Mode mode, View result, boolean sameArena) {
        if (result.seconds() <= 0) {
            if (bossChatEnabled(mode) && inWorld()) {
                postChatNotice(Component.empty().append(Component.translatable("evoassist.bossHealth.interrupted")
                        .withStyle(ChatFormatting.RED)));
            }
            return;
        }
        if (bossChatEnabled(mode) && inWorld()) postChatNotice(ChatComponents.styled(bossResultText(mode, result, true)));
        if (mode == Mode.TIMED && sameArena) BossClanMessages.send(bossResultText(mode, result, true));
    }

    public static void postBossPhaseResult(View result) {
        String text = bossPhaseResultText(result);
        if (bossChatEnabled(Mode.TIMED) && inWorld()) postChatNotice(ChatComponents.styled(text));
        BossClanMessages.send(text);
    }

    static String bossPhaseResultText(View result) {
        return tr("evoassist.bossHealth.phaseResult", bossName(result.current()), bossPhaseBadge(result.phase()),
                bossHealthChange(result), ChatFormatting.AQUA + formatBossMessageTime(result.seconds()) + ChatFormatting.WHITE);
    }

    public static boolean postBossPhase(Mode mode, Health health, Phase phase, long seconds) {
        boolean local = bossChatEnabled(mode);
        boolean clan = mode == Mode.KILL_TIME && ConfigBosses.killClanChat;
        if ((!local && !clan) || !inWorld()) return false;
        var message = bossChatComponent("evoassist.bossHealth.phaseCompleted", bossName(health), bossPhaseBadge(phase), phase.number(),
                ChatFormatting.AQUA + formatBossMessageTime(mode, seconds) + ChatFormatting.WHITE);
        if (clan) BossClanMessages.sendBattle(tr("evoassist.bossHealth.phaseCompleted", bossName(health),
                bossPhaseBadge(phase), phase.number(), ChatFormatting.AQUA + formatBossMessageTime(mode, seconds) + ChatFormatting.WHITE));
        if (local) {
            if (health.hp() != null && health.hp().signum() == 0) {
                queueBossResult(health.name(), Kind.PHASE, () -> {
                    if (bossChatEnabled(mode) && inWorld()) postChatNotice(message);
                });
            } else postChatNotice(message);
        }
        return true;
    }

    public static void postBossHealthResult(Mode mode, View result, long elapsedSeconds, String origin) {
        String time = ChatFormatting.AQUA + formatBossMessageTime(mode, elapsedSeconds) + ChatFormatting.WHITE;
        Runnable showResult;
        if (mode == Mode.TIMED) {
            BossClanMessages.send(bossResultText(result, false));
            showResult = () -> postBossHealthChat(mode, "evoassist.bossHealth.result",
                    bossName(result.current()), bossHealthChange(result), time);
        } else {
            String name = bossKillName(result.current(), origin);
            BossClanMessages.sendBattle(tr("evoassist.bossKill.result", name, time));
            showResult = () -> postBossHealthChat(mode, "evoassist.bossKill.result", name, time);
        }
        if (result.current().percent() == 0) {
            queueBossResult(result.current().name(), mode == Mode.KILL_TIME ? Kind.VICTORY : Kind.MEASUREMENT, showResult);
        } else showResult.run();
    }

    static String bossKillName(Health health, String origin) {
        String spawn = StatisticsScope.spawnNumber(origin);
        String name = bossName(health);
        if (spawn == null) return name;
        return ChatFormatting.DARK_GRAY + "[" + ChatFormatting.YELLOW + "#" + spawn
                + ChatFormatting.DARK_GRAY + "] " + name;
    }

    static void registerBossHealthWidget(SettingContainer section, Mode mode, boolean initialize) {
        String id = mode == Mode.TIMED ? "boss_health_measurement" : "boss_kill_time";
        String title = mode == Mode.TIMED ? "evoassist.bossHealth.widget" : "evoassist.bossKill.widget";
        var widget = new EvoPlusWidget(section, id, title, title + ".hint", initialize, false,
                () -> inWorld() && BossHealthTracker.INSTANCE.view(mode) != null,
                () -> bossHealthContent(mode, BossHealthTracker.INSTANCE.view(mode)));
        if (mode == Mode.KILL_TIME) bossKillWidget = widget;
    }

    static void registerBossDamageWidget(SettingContainer section, boolean initialize) {
        String title = "evoassist.bossDamage.widget";
        new EvoPlusWidget(section, "boss_personal_damage", title, title + ".hint", initialize, false,
                () -> inWorld() && DiamondWorldPackets.bossDamage(EvoAssistClient.statisticsScope()) != null,
                () -> bossDamageContent(DiamondWorldPackets.bossDamage(EvoAssistClient.statisticsScope())));
    }

    static EvoPlusWidget.Content bossDamageContent(BossDamageHistory.Result damage) {
        if (damage == null) damage = new BossDamageHistory.Result(tr("evoassist.bossHealth.example"), 430, 153, false);
        String name = damage.name().isBlank() ? tr("evoassist.bossDamage.unknown") : damage.name();
        String boss = bossName(name, damage.level(), bossLevelColor(damage.raid()));
        String amount = ResetDetails.amount(BigDecimal.valueOf(damage.amount()));
        return new EvoPlusWidget.Content("minecraft:textures/item/netherite_sword.png", 14,
                List.of(boss + ChatFormatting.DARK_GRAY + ": " + ChatFormatting.RED + amount + "❤"))
                .withItem(BossIcons.icon(damage)).withIconYOffset(-1);
    }

    public static void notifyBossAverage(BossAverage result) {
        if (BossHealthTracker.INSTANCE.trackingSuppressed()) return;
        if (ConfigVisual.notificationChat && ConfigBosses.averageDamageChat && inWorld()) {
            queueBossResult(result.name(), Kind.AVERAGE, () -> {
                if (ConfigVisual.notificationChat && ConfigBosses.averageDamageChat && inWorld()) postChatNotice(bossAverageChat(result));
            });
        }
    }

    static Component bossAverageChat(BossAverage result) {
        var boss = Component.literal(result.name()).withStyle(ChatFormatting.GOLD)
                .append(Component.literal(" [").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(Integer.toString(result.level())).withStyle(bossLevelColor(result.raid())))
                .append(Component.literal("]").withStyle(ChatFormatting.DARK_GRAY));
        return Component.translatable("evoassist.bossDamage.average.message", boss,
                Component.literal(ResetDetails.amount(result.amount()) + "❤").withStyle(ChatFormatting.RED))
                .withStyle(ChatFormatting.WHITE);
    }

    private static String bossResultContext() {
        var scope = EvoAssistClient.statisticsScope();
        var server = EvoPlusApi.getServer();
        return (scope == null ? "" : scope.key()) + "/" + (server == null ? "" : server.getOriginId());
    }

    private static void queueBossResult(String name, Kind kind, Runnable action) {
        bossResults.add(bossResultContext(), BossHealthTracker.normalized(name), kind, action, System.nanoTime());
    }

    public static void expectBossResult(String name) {
        if (inWorld()) bossResults.expect(bossResultContext(), BossHealthTracker.normalized(name), System.nanoTime());
    }

    public static void observeBossResultChat(String text) {
        bossResults.observe(bossResultContext(), ChatFormatting.stripFormatting(text).strip());
    }

    public static void flushBossResults() {
        if (BossHealthTracker.INSTANCE.trackingSuppressed()) bossResults.clear();
        else bossResults.flush(System.nanoTime());
    }
    public static void clearBossResults() { bossResults.clear(); BossIcons.clear(); }

    static EvoPlusWidget.Content bossHealthContent(Mode mode, View view) {
        if (view == null) {
            var example = new Health(null, tr("evoassist.bossHealth.example"), 430, false, 72, BigDecimal.valueOf(85_045), null);
            var initial = new Health(null, example.name(), example.level(), example.raid(), 88, BigDecimal.valueOf(103_944), null);
            view = new View(example, initial, -16, BigDecimal.valueOf(-18_899), 24, mode == Mode.TIMED, false, false, null);
        }
        String time = ChatFormatting.AQUA + formatBossTime(view.seconds());
        String timeKey = view.countdown() ? "evoassist.bossHealth.remaining" : "evoassist.bossKill.elapsed";
        var initial = view.initial();
        String health = bossHealthLine(view.current(), bossLevelColor(view.current().raid()));
        if (view.phase() != null) health += " " + bossPhaseBadge(view.phase());
        var lines = new java.util.ArrayList<>(List.of(health,
                ChatFormatting.GREEN + tr("evoassist.bossHealth.initial", bossHealthAmount(initial.percent(), initial.hp(), false)),
                ChatFormatting.GREEN + tr("evoassist.bossHealth.change", bossHealthChange(view)),
                ChatFormatting.WHITE + tr(timeKey, time)));
        if (view.waitingForBar()) lines.add(ChatFormatting.YELLOW + tr("evoassist.bossHealth.waiting"));
        if (view.interrupted()) lines.add(ChatFormatting.RED + tr("evoassist.bossHealth.interruptedStatus"));
        if (view.phaseCompleted()) lines.add(ChatFormatting.GREEN + tr("evoassist.bossHealth.phaseFinished"));
        return new EvoPlusWidget.Content("minecraft:textures/item/netherite_sword.png", 0, lines);
    }

    static String formatBossMessageTime(long seconds) {
        return TimeFormat.seconds(seconds, ConfigBosses.messageTimeFormat);
    }

    static String formatBossMessageTime(Mode mode, long seconds) {
        return TimeFormat.seconds(seconds, mode == Mode.TIMED ? ConfigBosses.messageTimeFormat : ConfigBosses.killMessageTimeFormat);
    }

    private static String formatBossTime(long seconds) {
        return TimeFormat.seconds(seconds, TimeFormat.Style.COMPACT);
    }

    public static String bossHealthLine(Health health) {
        return bossHealthLine(health, bossLevelColor(health.raid()));
    }

    private static String bossHealthLine(Health health, ChatFormatting levelColor) {
        return bossName(health.name(), health.level(), levelColor) + ChatFormatting.DARK_GRAY
                + ": " + bossHealthAmount(health.percent(), health.hp(), false);
    }

    private static String bossPhaseBadge(Phase phase) {
        return ChatFormatting.DARK_GRAY + "[" + ChatFormatting.AQUA + phase.label()
                + ChatFormatting.DARK_GRAY + "]" + ChatFormatting.WHITE;
    }

    private static String bossName(Health health) {
        return bossName(health.name(), health.level(), bossLevelColor(health.raid())) + ChatFormatting.WHITE;
    }

    static ChatFormatting bossLevelColor(boolean raid) {
        return raid ? ChatFormatting.AQUA : ChatFormatting.GOLD;
    }

    static String bossName(String boss, int level, ChatFormatting levelColor) {
        String name = ChatFormatting.GOLD + boss;
        if (level > 0) name += " " + ChatFormatting.DARK_GRAY + "[" + levelColor
                + level + ChatFormatting.DARK_GRAY + "]";
        return name;
    }

    private static String bossHealthChange(View view) {
        return bossHealthAmount(view.percentChange(), view.hpChange(), true);
    }

    private static String bossHealthAmount(double percent, BigDecimal hp, boolean showSign) {
        var rounded = BigDecimal.valueOf(percent).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros();
        int sign = rounded.signum() == 0 && hp != null ? hp.signum() : rounded.signum();
        String prefix = sign < 0 ? "−" : sign > 0 && showSign ? "+" : "";
        String value = ChatFormatting.YELLOW + prefix + rounded.abs().toPlainString() + "%";
        if (hp != null) value += " " + ChatFormatting.DARK_GRAY + "(" + ChatFormatting.RED
                + ResetDetails.amount(hp.abs()) + "❤" + ChatFormatting.DARK_GRAY + ")";
        return value + ChatFormatting.WHITE;
    }

    static Component goalChatMessage(String message) {
        var chat = chatPrefix();
        var amount = GOAL_AMOUNT.matcher(message);
        if (!amount.find()) return chat.append(Component.literal(message).withStyle(ChatFormatting.WHITE));
        return chat.append(Component.literal(message.substring(0, amount.start())).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(amount.group()).withStyle(ChatFormatting.AQUA))
                .append(Component.literal(message.substring(amount.end())).withStyle(ChatFormatting.WHITE));
    }

    // Separate registration from game state so registration and persistence can be checked without a client.
    public static void registerWidgets(AddonSettings settings, boolean initializeVisibility) {
        var mining = settings.category("mining", "evoassist.page.mining.title");
        widget(mining.section("pet_shots", "evoassist.ui.petShots.title"), "pet_mine_shots", "petShotsWidget", initializeVisibility,
                () -> inWorld() && MiningTracker.getInstance() != null && MiningTracker.getInstance().isConnected(),
                EvoPlusIntegration::petShotsContent);
        RuneSetWidget.register(mining.section("runes", "evoassist.runes.title"), initializeVisibility);
        widget(mining.section("statistics", "evoassist.ui.miningStatistics.title"), "mining_statistics", "miningWidget", initializeVisibility,
                () -> inWorld() && MiningTracker.getInstance() != null && MiningTracker.getInstance().isConnected(),
                EvoPlusIntegration::miningContent);
        var goals = settings.category("mining_goals", "evoassist.page.mining_goals.title");
        widget(goals, "block_goal", "blockGoalWidget", initializeVisibility,
                () -> rewardsAvailable() && MiningGoals.getInstance().blockGoal().active(), () -> miningGoalContent(true));
        widget(goals, "time_goal", "timeGoalWidget", initializeVisibility,
                () -> rewardsAvailable() && MiningGoals.getInstance().timeGoal().active(), () -> miningGoalContent(false));
        additionalWidget(goals, Type.MONEY, initializeVisibility);
        additionalWidget(goals, Type.SHARDS, initializeVisibility);
        var bosses = settings.category("bosses", "evoassist.page.bosses.title");
        var bossRewards = bosses.section("rewards", "evoassist.section.bossRewards");
        var rewardsWidget = new EvoPlusWidget(bossRewards, "boss_rewards", "evoassist.ui.bossWidget.title",
                "evoassist.ui.bossWidget.hint", initializeVisibility, false,
                EvoPlusIntegration::rewardsAvailable, () -> rewardsContent(false));
        bossRewards.toggle("show_mythic_rubies", "evoassist.bossKills.rubies.widget", false)
                .description("evoassist.bossKills.rubies.widget.hint")
                .visible(rewardsWidget::enabled)
                .bind(() -> ConfigBosses.showMythicRubies, value -> ConfigBosses.showMythicRubies = value);
        widget(bosses.section("rewards", "evoassist.section.bossRewards"), "boss_tokens", "bossTokensWidget", initializeVisibility,
                EvoPlusIntegration::rewardsAvailable, EvoPlusIntegration::tokensContent);
        var kills = settings.category("kills", "evoassist.page.kills.title");
        widget(kills, "player_kills", "killsWidget", initializeVisibility,
                EvoPlusIntegration::rewardsAvailable, EvoPlusIntegration::killsContent);
        var clan = settings.category("clan", "evoassist.page.clan.title");
        widget(clan, "clan_statistics", "clanWidget", initializeVisibility,
                EvoPlusIntegration::rewardsAvailable, () -> rewardsContent(true));
        var clanGoals = settings.category("clan_goals", "evoassist.page.clan_goals.title");
        additionalWidget(clanGoals, Type.CLAN_POINTS, initializeVisibility);
        additionalWidget(clanGoals, Type.CLAN_GOLD, initializeVisibility);
        additionalWidget(clanGoals, Type.CLAN_EXPERIENCE, initializeVisibility);
        var hunting = settings.category("hunting", "evoassist.page.hunting.title");
        widget(hunting, "souls", "soulsWidget", initializeVisibility,
                () -> inWorld() && HuntingInventory.goals().connected() && HuntingInventory.goals().ready(),
                () -> soulsContent(HuntingInventory.goals().count(FishingData.World.OVERWORLD),
                        HuntingInventory.goals().count(FishingData.World.NETHER), HuntingInventory.goals().count(FishingData.World.END)).withItem(HuntingInventory.icon()));
        widget(hunting, "hunting_goal", "huntingGoalWidget", initializeVisibility,
                () -> inWorld() && HuntingInventory.goals().connected() && HuntingInventory.goals().ready()
                        && HuntingInventory.goals().goal() != null,
                () -> huntingContent(HuntingInventory.goals().goal(), HuntingInventory.goals().progress())
                        .withItem(HuntingInventory.icon(HuntingInventory.goals().goal() == null
                                ? FishingData.World.OVERWORLD : HuntingInventory.goals().goal().world())));
        var fishing = settings.category("fishing_goals", "evoassist.page.fishing_goals.title");
        widget(fishing, "fishing_goal", "fishingGoalWidget", initializeVisibility,
                () -> inWorld() && FishingInventory.goals().connected() && FishingInventory.goals().ready()
                        && FishingInventory.goals().goal() != null, EvoPlusIntegration::fishingContent);
        EvoPlusFishingPage.register(settings, initializeVisibility);
    }

    private static void widget(SettingContainer category, String id, String key, boolean initializeVisibility,
                               BooleanSupplier available, Supplier<EvoPlusWidget.Content> content) {
        // Let EvoPlus translate metadata when displayed, including after a language switch.
        new EvoPlusWidget(category, id, "evoassist.ui." + key + ".title",
                "evoassist.ui." + key + ".hint", initializeVisibility, false, available, content);
    }

    private static void additionalWidget(SettingContainer category, Type type, boolean initializeVisibility) {
        String key = switch (type) {
            case MONEY -> "moneyGoalWidget";
            case SHARDS -> "shardGoalWidget";
            case CLAN_POINTS -> "clanPointsGoalWidget";
            case CLAN_GOLD -> "clanGoldGoalWidget";
            case CLAN_EXPERIENCE -> "clanExperienceGoalWidget";
        };
        widget(category, type.name().toLowerCase(java.util.Locale.ROOT) + "_goal", key, initializeVisibility,
                () -> inWorld() && AdditionalGoals.getInstance().connected()
                        && AdditionalGoals.getInstance().goal(type).active(),
                () -> additionalGoalContent(type));
    }

    public static boolean inWorld() {
        var client = Minecraft.getInstance();
        return client.player != null && client.level != null;
    }

    private static boolean rewardsAvailable() {
        return inWorld() && EvoAssistClient.rewardStatistics != null && EvoAssistClient.rewardStatistics.isConnected();
    }

    private static EvoPlusWidget.Content content(String texture, int size, String... lines) {
        return new EvoPlusWidget.Content("minecraft:textures/" + texture + ".png", size, List.of(lines));
    }

    private static String resources(long blocks, long money, long shards) {
        return resources(blocks, money, shards, true, true);
    }

    static String resources(long blocks, long money, long shards, boolean showMoney, boolean showShards) {
        return resources(blocks, BigDecimal.valueOf(money), shards, showMoney, showShards);
    }

    private static String resources(long blocks, BigDecimal money, long shards, boolean showMoney, boolean showShards) {
        return resources(blocks, money, shards, showMoney, showShards, ChatFormatting.AQUA);
    }

    static ChatFormatting miningRateColor(long rate) {
        if (rate >= 70_000) return ChatFormatting.LIGHT_PURPLE;
        if (rate >= 65_000) return ChatFormatting.GOLD;
        if (rate >= 60_000) return ChatFormatting.YELLOW;
        if (rate >= 55_000) return ChatFormatting.DARK_AQUA;
        if (rate >= 50_000) return ChatFormatting.AQUA;
        if (rate >= 40_000) return ChatFormatting.DARK_GREEN;
        if (rate >= 10_000) return ChatFormatting.GREEN;
        return ChatFormatting.WHITE;
    }

    static String hourlyResources(long blocks, long money, long shards, boolean showMoney, boolean showShards) {
        return resources(blocks, BigDecimal.valueOf(money), shards, showMoney, showShards, miningRateColor(blocks));
    }

    private static String resources(long blocks, BigDecimal money, long shards, boolean showMoney, boolean showShards,
                                    ChatFormatting blockColor) {
        var parts = new java.util.ArrayList<String>();
        parts.add(blockColor + NumberFormats.compact(blocks) + "§f\uE127");
        if (showMoney) parts.add("§a" + NumberFormats.compact(money) + "§f\uE135");
        if (showShards) parts.add("§d" + NumberFormats.compact(shards) + "§f\uE365");
        return String.join("§f | ", parts);
    }

    private static String mined(long blocks, long money, long shards) {
        return tr("evoassist.hud.mined") + resources(blocks, money, shards);
    }

    private static EvoPlusWidget.Content miningContent() {
        var counter = MiningTracker.getInstance();
        return content("item/netherite_pickaxe", 28,
                tr("evoassist.hud.time") + TimeFormat.duration(counter == null ? 0 : counter.uptime),
                tr("evoassist.hud.perHour") + hourlyResources(counter == null ? 0 : counter.BlocksPerHour,
                        counter == null ? 0 : counter.MoneyPerHour, counter == null ? 0 : counter.ShardsPerHour,
                        ConfigMining.showMoney, ConfigMining.showShards),
                tr("evoassist.hud.mined") + resources(counter == null ? 0 : counter.totalBrokenBlocks,
                        counter == null ? BigDecimal.ZERO : counter.accumulatedMoney(), counter == null ? 0 : counter.totalShards,
                        ConfigMining.showMoney, ConfigMining.showShards));
    }

    private static EvoPlusWidget.Content petShotsContent() {
        var tracker = MiningTracker.getInstance();
        var totals = tracker == null ? null : tracker.petStatistics();
        long money = totals == null ? 0 : ConfigStatistics.petLifetime ? totals.lifetimePetMoney : totals.petMoney;
        long shots = totals == null ? 0 : ConfigStatistics.petLifetime ? totals.lifetimePetShots : totals.petShots;
        return petShotsContent(money, shots).withItem(PetIcons.active());
    }

    static EvoPlusWidget.Content petShotsContent(long money, long shots) {
        String earnings = tr("evoassist.hud.petMoney") + "§a" + NumberFormats.compact(money) + "§f\uE135";
        String count = tr("evoassist.hud.petShots") + "§b" + NumberFormats.compact(shots);
        return content("item/wooden_pickaxe", 24, earnings, count);
    }

    public static EvoPlusWidget.Content soulsContent(long normal, long nether, long end) {
        return content("item/ghast_tear", 24, tr("evoassist.hunting.normal", normal),
                tr("evoassist.hunting.nether", nether), tr("evoassist.hunting.end", end));
    }
    public static EvoPlusWidget.Content huntingContent(HuntingGoals.Goal goal, long count) {
        if (goal == null) goal = new HuntingGoals.Goal(FishingData.World.OVERWORLD, 1000);
        String color = switch (goal.world()) { case OVERWORLD -> "§a"; case NETHER -> "§c"; case END -> "§d"; };
        String label = goal.world() == FishingData.World.OVERWORLD ? "evoassist.fishing.hud.overworld" : goal.world().label();
        return content("item/ghast_tear", 24, tr("evoassist.fishing.hud.world", color + tr(label) + "§f"),
                tr("evoassist.hunting.progress", "§b" + count + "§f", goal.target()),
                tr("evoassist.hunting.remaining", "§6" + Math.max(0, goal.target() - count) + "§f"));
    }

    private static EvoPlusWidget.Content fishingContent() {
        var goals = FishingInventory.goals();
        var goal = goals.goal();
        if (goal == null) goal = FishingGoals.Goal.level(FishingData.World.END,
                FishingData.Rarity.LEGENDARY, 18, 19, 663552);
        return fishingContent(goal, goals.goal() == null ? 0 : goals.progress());
    }

    public static EvoPlusWidget.Content fishingContent(FishingGoals.Goal goal, long experience) {
        String worldColor = switch (goal.world()) {
            case OVERWORLD -> "§a";
            case NETHER -> "§c";
            case END -> "§d";
        };
        String worldLabel = goal.world() == FishingData.World.OVERWORLD
                ? "evoassist.fishing.hud.overworld" : goal.world().label();
        String world = tr("evoassist.fishing.hud.world", worldColor + tr(worldLabel) + "§f");
        String inventory = tr("evoassist.fishing.hud.experience", "§b" + experience + "§f", goal.targetExperience());
        String remaining = tr("evoassist.fishing.remaining", "§6" + Math.max(0, goal.targetExperience() - experience) + "§f");
        if (goal.mode() == FishingGoals.Mode.LEVEL) {
            String rarityColor = switch (goal.rarity()) {
                case COMMON -> "§a";
                case RARE -> "§e";
                case LEGENDARY -> "§6";
            };
            return content("item/cod", 24,
                    tr("evoassist.fishing.hud.rarity", rarityColor + tr(goal.rarity().label()) + "§f"),
                    world,
                    tr("evoassist.fishing.hud.level", worldColor
                            + tr("evoassist.fishing.hud.levelValue", goal.targetLevel()) + "§f"),
                    inventory, remaining);
        }
        return content("item/cod", 24, world, inventory, remaining);
    }

    private static EvoPlusWidget.Content miningGoalContent(boolean blocks) {
        var goals = MiningGoals.getInstance();
        var goal = blocks ? goals.blockGoal() : goals.timeGoal();
        String complete = goal.complete ? " §a✓" : "";
        if (blocks) return content("item/netherite_pickaxe", 20,
                tr("evoassist.hud.blocks") + "§b" + goal.blocks + "§f / " + (goal.active() ? goal.target() : 10_000) + complete,
                tr("evoassist.hud.time") + TimeFormat.duration(goal.activeMillis),
                tr("evoassist.hud.mined") + "§a" + NumberFormats.compact(goal.money)
                        + "§f\uE135 | §d" + NumberFormats.compact(goal.shards) + "§f\uE365");
        return content("item/netherite_pickaxe", 20,
                tr("evoassist.hud.time") + TimeFormat.duration(goal.activeMillis) + " / "
                        + TimeFormat.duration((goal.active() ? goal.target() : 60) * 60_000L) + complete,
                mined(goal.blocks, goal.money, goal.shards));
    }

    private static EvoPlusWidget.Content additionalGoalContent(Type type) {
        var goal = AdditionalGoals.getInstance().goal(type);
        String texture = switch (type) {
            case MONEY, SHARDS -> "item/netherite_pickaxe";
            case CLAN_POINTS -> "block/sunflower_front";
            case CLAN_GOLD -> "item/gold_ingot";
            case CLAN_EXPERIENCE -> "item/experience_bottle";
        };
        String color = switch (type) {
            case MONEY, CLAN_EXPERIENCE -> "§a";
            case SHARDS -> "§d";
            case CLAN_POINTS -> "§b";
            case CLAN_GOLD -> "§e";
        };
        BigDecimal preview = BigDecimal.valueOf(switch (type) {
            case MONEY -> 5_000_000_000L;
            case SHARDS -> 1000;
            case CLAN_POINTS -> 5000;
            case CLAN_GOLD -> 100;
            case CLAN_EXPERIENCE -> 50;
        });
        String icon = type == Type.MONEY ? "\uE135" : type == Type.SHARDS ? "\uE365" : "";
        String progress = (type.clan ? tr(type.title) : tr("evoassist.hud.received")) + ": " + color
                + AdditionalGoals.format(type, goal.progress) + "§f" + icon + " / " + color
                + AdditionalGoals.format(type, goal.active() ? goal.target : preview) + "§f" + icon
                + (goal.complete ? " §a✓" : "");
        if (type.clan) return content(texture, 12, progress);
        String secondary = type == Type.MONEY ? "§d" + GoalAmount.format(BigDecimal.valueOf(goal.shards)) + "§f\uE365"
                : "§a" + GoalAmount.format(goal.money) + "§f\uE135";
        return content(texture, 20, progress, tr("evoassist.hud.time") + TimeFormat.duration(goal.activeMillis),
                tr("evoassist.hud.mined") + "§b" + GoalAmount.format(BigDecimal.valueOf(goal.blocks)) + "§f\uE127 | " + secondary);
    }

    private static RewardStatistics.Totals totals() {
        return EvoAssistClient.rewardStatistics == null ? new RewardStatistics.Totals() : EvoAssistClient.rewardStatistics.current();
    }

    private static EvoPlusWidget.Content rewardsContent(boolean clan) {
        var totals = totals();
        if (clan) return content("item/gold_ingot", 24,
                tr("evoassist.hud.clanPoints") + "§b" + RewardMessageParser.whole(ConfigStatistics.clanLifetime ? totals.lifetimeClanPoints : totals.clanPoints),
                tr("evoassist.hud.clanExperience") + "§a" + RewardMessageParser.whole(ConfigStatistics.clanLifetime ? totals.lifetimeClanExperience : totals.clanExperience),
                tr("evoassist.hud.clanGold") + "§e" + RewardMessageParser.whole(ConfigStatistics.clanLifetime ? totals.lifetimeClanGold : totals.clanGold));
        String money = tr("evoassist.hud.money") + "§a" + RewardMessageParser.compactMoney(totals.money) + "§f\uE135";
        String shards = tr("evoassist.hud.shards") + "§d" + RewardMessageParser.whole(totals.shards) + "§f\uE365";
        if (!ConfigBosses.showMythicRubies) return content("item/netherite_sword", 20, money, shards);
        String rubyCount = tr("evoassist.bossKills.rubies.count",
                ChatFormatting.DARK_AQUA + RewardMessageParser.whole(totals.mythicRubies));
        return content("item/netherite_sword", 20, money, shards, rubyCount);
    }

    private static EvoPlusWidget.Content killsContent() {
        return content("item/diamond_sword", 16,
                tr("evoassist.hud.kills") + "§b" + RewardMessageParser.whole(totals().kills));
    }

    private static EvoPlusWidget.Content tokensContent() {
        var totals = totals();
        return content("item/nether_star", 24,
                tr("evoassist.hud.ordinaryTokens") + "§e" + RewardMessageParser.whole(totals.tokens),
                tr("evoassist.hud.infernalTokens") + "§c" + RewardMessageParser.whole(totals.infernalTokens),
                tr("evoassist.hud.endTokens") + "§d" + RewardMessageParser.whole(totals.endTokens));
    }
}
