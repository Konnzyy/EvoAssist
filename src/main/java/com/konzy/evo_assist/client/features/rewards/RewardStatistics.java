package com.konzy.evo_assist.client.features.rewards;

import com.konzy.evo_assist.client.features.statistics.DailyStatisticsReset;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.konzy.evo_assist.client.features.rewards.DungeonCompletions.Dungeon;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.function.Consumer;

public final class RewardStatistics {
    public static final class Totals {
        private long lastDailyResetDay = Long.MIN_VALUE;
        private final Map<Dungeon, Long> dungeonCompletions = new EnumMap<>(Dungeon.class);
        private final Map<ConsumedPotion, Long> consumedPotions = new EnumMap<>(ConsumedPotion.class);
        public BigDecimal money = BigDecimal.ZERO;
        public long lifetimeClanPoints, lifetimeClanExperience, lifetimeClanGold;
        public long mythicRubies;
        private boolean rubyPeriodInitialized;
        public long shards, tokens, infernalTokens, endTokens, clanPoints, clanExperience, clanGold, kills;
    }

    private final Path file;
    private final Consumer<Exception> reportError;
    private final Consumer<RewardMessageParser.Reward> onReward;
    private final Map<String, Totals> servers = new HashMap<>();
    private final DungeonCompletions dungeons = new DungeonCompletions();
    private String dungeonServer = "";
    private String currentServer = "";
    private boolean connected;
    private boolean dailyResetPendingSave;
    private BigDecimal serverMoneyBase;
    private BigDecimal latestServerMoney;
    private BigDecimal localMoneyBase;

    public RewardStatistics(Path file, Consumer<Exception> reportError) {
        this(file, reportError, reward -> {});
    }

    public RewardStatistics(Path file, Consumer<Exception> reportError,
                            Consumer<RewardMessageParser.Reward> onReward) {
        this.file = file;
        this.reportError = reportError;
        this.onReward = onReward;
        load();
    }

    public Totals current() { return servers.computeIfAbsent(currentServer, key -> new Totals()); }
    public boolean hasServer() { return !currentServer.isEmpty(); }
    public boolean isConnected() { return connected; }
    public boolean hasBossStatistics() {
        return hasBossRewardStatistics() || hasBossTokenStatistics();
    }

    public boolean hasBossRewardStatistics() {
        if (!hasServer()) return false;
        Totals totals = current();
        return totals.money.signum() != 0 || totals.shards != 0 || totals.mythicRubies != 0;
    }

    public boolean hasBossTokenStatistics() {
        if (!hasServer()) return false;
        Totals totals = current();
        return totals.tokens != 0 || totals.infernalTokens != 0 || totals.endTokens != 0;
    }

    public void initializeMythicRubies(long previousCount) {
        if (!connected || current().rubyPeriodInitialized) return;
        current().mythicRubies = Math.max(0, previousCount);
        current().rubyPeriodInitialized = true;
        save();
    }

    public void recordMythicRuby() {
        if (!connected) return;
        current().mythicRubies = add(current().mythicRubies, 1);
        current().rubyPeriodInitialized = true;
        save();
    }

    public boolean hasClanStatistics() {
        if (!hasServer()) return false;
        Totals totals = current();
        return totals.clanPoints != 0 || totals.clanExperience != 0 || totals.clanGold != 0;
    }

    public boolean hasKillStatistics() { return hasServer() && current().kills > 0; }

    public void connect(String address) {
        serverMoneyBase = null;
        currentServer = address.strip().toLowerCase(Locale.ROOT);
        if (currentServer.endsWith(":25565")) currentServer = currentServer.substring(0, currentServer.length() - 6);
        if (!currentServer.equals(dungeonServer)) {
            dungeons.clear();
            dungeonServer = StatisticsScope.isModeKey(currentServer) ? currentServer : "";
        }
        connected = !currentServer.isEmpty();
        current();
        save();
    }

    public void disconnect() {
        save();
        connected = false;
    }

    public void clearDungeonSession() {
        dungeonServer = "";
        dungeons.clear();
    }

