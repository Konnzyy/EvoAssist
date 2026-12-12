package com.konzy.evo_assist.client.compat.evoplus;



import static com.konzy.evo_assist.client.util.Texts.tr;



import com.konzy.evo_assist.client.compat.evoplus.chat.EvoPlusChatSettings;
import com.konzy.evo_assist.client.compat.evoplus.fishing.EvoPlusFishingSettings;
import com.konzy.evo_assist.client.compat.evoplus.fishing.FishingGoalDraft;
import com.konzy.evo_assist.client.compat.evoplus.goals.GoalChanges;
import com.konzy.evo_assist.client.compat.evoplus.goals.GoalInputs;
import com.konzy.evo_assist.client.compat.evoplus.goals.GoalTargetControl;
import com.konzy.evo_assist.client.compat.evoplus.hunting.EvoPlusHuntingSettings;
import com.konzy.evo_assist.client.compat.evoplus.hunting.HuntingGoalDraft;
import com.konzy.evo_assist.client.compat.evoplus.statistics.DailyResetSettings;
import com.konzy.evo_assist.client.compat.evoplus.statistics.ResetDetails;
import com.konzy.evo_assist.client.compat.evoplus.ui.ChoiceControl;
import com.konzy.evo_assist.client.compat.evoplus.widgets.ReminderWidgets;
import com.konzy.evo_assist.client.EvoAssistClient;

import com.konzy.evo_assist.client.EvoAssistKeys;

import com.konzy.evo_assist.client.config.Config;

import com.konzy.evo_assist.client.config.ConfigBosses;

import com.konzy.evo_assist.client.config.ConfigClan;

import com.konzy.evo_assist.client.config.ConfigMining;

import com.konzy.evo_assist.client.features.statistics.StatisticsScope;

import com.konzy.evo_assist.client.features.mine.IncomeSource;

import com.konzy.evo_assist.client.features.boss.BossHealthTracker;

import com.konzy.evo_assist.client.features.boss.BossKillStatistics;
import com.konzy.evo_assist.client.features.rewards.ConsumedPotion;
import com.konzy.evo_assist.client.features.rewards.DungeonCompletions.Dungeon;
import com.konzy.evo_assist.client.features.rewards.RewardMessageParser;

import com.konzy.evo_assist.client.features.boss.BossHealthTracker.Mode;

import com.konzy.evo_assist.client.config.ConfigVisual;

import com.konzy.evo_assist.client.config.ConfigStatistics;

import com.konzy.evo_assist.client.features.goals.AdditionalGoals;

import com.konzy.evo_assist.client.features.goals.AdditionalGoals.Type;

import com.konzy.evo_assist.client.features.mine.MiningGoals;

import com.konzy.evo_assist.client.features.mine.MiningTracker;

import java.math.BigDecimal;

import java.util.Arrays;

import java.util.EnumSet;

import java.util.HashMap;

import java.util.HashSet;

import java.util.List;

import java.util.Locale;

import java.util.Map;

import java.util.Set;

import java.util.function.BooleanSupplier;

import java.util.function.Consumer;

import java.util.function.IntConsumer;

import java.util.function.IntSupplier;

import java.util.function.Supplier;

import java.util.stream.Collectors;

import net.minecraft.client.Minecraft;

import org.lwjgl.glfw.GLFW;

import ru.dargen.evoplus.api.addon.Addon;

import ru.dargen.evoplus.api.setting.AddonSettings;

import ru.dargen.evoplus.api.setting.SettingCategory;

import ru.dargen.evoplus.api.setting.SettingContainer;

import net.minecraft.ChatFormatting;
import ru.dargen.evoplus.api.ui.Anchor;
import ru.dargen.evoplus.api.ui.ButtonStyle;

import ru.dargen.evoplus.api.ui.TextStyle;

import ru.dargen.evoplus.api.ui.Align;
import ru.dargen.evoplus.api.ui.Ui;

import ru.dargen.evoplus.api.ui.UiElement;

import ru.dargen.evoplus.api.ui.UiWindow;

import ru.dargen.evoplus.api.setting.type.KeyBind;



public final class EvoPlusSettings {

    private static final int RESET_GOAL_PROGRESS = 1 << 6;

    private final AddonSettings settings;

    private final Ui ui;

    private final GoalChanges goals = new GoalChanges();

    private final Set<String> scopedGoalIds = new HashSet<>();

    private final Set<String> scheduledResets = new HashSet<>();

    private final Map<String, UiWindow> resetDialogs = new HashMap<>();

    private UiWindow statisticsResetDialog;



    public EvoPlusSettings(Addon addon) {

        settings = addon.getSettings();

        ui = addon.getUi();

    }



