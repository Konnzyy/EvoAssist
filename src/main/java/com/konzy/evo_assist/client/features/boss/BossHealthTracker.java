package com.konzy.evo_assist.client.features.boss;

import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.compat.evoplus.EvoPlusIntegration;
import com.konzy.evo_assist.client.config.ConfigBosses;
import com.konzy.evo_assist.client.compat.diamondworld.DiamondWorldPackets;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.konzy.evo_assist.client.features.boss.BossHealthMeasurement.Arena;
import com.konzy.evo_assist.client.features.boss.BossHealthMeasurement.CompletedPhase;
import com.konzy.evo_assist.client.features.boss.BossHealthMeasurement.Health;
import com.konzy.evo_assist.client.features.boss.BossHealthMeasurement.Phase;
import com.konzy.evo_assist.client.features.boss.BossHealthMeasurement.View;
import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.world.BossEvent;
import ru.dargen.evoplus.api.EvoPlusApi;

public final class BossHealthTracker implements ClientboundBossEventPacket.Handler {
    public static final BossHealthTracker INSTANCE = new BossHealthTracker();
    public static final String KEY = "measureBossHealth";
    private static final String AMOUNT = "([0-9]+(?:[ \\u00a0\\u202f][0-9]{3})*(?:[.,][0-9]+)?)";
    private static final Pattern HP = Pattern.compile("(?<![\\p{L}\\p{N}])" + AMOUNT + "\\s*[❤♥]");
    private static final Pattern LEADING_LABELS = Pattern.compile("^(?:\\s*\\[[^\\]]*]\\s*)+");
    private static final Pattern LEADING_AMOUNT = Pattern.compile("^[\\s:\\p{Co}]*" + AMOUNT);
    private static final Pattern PERCENT_WITH_HP = Pattern.compile("^%\\s*\\(\\s*" + AMOUNT + "\\s*\\)");
    private static final Pattern BARE_HP_SUFFIX = Pattern.compile("^(?:$|[\\[(\\p{Co}]|(?:hp|хп)\\b)", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern EXPLICIT_BOSS = Pattern.compile("^(.+?)\\s*\\[([0-9]{1,6})](?:\\s*\\[[^\\]]+])*\\s*:\\s*[0-9]+(?:[.,][0-9]+)?%");
    private static final Pattern PHASE_SUFFIX = Pattern.compile(
            "[\\[(]\\s*(?:(?:стадия|фаза|stage|phase)\\s+)?([0-9]{1,3})\\s*/\\s*([0-9]{1,3})\\s*[\\])]",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern CLAN_BOSS = Pattern.compile("^\\[(?:Клан|Clan)][^\\r\\n]*?:\\s*\\[#([0-9]{1,9})]\\s*(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern REWARD = Pattern.compile("^(?:Ваша награда за убийство босса|Your reward for killing (?:the )?boss) [\"«]([^\"»]+)[\"»]");
    private static final Pattern EU_REWARD = Pattern.compile(
            "^Your reward for eliminating ([^\\r\\n]+?) boss(?: \\([^\\r\\n)]*\\))?:\\s*$");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_WORDS = Pattern.compile("[^\\p{L}\\p{N}]+");
    private static final Pattern BOSS_NAME_PREFIX = Pattern.compile("^(?:boss|босс) ");
    private static final Pattern TITLE_DETAILS = Pattern.compile("[\\[0-9]");

    public record BossType(String name, int level, boolean raid, String material, int model) {
        public BossType(String name, int level, boolean raid) { this(name, level, raid, "", 0); }
    }
    public enum Mode { TIMED, KILL_TIME }

    private static final class Bar {
        private final String title;
        private final float progress;
        private Map<String, BossType> catalog;
        private Health sample;

        private Bar(String title, float progress) {
            this.title = title;
            this.progress = progress;
        }

        private Health health(UUID id, Map<String, BossType> types) {
            if (catalog != types) {
                sample = BossHealthTracker.sample(id, title, progress, types);
                catalog = types;
            }
            return sample;
        }
    }

    private static final class Run {
        private final Mode mode;
        private BossHealthMeasurement active;
        private View result;
        private boolean autoStarted;
        private boolean phaseStopped;

        private Run(Mode mode) {
            this.mode = mode;
        }
    }

    private record Encounter(Arena arena, String name, int level, boolean raid) {}

    record PhaseReport(String spawn, String name, int level, Phase phase) {
        boolean matches(Arena arena, Health boss) {
            return arena.origin() != null && arena.origin().endsWith("-" + spawn)
                    && boss.level() == level && normalized(boss.name()).equals(normalized(name));
        }
    }

    private final ClanArenaGuard arenaGuard = new ClanArenaGuard();
    private final BossSpawnClock spawnClock = new BossSpawnClock();
    private final Map<UUID, Bar> bars = new LinkedHashMap<>();
    private final Run timed = new Run(Mode.TIMED);
    private final Run killTime = new Run(Mode.KILL_TIME);
    private final Run[] runs = {killTime, timed};
    private Map<String, BossType> types = Map.of();
    private Encounter encounter;
    private Long encounterMissingSince;
    private int lastAnnouncedPhase;

    private BossHealthTracker() {}

    public void updateTypes(Map<String, BossType> catalog) { types = Map.copyOf(catalog); }

    public BossType bossType(String id) { return types.get(id); }

    public BossType bossType(String name, int level) {
        return types.values().stream().filter(type -> type.level() == level
                && normalized(type.name()).equals(normalized(name))).findFirst().orElse(null);
    }

    public void start() {
        arenaGuard.clear();
        if (timed.active != null) {
            timed.active = null;
            EvoPlusIntegration.postBossHealthChat(Mode.TIMED, "evoassist.bossHealth.cancelled");
            return;
        }
        Health health = inMode() ? findBoss() : null;
        if (health == null) {
            EvoPlusIntegration.postBossHealthChat(Mode.TIMED, "evoassist.bossHealth.missing");
            return;
        }
        long now = System.nanoTime();
        var currentArena = arena();
        trackEncounter(health, currentArena, now);
        begin(timed, health, currentArena, now);
    }

    private static boolean inMode() {
        var scope = EvoAssistClient.statisticsScope();
        return scope != null && StatisticsScope.isModeKey(scope.key());
    }

    private void begin(Run run, Health health, Arena currentArena, long now) {
        int duration = run.mode == Mode.TIMED ? ConfigBosses.healthDuration() : 0;
        var scope = EvoAssistClient.statisticsScope();
        long started = run.mode == Mode.KILL_TIME && scope != null
                ? spawnClock.startedAt(scope.key(), currentArena.origin(), health.name(), now) : now;
        run.active = new BossHealthMeasurement(health, currentArena, started, duration, now);
        run.phaseStopped = false;
        var other = run == timed ? killTime.active : timed.active;
        if (other != null && other.inArena(currentArena) && other.current().id().equals(health.id())) {
            run.active.observePhase(other.phase(), now);
        }
        run.result = null;
        run.autoStarted = true;
        if (run.mode == Mode.TIMED) EvoPlusIntegration.postBossHealthStarted(health, duration);
    }

    private Health findBoss() {
        var location = EvoPlusApi.getLocation();
        String locationId = location == null ? "" : normalized(location.getId()).replace(" ", "");
        BossType preferred = types.entrySet().stream()
                .filter(entry -> locationId.equals("boss" + normalized(entry.getKey()).replace(" ", "")))
                .map(Map.Entry::getValue).findFirst().orElse(null);
        Health only = null;
        boolean multiple = false;
        for (var entry : bars.entrySet()) {
            var bar = entry.getValue();
            Health candidate = bar.health(entry.getKey(), types);
            if (candidate == null || candidate.isDead()) continue;
            if (preferred != null && preferred.name().equals(candidate.name()) && preferred.level() == candidate.level()) {
                return candidate;
            }
            multiple |= only != null;
            only = candidate;
        }
        return multiple ? null : only;
    }

    private Run run(Mode mode) { return mode == Mode.TIMED ? timed : killTime; }

    public View view(Mode mode) {
        if (trackingSuppressed()) return null;
        var run = run(mode);
        return run.active == null ? run.result : run.active.view(System.nanoTime());
    }

    public boolean hasResult(Mode mode) { return run(mode).result != null; }

    public void resetResult(Mode mode) { run(mode).result = null; }

    public void tick() {
        if (trackingSuppressed()) return;
        long now = System.nanoTime();
        var currentArena = arena();
        for (var run : runs) updateRun(run, currentArena, now);

        if (encounter == null && !ConfigBosses.healthAutoStart && !EvoPlusIntegration.bossKillTrackingEnabled()
                && !ConfigBosses.averageDamageChat) return;
        Health health = inMode() ? findBoss() : null;
        trackEncounter(health, currentArena, now);
        if (health == null) return;
        if (timed.active == null && !timed.autoStarted && ConfigBosses.healthAutoStart) begin(timed, health, currentArena, now);
        if (killTime.active == null && !killTime.autoStarted && EvoPlusIntegration.bossKillTrackingEnabled()) {
            begin(killTime, health, currentArena, now);
        }
    }

    private void trackEncounter(Health health, Arena currentArena, long now) {
        if (health == null) {
            if (encounter != null && encounterMissingSince == null) encounterMissingSince = now;
            return;
        }
        var next = new Encounter(currentArena, health.name(), health.level(), health.raid());
        if (!next.equals(encounter) || encounterMissingSince != null && now - encounterMissingSince >= BossHealthMeasurement.BAR_WAIT) {
            if (encounter != null) DiamondWorldPackets.resetBossAverage();
            for (var run : runs) {
                if (!next.equals(encounter) || !run.phaseStopped) {
                    run.autoStarted = false;
                    run.phaseStopped = false;
                }
            }
            lastAnnouncedPhase = 0;
        }
        encounter = next;
        encounterMissingSince = null;
    }

    private void updateRun(Run run, Arena currentArena, long now) {
        var active = run.active;
        if (active == null) return;
        if (!active.inArena(currentArena)) active.waitForBar(now);
        var midpoint = active.pollHalfway(now);
        if (run.mode == Mode.TIMED && midpoint != null) EvoPlusIntegration.postBossMidpoint(midpoint);
        if (active.waiting()) {
            if (active.waitExpired(now)) interrupt(run, now, true);
            else if (active.inArena(currentArena)) tryResume(run, currentArena, now);
        } else if (active.expired(now)) finish(run, now);
    }

    public void observeSpawnMessage(String text) {
        if (trackingSuppressed()) return;
        if (BossSpawnClock.parse(text) == null || !inMode()) return;
        var scope = EvoAssistClient.statisticsScope();
        var currentArena = arena();
        if (spawnClock.observe(scope.key(), currentArena.origin(), text, System.nanoTime())
                && encounter != null && java.util.Objects.equals(encounter.arena().origin(), currentArena.origin())
                && normalized(encounter.name()).equals(normalized(BossSpawnClock.parse(text)))) {
            // A new respawn re-arms automatic measurements; a successor phase does not.
            for (var run : runs) if (run.active == null) {
                run.autoStarted = false;
                run.phaseStopped = false;
            }
        }
    }

    public void observeSystemChat(String message) {
        var text = ChatFormatting.stripFormatting(message).strip();
        boolean wasBlocked = trackingSuppressed();
        if (arenaGuard.observe(text, System.nanoTime())) clearMeasurements();
        var kills = EvoAssistClient.bossKillStatistics;
        if (trackingSuppressed()) {
            if (kills != null) kills.clearPendingReward();
            return;
        }
        var scope = EvoAssistClient.statisticsScope();
        if (kills != null) {
            int rubies = kills.observeRubyRewards(scope, text, System.nanoTime());
            if (EvoAssistClient.rewardStatistics != null) {
                for (int i = 0; i < rubies; i++) EvoAssistClient.rewardStatistics.recordMythicRuby();
            }
        }
        if (wasBlocked) bars.clear();
        observeSpawnMessage(text);
        String rewardBoss = parseRewardBoss(text);
        if (rewardBoss == null) {
            observeClanPhase(parseClanPhase(text));
            return;
        }
        if (scope != null) {
            var currentArena = arena();
            spawnClock.defeated(scope.key(), currentArena.origin(), rewardBoss);
            if (kills != null) {
                String name = normalized(rewardBoss);
                if (encounter != null && encounter.arena().equals(currentArena)
                        && name.equals(normalized(encounter.name()))) {
                    kills.record(scope, rewardBoss, encounter.level(), encounter.raid());
                } else {
                    var type = catalogType(name);
                    kills.record(scope, rewardBoss,
                            type == null ? 0 : type.level(), type == null ? null : type.raid());
                }
            }
        }
        DiamondWorldPackets.observeBossDefeat(rewardBoss);
        EvoPlusIntegration.expectBossResult(rewardBoss);
        if (timed.active == null && killTime.active == null) return;
        String name = normalized(rewardBoss);
        long now = System.nanoTime();
        var currentArena = arena();
        for (var run : runs) {
            var active = run.active;
            if (active == null || !active.inArena(currentArena) || !name.equals(normalized(active.current().name()))) continue;
            if (active.waitExpired(now)) interrupt(run, now, true);
            else {
                if (!active.expired(now)) active.update(active.current().dead(), now);
                finish(run, now);
            }
        }
    }

    private BossType catalogType(String normalizedName) {
        BossType match = null;
        for (var type : types.values()) {
            if (!normalizedName.equals(normalized(type.name())) || type.level() <= 0) continue;
            if (match != null && (match.level() != type.level() || match.raid() != type.raid())) return null;
            match = type;
        }
        return match;
    }

    private void observeClanPhase(PhaseReport report) {
        if (report == null) return;
        long now = System.nanoTime();
        var currentArena = arena();
        for (var run : runs) {
            var active = run.active;
            if (active != null && active.inArena(currentArena) && !active.expired(now) && !active.waitExpired(now)
                    && report.matches(currentArena, active.current())) observePhase(run, report.phase(), now);
        }
    }

    private void observePhase(Run run, Phase phase, long now) {
        if (!finishTimedPhase(run, phase, now)) announcePhase(run, run.active.observePhase(phase, now));
    }

    private boolean finishTimedPhase(Run run, Phase next, long now) {
        if (run.mode != Mode.TIMED || run.active == null || !run.active.nextPhase(next)) return false;
        finishTimedPhase(run, now);
        return true;
    }

    private void finishTimedPhase(Run run, long now) {
        run.result = run.active.freezePhase(now);
        run.active = null;
        run.phaseStopped = true;
        EvoPlusIntegration.postBossPhaseResult(run.result);
    }

    private void announcePhase(Run run, CompletedPhase completed) {
        if (completed != null && completed.phase().number() > lastAnnouncedPhase
                && EvoPlusIntegration.postBossPhase(run.mode, run.active.current(), completed.phase(), completed.seconds())) {
            lastAnnouncedPhase = completed.phase().number();
        }
    }

    @Override
    public void add(UUID id, Component name, float progress, BossEvent.BossBarColor color,
                    BossEvent.BossBarOverlay overlay, boolean darkenScreen, boolean playMusic, boolean createFog) {
        setBar(id, new Bar(name.getString(), progress));
    }

    @Override
    public void updateProgress(UUID id, float progress) {
        var bar = bars.get(id);
        if (bar != null) setBar(id, new Bar(bar.title, progress));
    }

    @Override
    public void updateName(UUID id, Component name) {
        var bar = bars.get(id);
        if (bar != null) setBar(id, new Bar(name.getString(), bar.progress));
    }

    @Override
    public void remove(UUID id) {
        bars.remove(id);
        long now = System.nanoTime();
        for (var run : runs) {
            if (run.active != null && run.active.current().id().equals(id)) markBarLost(run, now);
        }
    }

    private void setBar(UUID id, Bar bar) {
        bars.put(id, bar);
        if (trackingSuppressed()) return;
        if (timed.active == null && killTime.active == null) return;
        long now = System.nanoTime();
        var currentArena = arena();
        for (var run : runs) {
            var active = run.active;
            if (active == null) continue;
            if (active.waiting() || !active.inArena(currentArena)) {
                updateRun(run, currentArena, now);
                continue;
            }
            if (!active.current().id().equals(id)) continue;
            if (active.expired(now)) {
                finish(run, now);
                continue;
            }
            Health current = bar.health(id, types);
            if (current == null || !active.sameBoss(current)) active.waitForBar(now);
            else if (finishTimedPhase(run, current.phase(), now)) continue;
            else if (current.isDead() && !active.canConfirmDeathFromBar()) {
                if (run.mode == Mode.TIMED) finishTimedPhase(run, now);
                else active.waitForPhase(now);
            }
            else {
                active.update(current, now);
                if (current.isDead()) finish(run, now);
                else observePhase(run, current.phase(), now);
            }
        }
    }

    public void clearBars() {
        bars.clear();
        long now = System.nanoTime();
        for (var run : runs) {
            if (run.active != null) markBarLost(run, now);
        }
    }

    private void markBarLost(Run run, long now) {
        var active = run.active;
        if (!active.waiting() && active.expired(now) && active.inArena(arena())) finish(run, now);
        else active.waitForBar(now);
    }

    public boolean trackingSuppressed() { return arenaGuard.blocked(System.nanoTime()); }

    private void clearMeasurements() {
        for (var run : runs) {
            run.active = null;
            run.result = null;
            run.autoStarted = false;
            run.phaseStopped = false;
        }
        encounter = null;
        encounterMissingSince = null;
        lastAnnouncedPhase = 0;
        spawnClock.clear();
        DiamondWorldPackets.clearBossTracking();
        EvoPlusIntegration.clearBossResults();
    }

    public void onPlayerTeleport() {
        if (!trackingSuppressed()) return;
        arenaGuard.clear();
        clearMeasurements();
        bars.clear();
    }

    public void disconnect() {
        arenaGuard.clear();
        bars.clear();
        types = Map.of();
        spawnClock.clear();
        encounter = null;
        encounterMissingSince = null;
        lastAnnouncedPhase = 0;
        long now = System.nanoTime();
        for (var run : runs) {
            if (run.active != null) interrupt(run, now, false);
            run.autoStarted = false;
        }
    }

    private void finish(Run run, long now) {
        var scope = EvoAssistClient.statisticsScope();
        String origin = run.active.origin();
        if (scope != null && run.active.current().isDead()) {
            spawnClock.defeated(scope.key(), origin, run.active.current().name());
        }
        announcePhase(run, run.active.completeFinalPhase(now));
        run.result = run.active.freeze(now, false);
        long seconds = run.active.elapsedSeconds(now);
        run.active = null;
        EvoPlusIntegration.postBossHealthResult(run.mode, run.result, seconds, origin);
    }

    private void interrupt(Run run, long now, boolean announce) {
        boolean sameArena = run.active.inArena(arena());
        run.result = run.active.freeze(now, true);
        run.active = null;
        if (announce) EvoPlusIntegration.postBossHealthInterrupted(run.mode, run.result, sameArena);
    }

    private void tryResume(Run run, Arena currentArena, long now) {
        var active = run.active;
        UUID previousId = active.current().id();
        var previous = bars.get(previousId);
        Health replacement = previous == null ? null : previous.health(previousId, types);
        if (replacement == null || !active.sameBoss(replacement)) {
            replacement = null;
            for (var entry : bars.entrySet()) {
                var candidate = entry.getValue().health(entry.getKey(), types);
                if (candidate == null || !active.sameBoss(candidate)) continue;
                if (replacement != null) return;
                replacement = candidate;
            }
        }
        if (replacement != null && active.inArena(currentArena) && active.sameBoss(replacement)
                && finishTimedPhase(run, replacement.phase(), now)) return;
        if (replacement != null && active.resume(replacement, currentArena, now)) {
            if (replacement.isDead()) finish(run, now);
            else observePhase(run, replacement.phase(), now);
        }
    }

    private static Arena arena() {
        var server = EvoPlusApi.getServer();
        var location = EvoPlusApi.getLocation();
        String id = location == null ? null : location.getId();
        return new Arena(server == null ? null : server.getOriginId(), id == null || id.isBlank() ? null : id);
    }

    static Health sample(UUID id, String title, float progress, Map<String, BossType> types) {
        if (!Float.isFinite(progress)) return null;
        title = LEADING_LABELS.matcher(ChatFormatting.stripFormatting(title).strip()).replaceFirst("");
        String words = " " + normalized(title) + " ";
        String titleHead = TITLE_DETAILS.split(title, 2)[0];
        String titleName = normalized(titleHead);
        String compactName = BOSS_NAME_PREFIX.matcher(titleName).replaceFirst("").replace(" ", "");
        BossType type = null;
        int bestLength = 0;
        for (var entry : types.entrySet()) {
            String name = normalized(entry.getValue().name());
            boolean legionCommander = name.equals("бессмертныи легион")
                    && words.contains(" командир легиона ");
            if (name.length() > bestLength && (legionCommander || words.contains(" " + name + " ")
                    || compactName.equals(normalized(entry.getKey()).replace(" ", "")))) {
                type = entry.getValue();
                bestLength = name.length();
            }
        }
        if (type == null) {
            var explicit = EXPLICIT_BOSS.matcher(title);
            if (!explicit.find()) return null;
            type = new BossType(explicit.group(1).strip(), Integer.parseInt(explicit.group(2)), false);
        }
        BigDecimal health = readHealth(title, titleHead.length());
        return new Health(id, type.name(), type.level(), type.raid(),
                Math.clamp(progress * 100.0f, 0, 100), health, readPhase(title));
    }

    static String parseRewardBoss(String text) {
        var reward = REWARD.matcher(text);
        if (reward.find()) return reward.group(1);
        var euReward = EU_REWARD.matcher(text);
        return euReward.matches() ? euReward.group(1).strip() : null;
    }

    static PhaseReport parseClanPhase(String message) {
        var clan = CLAN_BOSS.matcher(message);
        if (!clan.matches()) return null;
        String title = clan.group(2);
        var boss = EXPLICIT_BOSS.matcher(title);
        if (!boss.find()) return null;
        Phase phase = readPhase(title.substring(boss.end()));
        if (phase == null) return null;
        return new PhaseReport(clan.group(1), boss.group(1).strip(), Integer.parseInt(boss.group(2)), phase);
    }

    private static Phase readPhase(String title) {
        var phase = PHASE_SUFFIX.matcher(title);
        while (phase.find()) {
            int number = Integer.parseInt(phase.group(1));
            int total = Integer.parseInt(phase.group(2));
            if (total > 1 && number > 0 && number <= total) return new Phase(number, total);
        }
        return null;
    }

    private static BigDecimal readHealth(String title, int endOfName) {
        var hearts = HP.matcher(title);
        if (hearts.find()) return amount(hearts.group(1));
        String tail = LEADING_LABELS.matcher(title.substring(endOfName)).replaceFirst("");
        var leading = LEADING_AMOUNT.matcher(tail);
        if (!leading.find()) return null;
        String suffix = tail.substring(leading.end()).stripLeading();
        if (suffix.startsWith("%")) {
            var parenthesized = PERCENT_WITH_HP.matcher(suffix);
            return parenthesized.find() ? amount(parenthesized.group(1)) : null;
        }
        return BARE_HP_SUFFIX.matcher(suffix).find() ? amount(leading.group(1)) : null;
    }

    private static BigDecimal amount(String value) {
        return new BigDecimal(value.replaceAll("[ \\u00a0\\u202f]", "").replace(',', '.'));
    }

    public static String normalized(String text) {
        if (text == null) return "";
        String decomposed = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return NON_WORDS.matcher(MARKS.matcher(decomposed).replaceAll("")).replaceAll(" ").strip();
    }
}