    public void reconcileBossMoney(BigDecimal serverMoney) {
        if (!connected || serverMoney == null) return;
        var totals = current();
        if (serverMoneyBase == null || serverMoney.compareTo(latestServerMoney) < 0) {
            serverMoneyBase = serverMoney;
            localMoneyBase = totals.money;
        } else if (serverMoney.compareTo(latestServerMoney) > 0) {
            var reconciled = localMoneyBase.add(serverMoney.subtract(serverMoneyBase));
            if (reconciled.compareTo(totals.money) != 0) {
                totals.money = reconciled;
                save();
            }
        }
        latestServerMoney = serverMoney;
    }

    public void receive(String message) {
        if (!connected) return;
        boolean changed = false;
        for (String line : message.split("\\R")) {
            if (PlayerKillParser.parse(line).isPresent()) {
                try {
                    current().kills = Math.addExact(current().kills, 1);
                    changed = true;
                } catch (ArithmeticException error) { reportError.accept(error); }
                continue;
            }
            var reward = RewardMessageParser.parse(line);
            if (reward.isEmpty()) continue;
            try {
                Totals totals = current();
                var value = reward.get();
                switch (value.type()) {
                    case MONEY -> totals.money = totals.money.add(value.amount());
                    case SHARDS -> totals.shards = Math.addExact(totals.shards, value.amount().longValueExact());
                    case TOKENS -> totals.tokens = Math.addExact(totals.tokens, value.amount().longValueExact());
                    case INFERNAL_TOKENS -> totals.infernalTokens = Math.addExact(totals.infernalTokens, value.amount().longValueExact());
                    case END_TOKENS -> totals.endTokens = Math.addExact(totals.endTokens, value.amount().longValueExact());
                    case CLAN_POINTS -> totals.clanPoints = Math.addExact(totals.clanPoints, value.amount().longValueExact());
                    case CLAN_EXPERIENCE -> totals.clanExperience = Math.addExact(totals.clanExperience, value.amount().longValueExact());
                    case CLAN_GOLD -> totals.clanGold = Math.addExact(totals.clanGold, value.amount().longValueExact());
                }
                switch (value.type()) {
                    case CLAN_POINTS -> totals.lifetimeClanPoints = add(totals.lifetimeClanPoints, value.amount().longValueExact());
                    case CLAN_EXPERIENCE -> totals.lifetimeClanExperience = add(totals.lifetimeClanExperience, value.amount().longValueExact());
                    case CLAN_GOLD -> totals.lifetimeClanGold = add(totals.lifetimeClanGold, value.amount().longValueExact());
                    default -> {}
                }
                changed = true;
                onReward.accept(value);
            } catch (ArithmeticException error) {
                reportError.accept(error);
            }
        }
        if (changed) save();
    }

    public void resetBosses() {
        resetBossRewards();
        resetBossTokens();
    }

    public void receiveConsumedPotions(String message) {
        if (!connected || !StatisticsScope.isModeKey(currentServer)) return;
        boolean changed = false;
        for (String line : message.split("\\R")) {
            var potion = ConsumedPotion.parse(line);
            if (potion == null) continue;
            current().consumedPotions.merge(potion, 1L, RewardStatistics::add);
            changed = true;
        }
        if (changed) save();
    }

    public Map<ConsumedPotion, Long> consumedPotions() {
        return connected ? Map.copyOf(current().consumedPotions) : Map.of();
    }

    public long totalConsumedPotions() {
        if (!connected) return 0;
        return current().consumedPotions.values().stream().reduce(0L, RewardStatistics::add);
    }

    public void resetConsumedPotions() {
        if (!connected || current().consumedPotions.isEmpty()) return;
        current().consumedPotions.clear();
        save();
    }

    public void receiveDungeonCompletions(String message) {
        // Dungeon transitions can temporarily hide the mode while keeping the same connection.
        if (dungeonServer.isEmpty()) return;
        boolean changed = false;
        long now = System.nanoTime();
        for (String line : message.split("\\R")) {
            var completed = dungeons.observe(line, now);
            if (completed == null) continue;
            servers.computeIfAbsent(dungeonServer, ignored -> new Totals())
                    .dungeonCompletions.merge(completed, 1L, RewardStatistics::add);
            changed = true;
        }
        if (changed) save();
    }