    public void register(boolean initializeBossHealth, boolean initializeBossKill, boolean initializeBossDamage) {

        var mine = category("mining", "mining");

        var pet = mine.section("pet_shots", "evoassist.ui.petShots.title");

        period(pet, () -> ConfigStatistics.petLifetime, value -> ConfigStatistics.petLifetime = value);

        resetWithKey(mine.section("pet_shots", "evoassist.ui.petShots.title"), "resetPetShots", "resetPetShots", "resetPetShots",

                () -> MiningTracker.getInstance() != null && MiningTracker.getInstance().hasPetStatistics(),

                () -> MiningTracker.getInstance().resetPetStatistics());

        reset(pet, "resetLifetimePet", "resetLifetimePet", "resetLifetimePet",

                () -> MiningTracker.getInstance() != null && MiningTracker.getInstance().hasLifetimePet(),

                () -> MiningTracker.getInstance().resetLifetimePet());


        resetWithKey(mine.section("statistics", "evoassist.ui.miningStatistics.title"), "resetMining", "resetMining", "resetMining",

                () -> MiningTracker.getInstance() != null && MiningTracker.getInstance().hasStatistics(),

                () -> MiningTracker.getInstance().reset());


        var rates = mine.section("rates", "evoassist.ui.rates.title");

        rates.enumSelect("mode", "evoassist.ui.rateMode.title", ConfigMining.RateMode.ACTIVE)

                .description("evoassist.ui.rateMode.hint").names(ConfigMining.RateMode::label)

                .bind(() -> ConfigMining.rateMode, value -> ConfigMining.rateMode = value).visible(() -> false);

        rates.custom("mode_control", "evoassist.ui.rateMode.title", api -> ChoiceControl.create(api,

                List.of(ConfigMining.RateMode.values()), () -> ConfigMining.rateMode,

                value -> ConfigMining.rateMode = value, ConfigMining.RateMode.ACTIVE, ConfigMining.RateMode::label))

                .description("evoassist.ui.rateMode.hint");

        rates.toggle("milestone_chat", "evoassist.ui.rateMilestone.chat", true)

                .description("evoassist.ui.rateMilestone.chat.hint")

                .bind(() -> ConfigMining.rateMilestoneChat, value -> ConfigMining.rateMilestoneChat = value);

        rates.toggle("milestone_popup", "evoassist.ui.rateMilestone.popup", true)

                .description("evoassist.ui.rateMilestone.popup.hint")

                .bind(() -> ConfigMining.rateMilestonePopup, value -> ConfigMining.rateMilestonePopup = value);

        var display = mine.section("display", "evoassist.ui.display.title");

        display.toggle("money", "evoassist.ui.showMiningMoney.title", true)

                .description("evoassist.ui.showMiningMoney.hint")

                .bind(() -> ConfigMining.showMoney, value -> ConfigMining.showMoney = value);

        display.toggle("shards", "evoassist.ui.showMiningShards.title", true)

                .description("evoassist.ui.showMiningShards.hint")

                .bind(() -> ConfigMining.showShards, value -> ConfigMining.showShards = value);

        display.toggle("hide_shard_messages", "evoassist.ui.hideShardMessages.title", false)
                .description("evoassist.ui.hideShardMessages.hint")
                .bind(() -> ConfigMining.hideShardMessages, value -> ConfigMining.hideShardMessages = value);

        var miningGoals = category("mining_goals", "mining_goals");

        integerGoal(miningGoals, "blockGoal", "evoassist.section.blocks", GoalInputs.MAX_BLOCKS,

                () -> ConfigMining.blockGoalTarget, value -> ConfigMining.blockGoalTarget = value, true);

        integerGoal(miningGoals, "timeGoal", "evoassist.section.time", 9_999,

                () -> ConfigMining.timeGoalMinutes, value -> ConfigMining.timeGoalMinutes = value, false);

        amountGoal(miningGoals, "moneyGoal", "evoassist.section.money", Type.MONEY);

        amountGoal(miningGoals, "shardGoal", "evoassist.section.shards", Type.SHARDS);

        var miningGeneral = miningGoals.section("general", "evoassist.section.general");

        goalNotifications(miningGeneral, () -> ConfigMining.goalNotifications, value -> ConfigMining.goalNotifications = value,

                () -> ConfigMining.goalChatMessages, value -> ConfigMining.goalChatMessages = value);

        reset(miningGeneral, "resetGoals", "resetGoals", "resetGoals",

                () -> MiningGoals.getInstance().hasProgress() || AdditionalGoals.getInstance().hasProgress(false),

                () -> MiningGoals.getInstance().resetAll());



        var bosses = category("bosses", "bosses");

        resetWithKey(bosses.section("rewards", "evoassist.section.bossRewards"), "resetBossRewards", "resetBossRewards", "resetBossRewards",

                () -> EvoAssistClient.rewardStatistics != null && EvoAssistClient.rewardStatistics.hasBossRewardStatistics(),

                () -> EvoAssistClient.rewardStatistics.resetBossRewards());

        resetWithKey(bosses.section("rewards", "evoassist.section.bossRewards"), "resetBossTokens", "resetBossTokens", "resetBossTokens",

                () -> EvoAssistClient.rewardStatistics != null && EvoAssistClient.rewardStatistics.hasBossTokenStatistics(),

                () -> EvoAssistClient.rewardStatistics.resetBossTokens());

        bossMeasurements(bosses, initializeBossHealth, initializeBossKill);

        var personalDamage = bosses.section("personal_damage", "evoassist.bossDamage.title");

        EvoPlusIntegration.registerBossDamageWidget(personalDamage, initializeBossDamage);

        personalDamage.toggle("average_chat", "evoassist.bossDamage.average.chat", true)

                .description("evoassist.bossDamage.average.chat.hint")

                .bind(() -> ConfigBosses.averageDamageChat, value -> ConfigBosses.averageDamageChat = value);

        var bossKills = bosses.section("boss_kills", "evoassist.bossKills.section");
        bossKills.button("open", "evoassist.bossKills.title", "evoassist.bossKills.open", this::openBossKills)
                .description("evoassist.bossKills.hint");
        bossKills.custom("reset", "evoassist.bossKills.reset", api -> resetControl(api,
                        () -> EvoAssistClient.bossKillStatistics != null
                                && EvoAssistClient.bossKillStatistics.hasEntries(EvoAssistClient.statisticsScope()),
                        this::confirmBossKillsReset))
                .description("evoassist.bossKills.reset.hint");

        resetWithKey(category("kills", "kills"), "resetKills", "resetKills", "resetKills",

                () -> EvoAssistClient.rewardStatistics != null && EvoAssistClient.rewardStatistics.hasKillStatistics(),

                () -> EvoAssistClient.rewardStatistics.resetKills());

        var clanPage = category("clan", "clan");

        period(clanPage, () -> ConfigStatistics.clanLifetime, value -> ConfigStatistics.clanLifetime = value);

        resetWithKey(category("clan", "clan"), "resetClan", "resetClan", "resetClan",

                () -> EvoAssistClient.rewardStatistics != null && EvoAssistClient.rewardStatistics.hasClanStatistics(),

                () -> EvoAssistClient.rewardStatistics.resetClan());

        reset(clanPage, "resetLifetimeClan", "resetLifetimeClan", "resetLifetimeClan",

                () -> EvoAssistClient.rewardStatistics != null && EvoAssistClient.rewardStatistics.hasLifetimeClan(),

                () -> EvoAssistClient.rewardStatistics.resetLifetimeClan());

        var dungeons = clanPage.section("dungeons", "evoassist.dungeons.section");
        dungeons.button("open", "evoassist.dungeons.title", "evoassist.bossKills.open", this::openDungeons)
                .description("evoassist.dungeons.hint");
        dungeons.custom("reset", "evoassist.dungeons.reset", api -> resetControl(api,
                        () -> EvoAssistClient.rewardStatistics != null
                                && !EvoAssistClient.rewardStatistics.dungeonCompletions().isEmpty(),
                        this::confirmDungeonsReset))
                .description("evoassist.dungeons.reset.hint");



        var clanGoals = category("clan_goals", "clan_goals");

        amountGoal(clanGoals, "clanPointsGoal", "evoassist.section.clanPoints", Type.CLAN_POINTS);

        amountGoal(clanGoals, "clanGoldGoal", "evoassist.section.clanGold", Type.CLAN_GOLD);

        amountGoal(clanGoals, "clanExperienceGoal", "evoassist.section.clanExperience", Type.CLAN_EXPERIENCE);

        var clanGeneral = clanGoals.section("general", "evoassist.section.general");

        goalNotifications(clanGeneral, () -> ConfigClan.goalNotifications, value -> ConfigClan.goalNotifications = value,

                () -> ConfigClan.goalChatMessages, value -> ConfigClan.goalChatMessages = value);

        reset(clanGeneral, "resetClanGoals", "resetGoals", "resetClanGoals",

                () -> AdditionalGoals.getInstance().hasProgress(true), () -> AdditionalGoals.getInstance().reset(true));



        var fishing = new EvoPlusFishingSettings(settings, ui, goals);

        fishing.register();

        var hunting = EvoPlusHuntingSettings.register(settings, goals);

        var alchemy = category("alchemy", "alchemy").section("potions", "evoassist.alchemy.section");
        alchemy.button("open", "evoassist.alchemy.title", "evoassist.bossKills.open", this::openPotionStatistics)
                .description("evoassist.alchemy.hint");
        alchemy.custom("reset", "evoassist.alchemy.reset", api -> resetControl(api,
                        () -> EvoAssistClient.rewardStatistics != null
                                && EvoAssistClient.rewardStatistics.totalConsumedPotions() > 0,
                        this::confirmPotionStatisticsReset))
                .description("evoassist.alchemy.reset.hint");

        EvoPlusChatSettings.register(settings, ui);



        // Keep the stored category and section IDs when renaming them in the menu.

        var general = settings.category("interface", "evoassist.page.general.title");

        var interfaceSettings = general.section("general", "evoassist.section.interface");

        EvoAssistKeys.bindMenu(interfaceSettings.key("menu_key", "evoassist.ui.menuKey.title",

                KeyBind.keyboard(GLFW.GLFW_KEY_RIGHT_CONTROL)).description("evoassist.ui.key.hint").modifiers(false));

        var notifications = general.section("notifications", "evoassist.section.notifications");

        notifications.toggle("popup", "evoassist.ui.notificationPopups.title", true)

                .description("evoassist.ui.notificationPopups.hint")

                .bind(() -> ConfigVisual.notificationPopups, value -> ConfigVisual.notificationPopups = value);

        notifications.intSlider("notice_duration", "evoassist.ui.goalNoticeDuration.title", 5, 1, 60)

                .description("evoassist.ui.goalNoticeDuration.hint")

                .bind(() -> ConfigVisual.goalNoticeDurationSeconds, value -> ConfigVisual.goalNoticeDurationSeconds = value);

        notifications.toggle("chat", "evoassist.ui.notificationChat.title", true)

                .description("evoassist.ui.notificationChat.hint")

                .bind(() -> ConfigVisual.notificationChat, value -> ConfigVisual.notificationChat = value);

        var reminderPage = settings.category("reminders", "evoassist.page.reminders.title");
        var roulette = reminderPage.section("roulette", "evoassist.reminders.roulette.title");
        ReminderWidgets.register(roulette, "roulette");
        roulette.toggle("roulette_chat", "evoassist.ui.rouletteReminder.chat", true)
                .description("evoassist.ui.rouletteReminder.chat.hint")
                .bind(() -> ConfigVisual.rouletteReminderChat, value -> ConfigVisual.rouletteReminderChat = value);
        roulette.toggle("roulette_popup", "evoassist.ui.rouletteReminder.popup", true)
                .description("evoassist.ui.rouletteReminder.popup.hint")
                .bind(() -> ConfigVisual.rouletteReminderPopup, value -> ConfigVisual.rouletteReminderPopup = value);
        var credits = reminderPage.section("credits", "evoassist.reminders.credits.title");
        ReminderWidgets.register(credits, "credits");
        credits.toggle("credits_chat", "evoassist.ui.dailyCredits.chat", true)
                .description("evoassist.ui.dailyCredits.chat.hint")
                .bind(() -> ConfigVisual.dailyCreditsChat, value -> ConfigVisual.dailyCreditsChat = value);
        credits.toggle("credits_popup", "evoassist.ui.dailyCredits.popup", true)
                .description("evoassist.ui.dailyCredits.popup.hint")
                .bind(() -> ConfigVisual.dailyCreditsPopup, value -> ConfigVisual.dailyCreditsPopup = value);
        var prayer = reminderPage.section("prayer", "evoassist.reminders.prayer.title");
        ReminderWidgets.register(prayer, "prayer");
        prayer.toggle("prayer_chat", "evoassist.ui.clanPrayer.chat", true)
                .description("evoassist.ui.clanPrayer.chat.hint")
                .bind(() -> ConfigVisual.clanPrayerChat, value -> ConfigVisual.clanPrayerChat = value);
        prayer.toggle("prayer_popup", "evoassist.ui.clanPrayer.popup", true)
                .description("evoassist.ui.clanPrayer.popup.hint")
                .bind(() -> ConfigVisual.clanPrayerPopup, value -> ConfigVisual.clanPrayerPopup = value);

        var statistics = category("statistics_reset", "statistics_reset");

        var selection = statistics.section("selection", "evoassist.ui.resetSelection.title");

        selection.toggle("mining", "evoassist.ui.resetSelection.mining", true).description("evoassist.ui.resetSelection.mining.hint")

                .bind(() -> ConfigStatistics.resetMining, v -> ConfigStatistics.resetMining = v);

        selection.toggle("pet_shots", "evoassist.ui.resetSelection.pets", true).description("evoassist.ui.resetSelection.pets.hint")

                .bind(() -> ConfigStatistics.resetPetShots, v -> ConfigStatistics.resetPetShots = v);

        selection.toggle("rewards", "evoassist.ui.resetSelection.rewards", true).description("evoassist.ui.resetSelection.rewards.hint")

                .bind(() -> ConfigStatistics.resetBossRewards, v -> ConfigStatistics.resetBossRewards = v);

        selection.toggle("tokens", "evoassist.ui.resetSelection.tokens", true).description("evoassist.ui.resetSelection.tokens.hint")

                .bind(() -> ConfigStatistics.resetBossTokens, v -> ConfigStatistics.resetBossTokens = v);

        selection.toggle("kills", "evoassist.ui.resetSelection.kills", true).description("evoassist.ui.resetSelection.kills.hint")

                .bind(() -> ConfigStatistics.resetKills, v -> ConfigStatistics.resetKills = v);

        selection.toggle("clan", "evoassist.ui.resetSelection.clan", true).description("evoassist.ui.resetSelection.clan.hint")

                .bind(() -> ConfigStatistics.resetClan, v -> ConfigStatistics.resetClan = v);

        selection.toggle("goal_progress", "evoassist.ui.resetSelection.goals", false)
                .description("evoassist.ui.resetSelection.goals.hint")
                .bind(() -> ConfigStatistics.resetGoalProgress, ConfigStatistics::resetGoalProgress);

        statistics.section("manual", "evoassist.section.manualReset")

                .custom("reset_session", "evoassist.ui.resetSession.title",

                        api -> resetControl(api, EvoPlusSettings::hasSessionStatistics, this::requestSessionReset))

                .description("evoassist.ui.resetSession.hint");

        new DailyResetSettings(EvoPlusSettings::saveConfig).register(statistics);



        settings.onSave(() -> {

            EvoAssistClient.refreshStatisticsScope();

            var scope = EvoAssistClient.statisticsScope();

            fishing.prepareSave();

            hunting.prepareSave();

            goals.save((changes, apply) -> Minecraft.getInstance().schedule(() -> {

                EvoAssistClient.refreshStatisticsScope();

                if (scope == EvoAssistClient.statisticsScope()) confirmGoalChanges(changes, () -> {

                    EvoAssistClient.refreshStatisticsScope();

                    if (scope == EvoAssistClient.statisticsScope()) apply.run();

                });

            }), EvoPlusSettings::saveConfig);

        });

    }



