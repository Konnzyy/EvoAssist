package com.konzy.evo_assist.client.features.reminders;

import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.network.Connection;

public final class RouletteReminder {
    private final Set<String> reminded = new HashSet<>();
    private WeakReference<Connection> connection = new WeakReference<>(null);
    private String origin;
    private boolean originConfirmed;
    private long readyAt;
    private Long observedDeadline;

    public void join(Connection next) {
        if (connection.get() == next) return;
        connection = new WeakReference<>(next);
        reminded.clear();
        clearObservation();
    }

    public void serverInfo(String name, int spawn) {
        origin = StatisticsScope.packetOrigin(name, spawn);
        originConfirmed = false;
        readyAt = 0;
        observedDeadline = null;
    }

    public void observe(long deadline) {
        if (origin != null) { readyAt = deadline; observedDeadline = deadline == 0 ? null : deadline; }
    }

    public void notifyReady(String currentOrigin, StatisticsScope scope, long now, BooleanSupplier notify) {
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

    public Long deadline(String currentOrigin) {
        return origin != null && currentOrigin != null && origin.equalsIgnoreCase(currentOrigin) ? observedDeadline : null;
    }

    public void clearObservation() {
        origin = null;
        originConfirmed = false;
        readyAt = 0;
        observedDeadline = null;
    }
}
