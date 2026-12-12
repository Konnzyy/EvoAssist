package com.konzy.evo_assist.client.features.mine;

import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.Config;
import com.konzy.evo_assist.client.config.ConfigMining;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;

public final class MiningLuckPotion {
    private static final long MAX_DURATION_MS = 7L * 24 * 60 * 60 * 1000;
    private static final Pattern PERCENT = Pattern.compile("([0-9]+(?:[.,][0-9]+)?)\\s*%");
    private final Map<Integer, String> types = new LinkedHashMap<>();
    private final Map<Integer, Effect> effects = new LinkedHashMap<>();
    private String profile = "";
    private long nextScan;

    public record Timer(int id, int quality, long remainingMs) {}
    record Bonus(int quality, BigDecimal power) {}
    private record Effect(int quality, long deadline) {}

    public void types(Map<Integer, String> update) {
        types.putAll(update);
    }

    public void timers(List<Timer> update, long receivedAt) {
        for (var timer : update) {
            if (!validQuality(timer.quality()) || timer.remainingMs() <= 0 || timer.remainingMs() > MAX_DURATION_MS) {
                effects.remove(timer.id());
            } else {
                effects.put(timer.id(), new Effect(timer.quality(), receivedAt + timer.remainingMs()));
            }
        }
    }

    Integer quality(long now) {
        Effect current = null;
        for (var entry : effects.entrySet()) {
            var effect = entry.getValue();
            if (effect.deadline() > now && isMiningLuck(types.getOrDefault(entry.getKey(), ""))
                    && (current == null || effect.deadline() >= current.deadline())) current = effect;
        }
        return current == null ? null : current.quality();
    }

    BigDecimal bonus(Integer quality) {
        if (quality == null) return BigDecimal.ZERO;
        if (profile.isEmpty()) return null;
        String prefix = profile + quality + "=";
        for (String entry : ConfigMining.miningLuckBonuses) {
            if (entry == null) continue;
            if (!entry.startsWith(prefix)) continue;
            try {
                BigDecimal power = new BigDecimal(entry.substring(prefix.length()));
                if (validPower(power)) return power;
            } catch (NumberFormatException ignored) {
            }
        }
        return null;
    }

    void observe(Minecraft client, StatisticsScope scope, long now) {
        String nextProfile = client.player.getUUID() + "/" + scope.key() + "/";
        if (!nextProfile.equals(profile)) {
            profile = nextProfile;
            nextScan = 0;
        }
        if (now < nextScan) return;
        nextScan = now + 250;
        var found = new LinkedHashMap<Integer, BigDecimal>();
        var inventory = client.player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) readItem(inventory.getItem(i), found);
        if (client.gui.screen() instanceof AbstractContainerScreen<?> screen) {
            String title = RuneSetStats.normalized(screen.getTitle().getString());
            if (title.contains("эффект") || title.contains("effect")) {
                for (var slot : screen.getMenu().slots) {
                    if (slot.container != inventory) readItem(slot.getItem(), found);
                }
            }
        }
        if (found.isEmpty()) return;
        var saved = new ArrayList<>(java.util.Arrays.stream(ConfigMining.miningLuckBonuses)
                .filter(Objects::nonNull).toList());
        boolean changed = false;
        for (var entry : found.entrySet()) {
            BigDecimal previous = bonus(entry.getKey());
            if (previous != null && previous.compareTo(entry.getValue()) == 0) continue;
            String prefix = profile + entry.getKey() + "=";
            saved.removeIf(value -> value.startsWith(prefix));
            saved.add(prefix + entry.getValue().toPlainString());
            changed = true;
        }
        if (changed) {
            ConfigMining.miningLuckBonuses = saved.toArray(String[]::new);
            EvoAssistClient.configurator.saveConfig(Config.class);
        }
    }

    private static void readItem(ItemStack stack, Map<Integer, BigDecimal> found) {
        var lore = stack.get(DataComponents.LORE);
        if (lore == null) return;
        var bonus = readBonus(stack.getHoverName().getString(), lore.lines().stream().map(line -> line.getString()).toList());
        if (bonus != null) found.put(bonus.quality(), bonus.power());
    }

    static Bonus readBonus(String name, List<String> lore) {
        if (!isMiningLuck(name)) return null;
        Integer quality = null;
        BigDecimal power = null;
        for (String row : lore) {
            String line = RuneSetStats.normalized(row);
            var percent = PERCENT.matcher(line);
            if (!percent.find()) continue;
            BigDecimal value = new BigDecimal(percent.group(1).replace(',', '.'));
            if (line.startsWith("качество:") || line.startsWith("quality:")) {
                if (validPower(value) && value.stripTrailingZeros().scale() <= 0) quality = value.intValue();
            } else if (line.contains("эффективность шахтерских рун") || line.contains("mining rune efficiency")
                    || line.contains("miner rune efficiency") || line.contains("efficiency of mining runes")
                    || line.contains("efficiency of miner runes") || line.contains("effectiveness of mining runes")
                    || line.contains("effectiveness of miner runes")) {
                if (validPower(value)) power = value;
            }
        }
        return quality == null || power == null ? null : new Bonus(quality, power);
    }

    private static boolean isMiningLuck(String name) {
        String normalized = RuneSetStats.normalized(name);
        return normalized.contains("шахтерской удачи") || normalized.contains("mining luck")
                || normalized.contains("miner's luck");
    }

    private static boolean validQuality(int quality) { return quality >= 0 && quality <= 100; }
    private static boolean validPower(BigDecimal power) {
        return power.signum() >= 0 && power.compareTo(BigDecimal.valueOf(100)) <= 0;
    }

    public void clearEffects() { effects.clear(); }
    public void disconnect() {
        clearEffects();
        types.clear();
        profile = "";
        nextScan = 0;
    }
}