    private static void bossMeasurements(SettingCategory bosses, boolean initializeBossHealth, boolean initializeBossKill) {

        var bossHealth = bosses.section("health_measurement", "evoassist.bossHealth.title");

        bossHealth.custom("duration", "evoassist.bossHealth.duration", EvoPlusSettings::bossDurationControl)

                .description("evoassist.bossHealth.duration.hint");

        actionKey(bossHealth, "start_key", "evoassist.bossHealth.key", "evoassist.bossHealth.key.hint",

                BossHealthTracker.KEY, BossHealthTracker.INSTANCE::start);

        bossHealth.toggle("auto_start", "evoassist.bossHealth.autoStart", false)

                .description("evoassist.bossHealth.autoStart.hint")

                .bind(() -> ConfigBosses.healthAutoStart, value -> ConfigBosses.healthAutoStart = value);

        EvoPlusIntegration.registerBossHealthWidget(bossHealth, Mode.TIMED, initializeBossHealth);

        bossHealth.toggle("chat", "evoassist.bossHealth.chat", true)

                .description("evoassist.bossHealth.chat.hint")

                .bind(() -> ConfigBosses.healthChat, value -> ConfigBosses.healthChat = value);

        bossHealth.toggle("clan_chat", "evoassist.bossHealth.clanChat", false)

                .description("evoassist.bossHealth.clanChat.hint")

                .bind(() -> ConfigBosses.healthClanChat, value -> ConfigBosses.healthClanChat = value);

        bossMessageTimeFormat(bossHealth, Mode.TIMED);
        bossResultReset(bossHealth, Mode.TIMED);



        var bossKill = bosses.section("kill_time", "evoassist.bossKill.title");

        EvoPlusIntegration.registerBossHealthWidget(bossKill, Mode.KILL_TIME, initializeBossKill);

        bossKill.toggle("chat", "evoassist.bossKill.chat", true)

                .description("evoassist.bossKill.chat.hint")

                .bind(() -> ConfigBosses.killChat, value -> ConfigBosses.killChat = value);

        bossKill.toggle("clan_chat", "evoassist.bossKill.clanChat", false)

                .description("evoassist.bossKill.clanChat.hint")

                .bind(() -> ConfigBosses.killClanChat, value -> ConfigBosses.killClanChat = value);

        bossMessageTimeFormat(bossKill, Mode.KILL_TIME);
        bossResultReset(bossKill, Mode.KILL_TIME);

    }



