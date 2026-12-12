package com.konzy.evo_assist.client.compat.evoplus.fishing;

import static com.konzy.evo_assist.client.util.Texts.tr;

import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.compat.evoplus.EvoPlusWidget;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.Config;
import com.konzy.evo_assist.client.config.ConfigFishing;
import com.konzy.evo_assist.client.compat.diamondworld.DiamondWorldPackets;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.konzy.evo_assist.client.features.fishing.FishingData.World;
import com.konzy.evo_assist.client.features.fishing.FishingInventory;
import com.konzy.evo_assist.client.features.fishing.FishingSpots.Spot;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import ru.dargen.evoplus.api.setting.AddonSettings;
import ru.dargen.evoplus.api.setting.SettingSection;

public final class EvoPlusFishingPage {
    private static EvoPlusWidget experienceWidget;
    private static SettingSection locationsSection;
    private static final Map<String, Set<String>> registeredSpotNames = new HashMap<>();
    private static List<Spot> lastCatalog = List.of();

    private EvoPlusFishingPage() {}

    public static boolean experienceWidgetEnabled() { return experienceWidget != null && experienceWidget.enabled(); }

    public static void register(AddonSettings settings, boolean initializeVisibility) {
        var page = settings.category("fishing", "evoassist.page.fishing.title");
        var bites = page.section("bites", "evoassist.fishing.bites.title");
        new EvoPlusWidget(bites, "fishing_bites", "evoassist.fishing.bites.widget", "evoassist.fishing.bites.hint",
                initializeVisibility, false, EvoPlusFishingPage::hasBites, EvoPlusFishingPage::bitesContent);
        locationsSection = page.section("locations", "evoassist.fishing.bites.locations");
        registeredSpotNames.clear();
        lastCatalog = List.of();
        locationsSection.custom("waiting", "evoassist.fishing.bites.waiting", ui -> ui.spacer(0, 0))
                .visible(() -> availableLocations().isEmpty());

        var notices = page.section("bite_notices", "evoassist.fishing.biteNotices.title");
        notices.toggle("chat", "evoassist.fishing.biteNotices.chat", true)
                .description("evoassist.fishing.biteNotices.chat.hint")
                .bind(() -> ConfigFishing.biteRecoveryChat, value -> ConfigFishing.biteRecoveryChat = value);
        notices.toggle("popup", "evoassist.fishing.biteNotices.popup", true)
                .description("evoassist.fishing.biteNotices.popup.hint")
                .bind(() -> ConfigFishing.biteRecoveryPopup, value -> ConfigFishing.biteRecoveryPopup = value);
        notices.toggle("boost_chat", "evoassist.fishing.biteBoost.chat", false)
                .description("evoassist.fishing.biteBoost.chat.hint")
                .bind(() -> ConfigFishing.biteBoostChat, value -> ConfigFishing.biteBoostChat = value);
        notices.toggle("boost_popup", "evoassist.fishing.biteBoost.popup", false)
                .description("evoassist.fishing.biteBoost.popup.hint")
                .bind(() -> ConfigFishing.biteBoostPopup, value -> ConfigFishing.biteBoostPopup = value);

        var experience = page.section("experience", "evoassist.fishing.experienceWidget.title");
        experienceWidget = new EvoPlusWidget(experience, "fish_experience", "evoassist.fishing.experienceWidget.title",
                "evoassist.fishing.experienceWidget.hint", initializeVisibility, false,
                () -> EvoPlusIntegration.inWorld() && FishingInventory.goals().connected() && FishingInventory.goals().ready(),
                EvoPlusFishingPage::experienceContent);
        experience.toggle("include_buckets", "evoassist.fishing.includeBuckets", true)
                .description("evoassist.fishing.experienceWidget.buckets.hint")
                .bind(() -> ConfigFishing.experienceWidgetBuckets, value -> ConfigFishing.experienceWidgetBuckets = value);
    }

    public static List<Spot> availableLocations() {
        var scope = EvoAssistClient.statisticsScope();
        return scope != null && StatisticsScope.isModeKey(scope.key())
                ? DiamondWorldPackets.spots().locations() : List.of();
    }

    public static void refreshLocations() {
        if (locationsSection == null) return;
        var catalog = availableLocations();
        if (catalog == lastCatalog) return;
        lastCatalog = catalog;
        for (var spot : catalog) {
            String id = spot.id();
            var names = registeredSpotNames.computeIfAbsent(id, ignored -> new HashSet<>());
            if (!names.add(spot.name())) continue;
            // EvoPlus fixes the label at registration. Each label edits this ID in the current profile.
            String settingId = names.size() == 1 ? "spot_" + id : "localized_spot_" + names.size() + "_" + id;
            locationsSection.toggle(settingId, spot.name(), true)
                    .bind(() -> ConfigFishing.spotEnabled(EvoAssistClient.statisticsScope(), id), enabled -> {
                        if (spotAvailable(spot) && ConfigFishing.setSpotEnabled(EvoAssistClient.statisticsScope(), id, enabled)) {
                            EvoAssistClient.configurator.saveConfig(Config.class);
                        }
                    }).visible(() -> spotAvailable(spot));
        }
    }

    private static boolean spotAvailable(Spot spot) { return availableLocations().contains(spot); }

    private static boolean hasBites() {
        return EvoPlusIntegration.inWorld() && availableLocations().stream().anyMatch(EvoPlusFishingPage::showSpot);
    }

    private static boolean showSpot(Spot spot) {
        return ConfigFishing.spotEnabled(EvoAssistClient.statisticsScope(), spot.id())
                && DiamondWorldPackets.spots().bite(spot.id()) != null;
    }

    private static EvoPlusWidget.Content bitesContent() {
        var lines = availableLocations().stream().filter(EvoPlusFishingPage::showSpot)
                .map(spot -> biteLine(spot.name(), DiamondWorldPackets.spots().bite(spot.id()))).toList();
        return new EvoPlusWidget.Content(null, 0, lines.isEmpty() ? List.of(tr("evoassist.fishing.bites.waiting")) : lines);
    }

    public static String biteLine(String name, double percent) {
        String color;
        if (percent > 100) color = "§b";
        else if (percent >= 75) color = "§a";
        else if (percent >= 40) color = "§6";
        else if (percent >= 10) color = "§c";
        else color = "§4";
        String rounded = BigDecimal.valueOf(percent).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return "§e" + name + " §7- " + color + rounded.replace(".", tr("evoassist.number.decimalSeparator")) + "%";
    }

    private static EvoPlusWidget.Content experienceContent() {
        boolean buckets = ConfigFishing.experienceWidgetBuckets;
        return experienceContent(FishingInventory.experience(World.OVERWORLD, buckets),
                FishingInventory.experience(World.NETHER, buckets), FishingInventory.experience(World.END, buckets));
    }

    public static EvoPlusWidget.Content experienceContent(long overworld, long nether, long end) {
        return new EvoPlusWidget.Content(null, 0, List.of(
                "§a" + tr("evoassist.fishing.experienceWidget.overworld") + ": §f" + overworld,
                "§c" + tr("evoassist.fishing.experienceWidget.nether") + ": §f" + nether,
                "§d" + tr("evoassist.fishing.experienceWidget.end") + ": §f" + end));
    }
}
