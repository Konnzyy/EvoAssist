package com.konzy.evo_assist.client.config;

import com.teamresourceful.resourcefulconfig.api.loader.ConfigParser;
import com.teamresourceful.resourcefulconfig.api.types.ResourcefulConfig;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

public final class ConfigStorage {
    private final Map<Class<?>, ResourcefulConfig> configs = new HashMap<>();
    private final Function<Class<?>, ResourcefulConfig> parser;

    public ConfigStorage() { this(ConfigParser::tryParse); }
    ConfigStorage(Function<Class<?>, ResourcefulConfig> parser) { this.parser = parser; }

    public void register(Class<?> type) {
        ResourcefulConfig config = Objects.requireNonNull(parser.apply(type), "Config parser returned null");
        config.load(event -> {});
        config.save();
        configs.put(type, config);
    }

    public boolean saveConfig(Class<?> type) {
        ResourcefulConfig config = configs.get(type);
        if (config == null) return false;
        config.save();
        return true;
    }
}
