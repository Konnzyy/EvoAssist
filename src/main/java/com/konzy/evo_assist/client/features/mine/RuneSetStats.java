package com.konzy.evo_assist.client.features.mine;

import com.konzy.evo_assist.client.compat.diamondworld.DiamondWorldPackets;
import com.konzy.evo_assist.client.features.statistics.StatisticsScope;
import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.konzy.evo_assist.client.EvoAssistClient;
import com.konzy.evo_assist.client.config.Config;
import com.konzy.evo_assist.client.config.ConfigMining;
import com.konzy.evo_assist.client.util.Texts;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

// Reads visible rune data and the server list of equipped rune names
public final class RuneSetStats {
    private static final Gson SNAPSHOT_JSON = new Gson();
    private static final Pattern FORMAT = Pattern.compile("(?i)§x(?:§[0-9a-f]){6}|§[0-9a-fk-orx]|[\\p{Co}\\p{Cf}]");
    private static final Pattern SPACE = Pattern.compile("[\\s\\p{Z}]+");
    private static final Pattern CHANCE = Pattern.compile("(?:^|\\s)1\\s*(?:к|to|in)\\s*([0-9][0-9 ,.]*)$");
    private static final Pattern POWER = Pattern.compile("(?:сила шахтерских рун|(?:miner|mining) rune power)\\s*:\\s*([+-]?[0-9]+(?:[.,][0-9]+)?%)$");
    private static final Pattern TORCH_NAME = Pattern.compile("(?:волшебный факел|magic torch)(?: \\([^)]*\\))?");
    private static final String TORCH_PERCENT = "[+-]?[0-9]+(?:[.,][0-9]+)?%";
    private static final Pattern TORCH_POWER = Pattern.compile(
            "(?:^|\\s)(" + TORCH_PERCENT + ")(?:[^\\p{L}\\p{N}%]*" + TORCH_PERCENT
                    + ")?\\s+(?:к силе шахтерских рун|(?:miner|mining) rune power)$");
    private static final int TORCH_REQUIRED_LEVEL = 481;
    private static final Pattern DISPLAY_POWER = Pattern.compile("[+-]?[0-9]+(?:[.,][0-9]+)?%");
    private static final Pattern RUNE_LEVEL = Pattern.compile("^(.+) ([IVXLCDM]+)$");
    private static final Set<Integer> EQUIPPED_SLOTS = Set.of(11, 13, 15, 27, 35);
    private static List<Rune> active;
    private static List<String> activeNames;
    private static Equipment equipment;
    private static BigDecimal torchPower;
    private static String torchProfile;
    private static Panel panel;
    private static Panel unboostedPanel;
    private static Integer panelPotionQuality;
    private static String setProfile;
    private static SavedSet savedSet;
    private static boolean restorePending;
    private static final List<DrawnLine> frame = new ArrayList<>();
    private static AbstractContainerScreen<?> readingBag;
    private static AbstractContainerScreen<?> panelSource;

    private RuneSetStats() {}

    public record Entry(String name, String denominator) {}
    record DrawnLine(int x, int y, String text) {}
    record Panel(Map<Kind, String> chances, String power) {}
    private record Rune(Kind kind, String name) {}
    record Equipment(BigDecimal power, Map<Kind, List<Long>> denominators) {}
    private record SavedSet(List<String> names, Equipment equipment, Panel baseline) {}
    enum Kind {
        UPGRADE("апгрейд", "upgrade"), MINER("добытчик", "miner"), GOLD("золото", "gold"),
        DESTROYER("разрушитель", "destroyer"), SAPPER("подрывник", "sapper", "bomber", "demolitionist", "demolition");

        private final String[] names;

        Kind(String... names) { this.names = names; }

        boolean matchesName(String name) {
            for (String candidate : names) {
                if (name.equals(candidate) || name.startsWith(candidate + " ")) return true;
            }
            return false;
        }

