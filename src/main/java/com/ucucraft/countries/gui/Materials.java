package com.ucucraft.countries.gui;

import org.bukkit.Material;

public final class Materials {

    private Materials() {
    }

    public static Material of(String name, Material fallback) {
        if (name == null || name.isBlank()) {
            return fallback;
        }
        Material material = Material.matchMaterial(name);
        return material != null ? material : fallback;
    }

    /** Configured material, else one guessed from the id, else the fallback. */
    public static Material icon(String configured, String id, Material fallback) {
        Material material = of(configured, null);
        return material != null ? material : guess(id, fallback);
    }

    /** "copper-age" -> COPPER_INGOT, "diamond-age" -> DIAMOND, "stone-age" -> STONE. */
    public static Material guess(String id, Material fallback) {
        if (id == null || id.isBlank()) {
            return fallback;
        }
        String base = id.toLowerCase().replace('-', '_');
        for (String suffix : new String[]{"_age", "_era", "_tier"}) {
            if (base.endsWith(suffix)) {
                base = base.substring(0, base.length() - suffix.length());
                break;
            }
        }
        for (String candidate : new String[]{base, base + "_ingot", base + "_block"}) {
            Material material = Material.matchMaterial(candidate);
            if (material != null && material.isItem()) {
                return material;
            }
        }
        return fallback;
    }
}