    public Map<Dungeon, Long> dungeonCompletions() {
        return connected ? Map.copyOf(current().dungeonCompletions) : Map.of();
    }

    public void resetDungeonCompletions() {
        if (!connected || current().dungeonCompletions.isEmpty()) return;
        dungeons.clear();
        current().dungeonCompletions.clear();
        save();
    }

    public void resetAll() {
        if (!connected) return;
        resetAll(current().lastDailyResetDay);
    }

    public boolean resetDaily(long day, boolean rewards, boolean tokens, boolean kills, boolean clan) {
        if (!connected || day <= current().lastDailyResetDay) return false;
        current().lastDailyResetDay = day;
        if (rewards) resetBossRewards();
        if (tokens) resetBossTokens();
        if (kills) resetKills();
        if (clan) resetClan();
        save();
        return rewards || tokens || kills || clan;
    }

    public boolean hasLifetimeClan() { var t = current(); return t.lifetimeClanPoints != 0 || t.lifetimeClanExperience != 0 || t.lifetimeClanGold != 0; }
    public void resetLifetimeClan() {
        var t = current(); t.lifetimeClanPoints = t.lifetimeClanExperience = t.lifetimeClanGold = 0; save();
    }
    private static long add(long a, long b) { return b > Long.MAX_VALUE - a ? Long.MAX_VALUE : a + b; }

    public boolean resetDaily(long day) {
        if (!connected) return false;
        if (day <= current().lastDailyResetDay) {
            if (dailyResetPendingSave) save();
            return false;
        }
        dailyResetPendingSave = true;
        resetAll(day);
        return true;
    }

    public long lastDailyResetDay(String key) {
        var totals = servers.get(key);
        return totals == null ? Long.MIN_VALUE : totals.lastDailyResetDay;
    }

    private void resetAll(long lastDailyResetDay) {
        serverMoneyBase = null;
        Totals cleared = new Totals();
        cleared.rubyPeriodInitialized = true;
        cleared.lifetimeClanPoints = current().lifetimeClanPoints;
        cleared.lifetimeClanExperience = current().lifetimeClanExperience;
        cleared.lifetimeClanGold = current().lifetimeClanGold;
        cleared.dungeonCompletions.putAll(current().dungeonCompletions);
        cleared.consumedPotions.putAll(current().consumedPotions);
        cleared.lastDailyResetDay = lastDailyResetDay;
        servers.put(currentServer, cleared);
        save();
    }

    public void resetBossRewards() {
        if (!hasServer()) return;
        serverMoneyBase = null;
        Totals totals = current();
        totals.money = BigDecimal.ZERO;
        totals.shards = 0;
        totals.mythicRubies = 0;
        totals.rubyPeriodInitialized = true;
        save();
    }

    public void resetBossTokens() {
        if (!hasServer()) return;
        Totals totals = current();
        totals.tokens = 0;
        totals.infernalTokens = 0;
        totals.endTokens = 0;
        save();
    }

    public void resetKills() {
        if (!hasServer()) return;
        current().kills = 0;
        save();
    }

    public void resetClan() {
        if (!hasServer()) return;
        Totals totals = current();
        totals.clanPoints = 0;
        totals.clanExperience = 0;
        totals.clanGold = 0;
        save();
    }

