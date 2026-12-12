package com.konzy.evo_assist.client.compat.evoplus.fishing;

import static com.konzy.evo_assist.client.util.Texts.tr;

import com.konzy.evo_assist.client.compat.evoplus.EvoPlusSettings;
import com.konzy.evo_assist.client.compat.evoplus.goals.GoalChanges;
import com.konzy.evo_assist.client.compat.evoplus.goals.GoalInputs;
import com.konzy.evo_assist.client.compat.evoplus.goals.GoalTargetControl;
import com.konzy.evo_assist.client.compat.evoplus.ui.ChoiceControl;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.Config;
import com.konzy.evo_assist.client.config.ConfigFishing;
import com.konzy.evo_assist.client.features.fishing.FishingData.Rarity;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import com.konzy.evo_assist.client.features.fishing.FishingGoals.Goal;
import com.konzy.evo_assist.client.features.fishing.FishingInventory;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import ru.dargen.evoplus.api.setting.AddonSettings;
import ru.dargen.evoplus.api.ui.ButtonStyle;
import ru.dargen.evoplus.api.ui.TextStyle;
import ru.dargen.evoplus.api.ui.Ui;

public final class EvoPlusFishingSettings {
    private final AddonSettings settings;
    private final Ui ui;
    private final FishingGoalDraft draft;
    public EvoPlusFishingSettings(AddonSettings settings, Ui ui, GoalChanges changes) {
        this.settings = settings; this.ui = ui;
        draft = new FishingGoalDraft(changes, FishingInventory::goals);
    }
    public void prepareSave() { draft.prepareSave(); }

