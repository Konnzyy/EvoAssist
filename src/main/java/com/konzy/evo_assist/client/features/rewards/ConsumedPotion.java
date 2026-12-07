package com.konzy.evo_assist.client.features.rewards;

import java.util.Locale;
import java.util.regex.Pattern;

public enum ConsumedPotion {
    // Display order: left column, then right column.
    FISHING("fishing", "клёва"),
    LUCK("luck", "удачи"),
    MINING("mining", "добычи"),
    HERBALISM("herbalism", "травничества"),
    STABILITY("stability", "стабильности"),
    CONCENTRATION("concentration", "концентрации"),
    HUNTER("hunter", "охотника"),
    MASTERY("mastery", "мастерства"),
    BLOODSUCKER("bloodsucker", "кровопийцы"),
    MOTIVATION("motivation", "мотивации"),
    MINER_LUCK("miner_luck", "шахтёрской удачи"),
    HALLUCINOGENIC("hallucinogenic", "галлюциногенное"),
    ENCHANTER("enchanter", "чародея"),
    JUBILATION("jubilation", "ликования"),
    FREEZING("freezing", "оледенения"),
    RESONANCE("resonance", "резонанса");

    private static final Pattern DRINK = Pattern.compile("^вы выпили (.+?)\\s+\\(/effects\\)$");

    private final String id;
    private final String serverName;

    ConsumedPotion(String id, String name) {
        this.id = id;
        this.serverName = id.equals("hallucinogenic") ? name + " зелье" : "зелье " + name.replace('ё', 'е');
    }

    public String id() { return id; }

    static ConsumedPotion parse(String raw) {
        String line = raw.replaceAll("§.", "").replace('\u00a0', ' ').replace('\u202f', ' ')
                .strip().toLowerCase(Locale.ROOT).replace('ё', 'е');
        var match = DRINK.matcher(line);
        if (!match.matches()) return null;
        String name = match.group(1).strip();
        for (var potion : values()) {
            if (name.equals(potion.serverName)) return potion;
        }
        return null;
    }
}
