package com.konzy.evo_assist.client.compat.evoplus.hunting;
import com.konzy.evo_assist.client.compat.evoplus.EvoPlusSettings;
import com.konzy.evo_assist.client.compat.evoplus.goals.GoalChanges;
import com.konzy.evo_assist.client.compat.evoplus.goals.GoalInputs;
import com.konzy.evo_assist.client.compat.evoplus.goals.GoalTargetControl;
import com.konzy.evo_assist.client.compat.evoplus.ui.ChoiceControl;
import com.konzy.evo_assist.client.config.ConfigHunting;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import com.konzy.evo_assist.client.features.hunting.HuntingInventory;
import com.konzy.evo_assist.client.features.hunting.HuntingGoals;
import com.konzy.evo_assist.client.util.GoalAmount;
import java.math.BigDecimal;
import java.util.List;
import ru.dargen.evoplus.api.setting.AddonSettings;
public final class EvoPlusHuntingSettings {
    public static HuntingGoalDraft register(AddonSettings settings, GoalChanges changes) {
        var draft = new HuntingGoalDraft(changes, HuntingInventory::goals);
        var category = settings.category("hunting", "evoassist.page.hunting.title");
        var goal = category.section("goal", "evoassist.hunting.goal");
        goal.enumSelect("world", "evoassist.fishing.world", World.OVERWORLD).names(World::label)
                .description("evoassist.hunting.world.hint").bind(draft::world, draft::world).visible(() -> false);
        goal.custom("world_control", "evoassist.fishing.world", api -> ChoiceControl.create(api,
                List.of(World.values()), draft::world, draft::world, World.OVERWORLD, World::label))
                .description("evoassist.hunting.world.hint");
        goal.custom("target", "evoassist.hunting.target", api -> GoalTargetControl.create(api, "evoassist.ui.reset", true,
                draft::target, draft::target, EvoPlusHuntingSettings::valid, () -> !draft.target().equals("0"), () -> draft.target("0"),
                () -> GoalInputs.tooltip(BigDecimal.valueOf(HuntingGoals.MAX), "1.5K")))
                .description("evoassist.hunting.target.hint");
        EvoPlusSettings.goalNotifications(category.section("general", "evoassist.section.general"),
                () -> ConfigHunting.goalNotifications, value -> ConfigHunting.goalNotifications = value,
                () -> ConfigHunting.goalChatMessages, value -> ConfigHunting.goalChatMessages = value);
        return draft;
    }
    private static boolean valid(String value) {
        try { return GoalAmount.parse(value, true).longValueExact() <= HuntingGoals.MAX; }
        catch (IllegalArgumentException | ArithmeticException invalid) { return false; }
    }
}
