package com.konzy.evo_assist.client.features.mine;

import java.util.Locale;

public enum IncomeSource {
    BLOCKS, BARRELS, RUNES, BOMBS, PETS, WANDS, MULTITOOL;

    public String key() { return name().toLowerCase(Locale.ROOT); }
}