    private static UiElement<?> bossDurationControl(Ui ui) {

        var input = ui.input(Integer.toString(ConfigBosses.healthDuration()), "").size(80, 16).maxLength(4);

        input.filter(value -> value.matches("[0-9]{0,4}"));

        input.tooltip(tr("evoassist.bossHealth.duration.range", ConfigBosses.HEALTH_MIN_SECONDS, ConfigBosses.HEALTH_MAX_SECONDS),

                tr("evoassist.bossHealth.duration.example", ConfigBosses.HEALTH_DEFAULT_SECONDS));

        input.onChange(value -> {

            if (value.isEmpty()) return;

            int seconds = Integer.parseInt(value);

            if (seconds >= ConfigBosses.HEALTH_MIN_SECONDS && seconds <= ConfigBosses.HEALTH_MAX_SECONDS) {

                ConfigBosses.healthSeconds = seconds;

            }

        });

        Runnable refresh = () -> {

            String value = Integer.toString(ConfigBosses.healthDuration());

            if (!input.isFocused() && !value.equals(input.getValue())) input.value(value);

        };

        input.onSubmit(value -> {

            input.focus(false);

            refresh.run();

        });

        var reset = ui.iconButton("evo-plus:textures/gui/icon/setting/reset.png", 14,
                "evoassist.ui.reset", () -> {
                    ConfigBosses.healthSeconds = ConfigBosses.HEALTH_DEFAULT_SECONDS;
                    input.focus(false);
                    refresh.run();
                });
        var resetSlot = ui.stack(14, 18).add(reset.position(0, 2));
        Runnable update = () -> {
            refresh.run();
            reset.visible(ConfigBosses.healthSeconds != ConfigBosses.HEALTH_DEFAULT_SECONDS);
        };
        var row = ui.row().size(98, 18).spacing(4).align(Align.CENTER).add(resetSlot, input);
        row.onTick(update);
        update.run();
        return row;

    }



    private static void bossMessageTimeFormat(SettingContainer section, Mode mode) {
        section.enumSelect("time_format", "evoassist.bossMessages.timeFormat",
                com.konzy.evo_assist.client.util.TimeFormat.Style.UNITS)
                .names(com.konzy.evo_assist.client.util.TimeFormat.Style::label)
                .description("evoassist.bossMessages.timeFormat.hint")
                .bind(() -> mode == Mode.TIMED ? ConfigBosses.messageTimeFormat : ConfigBosses.killMessageTimeFormat,
                        value -> {
                            if (mode == Mode.TIMED) ConfigBosses.messageTimeFormat = value;
                            else ConfigBosses.killMessageTimeFormat = value;
                        });
    }

    private static void bossResultReset(SettingContainer section, Mode mode) {

        var tracker = BossHealthTracker.INSTANCE;

        section.custom("reset_result", "evoassist.bossHealth.reset", api -> {

            var button = api.button("evoassist.ui.reset", () -> tracker.resetResult(mode)).size(80, 18);

            Runnable refresh = () -> button.enabled(tracker.hasResult(mode));

            refresh.run();

            return button.onTick(refresh);

        }).description("evoassist.bossHealth.reset.hint");

    }



    public static void goalNotifications(SettingContainer container, Supplier<Boolean> popup, Consumer<Boolean> setPopup,

                                  Supplier<Boolean> chat, Consumer<Boolean> setChat) {

        container.toggle("notifications", "evoassist.ui.goalNotifications.title", true)

                .description("evoassist.ui.goalNotifications.hint").bind(popup, setPopup);

        container.toggle("chat_notifications", "evoassist.ui.goalChat.title", true)

                .description("evoassist.ui.goalChat.hint").bind(chat, setChat);

    }



    public static void actionKey(SettingContainer container, String id, String title, String hint, String actionId, Runnable action) {

        var setting = container.key(id, title, KeyBind.NONE).description(hint).modifiers(false);

        EvoAssistKeys.bindAction(setting, actionId, action);

    }



    private SettingCategory category(String id, String page) {

        return settings.category(id, "evoassist.page." + page + ".title");

    }



    private void requestSessionReset() {

        EvoAssistClient.refreshStatisticsScope();

        var scope = EvoAssistClient.statisticsScope();

        if (scope == null || !hasSessionStatistics()) return;

        String question;

        if (!scope.mode().isEmpty()) {

            question = tr("evoassist.ui.resetSession.mode", scope.mode());

        } else if (scope.key().startsWith("singleplayer:")) {

            question = tr("evoassist.ui.resetSession.world");

        } else {

            question = tr("evoassist.ui.resetSession.server", scope.server());

        }

        int selected = selectionMask();
        int affectedCounters = selectedCountersWithData();
        var details = new java.util.ArrayList<String>();
        if ((affectedCounters & 1) != 0) details.add(tr("evoassist.ui.resetSummary.mining") + "\n" + miningResetDetails());
        if ((affectedCounters & 32) != 0) details.add(tr("evoassist.ui.petShots.title") + "\n" + resetStatistics("resetPetShots"));
        if ((affectedCounters & 2) != 0) details.add(tr("evoassist.ui.resetSelection.rewards") + "\n" + resetStatistics("resetBossRewards"));
        if ((affectedCounters & 4) != 0) details.add(tr("evoassist.ui.resetSelection.tokens") + "\n" + resetStatistics("resetBossTokens"));
        if ((affectedCounters & 8) != 0) details.add(tr("evoassist.ui.resetSelection.kills") + "\n" + resetStatistics("resetKills"));
        if ((affectedCounters & 16) != 0) details.add(tr("evoassist.ui.resetSelection.clan") + "\n" + resetStatistics("resetClan"));

        boolean resetGoals = (selected & RESET_GOAL_PROGRESS) != 0;
        List<String> affectedGoals = resetGoals ? goalsWithProgress() : List.of();
        if (!affectedGoals.isEmpty()) {
            String goals = affectedGoals.stream()
                    .map(id -> tr("evoassist.ui." + id + ".title") + "\n" + goalStatistics(id))
                    .collect(Collectors.joining("\n\n"));
            details.add(tr("evoassist.ui.resetSelection.goals") + "\n\n" + goals
                    + "\n\n" + tr("evoassist.ui.resetSelection.goals.keepTargets"));
        }

        confirmStatisticsReset(scope, question + "\n\n" + String.join("\n\n", details),
                () -> selected == selectionMask() && affectedCounters == selectedCountersWithData()
                        && (!resetGoals || affectedGoals.equals(goalsWithProgress())), () -> {
                    if ((affectedCounters & (1 | 32)) != 0)
                        MiningTracker.getInstance().resetSelected((affectedCounters & 1) != 0, (affectedCounters & 32) != 0);
                    var rewards = EvoAssistClient.rewardStatistics;
                    if ((affectedCounters & 2) != 0) rewards.resetBossRewards();
                    if ((affectedCounters & 4) != 0) rewards.resetBossTokens();
                    if ((affectedCounters & 8) != 0) rewards.resetKills();
                    if ((affectedCounters & 16) != 0) rewards.resetClan();
                    if (!affectedGoals.isEmpty()) {
                        MiningGoals.getInstance().resetAll();
                        AdditionalGoals.getInstance().reset(true);
                    }
                });

    }



