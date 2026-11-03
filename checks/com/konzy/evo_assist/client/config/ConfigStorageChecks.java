package com.konzy.evo_assist.client.config;

import com.teamresourceful.resourcefulconfig.api.types.ResourcefulConfig;
import com.teamresourceful.resourcefulconfig.common.config.Configurations;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

public final class ConfigStorageChecks {
    public static void main(String[] args) {
        List<String> calls = new ArrayList<>();
        var previousMods = java.util.Set.copyOf(Configurations.INSTANCE.getModIds());
        var previousConfigs = java.util.Set.copyOf(Configurations.INSTANCE.configs().keySet());
        ResourcefulConfig config = (ResourcefulConfig) Proxy.newProxyInstance(
                ResourcefulConfig.class.getClassLoader(), new Class<?>[]{ResourcefulConfig.class}, (self, method, values) -> {
                    calls.add(method.getName());
                    return method.getName().equals("id") ? "evoassist" : null;
                });
        var storage = new ConfigStorage(type -> config);
        storage.register(Config.class);
        if (!calls.equals(List.of("load", "save"))) throw new AssertionError("Load the existing file before saving defaults");
        if (!storage.saveConfig(Config.class) || !calls.equals(List.of("load", "save", "save")))
            throw new AssertionError("EvoPlus can still persist config changes");
        if (storage.saveConfig(String.class)) throw new AssertionError("Unknown config must not overwrite files");
        if (!previousMods.equals(Configurations.INSTANCE.getModIds())
                || !previousConfigs.equals(Configurations.INSTANCE.configs().keySet()))
            throw new AssertionError("Private config became visible to Resourceful's Mod Menu provider");
        System.out.println("Config storage checks passed: loading, saving and no automatic menu registration.");
    }
}
