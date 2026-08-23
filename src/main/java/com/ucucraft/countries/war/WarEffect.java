package com.ucucraft.countries.war;

import java.util.List;

import org.bukkit.potion.PotionEffectType;

/** Win or loss consequences read from war.yml. */
public record WarEffect(long durationSeconds, boolean disablePathBuffs, int claimLimitDelta,
                        List<TimedPotion> potionEffects) {

    public static final WarEffect NONE = new WarEffect(0, false, 0, List.of());

    public record TimedPotion(PotionEffectType type, int amplifier) {
    }
}