        static Kind forLine(String line) {
            if (line.contains("улучшить шахту до элитной") || line.contains("upgrading a mine to elite")
                    || line.contains("upgrade the mine") || line.contains("upgrade a mine")) return UPGRADE;
            if (line.contains("стак предметов из блока") || line.contains("full stack from mined blocks")
                    || line.contains("stack of items")) return MINER;
            if (line.contains("бустер при копании") || line.contains("booster while digging")
                    || line.contains("booster while mining")) return GOLD;
            if (line.contains("слой шахты") || line.contains("mine layer")) return DESTROYER;
            if (line.contains("призвать") && line.contains("бомбоч") || line.contains("bomb")
                    && (line.contains("random") || line.contains("summon") || line.contains("spawn"))) return SAPPER;
            return null;
        }
    }

    public static void active(List<String> names) {
        var runes = new ArrayList<Rune>();
        for (String raw : names) {
            String name = clean(raw);
            String normalized = normalized(name);
            for (Kind kind : Kind.values()) {
                if (kind.matchesName(normalized)) {
                    runes.add(new Rune(kind, name));
                    break;
                }
            }
        }
        var setNames = names.stream().map(RuneSetStats::normalized).sorted().toList();
        if (!setNames.equals(activeNames)) {
            activeNames = setNames;
            clearSetObservations();
        }
        active = List.copyOf(runes);
    }

    public static void observeMenus(Minecraft client, StatisticsScope scope) {
        if (client.player == null || scope == null || !StatisticsScope.isModeKey(scope.key())) return;
        DiamondWorldPackets.MINING_LUCK.observe(client, scope, System.currentTimeMillis());
        UUID player = client.player.getUUID();
        BigDecimal observed = null;
        var currentScreen = client.gui.screen();
        if (panelSource != currentScreen) panelSource = null;
        boolean matchesMode = DiamondWorldPackets.matchesRuneMode(scope);
        if (matchesMode) restoreSavedSet(player, scope);
        if (currentScreen instanceof AbstractContainerScreen<?> screen) {
            if (isRuneBag(screen.getTitle().getString())) {
                if (matchesMode) observeEquipment(readEquipment(screen), panelSource == screen);
            } else {
                observed = readTorch(screen, client.player.getInventory());
            }
        }
        observeTorch(player, scope, DiamondWorldPackets.playerLevel(scope), observed);
    }

    static void restoreSavedSet(UUID player, StatisticsScope scope) {
        String profile = player + "/" + scope.key();
        if (!profile.equals(setProfile)) {
            if (setProfile != null) clearSetObservations();
            setProfile = profile;
            savedSet = readSavedSet(ConfigMining.runeSetSnapshot(profile));
            restorePending = true;
        }
        if (!restorePending || activeNames == null) return;
        restorePending = false;
        if (panel == null && savedSet != null && activeNames.equals(savedSet.names())) {
            equipment = savedSet.equipment();
            observePanel(savedSet.baseline(), null);
        }
    }