    private static boolean miningHasData() {

        var m = MiningTracker.getInstance();

        return m.totalBrokenBlocks != 0 || m.uptime != 0 || m.accumulatedMoney().signum() != 0 || m.totalShards != 0;

    }

    private static String miningResetDetails() {

        var m = MiningTracker.getInstance();

        return ResetDetails.mining(m.totalBrokenBlocks, m.uptime, m.accumulatedMoney(), m.totalShards);

    }



    private static int selectionMask() {

        return (ConfigStatistics.resetPetShots ? 32 : 0) | (ConfigStatistics.resetMining ? 1 : 0) | (ConfigStatistics.resetBossRewards ? 2 : 0)

                | (ConfigStatistics.resetBossTokens ? 4 : 0) | (ConfigStatistics.resetKills ? 8 : 0) | (ConfigStatistics.resetClan ? 16 : 0)
                | (ConfigStatistics.resetGoalProgress ? RESET_GOAL_PROGRESS : 0);

    }



    private static void period(SettingContainer container, Supplier<Boolean> get, Consumer<Boolean> set) {

        container.custom("period", "evoassist.ui.statisticsPeriod.title", api -> ChoiceControl.create(api,

                List.of(false, true), get, set, false, value -> tr(value ? "evoassist.ui.statisticsPeriod.lifetime" : "evoassist.ui.statisticsPeriod.current")))

                .description("evoassist.ui.statisticsPeriod.hint");

    }



    private static boolean hasSessionStatistics() {

        return EvoAssistClient.statisticsScope() != null && (selectedCountersWithData() != 0
                || ConfigStatistics.resetGoalProgress && !goalsWithProgress().isEmpty());
    }

    private static int selectedCountersWithData() {
        var rewards = EvoAssistClient.rewardStatistics;
        return (ConfigStatistics.resetMining && miningHasData() ? 1 : 0)
                | (ConfigStatistics.resetBossRewards && rewards.hasBossRewardStatistics() ? 2 : 0)
                | (ConfigStatistics.resetBossTokens && rewards.hasBossTokenStatistics() ? 4 : 0)
                | (ConfigStatistics.resetKills && rewards.hasKillStatistics() ? 8 : 0)
                | (ConfigStatistics.resetClan && rewards.hasClanStatistics() ? 16 : 0)
                | (ConfigStatistics.resetPetShots && EvoAssistClient.mining.hasPetStatistics() ? 32 : 0);

    }

    private static List<String> goalsWithProgress() {
        var mining = MiningGoals.getInstance();
        var additional = AdditionalGoals.getInstance();
        var ids = new java.util.ArrayList<String>();
        if (mining.blockGoal().hasProgress()) ids.add("blockGoal");
        if (mining.timeGoal().hasProgress()) ids.add("timeGoal");
        if (additional.goal(Type.MONEY).hasProgress()) ids.add("moneyGoal");
        if (additional.goal(Type.SHARDS).hasProgress()) ids.add("shardGoal");
        if (additional.goal(Type.CLAN_POINTS).hasProgress()) ids.add("clanPointsGoal");
        if (additional.goal(Type.CLAN_GOLD).hasProgress()) ids.add("clanGoldGoal");
        if (additional.goal(Type.CLAN_EXPERIENCE).hasProgress()) ids.add("clanExperienceGoal");
        return ids;
    }

    private void confirmStatisticsReset(StatisticsScope scope, String body, BooleanSupplier available, Runnable action) {

        if (statisticsResetDialog != null && statisticsResetDialog.isOpen()) return;

        statisticsResetDialog = confirm("evoassist.ui.confirmReset", body, "evoassist.ui.reset", () -> {

            statisticsResetDialog = null;

            EvoAssistClient.refreshStatisticsScope();

            if (scope == EvoAssistClient.statisticsScope() && available.getAsBoolean()) action.run();

        });

    }



    private static boolean hasModeGoalScope() {

        var scope = EvoAssistClient.statisticsScope();

        return scope != null && StatisticsScope.isModeKey(scope.key());

    }



    void statisticsScopeChanged() {

        scopedGoalIds.forEach(goals::discard);

        if (statisticsResetDialog == null) return;

        if (statisticsResetDialog.isOpen()) statisticsResetDialog.close();

        statisticsResetDialog = null;

    }



    private void integerGoal(SettingCategory category, String id, String section, int max,

                             IntSupplier get, IntConsumer set, boolean blocks) {

        scopedGoalIds.add(id);

        Supplier<MiningGoals.Goal> goal = () -> blocks ? MiningGoals.getInstance().blockGoal() : MiningGoals.getInstance().timeGoal();

        goals.register(id, () -> Integer.toString(hasModeGoalScope() ? goal.get().target() : get.getAsInt()), value -> {

            int target = Integer.parseInt(value);

            var mining = MiningGoals.getInstance();

            if (hasModeGoalScope()) mining.setTarget(blocks, target);

            else {

                set.accept(target);

                mining.syncTargets();

            }

        }, value -> Integer.toString(blocks ? GoalInputs.blocks(value) : Integer.parseInt(value)),

                value -> goal.get().wouldResetProgress(Integer.parseInt(value)));

        var container = category.section(id, section);

        container.intField(id + "_target", "evoassist.ui." + id + ".title", 0, 0, max)

                .description("evoassist.ui." + id + ".hint")

                .bind(() -> Integer.parseInt(goals.get(id)), value -> editGoal(id, Integer.toString(value)))

                .visible(() -> false);

        container.custom(id + "_control", "evoassist.ui." + id + ".title", api -> GoalTargetControl.create(

                api, "evoassist.ui.reset." + id + ".title", blocks, () -> goals.get(id),

                value -> goals.edit(id, value), value -> blocks ? validBlocks(value) : validInteger(value, max),

                () -> canResetGoal(id), () -> requestGoalReset(id),

                () -> GoalInputs.tooltip(BigDecimal.valueOf(max), blocks ? "1.5M" : "60"), EvoAssistClient::statisticsScope))

                .description("evoassist.ui." + id + ".hint");

        progressActions(container, id, () -> goal.get().hasProgress(),

                () -> goal.get().active() && goal.get().complete, () -> MiningGoals.getInstance().resetProgress(blocks));

    }



