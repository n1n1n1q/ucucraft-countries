package com.ucucraft.countries.vault;

import java.util.Locale;
import org.bukkit.Material;
import java.util.EnumMap;
import java.util.Map;

/** Nine units equal one ingot or gem, including the corresponding raw materials and ore blocks. */
public record Reserve(String family, int units) {
    private static final Map<Material, Reserve> MATERIALS = new EnumMap<>(Material.class);
    static {
        for (String family : new String[]{"copper", "iron", "gold", "diamond"}) {
            String metal = family.toUpperCase(Locale.ROOT);
            for (String name : new String[]{metal + "_INGOT", "RAW_" + metal, metal + "_ORE", "DEEPSLATE_" + metal + "_ORE"})
                register(name, family, 9);
            register(metal + "_NUGGET", family, 1);
            register(metal + "_BLOCK", family, 81);
            register("RAW_" + metal + "_BLOCK", family, 81);
        }
        register("DIAMOND", "diamond", 9);
        register("NETHER_GOLD_ORE", "gold", 9);
    }

    private static void register(String name, String family, int units) {
        Material material = Material.getMaterial(name);
        if (material != null) MATERIALS.put(material, new Reserve(family, units));
    }

    public static Reserve of(Material material) { return MATERIALS.get(material); }

    public int space(CountryVault vault, int limit, int requested) {
        if (limit < 0) return requested;
        long remaining = (long) limit * 9;
        for (var stack : vault.raw()) {
            if (stack == null) continue;
            Reserve other = of(stack.getType());
            if (other != null && family.equals(other.family)) remaining -= (long) other.units * stack.getAmount();
        }
        return (int) Math.clamp(remaining / units, 0, requested);
    }
}
