package com.konzy.evo_assist.client.compat.evoplus.widgets;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

public final class PetIcons {
    private static ItemStack cachedItem;
    private static com.konzy.evo_assist.client.features.mine.PetShotData.Type cachedType;
    private static ItemStack activeItem;

    private PetIcons() {}

    public static Object active() {
        var type = com.konzy.evo_assist.client.features.mine.PetShotData.INSTANCE.selectedType(com.konzy.evo_assist.client.EvoAssistClient.statisticsScope());
        if (type == null || type.model() <= 0) return allay();
        var client = Minecraft.getInstance();
        if (client == null || client.level == null) return null;
        if (type.equals(cachedType)) return activeItem;
        var id = Identifier.tryParse(type.material().toLowerCase(java.util.Locale.ROOT));
        if (id == null || !net.minecraft.core.registries.BuiltInRegistries.ITEM.containsKey(id)) return allay();
        var item = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(id));
        item.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of((float) type.model()), List.of(), List.of(), List.of()));
        cachedType = type; activeItem = item; return item;
    }

    static Object allay() {
        var client = Minecraft.getInstance();
        if (client == null || client.level == null || client.getResourceManager().getResource(
                Identifier.parse("minecraft:models/prisonevo/pets/allay.json")).isEmpty()) return null;
        // DiamondWorld's wooden-pickaxe item definition maps custom model 41 to the Allay pet.
        if (cachedItem != null) return cachedItem;
        var item = new ItemStack(Items.WOODEN_PICKAXE);
        item.set(DataComponents.CUSTOM_MODEL_DATA,
                new CustomModelData(List.of(41f), List.of(), List.of(), List.of()));
        cachedItem = item;
        return item;
    }
}