    public void register() {
        ConfigFishing.normalize();
        var category = settings.category("fishing_goals", "evoassist.page.fishing_goals.title");
        var pet = category.section("pet", "evoassist.fishing.pet");
        pet.enumSelect("world", "evoassist.fishing.world", World.OVERWORLD)
                .description("evoassist.fishing.world.hint").names(World::label)
                .bind(() -> ConfigFishing.world, ConfigFishing::selectWorld).visible(() -> false);
        pet.custom("world_control", "evoassist.fishing.world", api -> ChoiceControl.create(api,
                java.util.List.of(World.values()), () -> ConfigFishing.world, ConfigFishing::selectWorld,
                World.OVERWORLD, World::label)).description("evoassist.fishing.world.hint");
        pet.enumSelect("rarity", "evoassist.fishing.rarity", Rarity.COMMON)
                .description("evoassist.fishing.rarity.hint").names(Rarity::label)
                .bind(() -> ConfigFishing.rarity, ConfigFishing::selectRarity).visible(() -> false);
        pet.custom("rarity_control", "evoassist.fishing.rarity", api -> ChoiceControl.create(api,
                java.util.List.of(Rarity.values()), () -> ConfigFishing.rarity, ConfigFishing::selectRarity,
                Rarity.COMMON, Rarity::label)).description("evoassist.fishing.rarity.hint");
        pet.choice("current_level", "evoassist.fishing.currentLevel", "1", () ->
                        IntStream.range(ConfigFishing.world.firstLevel(), ConfigFishing.world.maxLevel())
                                .mapToObj(Integer::toString).toList())
                .description("evoassist.fishing.currentLevel.hint")
                .bind(() -> Integer.toString(ConfigFishing.currentLevel), value -> {
                    ConfigFishing.selectCurrentLevel(Integer.parseInt(value));
                }).visible(() -> false);
        pet.custom("current_level_control", "evoassist.fishing.currentLevel", api -> FishingControls.level(api,
                        () -> IntStream.range(ConfigFishing.world.firstLevel(), ConfigFishing.world.maxLevel())
                                .mapToObj(Integer::toString).toList(),
                        () -> ConfigFishing.currentLevel, ConfigFishing::selectCurrentLevel,
                        () -> ConfigFishing.world.firstLevel()))
                .description("evoassist.fishing.currentLevel.hint");
        pet.intField("current_experience", "evoassist.fishing.currentExperience", 0, 0, Integer.MAX_VALUE)
                .description("evoassist.fishing.currentExperience.hint")
                .bind(() -> ConfigFishing.currentExperience, value -> {
                    ConfigFishing.currentExperience = value;
                    ConfigFishing.normalizeExperience();
                }).visible(() -> false);
        pet.custom("current_experience_control", "evoassist.fishing.currentExperience", FishingControls::experience)
                .description("evoassist.fishing.currentExperience.hint");
        pet.choice("target_level", "evoassist.fishing.targetLevel", "2", () ->
                        IntStream.rangeClosed(ConfigFishing.currentLevel + 1, ConfigFishing.world.maxLevel())
                                .mapToObj(Integer::toString).toList())
                .description("evoassist.fishing.targetLevel.hint")
                .bind(() -> Integer.toString(ConfigFishing.targetLevel), value -> {
                    ConfigFishing.targetLevel = Integer.parseInt(value);
                    ConfigFishing.normalizeLevels();
                }).visible(() -> false);
        pet.custom("target_level_control", "evoassist.fishing.targetLevel", api -> FishingControls.level(api,
                        () -> IntStream.rangeClosed(ConfigFishing.currentLevel + 1, ConfigFishing.world.maxLevel())
                                .mapToObj(Integer::toString).toList(),
                        () -> ConfigFishing.targetLevel, value -> ConfigFishing.targetLevel = value,
                        () -> ConfigFishing.currentLevel + 1))
                .description("evoassist.fishing.targetLevel.hint");
        pet.button("set_pet_goal", "evoassist.fishing.setPet", "evoassist.fishing.setGoal", () -> apply(() ->
                        Goal.level(ConfigFishing.world, ConfigFishing.rarity, ConfigFishing.currentLevel,
                                ConfigFishing.targetLevel, ConfigFishing.currentExperience), "evoassist.fishing.invalid"))
                .description("evoassist.fishing.setPet.hint");

        var custom = category.section("custom", "evoassist.fishing.custom");
        custom.enumSelect("world", "evoassist.fishing.world", World.OVERWORLD)
                .description("evoassist.fishing.world.hint").names(World::label)
                .bind(draft::world, draft::world).visible(() -> false);
        custom.custom("world_control", "evoassist.fishing.world", api -> ChoiceControl.create(api,
                java.util.List.of(World.values()), draft::world, draft::world,
                World.OVERWORLD, World::label)).description("evoassist.fishing.world.hint");
        custom.custom("experience_control", "evoassist.fishing.customExperience", api -> GoalTargetControl.create(
                api, "evoassist.ui.reset", true, draft::target, draft::target,
                EvoPlusFishingSettings::validTarget, draft::hasTarget, this::resetCustom,
                () -> GoalInputs.tooltip(java.math.BigDecimal.valueOf(
                        com.konzy.evo_assist.client.features.fishing.FishingGoals.MAX_CUSTOM_EXPERIENCE), "1.5M")))
                .description("evoassist.fishing.customExperience.hint");

        var general = category.section("general", "evoassist.section.general");
        general.toggle("include_buckets", "evoassist.fishing.includeBuckets", true)
                .description("evoassist.fishing.includeBuckets.hint")
                .bind(() -> ConfigFishing.includeBuckets, value -> ConfigFishing.includeBuckets = value);
        EvoPlusSettings.goalNotifications(general, () -> ConfigFishing.goalNotifications, value -> ConfigFishing.goalNotifications = value,
                () -> ConfigFishing.goalChatMessages, value -> ConfigFishing.goalChatMessages = value);
        general.custom("clear_goal", "evoassist.fishing.clear",
                        api -> EvoPlusSettings.resetControl(api, () -> FishingInventory.goals().goal() != null, this::clearGoal))
                .description("evoassist.fishing.clear.hint");
    }

