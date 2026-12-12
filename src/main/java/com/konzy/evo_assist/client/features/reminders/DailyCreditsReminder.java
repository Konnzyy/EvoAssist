package com.konzy.evo_assist.client.features.reminders;

import com.konzy.evo_assist.client.features.chat.ChatGradient;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.Connection;

public final class DailyCreditsReminder {
    private static final long MINUTE = 60_000;
    private static final long HOUR = 60 * MINUTE;
    private static final long REPEAT_DELAY = MINUTE;
    private static final long MAX_PLAYTIME = 4 * HOUR;
    // Provisional server-day boundary until the reward rollover is verified in-game.
    private static final ZoneId SERVER_DAY_ZONE = ZoneId.of("Europe/Kyiv");
    private static final LocalTime SERVER_DAY_RESET = LocalTime.of(2, 0);
    private static final Pattern PLAYTIME = Pattern.compile("^(?:провести|spend) ([124]) (?:час(?:а|ов)?|hours?)(?:\\s|$)");
    private static final Pattern TIME = Pattern.compile("(\\d{1,2})\\s*(д(?:н(?:я|ей)?)?|ч(?:ас(?:а|ов)?)?|мин(?:ут(?:а|ы)?)?|сек(?:унд(?:а|ы)?)?|d(?:ays?)?|h(?:ours?)?|min(?:utes?)?|s(?:ec(?:onds?)?)?)\\.?");
    private static final List<String> COOLDOWN_PREFIXES = List.of("новые кредиты через:", "new credits in:");
    private static final List<String> REWARD_IDS = List.of("vk", "telegram", "discord", "1h", "2h", "4h");

    private static final class Reward {
        long deadline, hours, lastNotifiedAt;
        boolean reminded, seenReady, repeatPending, unlinked;
        String name, lastCountdown = "";

        boolean hasLostDeadline() {
            return deadline == 0 && !lastCountdown.isEmpty();
        }
    }

    private final Path file;
    private final Consumer<Exception> reportError;
    private final Properties saved = new Properties();
    private final Map<String, Reward> rewards = new HashMap<>();
    private String accountRegion = "";
    private WeakReference<Connection> connection = new WeakReference<>(null);
    private String lastOrigin;
    private boolean loginPending;
    private long lastTick, nextMenuCheck, lastSave;
    private long playtimeDay, nextPlaytimeDay, onlineToday;
    private AbstractContainerScreen<?> lastRewardMenu;
    private boolean menuFromPreviousDay;
    private boolean dirty;

    public DailyCreditsReminder(Path file, Consumer<Exception> reportError) {
        this.file = file;
        this.reportError = reportError;
        if (!Files.isRegularFile(file)) return;
        try (var in = Files.newInputStream(file)) {
            saved.load(in);
        } catch (IOException | IllegalArgumentException error) {
            reportError.accept(error);
        }
    }

    public void join(Connection next) {
        // A backend transfer can replace the play listener without opening a new connection.
        if (connection.get() == next) return;
        connection = new WeakReference<>(next);
        lastOrigin = null;
        loginPending = true;
    }

    public void tick(Minecraft client, String address, String origin, Predicate<String> notify) {
        if (client.player == null) return;
        long now = System.currentTimeMillis();
        long elapsedClock = System.nanoTime() / 1_000_000;
        connect(client.player.getUUID(), address, elapsedClock);
        updateDay(now);
        if (elapsedClock >= nextMenuCheck) {
            nextMenuCheck = elapsedClock + 250;
            readMenu(client, now, notify);
        }
        advance(now, elapsedClock, origin, notify);
    }

