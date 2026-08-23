package com.ucucraft.countries.era;

import java.util.Map;

/** Quality gradient of an era: axis name to multiplier against vanilla. */
public record EraDebuffs(Map<String, Double> values) {

    public static final String MINING_SPEED = "mining-speed";
    public static final String WEAPON_POWER = "weapon-power";
    public static final String BOW_SPEED = "bow-speed";
    public static final String BOW_POWER = "bow-power";
    public static final String FISHING_SPEED = "fishing-speed";
    public static final String FISHING_YIELD = "fishing-yield";
    public static final String HOE_SPEED = "hoe-speed";
    public static final String TOOL_WEAR = "tool-wear";

    public static final EraDebuffs NONE = new EraDebuffs(Map.of());

    /** Multiplier for the axis; 1.00 (vanilla) when the era does not touch it. */
    public double of(String axis) {
        return values.getOrDefault(axis, 1.0);
    }

    public boolean touches(String axis) {
        return values.containsKey(axis);
    }
}