    private void amountGoal(SettingCategory category, String id, String section, Type type) {

        scopedGoalIds.add(id);

        Supplier<AdditionalGoals.Goal> goal = () -> AdditionalGoals.getInstance().goal(type);

        goals.register(id, () -> hasModeGoalScope() ? goal.get().target.toPlainString() : AdditionalGoals.configuredTarget(type),

                value -> {

                    var additional = AdditionalGoals.getInstance();

                    if (hasModeGoalScope()) additional.setTarget(type, new BigDecimal(value));

                    else {

                        AdditionalGoals.setConfiguredTarget(type, value);

                        additional.syncTargets();

                    }

                }, value -> AdditionalGoals.parseTarget(type, value).toPlainString(),

                value -> goal.get().wouldResetProgress(new BigDecimal(value)));

        var container = category.section(id, section);

        container.text(id + "_target", "evoassist.ui." + id + ".title", "0")

                .description("evoassist.ui." + id + ".hint").maxLength(32)

                .validator(value -> validAmount(type, value))

                .bind(() -> goals.get(id), value -> editGoal(id, value)).visible(() -> false);

        container.custom(id + "_control", "evoassist.ui." + id + ".title", api -> GoalTargetControl.create(

                api, "evoassist.ui.reset." + id + ".title", true, () -> goals.get(id),

                value -> goals.edit(id, value), value -> validAmount(type, value), () -> canResetGoal(id), () -> requestGoalReset(id),

                () -> GoalInputs.tooltip(type.maximum(), type == Type.MONEY ? "1.5B" : "1.5K"), EvoAssistClient::statisticsScope))

                .description("evoassist.ui." + id + ".hint");

        progressActions(container, id, () -> goal.get().hasProgress(),

                () -> goal.get().active() && goal.get().complete, () -> AdditionalGoals.getInstance().resetProgress(type));

    }



    private void progressActions(SettingContainer container, String id, BooleanSupplier hasProgress,

                                 BooleanSupplier complete, Runnable resetProgress) {

        container.button("repeat_goal", "evoassist.ui.repeatGoal.title", "evoassist.ui.repeatGoal.button", () -> {

            EvoAssistClient.refreshStatisticsScope();

            if (EvoAssistClient.statisticsScope() != null && complete.getAsBoolean()) resetProgress.run();

        }).description("evoassist.ui.repeatGoal.hint")

                .visible(() -> EvoAssistClient.statisticsScope() != null && complete.getAsBoolean());

        actionKey(container, "reset_progress_key", "evoassist.ui.resetProgressKey.title", "evoassist.ui.resetProgressKey.hint", id, () -> {

            EvoAssistClient.refreshStatisticsScope();

            var scope = EvoAssistClient.statisticsScope();

            if (scope == null || !hasProgress.getAsBoolean()) return;

            String goal = tr("evoassist.ui." + id + ".title");

            String question = scope.mode().isEmpty() ? tr("evoassist.ui.resetProgress.goal", goal)

                    : tr("evoassist.ui.resetProgress.mode", goal, scope.mode());

            confirmStatisticsReset(scope, question + "\n\n" + goalStatistics(id) + "\n\n"

                    + tr("evoassist.ui.resetProgress.details"), hasProgress, resetProgress);

        });

    }



    private static boolean validBlocks(String value) {

        try { GoalInputs.blocks(value); return true; }

        catch (IllegalArgumentException | ArithmeticException error) { return false; }

    }



    private static boolean validInteger(String value, int max) {

        try { int number = Integer.parseInt(value); return number >= 0 && number <= max; }

        catch (NumberFormatException error) { return false; }

    }



    private static boolean validAmount(Type type, String value) {

        try { AdditionalGoals.parseTarget(type, value); return true; }

        catch (IllegalArgumentException error) { return false; }

    }



    private void editGoal(String id, String value) {

        // Keep the stored native setting's reset behavior consistent with the inline button.

        if (new BigDecimal(goals.normalize(id, value)).signum() != 0

                || new BigDecimal(goals.normalize(id, goals.get(id))).signum() == 0) {

            goals.edit(id, value);

            return;

        }

        requestGoalReset(id);

    }



    private boolean canResetGoal(String id) {

        return new BigDecimal(goals.normalize(id, goals.get(id))).signum() != 0

                || new BigDecimal(goals.normalize(id, goals.current(id))).signum() != 0;

    }



    private void requestGoalReset(String id) {

        EvoAssistClient.refreshStatisticsScope();

        var scope = EvoAssistClient.statisticsScope();

        if (!canResetGoal(id)) return;

        var previousDialog = resetDialogs.get(id);

        if ((previousDialog != null && previousDialog.isOpen()) || !scheduledResets.add(id)) return;

        Minecraft.getInstance().schedule(() -> {

            scheduledResets.remove(id);

            EvoAssistClient.refreshStatisticsScope();

            if (scope != EvoAssistClient.statisticsScope()) return;

            String target = new BigDecimal(goals.normalize(id, goals.current(id))).signum() != 0

                    ? goals.current(id) : goals.get(id);

            String body = tr("evoassist.ui." + id + ".title") + ": " + target + " → 0\n\n"

                    + tr("evoassist.ui.willReset") + "\n" + goalStatistics(id) + "\n\n"

                    + tr("evoassist.ui.resetGoal.hint");

            if (hasModeGoalScope()) body = tr("evoassist.ui.goalScope.title") + " — " + scope.mode() + "\n\n" + body;

            resetDialogs.put(id, confirm("evoassist.ui.confirmReset", body, "evoassist.ui.reset", () -> {

                EvoAssistClient.refreshStatisticsScope();

                if (scope != EvoAssistClient.statisticsScope()) return;

                goals.reset(id);

                saveConfig();

            }));

        });

    }



    private void resetWithKey(SettingContainer container, String id, String title, String description,

                              BooleanSupplier available, Runnable reset) {

        var request = reset(container, id, title, description, available, reset);

        actionKey(container, id + "_key", "evoassist.ui.resetStatisticsKey.title", "evoassist.ui.resetStatisticsKey.hint", id, request);

    }



    private Runnable reset(SettingContainer container, String id, String title, String description,

                        BooleanSupplier available, Runnable reset) {

        Runnable request = () -> {

            EvoAssistClient.refreshStatisticsScope();

            var scope = EvoAssistClient.statisticsScope();

            if (scope == null || !available.getAsBoolean()) return;

            String body = tr("evoassist.ui." + description + ".description") + "\n\n"

                    + tr("evoassist.ui.willReset") + "\n" + resetStatistics(id);

            confirmStatisticsReset(scope, body, available, reset);

        };

        container.custom(id, "evoassist.ui." + title + ".title", api -> resetControl(api, available, request))

                .description("evoassist.ui." + description + ".hint");

        return request;

    }



    public static UiElement<?> resetControl(Ui ui, BooleanSupplier available, Runnable request) {

        var button = ui.button("evoassist.ui.reset", request).size(80, 18);

        Runnable update = () -> button.enabled(EvoAssistClient.statisticsScope() != null && available.getAsBoolean());

        update.run();

        return button.onTick(update);

    }



    private void confirmGoalChanges(List<GoalChanges.Change> changes, Runnable apply) {

        String body = changes.stream().map(change -> tr("evoassist.ui." + change.id() + ".title")

                + ": " + (change.id().equals(HuntingGoalDraft.ID) ? HuntingGoalDraft.display(change.previous()) : change.id().equals(FishingGoalDraft.ID) ? FishingGoalDraft.display(change.previous()) : change.previous())

                + " → " + (change.id().equals(HuntingGoalDraft.ID) ? HuntingGoalDraft.display(change.next()) : change.id().equals(FishingGoalDraft.ID) ? FishingGoalDraft.display(change.next()) : change.next()) + "\n"

                + goalStatistics(change.id())).collect(Collectors.joining("\n\n"));

        confirm("evoassist.ui.confirmGoalChange", body + "\n\n" + tr("evoassist.ui.goalChangeWarning"),

                "evoassist.settings.apply", apply);

    }