    public void save() {
        Properties values = new Properties();
        values.setProperty("lastServer", currentServer);
        for (var entry : servers.entrySet()) {
            if (entry.getKey().isEmpty()) continue;
            String prefix = "server." + Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(entry.getKey().getBytes(StandardCharsets.UTF_8)) + ".";
            Totals totals = entry.getValue();
            values.setProperty(prefix + "address", entry.getKey());
            values.setProperty(prefix + "money", totals.money.toPlainString());
            values.setProperty(prefix + "shards", Long.toString(totals.shards));
            if (totals.rubyPeriodInitialized)
                values.setProperty(prefix + "mythicRubies", Long.toString(totals.mythicRubies));
            values.setProperty(prefix + "tokens", Long.toString(totals.tokens));
            values.setProperty(prefix + "infernalTokens", Long.toString(totals.infernalTokens));
            values.setProperty(prefix + "endTokens", Long.toString(totals.endTokens));
            values.setProperty(prefix + "clanPoints", Long.toString(totals.clanPoints));
            values.setProperty(prefix + "clanExperience", Long.toString(totals.clanExperience));
            values.setProperty(prefix + "clanGold", Long.toString(totals.clanGold));
            values.setProperty(prefix + "lifetimeClanPoints", Long.toString(totals.lifetimeClanPoints));
            values.setProperty(prefix + "lifetimeClanExperience", Long.toString(totals.lifetimeClanExperience));
            values.setProperty(prefix + "lifetimeClanGold", Long.toString(totals.lifetimeClanGold));
            values.setProperty(prefix + "kills", Long.toString(totals.kills));
            totals.dungeonCompletions.forEach((dungeon, count) ->
                    values.setProperty(prefix + "dungeons." + dungeon.id(), Long.toString(count)));
            totals.consumedPotions.forEach((potion, count) ->
                    values.setProperty(prefix + "potions." + potion.id(), Long.toString(count)));
            if (totals.lastDailyResetDay != Long.MIN_VALUE)
                values.setProperty(prefix + "dailyResetDay", Long.toString(totals.lastDailyResetDay));
        }
        try {
            Files.createDirectories(file.getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (OutputStream out = Files.newOutputStream(temporary)) {
                values.store(out, "EvoAssist rewards and kills by server");
            }
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            dailyResetPendingSave = false;
        } catch (IOException error) {
            reportError.accept(error);
        }
    }

    private void load() {
        if (!Files.isRegularFile(file)) return;
        Properties values = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            values.load(in);
            currentServer = values.getProperty("lastServer", "");
            for (String key : values.stringPropertyNames()) {
                if (!key.startsWith("server.") || !key.endsWith(".address")) continue;
                String prefix = key.substring(0, key.length() - "address".length());
                try {
                    Totals totals = new Totals();
                    totals.money = new BigDecimal(values.getProperty(prefix + "money", "0")).max(BigDecimal.ZERO);
                    totals.shards = nonnegative(values, prefix + "shards");
                    totals.mythicRubies = nonnegative(values, prefix + "mythicRubies");
                    totals.rubyPeriodInitialized = values.containsKey(prefix + "mythicRubies");
                    totals.tokens = nonnegative(values, prefix + "tokens");
                    totals.infernalTokens = nonnegative(values, prefix + "infernalTokens");
                    totals.endTokens = nonnegative(values, prefix + "endTokens");
                    totals.clanPoints = nonnegative(values, prefix + "clanPoints");
                    totals.clanExperience = nonnegative(values, prefix + "clanExperience");
                    totals.clanGold = nonnegative(values, prefix + "clanGold");
                    totals.lifetimeClanPoints = values.containsKey(prefix + "lifetimeClanPoints") ? nonnegative(values, prefix + "lifetimeClanPoints") : totals.clanPoints;
                    totals.lifetimeClanExperience = values.containsKey(prefix + "lifetimeClanExperience") ? nonnegative(values, prefix + "lifetimeClanExperience") : totals.clanExperience;
                    totals.lifetimeClanGold = values.containsKey(prefix + "lifetimeClanGold") ? nonnegative(values, prefix + "lifetimeClanGold") : totals.clanGold;
                    totals.kills = nonnegative(values, prefix + "kills");
                    for (var dungeon : Dungeon.values()) {
                        long count = nonnegative(values, prefix + "dungeons." + dungeon.id());
                        if (count > 0) totals.dungeonCompletions.put(dungeon, count);
                    }
                    for (var potion : ConsumedPotion.values()) {
                        long count = nonnegative(values, prefix + "potions." + potion.id());
                        if (count > 0) totals.consumedPotions.put(potion, count);
                    }
                    totals.lastDailyResetDay = DailyStatisticsReset.savedDay(values.getProperty(prefix + "dailyResetDay"));
                    servers.put(values.getProperty(key), totals);
                } catch (NumberFormatException error) {
                    reportError.accept(error);
                }
            }
        } catch (IOException error) {
            reportError.accept(error);
        }
    }

    private static long nonnegative(Properties values, String key) {
        return Math.max(0, Long.parseLong(values.getProperty(key, "0")));
    }
}
