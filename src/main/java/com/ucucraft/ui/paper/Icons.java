package com.ucucraft.ui.paper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.block.banner.Pattern;
import org.bukkit.block.banner.PatternType;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BannerMeta;
import org.bukkit.inventory.meta.SkullMeta;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;

import com.ucucraft.ui.core.IconRef;

/**
 * Turns icon keys into items. A ref with an ItemStack handle draws that item. Otherwise the key
 * names it: "minecraft:barrel" (any item id), "head:&lt;uuid or name&gt;" for a player's face, or
 * "model:&lt;namespace:id&gt;" for a resource-pack item model on paper, or
 * "banner:&lt;base dye&gt;;&lt;pattern&gt;-&lt;dye&gt;;..." for a patterned banner. Unknown keys draw a barrier
 * so they show up in testing instead of leaving a hole.
 */
public final class Icons {

    private static final int CACHE = 512;

    private final Map<String, ItemStack> cache = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ItemStack> eldest) {
            return size() > CACHE;
        }
    };

    /** The item to show; callers must not change it. */
    public ItemStack resolve(IconRef icon) {
        if (icon.handle() instanceof ItemStack stack) {
            return stack;
        }
        return cache.computeIfAbsent(icon.key(), Icons::create);
    }

    public void clear() {
        cache.clear();
    }

    static ItemStack create(String key) {
        if (key.startsWith("head:")) {
            return head(key.substring(5));
        }
        if (key.startsWith("model:")) {
            NamespacedKey model = NamespacedKey.fromString(key.substring(6));
            ItemStack paper = ItemStack.of(Material.PAPER);
            if (model != null) {
                paper.editMeta(meta -> meta.setItemModel(model));
            }
            return paper;
        }
        if (key.startsWith("banner:")) {
            ItemStack banner = banner(key.substring(7));
            return banner != null ? banner : ItemStack.of(Material.BARRIER);
        }
        Material material = Material.matchMaterial(key);
        if (material == null || !material.isItem() || material.isAir()) {
            return ItemStack.of(Material.BARRIER);
        }
        return ItemStack.of(material);
    }

    /**
     * A banner from "base;pattern-dye;pattern-dye", e.g. "white;stripe_top-red;border-black".
     * Dyes are DyeColor names in any case, patterns are banner pattern ids. Null when any part is
     * unknown.
     */
    public static ItemStack banner(String spec) {
        String[] parts = spec.split(";");
        Material material = Material.matchMaterial(parts[0] + "_banner");
        if (material == null || !Tag.ITEMS_BANNERS.isTagged(material)) {
            return null;
        }
        List<Pattern> patterns = new ArrayList<>();
        var registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.BANNER_PATTERN);
        for (int i = 1; i < parts.length; i++) {
            int dash = parts[i].lastIndexOf('-');
            if (dash <= 0) {
                return null;
            }
            NamespacedKey id = NamespacedKey.fromString(parts[i].substring(0, dash).toLowerCase(Locale.ROOT));
            PatternType type = id == null ? null : registry.get(id);
            DyeColor dye = dye(parts[i].substring(dash + 1));
            if (type == null || dye == null) {
                return null;
            }
            patterns.add(new Pattern(dye, type));
        }
        ItemStack banner = ItemStack.of(material);
        banner.editMeta(BannerMeta.class, meta -> meta.setPatterns(patterns));
        return banner;
    }

    public static DyeColor dye(String name) {
        try {
            return DyeColor.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static ItemStack head(String owner) {
        ItemStack head = ItemStack.of(Material.PLAYER_HEAD);
        UUID id = parseUuid(owner);
        head.editMeta(SkullMeta.class, meta -> {
            if (id != null) {
                meta.setOwningPlayer(Bukkit.getOfflinePlayer(id));
            } else {
                var online = Bukkit.getPlayerExact(owner);
                meta.setPlayerProfile(online != null ? online.getPlayerProfile() : Bukkit.createProfile(owner));
            }
        });
        return head;
    }

    private static UUID parseUuid(String text) {
        try {
            return text.length() == 36 ? UUID.fromString(text) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