    private void openBossKills() {
        EvoAssistClient.refreshStatisticsScope();
        var stats = EvoAssistClient.bossKillStatistics;
        var scope = EvoAssistClient.statisticsScope();
        if (stats == null) return;
        var window = ui.window("evoassist.bossKills.title", 390, 269, false, true);
        var entries = stats.entries(scope);
        double width = window.getBodyWidth() - 20;
        var search = ui.input("", tr("evoassist.bossKills.search")).size(width, 18).maxLength(80);
        var list = ui.scroll(width, Math.max(40, window.getBodyHeight() - 90));
        var rows = list.getContent().spacing(4);
        java.util.function.Consumer<String> filter = query -> {
            String term = BossHealthTracker.normalized(query);
            boolean searchByLevel = term.matches("[0-9]+");
            rows.clear();
            for (var boss : entries) {
                boolean matches = searchByLevel
                        ? boss.level() > 0 && Integer.toString(boss.level()).contains(term)
                        : BossHealthTracker.normalized(boss.name()).contains(term);
                if (!matches) continue;
                rows.add(ui.text(bossKillRow(boss)).maxWidth(width - 14, true));
            }
            if (rows.getChildren().isEmpty()) {
                String message = entries.isEmpty() ? "evoassist.bossKills.empty" : "evoassist.bossKills.noMatches";
                if (scope == null || !StatisticsScope.isModeKey(scope.key())) message = "evoassist.bossKills.join";
                rows.add(ui.text(tr(message)).maxWidth(width - 14, true));
            }
            list.scrollToTop();
        };
        search.onChange(filter);
        filter.accept("");
        long total = entries.stream().mapToLong(BossKillStatistics.Entry::wins).sum();
        // Match the inset of EvoPlus scroll content while keeping the search full width.
        var totals = ui.column().spacing(4).padding(4, 0)
                .add(ui.text(statisticCount("evoassist.bossKills.total", ChatFormatting.YELLOW, total)),
                        ui.text(bossKillBreakdown(entries)).maxWidth(width - 8, true),
                        ui.text(statisticCount("evoassist.bossKills.rubies.count", ChatFormatting.DARK_AQUA,
                                stats.mythicRubies(scope))));
        var column = ui.column().spacing(6).padding(10, 8)
                .add(search, totals, list);
        window.getContent().add(column.anchor(Anchor.TOP_LEFT));
        window.getFooter().add(ui.button("evoassist.bossKills.close", window::close));
        window.open();
    }

    static String bossKillBreakdown(List<BossKillStatistics.Entry> entries) {
        long ordinary = 0;
        long raids = 0;
        long unknown = 0;
        for (var boss : entries) {
            Boolean raid = bossRaid(boss);
            if (raid == null) unknown += boss.wins();
            else if (raid) raids += boss.wins();
            else ordinary += boss.wins();
        }
        String separator = " " + ChatFormatting.GRAY + "| ";
        String breakdown = statisticCount("evoassist.bossKills.ordinary", ChatFormatting.GREEN, ordinary)
                + separator + statisticCount("evoassist.bossKills.raid", ChatFormatting.AQUA, raids);
        if (unknown > 0) {
            breakdown += separator + statisticCount("evoassist.bossKills.unknown", ChatFormatting.GRAY, unknown);
        }
        return breakdown;
    }

    private static Boolean bossRaid(BossKillStatistics.Entry boss) {
        if (boss.raid() != null || boss.level() <= 0) return boss.raid();
        var type = BossHealthTracker.INSTANCE.bossType(boss.name(), boss.level());
        return type == null ? null : Boolean.valueOf(type.raid());
    }

    static String bossKillRow(BossKillStatistics.Entry boss) {
        Boolean raid = bossRaid(boss);
        var levelColor = raid == null ? ChatFormatting.GRAY : EvoPlusIntegration.bossLevelColor(raid);
        String name = EvoPlusIntegration.bossName(boss.name(), boss.level(), levelColor);
        if (boss.level() <= 0) name += " " + ChatFormatting.DARK_GRAY + "[–]";
        return tr("evoassist.bossKills.row", name + ChatFormatting.RESET, boss.wins());
    }

    private void confirmBossKillsReset() {
        EvoAssistClient.refreshStatisticsScope();
        var stats = EvoAssistClient.bossKillStatistics;
        var scope = EvoAssistClient.statisticsScope();
        if (stats == null || !stats.hasEntries(scope)) return;
        var entries = stats.entries(scope);
        long total = entries.stream().mapToLong(BossKillStatistics.Entry::wins).sum();
        confirm("evoassist.ui.confirmReset",
                tr("evoassist.bossKills.reset.confirm", scope.mode(), total, stats.mythicRubies(scope), entries.size()),
                "evoassist.ui.reset", () -> {
                    EvoAssistClient.refreshStatisticsScope();
                    if (scope.equals(EvoAssistClient.statisticsScope())) stats.reset(scope);
                });
    }

    private void openDungeons() {
        EvoAssistClient.refreshStatisticsScope();
        var stats = EvoAssistClient.rewardStatistics;
        if (stats == null) return;
        var scope = EvoAssistClient.statisticsScope();
        var window = ui.window("evoassist.dungeons.title", 330, 170, true, true);
        var body = window.getContent().spacing(6);
        if (scope == null || !StatisticsScope.isModeKey(scope.key())) {
            body.add(ui.text(tr("evoassist.bossKills.join")));
        } else {
            var counts = stats.dungeonCompletions();
            long total = counts.values().stream().mapToLong(Long::longValue).sum();
            body.add(ui.text(statisticCount("evoassist.dungeons.total", ChatFormatting.YELLOW, total)));
            double rowWidth = window.getBodyWidth() - 20;
            for (var dungeon : Dungeon.values()) {
                String label = EvoPlusIntegration.bossName(tr("evoassist.dungeons." + dungeon.id()),
                        dungeon.level(), ChatFormatting.GOLD);
                String row = label + ChatFormatting.RESET + " – " + counts.getOrDefault(dungeon, 0L);
                body.add(ui.text(row).maxWidth(rowWidth, true));
            }
        }
        window.getFooter().add(ui.button("evoassist.bossKills.close", window::close));
        window.open();
    }

    private void confirmDungeonsReset() {
        EvoAssistClient.refreshStatisticsScope();
        var stats = EvoAssistClient.rewardStatistics;
        var scope = EvoAssistClient.statisticsScope();
        if (stats == null || scope == null || !StatisticsScope.isModeKey(scope.key())) return;
        long total = stats.dungeonCompletions().values().stream().mapToLong(Long::longValue).sum();
        if (total == 0) return;
        confirm("evoassist.ui.confirmReset", tr("evoassist.dungeons.reset.confirm", scope.mode(), total),
                "evoassist.ui.reset", () -> {
                    EvoAssistClient.refreshStatisticsScope();
                    if (scope.equals(EvoAssistClient.statisticsScope())) stats.resetDungeonCompletions();
                });
    }

