package com.konzy.evo_assist.client.features;

import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.network.Connection;

final class RouletteReminder {
    private final Set<String> reminded = new HashSet<>();
    private WeakReference<Connection> connection = new WeakReference<>(null);
    private String origin;
    private boolean originConfirmed;
    private long readyAt;
    private Long observedDeadline;

    void join(Connection next) {
        if (connection.get() == next) return;
        connection = new WeakReference<>(next);
        reminded.clear();
        clearObservation();
    }

    void serverInfo(String name, int spawn) {
        origin = StatisticsScope.packetOrigin(name, spawn);
        originConfirmed = false;
        readyAt = 0;
        observedDeadline = null;
    }

    void observe(long deadline) {
        if (origin != null) { readyAt = deadline; observedDeadline = deadline == 0 ? null : deadline; }
    }

    void notifyReady(String currentOrigin, StatisticsScope scope, long now, BooleanSupplier notify) {
        if (origin == null || currentOrigin == null) return;
        if (!origin.equalsIgnoreCase(currentOrigin)) {
            if (originConfirmed) clearObservation();
            return;
        }
        originConfirmed = true;
        if (readyAt == 0 || now < readyAt || scope == null || !StatisticsScope.isModeKey(scope.key())) return;
        readyAt = 0;
        if (!reminded.contains(scope.key()) && notify.getAsBoolean()) reminded.add(scope.key());
    }

    Long deadline(String currentOrigin) {
        return origin != null && currentOrigin != null && origin.equalsIgnoreCase(currentOrigin) ? observedDeadline : null;
    }

    void clearObservation() {
        origin = null;
        originConfirmed = false;
        readyAt = 0;
        observedDeadline = null;
    }
}