    void connect(UUID account, String address, long elapsedClock) {
        String host = ChatGradient.hostname(address);
        String group = host;
        if (!host.split("\\.", 2)[0].startsWith("test")) {
            if (host.equals("diamondworld.gg") || host.endsWith(".diamondworld.gg")) group = "eu";
            if (host.equals("diamondworld.pro") || host.endsWith(".diamondworld.pro")
                    || host.equals("diamondworld.ru") || host.endsWith(".diamondworld.ru")
                    || host.equals("diamondworld.fun") || host.endsWith(".diamondworld.fun")) group = "cis";
        }
        String key = account + "." + group + ".";
        if (key.equals(accountRegion)) return;
        disconnect();
        accountRegion = key;
        lastTick = lastSave = elapsedClock;
        playtimeDay = number(key + "playtimeDay");
        nextPlaytimeDay = 0;
        onlineToday = Math.min(MAX_PLAYTIME, number(key + "onlineToday"));
        for (String id : REWARD_IDS) {
            String prefix = key + id + ".";
            String name = saved.getProperty(prefix + "name");
            if (name == null) continue;
            Reward reward = new Reward();
            reward.name = name;
            reward.hours = hours(id);
            reward.deadline = number(prefix + "deadline");
            reward.reminded = Boolean.parseBoolean(saved.getProperty(prefix + "reminded"));
            reward.lastNotifiedAt = number(prefix + "lastNotifiedAt");
            reward.seenReady = Boolean.parseBoolean(saved.getProperty(prefix + "seenReady"));
            reward.lastCountdown = saved.getProperty(prefix + "countdown", "");
            reward.unlinked = Boolean.parseBoolean(saved.getProperty(prefix + "unlinked"));
            rewards.put(id, reward);
        }
    }

    public record View(String id, String status, long remaining) {}

    public List<View> views(long now) {
        if (accountRegion.isEmpty()) return List.of();
        return REWARD_IDS.stream().map(id -> {
            Reward reward = rewards.get(id);
            if (reward != null && reward.unlinked) return new View(id, "unlinked", 0);
            if (reward == null || reward.hasLostDeadline() || reward.deadline > now + 24 * HOUR) return new View(id, "unknown", 0);
            if (reward.seenReady) return new View(id, "ready", 0);
            if (reward.deadline > now) return new View(id, "wait", reward.deadline - now);
            long play = reward.hours * HOUR - onlineToday;
            if (play > 0) return new View(id, "play", play);
            return new View(id, reward.hours == 0 && reward.deadline == 0 ? "unknown" : "check", 0);
        }).toList();
    }

    private long number(String key) {
        try {
            return Math.max(0, Long.parseLong(saved.getProperty(key, "0")));
        } catch (NumberFormatException error) {
            return 0;
        }
    }

    private void readMenu(Minecraft client, long now, Predicate<String> notify) {
        if (client.gui.screen() != lastRewardMenu) {
            lastRewardMenu = null;
            menuFromPreviousDay = false;
        }
        if (menuFromPreviousDay || !(client.gui.screen() instanceof AbstractContainerScreen<?> screen)) return;
        String title = plain(screen.getTitle().getString()).toLowerCase(Locale.ROOT);
        if (!title.contains("ежедневная награда") && !title.contains("daily reward")) return;
        lastRewardMenu = screen;
        for (var slot : screen.getMenu().slots) {
            if (slot.container == client.player.getInventory()) continue;
            var stack = slot.getItem();
            var lore = stack.get(DataComponents.LORE);
            if (lore == null) continue;
            observe(plain(stack.getHoverName().getString()),
                    lore.lines().stream().map(line -> plain(line.getString())).toList(), now, notify);
        }
    }

