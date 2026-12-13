package com.ucucraft.countries.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import com.ucucraft.countries.Services;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;

/** Items and texts for the chest screens (the treasury); floating menus live in menu.screen. */
final class Ui {

    private final Services services;

    Ui(Services services) {
        this.services = services;
    }

    /** Menu text from the language file. */
    Component t(String key, String... placeholders) {
        return services.messages.component(key, placeholders);
    }

    static String name(UUID id) {
        return LiveMenuData.name(id);
    }

    static ItemStack item(Material material, Component name, List<Component> lore) {
        return describe(ItemStack.of(material), name, lore);
    }

    /** A copy of the item with this name and upright lore, and no vanilla tooltip lines. */
    static ItemStack describe(ItemStack item, Component name, List<Component> lore) {
        ItemStack copy = item.clone();
        copy.editMeta(meta -> {
            // Heads and renamed banners ignore the item name, so the custom name carries it too.
            meta.itemName(name);
            meta.customName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(plain(lore));
            meta.addItemFlags(ItemFlag.values());
        });
        return copy;
    }

    static ItemStack filler(Material material) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(meta -> meta.setHideTooltip(true));
        return item;
    }

    static ItemStack headItem(UUID id) {
        ItemStack item = ItemStack.of(Material.PLAYER_HEAD);
        OfflinePlayer player = Bukkit.getOfflinePlayer(id);
        item.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(player));
        return item;
    }

    /** Lore lines start italic by default; menus want them upright. */
    private static List<Component> plain(List<Component> lore) {
        List<Component> result = new ArrayList<>();
        for (Component line : lore) {
            result.add(line.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        return result;
    }
}