    private static SavedSet readSavedSet(String json) {
        if (json == null) return null;
        try {
            SavedSet cached = SNAPSHOT_JSON.fromJson(json, SavedSet.class);
            if (cached == null || cached.names() == null || cached.equipment() == null || cached.baseline() == null
                    || cached.equipment().power() == null || cached.equipment().denominators() == null
                    || cached.baseline().chances() == null) return null;
            String power = cached.baseline().power();
            if (power != null && !DISPLAY_POWER.matcher(power).matches()) return null;
            for (var entry : cached.equipment().denominators().entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null
                        || entry.getValue().stream().anyMatch(value -> value == null || value <= 0)) return null;
            }
            for (var entry : cached.baseline().chances().entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null || parseDenominator(entry.getValue()) <= 0) return null;
            }
            return cached;
        } catch (JsonParseException ignored) {
            return null;
        }
    }

    static void observeEquipment(Equipment verified, boolean panelFromSameMenu) {
        if (verified == null) return;
        equipment = verified;
        if (panelFromSameMenu) saveObservedSet();
    }

    private static void saveObservedSet() {
        if (setProfile == null || activeNames == null || panel == null) return;
        Panel baseline = unboostedPanel;
        if (panelPotionQuality != null) baseline = baselineDuringPotion();
        if (baseline == null) return;
        var snapshot = new SavedSet(activeNames, equipment, baseline);
        if (snapshot.equals(savedSet)) return;
        ConfigMining.rememberRuneSet(setProfile, SNAPSHOT_JSON.toJson(snapshot));
        savedSet = snapshot;
        EvoAssistClient.configurator.saveConfig(Config.class);
    }

    private static Panel baselineDuringPotion() {
        var chances = new EnumMap<Kind, String>(Kind.class);
        for (var row : panel.chances().entrySet()) {
            Kind kind = row.getKey();
            String baseline = unboostedPanel == null ? null : unboostedPanel.chances().get(kind);
            if (baseline == null) {
                var base = equipment.denominators().getOrDefault(kind, List.of());
                long count = active.stream().filter(rune -> rune.kind() == kind).count();
                if (count > 0 && base.size() == count) {
                    baseline = formatDenominator(adjustedDenominator(base, 0), row.getValue());
                }
            }
            if (baseline != null) chances.put(kind, baseline);
        }
        if (chances.isEmpty() && !panel.chances().isEmpty()) return null;
        String power = unboostedPanel == null ? formatPower(equipment.power(), null) : unboostedPanel.power();
        return new Panel(chances, power);
    }

    static BigDecimal observeTorch(UUID player, StatisticsScope scope, Integer level, BigDecimal observed) {
        String profile = player + "/" + scope.key();
        if (!profile.equals(torchProfile)) {
            torchProfile = profile;
            torchPower = ConfigMining.torchBonus(profile);
        }
        BigDecimal next = level != null && level < TORCH_REQUIRED_LEVEL ? BigDecimal.ZERO : observed;
        if (next != null && (torchPower == null || next.compareTo(torchPower) != 0)) {
            torchPower = next;
            ConfigMining.rememberTorchBonus(profile, next);
            EvoAssistClient.configurator.saveConfig(Config.class);
        }
        return torchPower;
    }

    private static BigDecimal readTorch(AbstractContainerScreen<?> screen, Inventory inventory) {
        for (var slot : screen.getMenu().slots) {
            if (slot.container == inventory) continue;
            var stack = slot.getItem();
            if (!TORCH_NAME.matcher(normalized(stack.getHoverName().getString())).matches()) continue;
            var lore = stack.get(DataComponents.LORE);
            if (lore == null) continue;
            BigDecimal bonus = readTorchPower(lore.lines().stream().map(line -> line.getString()).toList());
            if (bonus != null && bonus.signum() >= 0) return bonus;
        }
        return null;
    }

    private static Equipment readEquipment(AbstractContainerScreen<?> screen) {
        if (activeNames == null) return null;
        var seen = new ArrayList<String>();
        BigDecimal total = BigDecimal.ZERO;
        var denominators = new EnumMap<Kind, List<Long>>(Kind.class);
        for (var slot : screen.getMenu().slots) {
            if (!EQUIPPED_SLOTS.contains(slot.index)) continue;
            var stack = slot.getItem();
            String name = normalized(stack.getHoverName().getString());
            if (!activeNames.contains(name)) continue;
            var lore = stack.get(DataComponents.LORE);
            if (lore == null) return null;
            seen.add(name);
            for (var row : lore.lines()) {
                String line = normalized(row.getString());
                var bonus = POWER.matcher(line);
                if (bonus.matches()) total = total.add(parsePercent(bonus.group(1)));

                Kind kind = Kind.forLine(line);
                if (kind == null || !kind.matchesName(name)) continue;
                var chance = CHANCE.matcher(line);
                if (!chance.find()) continue;
                long denominator = parseDenominator(chance.group(1));
                if (denominator > 0) denominators.computeIfAbsent(kind, ignored -> new ArrayList<>()).add(denominator);
            }
        }
        seen.sort(String::compareTo);
        return seen.equals(activeNames) ? new Equipment(total, denominators) : null;
    }

    private static long parseDenominator(String value) {
        try {
            return Long.parseLong(value.replace(" ", "").replace(",", "").replace(".", ""));
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    static BigDecimal readTorchPower(List<String> lore) {
        for (String row : lore) {
            String normalized = normalized(row);
            var bonus = TORCH_POWER.matcher(normalized);
            if (bonus.find()) return parsePercent(bonus.group(1));
            bonus = POWER.matcher(normalized);
            if (bonus.matches()) return parsePercent(bonus.group(1));
        }
        return null;
    }

    public static void beginFrame(Object screen, StatisticsScope scope) {
        frame.clear();
        readingBag = scope != null && StatisticsScope.isModeKey(scope.key())
                && screen instanceof AbstractContainerScreen<?> container
                && isRuneBag(container.getTitle().getString()) ? container : null;
    }

    private static boolean isRuneBag(String title) {
        return switch (normalized(title)) {
            case "мешок для рун", "мешок рун", "rune bag", "runes bag", "bag of runes" -> true;
            default -> false;
        };
    }

    public static void observeText(FormattedCharSequence text, int x, int y) {
        if (readingBag == null || frame.size() >= 256) return;
        var line = new StringBuilder();
        text.accept((index, style, codePoint) -> {
            if (line.length() >= 256) return false;
            line.appendCodePoint(codePoint);
            return true;
        });
        frame.add(new DrawnLine(x, y, line.toString()));
    }

    public static void endFrame() {
        if (readingBag == null) return;
        Panel read = readPanel(frame);
        if (read != null) {
            observePanel(read, potionQuality());
            panelSource = readingBag;
        }
        readingBag = null;
        frame.clear();
    }

    static void observePanel(Panel observed, Integer quality) {
        panel = observed;
        panelPotionQuality = quality;
        if (quality == null) unboostedPanel = observed;
    }

    static Panel readPanel(List<DrawnLine> lines) {
        for (var header : lines) {
            String title = normalized(header.text());
            if (!title.equals("статистика сета") && !title.equals("set stats") && !title.equals("set statistics")) continue;
            var chances = new EnumMap<Kind, String>(Kind.class);
            String power = null;
            for (var row : lines) {
                if (Math.abs(row.x() - header.x()) > 3 || row.y() <= header.y() || row.y() - header.y() > 180) continue;
                String line = normalized(row.text());
                var bonus = POWER.matcher(line);
                if (bonus.matches()) {
                    power = bonus.group(1);
                    continue;
                }
                var match = CHANCE.matcher(line);
                if (!match.find()) continue;
                Kind kind = Kind.forLine(line);
                if (kind != null) chances.putIfAbsent(kind, match.group(1).strip());
            }
            return new Panel(Map.copyOf(chances), power);
        }
        return null;
    }

    public static List<Entry> entries() {
        if (active == null) return List.of();
        var groups = new LinkedHashMap<Kind, Map<String, Integer>>();
        for (Rune rune : active) {
            groups.computeIfAbsent(rune.kind(), ignored -> new LinkedHashMap<>()).merge(rune.name(), 1, Integer::sum);
        }
        var entries = new ArrayList<Entry>();
        Integer quality = potionQuality();
        String power = power(quality);
        double powerPercent = power == null ? 0 : parsePercent(power).doubleValue();
        groups.forEach((kind, names) -> {
            String label = runeLabel(names);
            String shown = null;
            if (panel != null) {
                var fallback = Objects.equals(panelPotionQuality, quality) ? panel : unboostedPanel;
                if (fallback != null) shown = fallback.chances().get(kind);
            }
            if (panel != null && panel.chances().containsKey(kind) && equipment != null) {
                List<Long> denominators = equipment.denominators().getOrDefault(kind, List.of());
                int count = names.values().stream().mapToInt(Integer::intValue).sum();
                if (denominators.size() == count) {
                    long adjusted = adjustedDenominator(denominators, powerPercent);
                    if (adjusted > 0) {
                        shown = formatDenominator(adjusted, panel.chances().get(kind));
                    }
                }
            }
            entries.add(new Entry(label, shown));
        });
        return List.copyOf(entries);
    }

    private static String runeLabel(Map<String, Integer> names) {
        var fullNames = new ArrayList<String>();
        var levels = new ArrayList<String>();
        String sharedName = null;
        for (var entry : names.entrySet()) {
            String count = entry.getValue() > 1 ? " ×" + entry.getValue() : "";
            fullNames.add(entry.getKey() + count);
            var match = RUNE_LEVEL.matcher(entry.getKey());
            if (!match.matches()) continue;
            if (sharedName == null) sharedName = match.group(1);
            if (sharedName.equalsIgnoreCase(match.group(1))) levels.add(match.group(2) + count);
        }
        if (levels.size() < 2 || levels.size() != fullNames.size()) return String.join(" + ", fullNames);
        return Texts.tr("evoassist.runes.mixedLevels",
                sharedName + " " + String.join(", ", levels.subList(0, levels.size() - 1)), levels.getLast());
    }

    private static String formatDenominator(long denominator, String source) {
        String formatted = String.format(Locale.ROOT, "%,d", denominator);
        return source.contains(",") ? formatted : formatted.replace(',', ' ');
    }

    static long adjustedDenominator(List<Long> base, double powerPercent) {
        double chance = base.stream().mapToDouble(denominator -> 1.0 / denominator).sum();
        double adjusted = chance * (1 + powerPercent / 100);
        return adjusted > 0 ? (long) Math.ceil(1 / adjusted) : 0;
    }

    public static boolean hasActiveList() { return active != null; }
    public static boolean hasPanel() { return panel != null; }
    public static boolean hasChances() { return panel != null && !panel.chances().isEmpty(); }

    public static boolean needsPotionBonus() {
        return DiamondWorldPackets.MINING_LUCK.bonus(potionQuality()) == null;
    }

    private static Integer potionQuality() {
        return DiamondWorldPackets.MINING_LUCK.quality(System.currentTimeMillis());
    }

    public static String power() { return power(potionQuality()); }

    private static String power(Integer quality) {
        if (panel == null) return null;
        BigDecimal equipped = equipment == null ? null : equipment.power();
        BigDecimal potion = DiamondWorldPackets.MINING_LUCK.bonus(quality);
        return powerWithPotion(panel.power(), unboostedPanel == null ? null : unboostedPanel.power(),
                panelPotionQuality != null, Objects.equals(panelPotionQuality, quality),
                equipped, torchPower, potion);
    }

    static String powerWithPotion(String shown, String unboosted, boolean capturedWithPotion, boolean sameEffect,
                                  BigDecimal equipped, BigDecimal torch, BigDecimal potion) {
        BigDecimal activeBonus = potion == null ? BigDecimal.ZERO : potion;
        if (equipped != null && torch != null) {
            BigDecimal total = equipped.add(torch).add(activeBonus);
            return total.signum() == 0 && shown == null ? null : formatPower(total, shown);
        }
        if (!capturedWithPotion) {
            if (activeBonus.signum() == 0) return shown;
            BigDecimal base = shown == null ? BigDecimal.ZERO : parsePercent(shown);
            return formatPower(base.add(activeBonus), shown);
        }
        if (equipped != null) {
            // When a panel was read during the effect, use a clean baseline or the item bonuses.
            BigDecimal base = unboosted == null ? equipped : parsePercent(unboosted);
            return formatPower(base.add(activeBonus), shown);
        }
        if (sameEffect) return shown;
        return unboosted;
    }

    private static String formatPower(BigDecimal total, String source) {
        String value = total.stripTrailingZeros().toPlainString();
        if (source != null && source.contains(",")) value = value.replace('.', ',');
        return (total.signum() > 0 ? "+" : "") + value + "%";
    }

    private static BigDecimal parsePercent(String value) {
        return new BigDecimal(value.substring(0, value.length() - 1).replace(',', '.'));
    }

    public static void clear() {
        torchPower = null;
        torchProfile = null;
        active = null;
        activeNames = null;
        setProfile = null;
        savedSet = null;
        clearSetObservations();
        readingBag = null;
        frame.clear();
    }

    private static void clearSetObservations() {
        equipment = null;
        panel = null;
        unboostedPanel = null;
        panelPotionQuality = null;
        panelSource = null;
        restorePending = true;
    }

    private static String clean(String text) {
        return SPACE.matcher(FORMAT.matcher(text).replaceAll("")).replaceAll(" ").strip();
    }

    static String normalized(String text) {
        return clean(text).toLowerCase(Locale.ROOT).replace('ё', 'е');
    }
}
