package com.konzy.evo_assist.client.features.boss;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

public final class BossHealthMeasurement {
    private static final long SECOND = TimeUnit.SECONDS.toNanos(1);
    static final long BAR_WAIT = TimeUnit.SECONDS.toNanos(10);

    record Arena(String origin, String location) {}

    public record Phase(int number, int total) {
        public String label() { return number + "/" + total; }
    }

    record CompletedPhase(Phase phase, long seconds) {}

    public record Health(UUID id, String name, int level, boolean raid, double percent, BigDecimal hp, Phase phase) {
        Health dead() { return new Health(id, name, level, raid, 0, BigDecimal.ZERO, phase); }
        boolean isDead() { return percent == 0 || hp != null && hp.signum() == 0; }
    }

    public record View(Health current, Health initial, double percentChange, BigDecimal hpChange,
                       long seconds, boolean countdown, boolean waitingForBar, boolean interrupted, Phase phase,
                       boolean phaseCompleted) {
        public View(Health current, Health initial, double percentChange, BigDecimal hpChange,
                    long seconds, boolean countdown, boolean waitingForBar, boolean interrupted, Phase phase) {
            this(current, initial, percentChange, hpChange, seconds, countdown, waitingForBar, interrupted, phase, false);
        }
    }

    private Health initial;
    private final long startedAt;
    private final Arena arena;
    private final long duration;
    private Health current;
    private Long missingSince;
    private long observedAt;
    private Phase phase;
    private long phaseStartedAt;
    private boolean waitingForPhase;
    private boolean resetPhaseHealth;
    private boolean halfwayHandled;

    BossHealthMeasurement(Health initial, Arena arena, long startedAt, int durationSeconds) {
        this(initial, arena, startedAt, durationSeconds, startedAt);
    }

    BossHealthMeasurement(Health initial, Arena arena, long startedAt, int durationSeconds, long observedAt) {
        this.initial = initial;
        this.current = initial;
        this.arena = arena;
        this.startedAt = startedAt;
        this.observedAt = observedAt;
        this.duration = TimeUnit.SECONDS.toNanos(durationSeconds);
        this.phase = initial.phase();
        this.phaseStartedAt = initial.phase() != null && initial.phase().number() == 1 ? startedAt : observedAt;
    }

    boolean nextPhase(Phase next) {
        return phase != null && next != null && phase.total() == next.total() && next.number() > phase.number();
    }

    View freezePhase(long now) {
        current = current.dead();
        var result = snapshot(now, true, false);
        return new View(result.current(), result.initial(), result.percentChange(), result.hpChange(), result.seconds(),
                false, false, false, phase, true);
    }

    Health current() { return current; }
    Phase phase() { return phase; }

    String origin() { return arena.origin(); }
    boolean inArena(Arena currentArena) { return arena.equals(currentArena); }
    boolean sameBoss(Health health) { return initial.name().equals(health.name()) && initial.level() == health.level(); }
    boolean waiting() { return missingSince != null; }
    long lastSeenOr(long now) { return waiting() ? observedAt : now; }

    void waitForBar(long now) {
        if (!waiting()) missingSince = now;
    }

    boolean canConfirmDeathFromBar() {
        return !waitingForPhase && (phase == null || phase.number() == phase.total());
    }

    void waitForPhase(long now) {
        waitForBar(now);
        waitingForPhase = true;
    }

    CompletedPhase observePhase(Phase next, long now) {
        if (next == null || phase != null && (next.total() != phase.total() || next.number() <= phase.number())) return null;
        var previous = phase;
        long seconds = TimeUnit.NANOSECONDS.toSeconds(Math.max(0, now - phaseStartedAt));
        phase = next;
        phaseStartedAt = now;
        if (duration == 0 && (previous != null || next.number() > 1)) {
            resetPhaseHealth = true;
            if (Objects.equals(current.phase(), next)) resetPhaseHealth(current);
        }
        return previous != null && next.number() == previous.number() + 1 ? new CompletedPhase(previous, seconds) : null;
    }

    CompletedPhase completeFinalPhase(long now) {
        if (!current.isDead() || phase == null || phase.number() != phase.total()) return null;
        return new CompletedPhase(phase, TimeUnit.NANOSECONDS.toSeconds(Math.max(0, now - phaseStartedAt)));
    }

    boolean waitExpired(long now) { return waiting() && (expired(now) || now - missingSince >= BAR_WAIT); }

    boolean resume(Health health, Arena currentArena, long now) {
        if (!waiting() || waitExpired(now) || !inArena(currentArena) || !sameBoss(health)
                || health.isDead() && !canConfirmDeathFromBar()
                || !Objects.equals(current.id(), health.id()) && arena.location() == null) return false;
        current = health.isDead() ? health.dead() : health;
        resetPhaseHealth(current);
        observedAt = now;
        missingSince = null;
        waitingForPhase = false;
        return true;
    }

    void update(Health health, long now) {
        if (Objects.equals(current.id(), health.id()) && sameBoss(health)) {
            current = health.isDead() ? health.dead() : health;
            resetPhaseHealth(current);
            observedAt = now;
        }
    }

    private void resetPhaseHealth(Health health) {
        if (!resetPhaseHealth || health.isDead()) return;
        if (health.phase() != null && !Objects.equals(phase, health.phase())) return;
        initial = health;
        resetPhaseHealth = false;
    }

    View pollHalfway(long now) {
        if (duration == 0 || halfwayHandled) return null;
        long halfway = ((TimeUnit.NANOSECONDS.toSeconds(duration) + 1) / 2) * SECOND;
        if (now - startedAt < halfway) return null;
        halfwayHandled = true;
        if (waiting() || expired(now) || current.isDead()) return null;
        return snapshot(now, true, false);
    }

    boolean expired(long now) { return duration > 0 && now - startedAt >= duration; }

    long elapsedSeconds(long now) { return TimeUnit.NANOSECONDS.toSeconds(elapsed(now)); }

    View view(long now) { return snapshot(now, false, false); }

    View freeze(long now, boolean interrupted) {
        return snapshot(interrupted ? lastSeenOr(now) : now, true, interrupted);
    }

    private long elapsed(long now) {
        return Math.clamp(now - startedAt, 0, duration == 0 ? Long.MAX_VALUE : duration);
    }

    private View snapshot(long now, boolean frozen, boolean interrupted) {
        long elapsed = elapsed(now);
        boolean countdown = duration > 0 && !frozen;
        long seconds = countdown ? (duration - elapsed + SECOND - 1) / SECOND : TimeUnit.NANOSECONDS.toSeconds(elapsed);
        var hpChange = current.hp() == null || initial.hp() == null ? null : current.hp().subtract(initial.hp());
        return new View(current, initial, current.percent() - initial.percent(), hpChange,
                seconds, countdown, !frozen && waiting(), interrupted, phase, false);
    }
}
