package com.ucucraft.ui.paper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import com.ucucraft.ui.core.IconRef;

/**
 * Turns icon keys into items. A ref with an ItemStack handle draws that item. Otherwise the key
 * names it: "minecraft:barrel" (any item id), "head:&lt;uuid or name&gt;" for a player's face, or
 * "model:&lt;namespace:id&gt;" for a resource-pack item model on paper. Unknown keys draw a barrier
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
        Material material = Material.matchMaterial(key);
        if (material == null || !material.isItem() || material.isAir()) {
            return ItemStack.of(Material.BARRIER);
        }
        return ItemStack.of(material);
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
