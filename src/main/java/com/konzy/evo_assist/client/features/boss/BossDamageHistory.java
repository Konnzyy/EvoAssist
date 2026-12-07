package com.konzy.evo_assist.client.features.boss;

import java.util.HashMap;
import java.util.Map;

public final class BossDamageHistory {
    public record Result(String name, int level, int amount, boolean raid) {}
    private final Map<String, Result> results = new HashMap<>();

    public Result latest(String scope) { return results.get(scope); }
    public void record(String scope, Result result) { results.put(scope, result); }
    public void clear() { results.clear(); }
}
