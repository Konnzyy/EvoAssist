package com.konzy.evo_assist.client.compat.evoplus.boss;

import com.konzy.evo_assist.client.features.boss.BossDamageHistory;
import com.konzy.evo_assist.client.features.boss.BossHealthTracker;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

public final class BossIcons {
    private static BossHealthTracker.BossType cachedType;
    private static ItemStack cachedItem;

    private BossIcons() {}

    public static void clear() { cachedType = null; cachedItem = null; }

    public static Object icon(BossDamageHistory.Result damage) {
        if (damage == null) return null;
        var client = Minecraft.getInstance();
        if (client == null || client.level == null) return null;
        var type = BossHealthTracker.INSTANCE.bossType(damage.name(), damage.level());
        if (type == null || type.material().isBlank()) return null;
        if (type.equals(cachedType)) return cachedItem;
        var id = Identifier.tryParse(type.material().toLowerCase(Locale.ROOT));
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return null;
        try {
            var item = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
            if (item.isEmpty()) return null;
            if (type.model() > 0) item.set(DataComponents.CUSTOM_MODEL_DATA,
                    new CustomModelData(List.of((float) type.model()), List.of(), List.of(), List.of()));
            cachedType = type;
            cachedItem = item;
            return item;
        } catch (IllegalStateException notReady) {
            return null;
        }
    }
}