    private void clearGoal() {
        EvoAssistClient.refreshStatisticsScope();
        var scope = EvoAssistClient.statisticsScope();
        var goals = FishingInventory.goals();
        var goal = goals.goal();
        if (scope == null || goal == null) return;
        var window = ui.window("evoassist.ui.confirmReset", 380, 280, true, true);
        window.getContent().add(ui.text(tr("evoassist.fishing.clear.hint") + "\n\n"
                + tr("evoassist.fishing.targetExperience", goal.targetExperience()) + "\n"
                + tr("evoassist.fishing.inventory", goals.progress(), goal.targetExperience()), TextStyle.BODY)
                .maxWidth(window.getBodyWidth() - 20, true));
        window.getFooter().add(ui.button("evoassist.ui.cancel", window::close),
                ui.button("evoassist.ui.reset", ButtonStyle.DANGER, () -> {
                    window.close();
                    EvoAssistClient.refreshStatisticsScope();
                    if (scope != EvoAssistClient.statisticsScope() || goal != goals.goal()) return;
                    draft.discard();
                    goals.reset();
                    ConfigFishing.customExperience = "0";
                }));
        window.open();
    }

    private static boolean validTarget(String value) {
        try {
            long amount = com.konzy.evo_assist.client.util.GoalAmount.parse(value, true).longValueExact();
            return amount <= com.konzy.evo_assist.client.features.fishing.FishingGoals.MAX_CUSTOM_EXPERIENCE;
        } catch (IllegalArgumentException | ArithmeticException invalid) { return false; }
    }

    private void resetCustom() {
        EvoAssistClient.refreshStatisticsScope();
        var scope = EvoAssistClient.statisticsScope();
        var goals = FishingInventory.goals();
        if (goals.goal() == null || goals.goal().mode() != com.konzy.evo_assist.client.features.fishing.FishingGoals.Mode.CUSTOM) {
            draft.reset(); return;
        }
        var window = ui.window("evoassist.ui.confirmReset", 380, 240, true, true);
        window.getContent().add(ui.text(tr("evoassist.fishing.clear.hint") + "\n\n"
                + tr("evoassist.fishing.inventory", goals.progress(), goals.goal().targetExperience()), TextStyle.BODY)
                .maxWidth(window.getBodyWidth() - 20, true));
        window.getFooter().add(ui.button("evoassist.ui.cancel", window::close),
                ui.button("evoassist.ui.reset", ButtonStyle.DANGER, () -> {
                    window.close();
                    EvoAssistClient.refreshStatisticsScope();
                    if (scope != EvoAssistClient.statisticsScope()) return;
                    draft.reset();
                    EvoAssistClient.configurator.saveConfig(Config.class);
                }));
        window.open();
    }

    private void apply(Supplier<Goal> create, String errorKey) {
        var goals = FishingInventory.goals();
        if (!goals.connected()) { message("evoassist.fishing.error", tr("evoassist.fishing.join")); return; }
        Goal goal;
        try { goal = create.get(); }
        catch (IllegalArgumentException error) {
            message("evoassist.fishing.error", tr(errorKey));
            return;
        }
        FishingInventory.refresh(Minecraft.getInstance());
        draft.discard();
        goals.setGoal(goal);
        EvoAssistClient.configurator.saveConfig(Config.class);
        message("evoassist.fishing.set", tr("evoassist.fishing.targetExperience", goal.targetExperience()) + "\n"
                + tr("evoassist.fishing.inventory", goals.progress(), goal.targetExperience()) + "\n"
                + tr("evoassist.fishing.remaining", goals.remaining()));
    }

    private void message(String title, String body) {
        var window = ui.window(title, 380, 240, true, true);
        window.getContent().add(ui.text(body, TextStyle.BODY).maxWidth(window.getBodyWidth() - 20, true));
        window.getFooter().add(ui.button("evoassist.ui.done", window::close));
        window.open();
    }
}
