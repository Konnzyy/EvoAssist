package com.konzy.evo_assist.client.features.updates;

import com.google.gson.Gson;
import com.konzy.evo_assist.client.config.EvoAssistFiles;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.VersionParsingException;
import net.minecraft.SharedConstants;
import org.slf4j.LoggerFactory;

public final class AddonReleases {
    public static final String MODRINTH = "https://modrinth.com/mod/evoassist";
    private static final String GITHUB = "https://github.com/Konnzyy/EvoAssist";
    private static final String PROJECT = "6mYX3QSe";
    private static final URI API = URI.create("https://api.modrinth.com/v2/project/" + PROJECT + "/version");
    private static final Pattern LANGUAGE = Pattern.compile("(?i)^(?:#{1,6}\\s*|\\*\\*)?(ru|en|русский|english):?(?:\\*\\*)?$");
    private static final long LIMIT = 2 * 1024 * 1024;
    private static final long INTERVAL = Duration.ofMinutes(20).toNanos();
    private static final Gson GSON = new Gson();

    private record Version(String project_id, String id, String version_number, String date_published,
                           String status, String version_type, List<String> game_versions,
                           List<String> loaders, String changelog) {}

    public record Release(String number, String id, LocalDate date, String notes) {
        public String url() { return MODRINTH + "/version/" + id; }
    }

    public enum Status { LOADING, ONLINE, OFFLINE }
    public record Snapshot(List<Release> history, Release update, Status status) {}

    private final String installed;
    private volatile Snapshot snapshot = new Snapshot(List.of(), null, Status.LOADING);
    private boolean started;
    private long lastCheck;
    private long lastTick;
    private long remaining;
    private String lastNotified;

    public AddonReleases(String installed) { this.installed = installed; }
    public Snapshot snapshot() { return snapshot; }

    // Called on the client thread. Network, parsing and disk I/O run off the render thread.
    public void refresh(long now) {
        if (started && now - lastCheck < INTERVAL) return;
        boolean first = !started;
        started = true;
        lastCheck = now;
        String game = SharedConstants.getCurrentVersion().name();
        Path file = EvoAssistFiles.resolve("modrinth-versions.json");
        Thread.startVirtualThread(() -> {
            if (first) {
                try {
                    if (Files.isRegularFile(file) && Files.size(file) <= LIMIT) {
                        snapshot = parse(Files.readString(file), installed, game, Status.LOADING);
                    }
                } catch (IOException | RuntimeException ignored) {
                    // A broken cache is replaced on the next successful request.
                }
            }
            try (var http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
                var request = HttpRequest.newBuilder(API).timeout(Duration.ofSeconds(12))
                        .header("User-Agent", "EvoAssist/" + installed + " (" + GITHUB + ")").build();
                var response = http.send(request, BodyHandlers.limiting(BodyHandlers.ofString(), LIMIT));
                if (response.statusCode() != 200) throw new IOException("Modrinth HTTP " + response.statusCode());
                snapshot = parse(response.body(), installed, game, Status.ONLINE);
                try {
                    Files.writeString(file, response.body());
                } catch (IOException error) {
                    LoggerFactory.getLogger("EvoAssist").debug("Could not cache release notes", error);
                }
            } catch (Exception error) {
                if (error instanceof InterruptedException) Thread.currentThread().interrupt();
                snapshot = new Snapshot(snapshot.history(), null, Status.OFFLINE);
                LoggerFactory.getLogger("EvoAssist").debug("Could not refresh release notes", error);
            }
        });
    }

    // Count only time spent playing. Reconnecting must not restart the reminder.
    public Release reminder(long now, boolean playing, boolean enabled, Release update) {
        if (playing && lastTick != 0) remaining -= Math.max(0, now - lastTick);
        lastTick = playing ? now : 0;
        if (!playing || !enabled || update == null) return null;
        if (update.number().equals(lastNotified) && remaining > 0) return null;
        lastNotified = update.number();
        remaining = INTERVAL;
        return update;
    }

    static Snapshot parse(String json, String installed, String game, Status status) {
        var versions = GSON.fromJson(json, Version[].class);
        var history = new java.util.ArrayList<Release>();
        Release update = null;
        net.fabricmc.loader.api.Version newest = version(installed);
        for (var v : versions) {
            if (v == null || !PROJECT.equals(v.project_id) || !"listed".equals(v.status)
                    || v.id == null || !v.id.matches("[a-zA-Z0-9]{1,32}")
                    || v.version_number == null || v.date_published == null
                    || v.game_versions == null || !v.game_versions.contains(game)
                    || v.loaders == null || !v.loaders.contains("fabric")) continue;
            var number = v.version_number.replaceFirst("^[vV]", "");
            var candidate = version(number);
            if (candidate == null || candidate.hasWildcard()) continue;
            LocalDate date;
            try {
                date = Instant.parse(v.date_published).atZone(ZoneId.systemDefault()).toLocalDate();
            } catch (java.time.DateTimeException ignored) { continue; }
            String notes = v.changelog == null ? "" : v.changelog;
            var release = new Release(number, v.id, date, notes);
            history.add(release);
            if (status == Status.ONLINE && newest != null && "release".equals(v.version_type)
                    && candidate.getPrereleaseKey().isEmpty() && candidate.compareTo(newest) > 0) {
                newest = candidate;
                update = release;
            }
        }
        history.sort(Comparator.comparing(Release::date).reversed());
        return new Snapshot(List.copyOf(history), update, status);
    }

    private static SemanticVersion version(String text) {
        try {
            return SemanticVersion.parse(text);
        } catch (VersionParsingException ignored) { return null; }
    }

    public static List<String> lines(String notes, boolean russian) {
        var common = new java.util.ArrayList<String>();
        var ru = new java.util.ArrayList<String>();
        var en = new java.util.ArrayList<String>();
        var current = common;
        for (String line : notes.lines().toList()) {
            line = line.strip();
            if (line.isBlank() || line.equals("---") || line.startsWith("<!--") && line.endsWith("-->")) continue;
            var heading = LANGUAGE.matcher(line);
            if (heading.matches()) {
                current = heading.group(1).matches("(?iu)ru|русский") ? ru : en;
                continue;
            }
            line = line.replaceFirst("^[-*+]\\s+", "").replace("**", "").replace("\u0060", "")
                    .replaceAll("\\[([^\\]]+)]\\([^)]+\\)", "$1").replace("§", "");
            if (!line.isBlank()) current.add(line);
        }
        if (ru.isEmpty() && en.isEmpty()) return common;
        return en.isEmpty() || russian && !ru.isEmpty() ? ru : en;
    }
}