    private void openPotionStatistics() {
        EvoAssistClient.refreshStatisticsScope();
        var stats = EvoAssistClient.rewardStatistics;
        if (stats == null) return;
        var scope = EvoAssistClient.statisticsScope();
        var window = ui.window("evoassist.alchemy.title", 420, 235, true, true);
        var body = window.getContent().spacing(6);
        if (scope == null || !StatisticsScope.isModeKey(scope.key())) {
            body.add(ui.text(tr("evoassist.bossKills.join")));
        } else {
            body.add(ui.text(statisticCount("evoassist.alchemy.total", ChatFormatting.YELLOW, stats.totalConsumedPotions())));
            var counts = stats.consumedPotions();
            var potions = ConsumedPotion.values();
            double gap = 16;
            double columnWidth = (window.getBodyWidth() - 20 - gap) / 2;
            int rows = potions.length / 2;
            for (int row = 0; row < rows; row++) {
                var left = potions[row];
                var right = potions[row + rows];
                body.add(ui.row().spacing(gap).align(Align.START).add(
                        ui.text(potionRow(left, counts.getOrDefault(left, 0L))).width(columnWidth).maxWidth(columnWidth, true),
                        ui.text(potionRow(right, counts.getOrDefault(right, 0L))).width(columnWidth).maxWidth(columnWidth, true)));
            }
        }
        window.getFooter().add(ui.button("evoassist.bossKills.close", window::close));
        window.open();
    }

    private static String statisticCount(String key, ChatFormatting labelColor, long count) {
        return labelColor + tr(key, ChatFormatting.WHITE + RewardMessageParser.whole(count));
    }

    private static String potionRow(ConsumedPotion potion, long count) {
        ChatFormatting nameColor = switch (potion) {
            case FISHING, LUCK, MINING, HERBALISM, STABILITY, CONCENTRATION -> ChatFormatting.GREEN;
            case HUNTER, MASTERY, BLOODSUCKER, MOTIVATION, MINER_LUCK, HALLUCINOGENIC -> ChatFormatting.RED;
            case ENCHANTER, JUBILATION, FREEZING, RESONANCE -> ChatFormatting.LIGHT_PURPLE;
        };
        return nameColor + tr("evoassist.alchemy.potion." + potion.id())
                + ChatFormatting.RESET + " – " + RewardMessageParser.whole(count);
    }

    private void confirmPotionStatisticsReset() {
        EvoAssistClient.refreshStatisticsScope();
        var stats = EvoAssistClient.rewardStatistics;
        var scope = EvoAssistClient.statisticsScope();
        if (stats == null || scope == null || !StatisticsScope.isModeKey(scope.key())) return;
        long total = stats.totalConsumedPotions();
        if (total == 0) return;
        confirm("evoassist.ui.confirmReset",
                tr("evoassist.alchemy.reset.confirm", scope.mode(), RewardMessageParser.whole(total)),
                "evoassist.ui.reset", () -> {
                    EvoAssistClient.refreshStatisticsScope();
                    if (scope.equals(EvoAssistClient.statisticsScope())) stats.resetConsumedPotions();
                });
    }

    private UiWindow confirm(String title, String body, String actionLabel, Runnable action) {

        var window = ui.window(title, 380, 300, true, true);

        window.getContent().add(ui.text(body, TextStyle.BODY).maxWidth(window.getBodyWidth() - 20, true));

        window.getFooter().add(ui.button("evoassist.ui.cancel", window::close),

                ui.button(actionLabel, ButtonStyle.DANGER, () -> {

                    window.close();

                    action.run();

                }));

        return window.open();

    }



    private static String goalStatistics(String id) {

        if (id.equals(HuntingGoalDraft.ID)) {

            var hunting = com.konzy.evo_assist.client.features.hunting.HuntingInventory.goals();

            return hunting.goal() == null ? "" : tr("evoassist.hunting.progress", hunting.progress(), hunting.goal().target());

        }

        if (id.equals(FishingGoalDraft.ID)) {

            var fishing = com.konzy.evo_assist.client.features.fishing.FishingInventory.goals();

            return fishing.goal() == null ? "" : tr("evoassist.fishing.inventory", fishing.progress(), fishing.goal().targetExperience());

        }

        if (id.equals("blockGoal")) return ResetDetails.goal(MiningGoals.getInstance().blockGoal(), true);

        if (id.equals("timeGoal")) return ResetDetails.goal(MiningGoals.getInstance().timeGoal(), false);

        Type type = switch (id) {

            case "moneyGoal" -> Type.MONEY;

            case "shardGoal" -> Type.SHARDS;

            case "clanPointsGoal" -> Type.CLAN_POINTS;

            case "clanGoldGoal" -> Type.CLAN_GOLD;

            case "clanExperienceGoal" -> Type.CLAN_EXPERIENCE;

            default -> throw new IllegalArgumentException(id);

        };

        return ResetDetails.goal(AdditionalGoals.getInstance().goal(type), type);

    }



    private static String resetStatistics(String id) {

        if (id.equals("resetLifetimePet")) {

            var t = MiningTracker.getInstance().petStatistics();

            return ResetDetails.lines(ResetDetails.money(BigDecimal.valueOf(t.lifetimePetMoney)),
                    ResetDetails.value("evoassist.hud.petShots", t.lifetimePetShots));

        }

        if (id.equals("resetLifetimeClan")) {

            var t = EvoAssistClient.rewardStatistics.current();

            return ResetDetails.lines(ResetDetails.value("evoassist.hud.clanPoints", t.lifetimeClanPoints),
                    ResetDetails.value("evoassist.hud.clanExperience", t.lifetimeClanExperience),
                    ResetDetails.value("evoassist.hud.clanGold", t.lifetimeClanGold));

        }

        if (id.equals("resetPetShots")) {

            var totals = MiningTracker.getInstance().petStatistics();

            return ResetDetails.lines(ResetDetails.money(BigDecimal.valueOf(totals.petMoney)),
                    ResetDetails.value("evoassist.hud.petShots", totals.petShots));

        }

        if (id.equals("resetMining")) {

            var mining = MiningTracker.getInstance();

            return ResetDetails.mining(mining.totalBrokenBlocks, mining.uptime, mining.accumulatedMoney(), mining.totalShards)

                    + (mining.hasPetStatistics() ? "\n\n" + tr("evoassist.ui.petShots.title") + "\n" + resetStatistics("resetPetShots") : "");

        }

        if (id.equals("resetGoals") || id.equals("resetClanGoals")) {

            List<String> ids = id.equals("resetGoals") ? List.of("blockGoal", "timeGoal", "moneyGoal", "shardGoal")

                    : List.of("clanPointsGoal", "clanGoldGoal", "clanExperienceGoal");

            return ids.stream().map(goal -> tr("evoassist.ui." + goal + ".title") + "\n" + goalStatistics(goal))

                    .collect(Collectors.joining("\n\n"));

        }

        var totals = EvoAssistClient.rewardStatistics.current();

        return switch (id) {

            case "resetBossRewards" -> ResetDetails.lines(ResetDetails.money(totals.money),
                    ResetDetails.value("evoassist.hud.shards", totals.shards),
                    totals.mythicRubies == 0 ? "" : tr("evoassist.bossKills.rubies.count", totals.mythicRubies));

            case "resetBossTokens" -> ResetDetails.lines(ResetDetails.value("evoassist.hud.ordinaryTokens", totals.tokens),
                    ResetDetails.value("evoassist.hud.infernalTokens", totals.infernalTokens),
                    ResetDetails.value("evoassist.hud.endTokens", totals.endTokens));

            case "resetKills" -> ResetDetails.value("evoassist.hud.kills", totals.kills);

            case "resetClan" -> ResetDetails.lines(ResetDetails.value("evoassist.hud.clanPoints", totals.clanPoints),
                    ResetDetails.value("evoassist.hud.clanExperience", totals.clanExperience),
                    ResetDetails.value("evoassist.hud.clanGold", totals.clanGold));

            default -> throw new IllegalArgumentException(id);

        };

    }



    private static void saveConfig() { EvoAssistClient.configurator.saveConfig(Config.class); }

}
