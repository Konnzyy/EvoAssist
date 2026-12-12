package com.konzy.evo_assist.client.features.reminders;

import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;

public final class ClanPrayerReminder {
    private static final int REQUIRED_PRAYERS = 12;
    private static final long REPEAT_INTERVAL = 10 * 60_000L;
    private static final ZoneId SERVER_ZONE = ZoneId.of("Europe/Moscow");
    private static final Pattern MEMBER = Pattern.compile("([A-Za-z0-9_]{1,16})$");
    private static final Pattern STATUS = Pattern.compile(
            "^(?:использовал молитву|used prayer|prayer used|prayed|has prayed)\\s*:\\s*(да|нет|yes|no)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private final Path file;
    private final Consumer<Exception> reportError;
    private final LongSupplier clock;
    private final Properties saved = new Properties();
    private final Set<String> prayers = new HashSet<>();
    private String key = "", scopeKey = "", clan = "", origin;
    private long day = Long.MIN_VALUE, nextMenuCheck, lastSave, lastReminderAt;
    private boolean available, prayed, full, notified, clanConfirmed, dirty;
    private Object previousMenu;
    private long menuDay;

    public ClanPrayerReminder(Path file, Consumer<Exception> reportError) {
        this(file, reportError, System::currentTimeMillis);
    }

    ClanPrayerReminder(Path file, Consumer<Exception> reportError, LongSupplier clock) {
        this.file = file.toAbsolutePath();
        this.reportError = reportError;
        this.clock = clock;
        if (!Files.isRegularFile(file)) return;
        try (var in = Files.newInputStream(file)) {
            saved.load(in);
        } catch (IOException | IllegalArgumentException error) { reportError.accept(error); }
    }

    public void connect(UUID account, StatisticsScope scope) {
        String next = scope == null || !StatisticsScope.isModeKey(scope.key()) ? "" : account + "." + scope.key() + ".";
        if (next.equals(key)) return;
        disconnect();
        key = next;
        if (key.isEmpty()) return;
        scopeKey = scope.key();
        clan = saved.getProperty(key + "clan", "");
        try { day = Long.parseLong(saved.getProperty(key + "day", "-9223372036854775808")); }
        catch (NumberFormatException ignored) { day = Long.MIN_VALUE; }
        available = Boolean.parseBoolean(saved.getProperty(key + "available"));
        prayed = Boolean.parseBoolean(saved.getProperty(key + "prayed"));
        prayers.addAll(List.of(saved.getProperty(key + "prayers", "").split(",")));
        prayers.remove("");
        full = prayers.size() >= REQUIRED_PRAYERS;
        updateDay();
    }

    public void clanInfo(StatisticsScope scope, String name) {
        if (scope == null || !scope.key().equals(scopeKey)) return;
        updateDay();
        if (!clan.equals(name)) {
            if (!clan.isEmpty()) {
                available = prayed = full = false;
                prayers.clear();
            }
            clan = name;
            dirty = true;
        }
        clanConfirmed = true;
    }

    public void observeMessage(String message) {
        if (key.isEmpty()) return;
        updateDay();
        String plain = ChatFormatting.stripFormatting(message).strip();
        if (plain.equals("Вы еще не использовали молитву у алтаря клана сегодня!")
                || plain.equals("Вы ещё не использовали молитву у алтаря клана сегодня!")
                || plain.equals("You have not yet prayed at the Clan Altar today!")) {
            if (!available) { available = true; dirty = true; }
        }
        if (plain.replace("\\n", "\n").lines().anyMatch(line ->
                line.equals("Вы успешно помолились") || line.equals("Prayer successful"))) {
            if (!prayed) { prayed = true; dirty = true; }
        }
    }

    void observeMember(String name, boolean usedPrayer, String playerName) {
        updateDay();
        String member = name.toLowerCase(Locale.ROOT);
        if (usedPrayer ? prayers.add(member) : prayers.remove(member)) dirty = true;
        if (member.equalsIgnoreCase(playerName) && usedPrayer && !prayed) {
            prayed = true;
            dirty = true;
        }
        if (prayers.size() >= REQUIRED_PRAYERS && !full) { full = true; dirty = true; }
    }

    public void tick(Minecraft client, String nextOrigin, BooleanSupplier notify) {
        if (key.isEmpty()) return;
        updateDay();
        if (client.player != null && clock.getAsLong() >= nextMenuCheck) {
            nextMenuCheck = clock.getAsLong() + 250;
            if (client.gui.screen() instanceof AbstractContainerScreen<?> screen) {
                if (previousMenu != screen) { previousMenu = screen; menuDay = day; }
                String title = ChatFormatting.stripFormatting(screen.getTitle().getString()).toLowerCase(Locale.ROOT);
                if (clanConfirmed && menuDay == day && (title.contains("клан / участники")
                        || title.contains("clan / members"))) {
                    for (var slot : screen.getMenu().slots) {
                        if (slot.container == client.player.getInventory()) continue;
                        var item = slot.getItem();
                        var lore = item.get(DataComponents.LORE);
                        if (lore == null) continue;
                        var member = MEMBER.matcher(ChatFormatting.stripFormatting(item.getHoverName().getString()).strip());
                        if (!member.find()) continue;
                        for (var line : lore.lines()) {
                            var status = STATUS.matcher(ChatFormatting.stripFormatting(line.getString()).strip());
                            if (status.matches()) observeMember(member.group(1),
                                    status.group(1).equalsIgnoreCase("да") || status.group(1).equalsIgnoreCase("yes"),
                                    client.player.getName().getString());
                        }
                    }
                }
            } else previousMenu = null;
        }
        advance(nextOrigin, notify);
        if (dirty && clock.getAsLong() - lastSave >= 5_000) save();
    }

    public String widgetStatus() {
        updateDay();
        if (key.isEmpty() || !clanConfirmed) return "unknown";
        if (clan.isBlank()) return "noClan";
        if (full) return "full";
        if (prayed) return "prayed";
        return available ? "needed" : "unknown";
    }

    public long resetRemaining() {
        var now = Instant.ofEpochMilli(clock.getAsLong()).atZone(SERVER_ZONE);
        var next = now.toLocalDate().atTime(3, 0).atZone(SERVER_ZONE);
        if (!next.isAfter(now)) next = next.plusDays(1);
        return Math.max(0, next.toInstant().toEpochMilli() - clock.getAsLong());
    }

    void advance(String nextOrigin, BooleanSupplier notify) {
        updateDay();
        if (nextOrigin == null) return;
        if (!nextOrigin.equals(origin)) { origin = nextOrigin; notified = false; }
        if (!key.isEmpty() && clanConfirmed && !clan.isBlank() && !ReminderWarp.isHub(origin)
                && available && !prayed && !full
                && (!notified || clock.getAsLong() - lastReminderAt >= REPEAT_INTERVAL)
                && notify.getAsBoolean()) {
            notified = true;
            lastReminderAt = clock.getAsLong();
        }
    }

    private void updateDay() {
        long today = Instant.ofEpochMilli(clock.getAsLong()).atZone(SERVER_ZONE).minusHours(3).toLocalDate().toEpochDay();
        if (today == day) return;
        day = today;
        available = prayed = full = notified = false;
        prayers.clear();
        dirty = !key.isEmpty();
    }

    public void disconnect() {
        save();
        key = scopeKey = clan = "";
        day = Long.MIN_VALUE;
        origin = null;
        prayers.clear();
        available = prayed = full = notified = clanConfirmed = dirty = false;
        previousMenu = null;
        nextMenuCheck = 0;
        lastReminderAt = 0;
    }

    public void save() {
        if (!dirty || key.isEmpty()) return;
        saved.setProperty(key + "clan", clan);
        saved.setProperty(key + "day", Long.toString(day));
        saved.setProperty(key + "available", Boolean.toString(available));
        saved.setProperty(key + "prayed", Boolean.toString(prayed));
        saved.setProperty(key + "full", Boolean.toString(full));
        saved.setProperty(key + "prayers", String.join(",", prayers));
        lastSave = clock.getAsLong();
        try {
            Files.createDirectories(file.getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (var out = Files.newOutputStream(temporary)) { saved.store(out, "EvoAssist daily clan prayer"); }
            try { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException error) { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING); }
            dirty = false;
        } catch (IOException error) { reportError.accept(error); }
    }
}