    void observe(String name, List<String> lore, long now, Predicate<String> notify) {
        name = plain(name);
        String id = rewardId(name.toLowerCase(Locale.ROOT));
        if (id == null) return;
        boolean claimable = false;
        boolean linkPrompt = false;
        boolean hasRewardLine = false;
        boolean hasCooldownLine = false;
        String countdown = "";
        long wait = 0;
        for (String line : lore) {
            String lower = plain(line).toLowerCase(Locale.ROOT).strip();
            linkPrompt |= lower.matches("(?:нажмите,?\\s+чтобы\\s+привязать\\s+аккаунт|click\\s+to\\s+(?:link|connect)\\s+(?:your\\s+)?account)[.!]?");
            hasRewardLine |= lower.startsWith("награда:") || lower.startsWith("reward:");
            if (lower.contains("нажмите, чтобы получить награду") || lower.contains("click to claim your reward")) {
                claimable = true;
            }
            for (String prefix : COOLDOWN_PREFIXES) {
                if (!lower.startsWith(prefix)) continue;
                hasCooldownLine = true;
                String text = lower.substring(prefix.length()).strip();
                long duration = cooldown(text);
                if (duration <= 0) continue;
                countdown = text;
                wait = duration;
            }
        }
        long requiredHours = hours(id);
        boolean unlinked = requiredHours == 0 && linkPrompt && !claimable && wait == 0;
        if (!unlinked && !claimable && wait == 0 && (requiredHours == 0 || !hasRewardLine || hasCooldownLine)) return;
        updateDay(now);
        Reward reward = rewards.computeIfAbsent(id, ignored -> {
            dirty = true;
            return new Reward();
        });
        reward.name = name;
        reward.hours = requiredHours;
        if (unlinked) {
            if (!reward.unlinked || reward.deadline != 0 || reward.seenReady) dirty = true;
            reward.unlinked = true;
            reward.deadline = reward.lastNotifiedAt = 0;
            reward.lastCountdown = "";
            reward.seenReady = reward.reminded = reward.repeatPending = false;
            return;
        }
        if (reward.unlinked) { reward.unlinked = false; dirty = true; }
        if (wait > 0) {
            long deadline = now + wait;
            if (reward.seenReady || reward.deadline == 0
                    || deadline < reward.deadline - 2 * MINUTE
                    || !countdown.equals(reward.lastCountdown) && deadline > reward.deadline + 2 * MINUTE) {
                reward.deadline = deadline;
                reward.reminded = false; reward.repeatPending = false;
                reward.seenReady = false;
                dirty = true;
            }
            if (!reward.lastCountdown.equals(countdown)) {
                reward.lastCountdown = countdown;
                dirty = true;
            }
        } else {
            if (claimable && requiredHours > 0 && (reward.deadline != 0 || reward.hasLostDeadline())) {
                if (reward.hasLostDeadline() && !reward.seenReady) { reward.reminded = false; reward.repeatPending = false; }
                reward.deadline = 0;
                reward.lastCountdown = "";
                dirty = true;
            }
            if (reward.seenReady != claimable) {
                reward.seenReady = claimable;
                dirty = true;
            }
            if (claimable) sendReminder(reward, now, false, notify);
        }
    }

    void advance(long now, long elapsedClock, String origin, Predicate<String> notify) {
        boolean entry = loginPending || (lastOrigin != null && !ReminderWarp.isHub(lastOrigin) && ReminderWarp.isHub(origin));
        loginPending = false;
        if (origin != null && !origin.isBlank()) lastOrigin = origin;

        long elapsed = Math.clamp(elapsedClock - lastTick, 0, 5_000);
        lastTick = elapsedClock;
        updateDay(now);
        long online = Math.min(MAX_PLAYTIME, onlineToday + Math.min(elapsed, now - playtimeDay));
        if (online > onlineToday) {
            onlineToday = online;
            dirty = true;
        }
        for (Reward reward : rewards.values()) {
            if (reward.unlinked) continue;
            if (reward.seenReady) {
                if (entry || reward.repeatPending) sendReminder(reward, now, true, notify);
                continue;
            }
            // Older builds could erase the deadline on a partial card while leaving the countdown text behind.
            if (now < reward.deadline || reward.hasLostDeadline() || (reward.hours == 0 && reward.deadline == 0)) continue;
            if (onlineToday >= reward.hours * HOUR) sendReminder(reward, now, entry || reward.repeatPending, notify);
        }
        if (dirty && elapsedClock - lastSave >= 15_000) {
            save();
            lastSave = elapsedClock;
        }
    }

