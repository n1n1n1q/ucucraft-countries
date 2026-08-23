package com.ucucraft.countries.gui;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class Icons {

    /** Set from gui.yml on load; menu icons never fight for it, so a shared default is enough. */
    private static boolean hideAttributes = true;

    private Icons() {
    }

    public static void setHideAttributes(boolean hide) {
        hideAttributes = hide;
    }

    public static Builder of(Material material) {
        return new Builder(material);
    }

    public static Component mini(String text) {
        return MiniMessage.miniMessage().deserialize(text).decoration(TextDecoration.ITALIC, false);
    }

    public static final class Builder {

        private final ItemStack stack;
        private final List<Component> lore = new ArrayList<>();
        private Component name;
        private OfflinePlayer owner;
        private boolean glow;
        private boolean attributes = !hideAttributes;

        private Builder(Material material) {
            this.stack = new ItemStack(material);
        }

        public Builder amount(int amount) {
            stack.setAmount(Math.max(1, Math.min(stack.getMaxStackSize(), amount)));
            return this;
        }

        public Builder name(Component component) {
            this.name = component;
            return this;
        }

        public Builder name(String miniMessage) {
            return name(mini(miniMessage));
        }

        public Builder lore(List<Component> lines) {
            lore.addAll(lines);
            return this;
        }

        public Builder owner(OfflinePlayer player) {
            this.owner = player;
            return this;
        }

        public Builder glow(boolean glow) {
            this.glow = glow;
            return this;
        }

        /** Opt back in to the vanilla attribute block for an icon that should show its stats. */
        public Builder attributes(boolean show) {
            this.attributes = show;
            return this;
        }

        public ItemStack build() {
            ItemMeta meta = stack.getItemMeta();
            if (meta != null) {
                if (name != null) {
                    meta.displayName(name.decoration(TextDecoration.ITALIC, false));
                }
                if (!lore.isEmpty()) {
                    meta.lore(lore);
                }
                if (glow) {
                    meta.setEnchantmentGlintOverride(true);
                }
                if (!attributes) {
                    meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
                }
                if (owner != null && meta instanceof SkullMeta skull) {
                    skull.setOwningPlayer(owner);
                }
                stack.setItemMeta(meta);
            }
            return stack;
        }
    }
}
