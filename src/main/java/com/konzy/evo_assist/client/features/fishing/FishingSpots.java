package com.konzy.evo_assist.client.features.fishing;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class FishingSpots {
    public record Spot(String id, String name) {}

    private static final long BOOST_COOLDOWN = TimeUnit.MINUTES.toNanos(1);
    private static final List<String> DISPLAY_ORDER = List.of("bay", "azurepond", "citycanal", "swamp",
            "ambergrot", "basalt", "netherval", "magma", "endwharf", "silence", "crystal");
    private static final Comparator<Spot> BY_DISPLAY_ORDER = Comparator
            .comparingInt((Spot spot) -> {
                int index = DISPLAY_ORDER.indexOf(spot.id());
                return index < 0 ? DISPLAY_ORDER.size() : index;
            }).thenComparing(Spot::id);

    private Map<String, String> available = Map.of();
    private List<Spot> locations = List.of();
    private final Map<String, Double> bites = new HashMap<>();
    private final Set<String> announcedBoosts = new HashSet<>();
    private final Set<String> pendingBoosts = new LinkedHashSet<>();
    private final Map<String, Long> lastBoosts = new HashMap<>();
    private boolean catalogReceived;
    private boolean spawnSnapshot;

    public List<Spot> locations() { return locations; }

    public Double bite(String id) { return bites.get(id); }

    public void updateLocations(Map<String, String> locations) {
        if (catalogReceived && available.equals(locations)) return;
        catalogReceived = true;
        available = Map.copyOf(locations);
        bites.keySet().retainAll(available.keySet());
        pendingBoosts.retainAll(available.keySet());
        this.locations = available.entrySet().stream().map(entry -> new Spot(entry.getKey(), entry.getValue()))
                .sorted(BY_DISPLAY_ORDER).toList();
    }

    public void updateBites(Map<String, Double> updates, Consumer<Spot> recovered) {
        updateBites(updates, recovered, spot -> false);
    }

    public void updateBites(Map<String, Double> updates, Consumer<Spot> recovered, Predicate<Spot> boostEnabled) {
        updates.forEach((id, bite) -> {
            String name = available.get(id);
            if ((catalogReceived && name == null) || !Double.isFinite(bite) || bite < 0) return;
            Double previous = bites.put(id, bite);
            if (bite <= 100) {
                announcedBoosts.remove(id);
                pendingBoosts.remove(id);
            } else if (!announcedBoosts.contains(id)
                    && (previous == null ? spawnSnapshot : previous <= 100)) {
                pendingBoosts.add(id);
            }
            if (name != null && previous != null && previous < 100 && bite >= 100) {
                var spot = new Spot(id, name);
                boolean boostTakesPriority = bite > 100 && (pendingBoosts.contains(id) || announcedBoosts.contains(id))
                        && boostEnabled.test(spot);
                if (!boostTakesPriority) recovered.accept(spot);
            }
        });
    }

    public void announceBoost(String name, long now, Predicate<Spot> notify) {
        for (Spot spot : locations) {
            if (spot.name().equalsIgnoreCase(name)) {
                notifyBoost(spot, now, notify);
                return;
            }
        }
    }

    public void deliverBoosts(long now, Predicate<Spot> notify) {
        pendingBoosts.removeIf(id -> {
            String name = available.get(id);
            if (name == null) return false;
            notifyBoost(new Spot(id, name), now, notify);
            return true;
        });
    }

    private void notifyBoost(Spot spot, long now, Predicate<Spot> notify) {
        String id = spot.id();
        Long last = lastBoosts.get(id);
        if ((last == null || now - last >= BOOST_COOLDOWN) && notify.test(spot)) {
            announcedBoosts.add(id);
            lastBoosts.put(id, now);
        }
    }

    public void changeSpawn(String previous, String next) {
        boolean sameMode = previous != null && next != null && previous.startsWith(next.substring(0, next.lastIndexOf('-') + 1));
        if (!sameMode) announcedBoosts.clear();
        spawnSnapshot = sameMode && !previous.equals(next);
        clearBites();
    }

    public void reset() {
        announcedBoosts.clear();
        lastBoosts.clear();
        spawnSnapshot = false;
        clearBites();
    }

    private void clearBites() {
        available = Map.of();
        locations = List.of();
        bites.clear();
        pendingBoosts.clear();
        catalogReceived = false;
    }
}
