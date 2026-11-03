package com.konzy.evo_assist.client.compat.evoplus;

import static com.konzy.evo_assist.client.util.Texts.tr;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.Config;
import com.konzy.evo_assist.client.config.ConfigClan;
import com.konzy.evo_assist.client.config.ConfigMining;
import com.konzy.evo_assist.client.config.ConfigVisual;
import com.konzy.evo_assist.client.config.ConfigFishing;
import com.konzy.evo_assist.client.features.fishing.FishingData;
import com.konzy.evo_assist.client.features.fishing.FishingGoals;
import com.konzy.evo_assist.client.features.fishing.FishingInventory;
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
import java.nio.file.Files;
import java.time.Duration;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;
import ru.dargen.evoplus.api.EvoPlusApi;
import ru.dargen.evoplus.api.addon.Addon;
import ru.dargen.evoplus.api.addon.EvoPlusAddon;
import ru.dargen.evoplus.api.data.Notification;
import ru.dargen.evoplus.api.setting.AddonSettings;
import ru.dargen.evoplus.api.setting.SettingContainer;

public final class EvoPlusIntegration implements EvoPlusAddon {
    private static AddonSettings settings;
    private static boolean widgetMigrationNeedsSave;

    @Override
    public void onInitialize(Addon addon) {
        settings = addon.getSettings();
        // EvoPlus loads each widget's saved state when it is registered.
        boolean initializeVisibility = !Files.isRegularFile(settings.getFile())
                || !ConfigVisual.widgetsInitializedForEvoPlus;
        registerWidgets(settings, initializeVisibility);
        if (initializeVisibility) {
            settings.save();
            ConfigVisual.widgetsInitializedForEvoPlus = true;
            widgetMigrationNeedsSave = true;
        }
        new EvoPlusSettings(addon).register();
        LoggerFactory.getLogger("EvoAssist").info(
                "Registered 15 EvoAssist widgets in EvoPlus; initialized disabled visibility: {}", initializeVisibility);
    }

    public static void openWidgetSettings() {
        if (settings != null) settings.open();
    }

    public static void savePendingWidgetMigration() {
        if (!widgetMigrationNeedsSave) return;
        ConfigVisual.widgetsInitializedForEvoPlus = true;
        EvoAssistClient.configurator.saveConfig(Config.class);
        widgetMigrationNeedsSave = false;
    }

    public static void notifyGoal(String message, boolean clan) {
        if (!(clan ? ConfigClan.goalNotifications : ConfigMining.goalNotifications)) return;
        Notification notification = goalNotification(message);
        Minecraft.getInstance().execute(() -> EvoPlusApi.showNotification(notification));
    }

    public static Notification goalNotification(String message) {
        return Notification.builder().title("EvoAssist").message(message)
                .duration(Duration.ofMillis(ConfigVisual.goalNoticeDurationMillis())).build();
    }

    public static void notifyFishingGoal(String message) {
        if (!ConfigFishing.goalNotifications) return;
        Minecraft.getInstance().execute(() -> EvoPlusApi.showNotification(goalNotification(message)));
    }

    // Separate registration from game state so registration and persistence can be checked without a client.
    public static void registerWidgets(AddonSettings settings, boolean initializeVisibility) {
        var mining = settings.category("mining", "evoassist.page.mining.title");
        widget(mining, "mining_statistics", "miningWidget", initializeVisibility,
                EvoPlusIntegration::inWorld, EvoPlusIntegration::miningContent);
        var goals = settings.category("mining_goals", "evoassist.page.mining_goals.title");
        widget(goals, "block_goal", "blockGoalWidget", initializeVisibility,
                () -> inWorld() && MiningGoals.getInstance().blockGoal().active(), () -> miningGoalContent(true));
        widget(goals, "time_goal", "timeGoalWidget", initializeVisibility,
                () -> inWorld() && MiningGoals.getInstance().timeGoal().active(), () -> miningGoalContent(false));
        additionalWidget(goals, Type.MONEY, initializeVisibility);
        additionalWidget(goals, Type.SHARDS, initializeVisibility);
        var bosses = settings.category("bosses", "evoassist.page.bosses.title");
        widget(bosses, "boss_rewards", "bossWidget", initializeVisibility,
                EvoPlusIntegration::rewardsAvailable, () -> rewardsContent(false));
        widget(bosses, "boss_tokens", "bossTokensWidget", initializeVisibility,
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
                () -> inWorld() && AdditionalGoals.getInstance().goal(type).active()
                        && (!type.clan || AdditionalGoals.getInstance().connected()),
                () -> additionalGoalContent(type));
    }

    private static boolean inWorld() {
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
        String[] colors = {"§b", "§a", "§d"};
        String[] icons = {"\uE127", "\uE135", "\uE365"};
        long[] amounts = {blocks, money, shards};
        var parts = new java.util.ArrayList<String>();
        for (int i = 0; i < amounts.length; i++) {
            if (i == 1 && !showMoney || i == 2 && !showShards) continue;
            parts.add(colors[i] + NumberFormats.compact(amounts[i]) + "§f" + icons[i]);
        }
        return String.join(" / ", parts);
    }

    private static String mined(long blocks, long money, long shards) {
        return tr("evoassist.hud.mined") + resources(blocks, money, shards);
    }

    private static EvoPlusWidget.Content miningContent() {
        var counter = MiningTracker.getInstance();
        return content("item/netherite_pickaxe", 28,
                tr("evoassist.hud.time") + TimeFormat.duration(counter == null ? 0 : counter.uptime),
                tr("evoassist.hud.perHour") + resources(counter == null ? 0 : counter.BlocksPerHour,
                        counter == null ? 0 : counter.MoneyPerHour, counter == null ? 0 : counter.ShardsPerHour,
                        ConfigMining.showMoney, ConfigMining.showShards),
                tr("evoassist.hud.mined") + resources(counter == null ? 0 : counter.totalBrokenBlocks,
                        counter == null ? 0 : counter.totalMoney, counter == null ? 0 : counter.totalShards,
                        ConfigMining.showMoney, ConfigMining.showShards));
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
                        + "§f\uE135 / §d" + NumberFormats.compact(goal.shards) + "§f\uE365");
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
                tr("evoassist.hud.mined") + "§b" + GoalAmount.format(BigDecimal.valueOf(goal.blocks)) + "§f\uE127 / " + secondary);
    }

    private static RewardStatistics.Totals totals() {
        return EvoAssistClient.rewardStatistics == null ? new RewardStatistics.Totals() : EvoAssistClient.rewardStatistics.current();
    }

    private static EvoPlusWidget.Content rewardsContent(boolean clan) {
        var totals = totals();
        if (clan) return content("item/gold_ingot", 24,
                tr("evoassist.hud.clanPoints") + "§b" + RewardMessageParser.whole(totals.clanPoints),
                tr("evoassist.hud.clanExperience") + "§a" + RewardMessageParser.whole(totals.clanExperience),
                tr("evoassist.hud.clanGold") + "§e" + RewardMessageParser.whole(totals.clanGold));
        return content("item/netherite_sword", 20,
                tr("evoassist.hud.money") + "§a" + RewardMessageParser.compactMoney(totals.money) + "§f\uE135",
                tr("evoassist.hud.shards") + "§d" + RewardMessageParser.whole(totals.shards) + "§f\uE365");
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
