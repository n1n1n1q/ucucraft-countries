package com.ucucraft.countries.gui;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;

public final class MenuListener implements Listener {

    private final MenuRegistry menus;

    public MenuListener(MenuRegistry menus) {
        this.menus = menus;
    }

    private Menu menuOf(Inventory inventory) {
        return inventory != null && inventory.getHolder() instanceof Menu menu ? menu : null;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        Menu menu = menuOf(top);
        if (menu == null || !(event.getWhoClicked() instanceof Player)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() == top) {
            menu.click(event.getSlot(), event.getClick());
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (menuOf(event.getView().getTopInventory()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (menuOf(event.getInventory()) != null && event.getPlayer() instanceof Player player) {
            menus.untrack(player);
        }
    }
}
