package com.ucucraft.countries.menu;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import net.kyori.adventure.text.Component;

/** A chest screen whose slots are buttons. Items can never be taken out of it by hand. */
final class ChestMenu implements InventoryHolder {

    /** Takes down any other menu (an MC GUI page) before a chest opens; true if one was up. */
    static java.util.function.Predicate<Player> beforeOpen = player -> false;
    private static Plugin owner;

    private final String kind;
    private final Inventory inventory;
    private final Map<Integer, BiConsumer<Player, ClickType>> actions = new HashMap<>();
    /** Shift-click on a slot of the viewer's own inventory; the int is the player-inventory slot. */
    private BiConsumer<Player, Integer> ownShiftClick;
    /** Rebuilds this screen for its viewer, so others watching the same data can be refreshed. */
    private Consumer<Player> redraw;

    ChestMenu(String kind, int rows, Component title) {
        this.kind = kind;
        this.inventory = Bukkit.createInventory(this, rows * 9, title);
    }

    /** The open screen of this kind and size, emptied for redrawing, or a fresh one. */
    static ChestMenu reuse(Player player, String kind, int rows, Component title) {
        if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof ChestMenu open
                && open.kind.equals(kind) && open.inventory.getSize() == rows * 9) {
            open.inventory.clear();
            open.actions.clear();
            open.ownShiftClick = null;
            open.redraw = null;
            return open;
        }
        return new ChestMenu(kind, rows, title);
    }

    /** Redraws the screen of everyone else looking at a screen of this kind right now. */
    static void redrawOthers(String kind, Player except) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player != except && player.getOpenInventory().getTopInventory().getHolder(false) instanceof ChestMenu open
                    && open.kind.equals(kind) && open.redraw != null) {
                open.redraw.accept(player);
            }
        }
    }

    void set(int slot, ItemStack item, Consumer<Player> action) {
        if (action == null) {
            label(slot, item);
        } else {
            onClick(slot, item, (player, click) -> action.accept(player));
        }
    }

    /** An item that does nothing when clicked. */
    void label(int slot, ItemStack item) {
        inventory.setItem(slot, item);
        actions.remove(slot);
    }

    /** A button that also sees which click was used (left, right, shift). */
    void onClick(int slot, ItemStack item, BiConsumer<Player, ClickType> action) {
        inventory.setItem(slot, item);
        actions.put(slot, action);
    }

    void onOwnShiftClick(BiConsumer<Player, Integer> action) {
        this.ownShiftClick = action;
    }

    void redraw(Consumer<Player> redraw) {
        this.redraw = redraw;
    }

    void fill(ItemStack item) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            if (inventory.getItem(slot) == null) {
                inventory.setItem(slot, item);
            }
        }
    }

    int size() {
        return inventory.getSize();
    }

    void open(Player player) {
        if (player.getOpenInventory().getTopInventory() == inventory) {
            return;
        }
        player.closeDialog();
        if (beforeOpen.test(player) && owner != null) {
            // The page's view gives the player back their place first; the chest follows a tick later.
            Bukkit.getScheduler().runTask(owner, () -> {
                if (player.isOnline()) {
                    player.openInventory(inventory);
                }
            });
            return;
        }
        player.openInventory(inventory);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    static final class Clicks implements Listener {

        private final Plugin plugin;

        Clicks(Plugin plugin) {
            this.plugin = plugin;
            owner = plugin;
        }

        @EventHandler(ignoreCancelled = true)
        public void onClick(InventoryClickEvent event) {
            if (!(event.getView().getTopInventory().getHolder(false) instanceof ChestMenu menu)) {
                return;
            }
            event.setCancelled(true);
            if (!(event.getWhoClicked() instanceof Player player)) {
                return;
            }
            ClickType click = event.getClick();
            if (event.getClickedInventory() == menu.inventory) {
                BiConsumer<Player, ClickType> action = menu.actions.get(event.getRawSlot());
                if (action != null && plain(click)) {
                    // Opening the next screen from inside the click event confuses the client.
                    Bukkit.getScheduler().runTask(plugin, () -> action.accept(player, click));
                }
            } else if (event.getClickedInventory() == event.getView().getBottomInventory()
                    && click.isShiftClick() && menu.ownShiftClick != null) {
                int slot = event.getSlot();
                BiConsumer<Player, Integer> action = menu.ownShiftClick;
                Bukkit.getScheduler().runTask(plugin, () -> action.accept(player, slot));
            }
        }

        private static boolean plain(ClickType click) {
            return click == ClickType.LEFT || click == ClickType.RIGHT
                    || click == ClickType.SHIFT_LEFT || click == ClickType.SHIFT_RIGHT;
        }

        @EventHandler(ignoreCancelled = true)
        public void onDrag(InventoryDragEvent event) {
            if (event.getView().getTopInventory().getHolder(false) instanceof ChestMenu) {
                event.setCancelled(true);
            }
        }
    }
}
