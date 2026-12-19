package com.ucucraft.countries.era;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * One line of an era's {@code unlocks}: a vanilla item, a family of them ({@code "*COPPER_LANTERN"})
 * or a UCUCraft Items custom item ({@code item:rose_gold_ingot}). The menus show one entry per line.
 *
 * @param entry     the line as written
 * @param materials every vanilla item it gates; empty for a custom item
 * @param shown     the item the menus draw: the material itself, a family's shortest member, or for a
 *                  custom item null
 * @param customId  the custom item id, or null for vanilla entries
 */
public record Unlock(String entry, List<Material> materials, Material shown, String customId) {

    /** The tag UCUCraft Items stores its ids under. */
    public static final NamespacedKey ITEM_ID = new NamespacedKey("ucucraftitems", "item_id");

    public boolean family() {
        return materials.size() > 1;
    }

    /** The custom id of the stack, or null for vanilla items and other plugins' items. */
    public static String customId(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        return stack.getItemMeta().getPersistentDataContainer().get(ITEM_ID, PersistentDataType.STRING);
    }

    /**
     * Reads one {@code unlocks} line. Returns null and reports to {@code warn} when nothing matches.
     *
     * @param all the materials to match families against; legacy ones are skipped
     */
    public static Unlock parse(String raw, Collection<Material> all, Consumer<String> warn) {
        String entry = raw.trim();
        if (entry.regionMatches(true, 0, "item:", 0, 5)) {
            String id = entry.substring(5).trim().toLowerCase(Locale.ROOT);
            if (id.isEmpty()) {
                warn.accept("Empty custom item id in eras.yml unlocks");
                return null;
            }
            return new Unlock(entry, List.of(), null, id);
        }
        if (entry.contains("*")) {
            Pattern pattern = Pattern.compile(entry.toUpperCase(Locale.ROOT).replace("*", ".*"));
            List<Material> matched = new ArrayList<>();
            for (Material material : all) {
                if (!material.name().startsWith("LEGACY_") && pattern.matcher(material.name()).matches()) {
                    matched.add(material);
                }
            }
            if (matched.isEmpty()) {
                warn.accept("Nothing matches '" + entry + "' in eras.yml unlocks");
                return null;
            }
            Material shown = matched.stream()
                    .min((a, b) -> a.name().length() != b.name().length()
                            ? Integer.compare(a.name().length(), b.name().length()) : a.name().compareTo(b.name()))
                    .orElseThrow();
            return new Unlock(entry, List.copyOf(matched), shown, null);
        }
        Material material = Material.matchMaterial(entry);
        if (material == null) {
            warn.accept("Unknown material '" + entry + "' in eras.yml unlocks");
            return null;
        }
        return new Unlock(entry, List.of(material), material, null);
    }
}
