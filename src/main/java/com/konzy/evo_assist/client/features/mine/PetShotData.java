package com.konzy.evo_assist.client.features.mine;

import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.google.gson.JsonParser;
import java.util.*;
import net.minecraft.ChatFormatting;

public final class PetShotData {
    public static final PetShotData INSTANCE = new PetShotData();
    public record Type(String name, String material, int model) {}
    private final Map<String, Type> types = new HashMap<>();
    private List<String> active = List.of();
    private String scope;
    public void types(Map<String, Type> update) { types.putAll(update); }
    public void active(String json, StatisticsScope scope) {
        var parsed = JsonParser.parseString(json);
        if (parsed.isJsonNull()) { clearActive(); return; }
        var list = new ArrayList<String>();
        var elements = parsed.isJsonArray() ? parsed.getAsJsonArray() : java.util.List.of(parsed);
        for (var element : elements) {
            if (!element.isJsonObject()) continue;
            var o = element.getAsJsonObject();
            var id = o.get("pet");
            if (id != null && id.isJsonPrimitive() && id.getAsJsonPrimitive().isString()) list.add(id.getAsString());
        }
        this.scope = scope == null ? null : scope.key();
        active = List.copyOf(list);
    }
    public static boolean supported(String name) {
        return Set.of("эллей", "летучая мышь", "allay", "bat").contains(plain(name).toLowerCase(Locale.ROOT));
    }
    public Type selectedType(StatisticsScope current) {
        if (current == null || !current.key().equals(scope)) return null;
        return active.stream()
                .map(id -> types.getOrDefault(id, new Type(id, "minecraft:wooden_pickaxe", 0)))
                .filter(type -> supported(type.name()))
                .findFirst().orElse(null);
    }
    private static String plain(String s) { return ChatFormatting.stripFormatting(s).strip(); }

    public void clearActive() { active = List.of(); scope = null; }
    public void disconnect() {
        clearActive();
        types.clear();
    }
}