    private void updateDay(long now) {
        if (now >= playtimeDay && now < nextPlaytimeDay) return;
        var date = Instant.ofEpochMilli(now).atZone(SERVER_DAY_ZONE).toLocalDate();
        long start = dayBoundary(date);
        if (now < start) {
            date = date.minusDays(1);
            start = dayBoundary(date);
        }
        nextPlaytimeDay = dayBoundary(date.plusDays(1));
        if (playtimeDay == start) return;

        playtimeDay = start;
        onlineToday = 0;
        // A menu kept open over the rollover can still show yesterday's cards.
        menuFromPreviousDay = lastRewardMenu != null;
        for (Reward reward : rewards.values()) {
            if (reward.hours == 0) continue;
            reward.reminded = false; reward.repeatPending = false;
            reward.seenReady = false;
        }
        dirty = true;
    }

    private static long dayBoundary(LocalDate date) {
        return date.atTime(SERVER_DAY_RESET).atZone(SERVER_DAY_ZONE).toInstant().toEpochMilli();
    }

    private void sendReminder(Reward reward, long now, boolean entry, Predicate<String> notify) {
        if (reward.reminded && now == reward.lastNotifiedAt) return;
        if (reward.reminded && !entry) return;
        if (reward.reminded && now - reward.lastNotifiedAt < REPEAT_DELAY) {
            reward.repeatPending = true;
            return;
        }
        if (!notify.test(reward.name)) return;
        reward.repeatPending = false;
        reward.reminded = true;
        reward.lastNotifiedAt = now;
        dirty = true;
    }

    public void disconnect() {
        save();
        rewards.clear();
        accountRegion = "";
        nextMenuCheck = 0;
        lastRewardMenu = null;
        menuFromPreviousDay = false;
    }

    private void save() {
        if (!dirty || accountRegion.isEmpty()) return;
        saved.setProperty(accountRegion + "playtimeDay", Long.toString(playtimeDay));
        saved.setProperty(accountRegion + "onlineToday", Long.toString(onlineToday));
        rewards.forEach((id, reward) -> {
            String prefix = accountRegion + id + ".";
            saved.setProperty(prefix + "name", reward.name);
            saved.setProperty(prefix + "deadline", Long.toString(reward.deadline));
            saved.setProperty(prefix + "reminded", Boolean.toString(reward.reminded));
            saved.setProperty(prefix + "lastNotifiedAt", Long.toString(reward.lastNotifiedAt));
            saved.setProperty(prefix + "seenReady", Boolean.toString(reward.seenReady));
            saved.setProperty(prefix + "countdown", reward.lastCountdown);
            saved.setProperty(prefix + "unlinked", Boolean.toString(reward.unlinked));
        });
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (var out = Files.newOutputStream(temporary)) {
                saved.store(out, "EvoAssist daily credit reminders");
            }
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException error) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
            dirty = false;
        } catch (IOException error) {
            reportError.accept(error);
        }
    }

    private static String rewardId(String name) {
        var playtime = PLAYTIME.matcher(name);
        if (playtime.find()) return playtime.group(1) + "h";
        if (name.contains("discord")) return "discord";
        if (name.contains("telegram")) return "telegram";
        if (name.contains(" vk") || name.startsWith("vk ")) return "vk";
        return null;
    }

    private static long hours(String id) {
        return id.endsWith("h") ? id.charAt(0) - '0' : 0;
    }

    static long cooldown(String text) {
        var matcher = TIME.matcher(text);
        long total = 0;
        long precision = Long.MAX_VALUE;
        int end = 0;
        while (matcher.find()) {
            if (!text.substring(end, matcher.start()).isBlank()) return 0;
            long unit = switch (matcher.group(2).charAt(0)) {
                case 'd', 'д' -> 24 * HOUR;
                case 'h', 'ч' -> HOUR;
                case 'm', 'м' -> MINUTE;
                default -> 1_000;
            };
            total += Long.parseLong(matcher.group(1)) * unit;
            precision = Math.min(precision, unit);
            end = matcher.end();
        }
        // The server rounds down the displayed remaining time.
        return end == 0 || !text.substring(end).isBlank() || total > 24 * HOUR ? 0 : Math.min(24 * HOUR, total + precision);
    }

    private static String plain(String value) {
        return ChatFormatting.stripFormatting(value).replace('\u00A0', ' ').strip();
    }
}
