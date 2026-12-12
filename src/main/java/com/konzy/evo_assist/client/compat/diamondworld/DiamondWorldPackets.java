package com.konzy.evo_assist.client.compat.diamondworld;

import com.konzy.evo_assist.client.features.mine.MiningLuckPotion;
import com.konzy.evo_assist.client.features.mine.PetShotData;
import com.konzy.evo_assist.client.features.mine.RuneSetStats;
import com.konzy.evo_assist.client.features.reminders.RouletteReminder;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.config.ConfigFishing;
import com.konzy.evo_assist.client.config.ConfigVisual;
import com.konzy.evo_assist.client.features.boss.BossDamageHistory;
import com.konzy.evo_assist.client.features.boss.BossHealthTracker;
import com.konzy.evo_assist.client.features.fishing.FishingSpots;
import io.netty.buffer.ByteBuf;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.Connection;
import net.minecraft.resources.Identifier;

public final class DiamondWorldPackets {
    public static final Identifier CHANNEL = Identifier.fromNamespaceAndPath("dw", "evoplus");
    private static final int BYTE_MASK = 103;
    private static final int INT_MASK = 0x67676767;
    private static final long DOUBLE_MASK = 7451037802321897319L;
    private static final int MAX_SPOTS = 128;
    private static final int MAX_PENDING = 128;
    private static final Pattern LOCATION_ID = Pattern.compile("[a-z0-9_.-]{1,64}");
    private static final Pattern FISHING_BOOST_CHAT = Pattern.compile("На локации \"([^\"]+)\" повышенный кл[ёе]в!");
    private static final Pattern UNSAFE_NAME = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]|&[0-9a-fk-orx]", Pattern.CASE_INSENSITIVE);
    private static final ArrayDeque<Consumer<StatisticsScope>> PENDING = new ArrayDeque<>();
    private static final FishingSpots SPOTS = new FishingSpots();
    private static final RouletteReminder ROULETTE = new RouletteReminder();
    public static final MiningLuckPotion MINING_LUCK = new MiningLuckPotion();
    private static String packetOrigin;
    private static String runeMode;
    private static String lastConfirmedFishingOrigin;
    private static boolean originConfirmed;
    private static ServerTotals pendingTotals;
    private static Integer playerLevel;
    private static String playerLevelScope;
    private static BossDamageCounter bossDamageCounter;
    private static BossDamage pendingBossDamage;
    private static BossDamageHistory bossDamageHistory;
    private static String pendingClanName;
    private static String pendingPets;

    private record BossDamage(String bossId, int amount) {}
    public record BossAverage(String name, int level, BigDecimal amount, boolean raid) {}

    private record BossDamageCounter(String bossId, int total, long sum, long samples) {}

    private record ServerTotals(Long blocks, BigDecimal shaftMoney, BigDecimal bossMoney, Integer level) {
        ServerTotals merge(ServerTotals newer) {
            return new ServerTotals(newer.blocks != null ? newer.blocks : blocks,
                    newer.shaftMoney != null ? newer.shaftMoney : shaftMoney,
                    newer.bossMoney != null ? newer.bossMoney : bossMoney,
                    newer.level != null ? newer.level : level);
        }
    }

    private DiamondWorldPackets() {}

    public static FishingSpots spots() { return SPOTS; }

    public static boolean matchesRuneMode(StatisticsScope scope) {
        return runeMode != null && scope.key().endsWith("/" + runeMode.toLowerCase(Locale.ROOT));
    }

    public static Integer playerLevel(StatisticsScope scope) {
        return scope != null && scope.key().equals(playerLevelScope) ? playerLevel : null;
    }
    public static void setBossDamageHistory(BossDamageHistory history) { bossDamageHistory = history; }

    public static BossDamageHistory.Result bossDamage(StatisticsScope scope) {
        if (BossHealthTracker.INSTANCE.trackingSuppressed()) return null;
        return bossDamageHistory == null || scope == null ? null : bossDamageHistory.latest(scope.key());
    }

    public static Long rouletteDeadlineMillis() {
        Long seconds = originConfirmed ? ROULETTE.deadline(packetOrigin) : null;
        return seconds == null || seconds > Long.MAX_VALUE / 1000 ? null : seconds * 1000;
    }

    public static void clearBossTracking() {
        bossDamageCounter = null;
        pendingBossDamage = null;
        if (bossDamageHistory != null) bossDamageHistory.clear();
    }

    public static void resetBossAverage() { bossDamageCounter = null; }

    public static void observeBossDefeat(String name) {
        enqueue(scope -> {
            if (scope == null || !StatisticsScope.isModeKey(scope.key()) || BossHealthTracker.INSTANCE.trackingSuppressed()) return;
            var result = finishBossAverage(name);
            if (result != null) EvoPlusIntegration.notifyBossAverage(result);
        });
    }

    static BossAverage finishBossAverage(String name) {
        if (bossDamageCounter == null) return null;
        var type = BossHealthTracker.INSTANCE.bossType(bossDamageCounter.bossId());
        if (type == null || !type.name().equalsIgnoreCase(name.strip())) return null;
        var counter = bossDamageCounter;
        bossDamageCounter = null;
        if (counter.samples() == 0) return null;
        BigDecimal average = BigDecimal.valueOf(counter.sum()).divide(BigDecimal.valueOf(counter.samples()),
                1, java.math.RoundingMode.HALF_UP).stripTrailingZeros();
        return new BossAverage(type.name(), type.level(), average, type.raid());
    }

    public static void observeFishingBoostChat(String message, String currentOrigin, StatisticsScope scope) {
        if (boostNoticesEnabled()) {
            observeFishingBoostChat(message, currentOrigin, scope, EvoPlusIntegration::notifyFishingBoost);
        }
    }

    static void observeFishingBoostChat(String message, String currentOrigin, StatisticsScope scope,
                                        Predicate<FishingSpots.Spot> notifyBoost) {
        if (packetOrigin == null || !packetOrigin.equalsIgnoreCase(currentOrigin)
                || scope == null || !StatisticsScope.isModeKey(scope.key())) return;
        var announcement = FISHING_BOOST_CHAT.matcher(ChatFormatting.stripFormatting(message).strip());
        if (announcement.matches()) {
            SPOTS.announceBoost(announcement.group(1), System.nanoTime(),
                    spot -> ConfigFishing.spotEnabled(scope, spot.id()) && notifyBoost.test(spot));
        }
    }

    public static void observe(ByteBuf packet) {
        // The read index of the original payload belongs to EvoPlus.
        var data = packet.duplicate();
        try {
            String type = readString(data, 64);
            switch (type) {
                case "serverinfo" -> {
                    String name = readString(data, 64);
                    int spawn = data.readInt() ^ INT_MASK;
                    if (!data.isReadable()) enqueue(() -> {
                        String next = StatisticsScope.packetOrigin(name, spawn);
                        String nextRuneMode = next == null ? null : next.substring(0, next.lastIndexOf('-'));
                        // EvoPlus can report a spawn change before serverinfo reaches this listener.
                        // Rune observations belong to the mode and survive that temporary origin loss.
                        if (!Objects.equals(runeMode, nextRuneMode)) {
                            RuneSetStats.clear();
                            playerLevel = null;
                            playerLevelScope = null;
                            if (runeMode != null) MINING_LUCK.clearEffects();
                            runeMode = nextRuneMode;
                        }
                        if (next == null || !next.equals(packetOrigin)) {
                            PetShotData.INSTANCE.clearActive();
                            pendingPets = null;
                            SPOTS.changeSpawn(lastConfirmedFishingOrigin, next);
                            bossDamageCounter = null;
                            pendingBossDamage = null;
                        }
                        if (next == null) lastConfirmedFishingOrigin = null;
                        packetOrigin = next;
                        pendingClanName = null;
                        originConfirmed = false;
                        pendingTotals = null;
                        ROULETTE.serverInfo(name, spawn);
                    });
                }
                case "statisticinfo" -> readStatistics(data);
                case "activerunes" -> readActiveRunes(data);
                case "potiontypes" -> readPotionTypes(data);
                case "potiontimers" -> readPotionTimers(data);
                case "pettypes" -> readPetTypes(data);
                case "bosstypes" -> readBossTypes(data);
                case "bossdamage" -> readBossDamage(data);
                case "claninfo" -> readClanInfo(data);
                case "fishingpots" -> readLocations(data);
                case "spotnibbles" -> readBites(data);
            }
        } catch (IllegalArgumentException | IndexOutOfBoundsException ignored) {
        }
    }

    private static void readActiveRunes(ByteBuf data) {
        int count = readCount(data, 1);
        var names = new java.util.ArrayList<String>(count);
        for (int i = 0; i < count; i++) names.add(readString(data, 2048));
        if (!data.isReadable()) enqueue(() -> {
            if (packetOrigin != null) RuneSetStats.active(names);
        });
    }

    private static void readPotionTypes(ByteBuf data) {
        int count = readCount(data, 2);
        var types = new LinkedHashMap<Integer, String>();
        for (int i = 0; i < count; i++) {
            String name = readString(data, 2048);
            types.put(readVarInt(data), name);
        }
        if (!data.isReadable()) enqueue(() -> MINING_LUCK.types(types));
    }

    private static void readPotionTimers(ByteBuf data) {
        int count = readCount(data, 16);
        var timers = new java.util.ArrayList<MiningLuckPotion.Timer>(count);
        for (int i = 0; i < count; i++) {
            timers.add(new MiningLuckPotion.Timer(data.readInt() ^ INT_MASK, data.readInt() ^ INT_MASK,
                    data.readLong() ^ DOUBLE_MASK));
        }
        long receivedAt = System.currentTimeMillis();
        if (!data.isReadable()) enqueue(() -> MINING_LUCK.timers(timers, receivedAt));
    }

    private static void readStatistics(ByteBuf data) {
        int count = readCount(data, 2);
        String timer = null;
        String blocks = null;
        String level = null;
        String statistics = null;
        String pets = null;
        for (int i = 0; i < count; i++) {
            String key = readString(data, 64);
            switch (key) {
                case "dailyChestTime" -> timer = readOptionalString(data, 16);
                case "blocks" -> blocks = readOptionalString(data, 32);
                case "level" -> level = readOptionalString(data, 32);
                case "pets" -> pets = readOptionalString(data, 16_384);
                case "statistic" -> statistics = readOptionalString(data, 16_384);
                default -> skipString(data);
            }
        }
        if (data.isReadable()) return;
        if (pets != null) { String value = pets; enqueue(() -> pendingPets = value); }
        Long deadline = nonnegativeLong(timer);
        if (deadline != null) {
            enqueue(() -> ROULETTE.observe(deadline >= 1_000_000_000L ? deadline : 0));
        }
        Long blockTotal = nonnegativeLong(blocks);
        Long reportedLevel = nonnegativeLong(level == null ? null : level.strip());
        // A zero level can represent unavailable progression data.
        Integer currentLevel = reportedLevel != null && reportedLevel > 0 && reportedLevel <= Integer.MAX_VALUE
                ? reportedLevel.intValue() : null;
        BigDecimal shaftMoney = null;
        BigDecimal bossMoney = null;
        if (statistics != null) {
            try {
                var parsed = JsonParser.parseString(statistics);
                if (parsed.isJsonObject()) {
                    shaftMoney = money(parsed.getAsJsonObject().get("MONEY_FROM_SHAFT"));
                    bossMoney = money(parsed.getAsJsonObject().get("MONEY_FROM_BOSSES"));
                }
            } catch (JsonParseException ignored) {
            }
        }
        if (blockTotal == null && shaftMoney == null && bossMoney == null && currentLevel == null) return;
        var snapshot = new ServerTotals(blockTotal, shaftMoney, bossMoney, currentLevel);
        enqueue(() -> {
            if (packetOrigin != null) pendingTotals = pendingTotals == null ? snapshot : pendingTotals.merge(snapshot);
        });
    }

    private static Long nonnegativeLong(String value) {
        if (value == null) return null;
        try {
            long parsed = Long.parseLong(value);
            return parsed < 0 ? null : parsed;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static BigDecimal money(JsonElement value) {
        if (value == null || !value.isJsonPrimitive()) return null;
        try {
            String raw = value.getAsString();
            if (raw.length() > 64) return null;
            BigDecimal number = new BigDecimal(raw);
            return number.signum() < 0 || Math.abs((long) number.scale()) > 32 ? null : number;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static void readLocations(ByteBuf data) {
        int count = readCount(data, 2);
        var locations = new LinkedHashMap<String, String>();
        for (int i = 0; i < count; i++) {
            String id = readId(data);
            String name = cleanName(readString(data, 256));
            locations.put(id, name.isEmpty() ? id : name);
        }
        if (!data.isReadable()) enqueue(() -> SPOTS.updateLocations(locations));
    }

    private static void readBossTypes(ByteBuf data) {
        int count = readVarInt(data);
        if (count < 0 || count > 1024 || count > data.readableBytes() / 7) return;
        var types = new LinkedHashMap<String, BossHealthTracker.BossType>();
        for (int i = 0; i < count; i++) {
            String id = readString(data, 64);
            String name = cleanName(readString(data, 256));
            String material = readString(data, 128);
            int level = readVarInt(data);
            int model = readVarInt(data);
            readVarInt(data); // Capture points.
            boolean raid = (data.readByte() ^ BYTE_MASK) != 0;
            if (!name.isBlank() && level >= 0) types.put(id, new BossHealthTracker.BossType(name, level, raid, material, model));
        }
        if (!data.isReadable()) enqueue(() -> BossHealthTracker.INSTANCE.updateTypes(types));
    }

    private static void readPetTypes(ByteBuf data) {
        int count = readVarInt(data);
        if (count < 0 || count > 256 || count > data.readableBytes() / 5) return;
        var types = new LinkedHashMap<String, PetShotData.Type>();
        for (int i = 0; i < count; i++) {
            String id = readString(data, 64), name = cleanName(readString(data, 256));
            readString(data, 64); // Rarity.
            String material = readString(data, 128); int model = readVarInt(data);
            types.put(id, new PetShotData.Type(name, material, model));
        }
        if (!data.isReadable()) enqueue(() -> PetShotData.INSTANCE.types(types));
    }

    private static void readClanInfo(ByteBuf data) {
        int count = readVarInt(data);
        if (count < 0 || count > 128 || count > data.readableBytes() / 2) return;
        String name = null;
        for (int i = 0; i < count; i++) {
            String key = readString(data, 128);
            if (key.equals("name")) {
                try {
                    var value = JsonParser.parseString(readString(data, 512));
                    if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) name = value.getAsString();
                } catch (JsonParseException ignored) { return; }
            } else skipString(data);
        }
        if (name != null && !data.isReadable()) {
            String clan = name;
            enqueue(() -> pendingClanName = clan);
        }
    }

    private static void readBossDamage(ByteBuf data) {
        String bossId = readString(data, 64);
        int total = data.readInt() ^ INT_MASK;
        if (!bossId.isBlank() && total >= 0 && !data.isReadable()) {
            enqueue(scope -> updateBossDamage(bossId, total, scope));
        }
    }

    private static void updateBossDamage(String bossId, int total, StatisticsScope scope) {
        if (BossHealthTracker.INSTANCE.trackingSuppressed()) { clearBossTracking(); return; }
        if (packetOrigin == null) return;
        var previous = bossDamageCounter;
        long sum = previous != null && bossId.equals(previous.bossId()) ? previous.sum() : 0;
        long samples = previous != null && bossId.equals(previous.bossId()) ? previous.samples() : 0;
        if (previous != null && bossId.equals(previous.bossId()) && total > previous.total()) {
            int amount = total - previous.total();
            sum += amount;
            samples++;
            pendingBossDamage = new BossDamage(bossId, amount);
            if (scope != null && StatisticsScope.isModeKey(scope.key())) recordBossDamage(scope);
        }
        bossDamageCounter = new BossDamageCounter(bossId, total, sum, samples);
    }

    private static void recordBossDamage(StatisticsScope scope) {
        if (pendingBossDamage == null || bossDamageHistory == null) return;
        var type = BossHealthTracker.INSTANCE.bossType(pendingBossDamage.bossId());
        bossDamageHistory.record(scope.key(), new BossDamageHistory.Result(type == null ? "" : type.name(),
                type == null ? 0 : type.level(), pendingBossDamage.amount(), type != null && type.raid()));
        pendingBossDamage = null;
    }

    private static void readBites(ByteBuf data) {
        int count = readCount(data, 9);
        var bites = new LinkedHashMap<String, Double>();
        for (int i = 0; i < count; i++) {
            String id = readId(data);
            double value = Double.longBitsToDouble(data.readLong() ^ DOUBLE_MASK);
            bites.put(id, value);
        }
        if (!bites.isEmpty() && !data.isReadable()) enqueue(scope -> SPOTS.updateBites(bites,
                spot -> {
                    if (ConfigFishing.spotEnabled(scope, spot.id())) EvoPlusIntegration.notifyFishingRecovery(spot);
                },
                spot -> ConfigFishing.spotEnabled(scope, spot.id()) && boostNoticesEnabled()));
    }

    private static String cleanName(String name) {
        String text = UNSAFE_NAME.matcher(ChatFormatting.stripFormatting(name)).replaceAll("").strip();
        if (text.length() >= 2 && text.startsWith("\"") && text.endsWith("\"")) {
            return text.substring(1, text.length() - 1).strip();
        }
        return text;
    }

    private static int readCount(ByteBuf data, int minimumBytes) {
        int count = readVarInt(data);
        if (count < 0 || count > MAX_SPOTS || count > data.readableBytes() / minimumBytes) {
            throw new IllegalArgumentException("Invalid fishing collection size");
        }
        return count;
    }

    private static String readId(ByteBuf data) {
        String id = readString(data, 64).strip().toLowerCase(Locale.ROOT);
        if (!LOCATION_ID.matcher(id).matches()) throw new IllegalArgumentException("Invalid fishing location ID");
        return id;
    }

    private static String readString(ByteBuf data, int maxBytes) {
        int length = readVarInt(data);
        if (length < 0 || length > maxBytes || length > data.readableBytes()) {
            throw new IllegalArgumentException("Invalid DW string length");
        }
        return decodeString(data, length);
    }

    private static String decodeString(ByteBuf data, int length) {
        byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++) bytes[i] = (byte) (data.readByte() ^ BYTE_MASK ^ (i & 0xff));
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void skipString(ByteBuf data) {
        int length = readVarInt(data);
        if (length < 0 || length > data.readableBytes()) throw new IllegalArgumentException("Invalid DW string length");
        data.skipBytes(length);
    }

    private static String readOptionalString(ByteBuf data, int limit) {
        int length = readVarInt(data);
        if (length < 0 || length > data.readableBytes()) throw new IllegalArgumentException("Invalid DW string length");
        if (length <= limit) return decodeString(data, length);
        data.skipBytes(length);
        return null;
    }

    private static int readVarInt(ByteBuf data) {
        int value = 0;
        for (int shift = 0; shift < 32; shift += 7) {
            int next = data.readUnsignedByte() ^ BYTE_MASK;
            if (shift == 28 && (next & 0xf0) != 0) break;
            value |= (next & 0x7f) << shift;
            if ((next & 0x80) == 0) return value;
        }
        throw new IllegalArgumentException("Invalid DW VarInt");
    }

    private static void enqueue(Runnable update) {
        enqueue(scope -> update.run());
    }

    private static void enqueue(Consumer<StatisticsScope> update) {
        synchronized (PENDING) {
            if (PENDING.size() >= MAX_PENDING) {
                PENDING.clear();
                PENDING.addLast(scope -> clearObservations());
            }
            PENDING.addLast(update);
        }
    }

    public static void tick(String currentOrigin, StatisticsScope scope, long now, BooleanSupplier notifyRoulette) {
        tick(currentOrigin, scope, now, notifyRoulette,
                spot -> boostNoticesEnabled() && EvoPlusIntegration.notifyFishingBoost(spot));
    }

    static void tick(String currentOrigin, StatisticsScope scope, long now, BooleanSupplier notifyRoulette,
                     Predicate<FishingSpots.Spot> notifyBoost) {
        List<Consumer<StatisticsScope>> updates;
        synchronized (PENDING) {
            updates = List.copyOf(PENDING);
            PENDING.clear();
        }
        // Check after each preceding serverinfo update, so a transfer cannot use the wrong profile.
        for (var update : updates) {
            update.accept(packetOrigin != null && packetOrigin.equalsIgnoreCase(currentOrigin) ? scope : null);
        }
        ROULETTE.notifyReady(currentOrigin, scope, now, notifyRoulette);
        if (packetOrigin == null || currentOrigin == null) return;
        if (!packetOrigin.equalsIgnoreCase(currentOrigin)) {
            if (originConfirmed) {
                packetOrigin = null;
                pendingTotals = null;
                bossDamageCounter = null;
                pendingBossDamage = null;
                originConfirmed = false;
            }
            return;
        }
        originConfirmed = true;
        if (scope == null || !StatisticsScope.isModeKey(scope.key())) return;
        if (pendingClanName != null && EvoAssistClient.clanPrayer != null) {
            EvoAssistClient.clanPrayer.clanInfo(scope, pendingClanName);
            pendingClanName = null;
        }
        recordBossDamage(scope);
        lastConfirmedFishingOrigin = packetOrigin;
        SPOTS.deliverBoosts(System.nanoTime(), spot -> ConfigFishing.spotEnabled(scope, spot.id()) && notifyBoost.test(spot));
        if (pendingPets != null) {
            try { PetShotData.INSTANCE.active(pendingPets, scope); }
            catch (RuntimeException malformed) { PetShotData.INSTANCE.clearActive(); }
            pendingPets = null;
        }
        if (pendingTotals == null) return;
        var snapshot = pendingTotals;
        pendingTotals = null;
        if (snapshot.level != null) {
            playerLevel = snapshot.level;
            playerLevelScope = scope.key();
        }
        if (EvoAssistClient.mining != null && (snapshot.blocks != null || snapshot.shaftMoney != null))
            EvoAssistClient.mining.reconcile(snapshot.blocks, snapshot.shaftMoney);
        if (EvoAssistClient.rewardStatistics != null && snapshot.bossMoney != null)
            EvoAssistClient.rewardStatistics.reconcileBossMoney(snapshot.bossMoney);
    }

    public static void join(Connection connection) {
        ROULETTE.join(connection);
    }

    public static void disconnect() {
        synchronized (PENDING) { PENDING.clear(); }
        clearObservations();
        PetShotData.INSTANCE.disconnect();
        if (bossDamageHistory != null) bossDamageHistory.clear();
    }

    private static void clearObservations() {
        MINING_LUCK.disconnect();
        RuneSetStats.clear();
        runeMode = null;
        playerLevel = null;
        playerLevelScope = null;
        SPOTS.reset();
        pendingPets = null;
        ROULETTE.clearObservation();
        packetOrigin = null;
        lastConfirmedFishingOrigin = null;
        originConfirmed = false;
        pendingTotals = null;
        bossDamageCounter = null;
        pendingBossDamage = null;
        pendingClanName = null;
    }

    private static boolean boostNoticesEnabled() {
        return ConfigVisual.notificationChat && ConfigFishing.biteBoostChat
                || ConfigVisual.notificationPopups && ConfigFishing.biteBoostPopup;
    }
}
