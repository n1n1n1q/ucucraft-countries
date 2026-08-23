package com.ucucraft.countries.gui;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.config.Messages;
import com.ucucraft.countries.model.Country;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.sound.Sound;
import net.kyori.adventure.text.Component;

/**
 * Base of every inventory screen. Subclasses declare their id, size and contents;
 * clicks are bound to slots while building, so there is no slot arithmetic twice.
 */
public abstract class Menu implements InventoryHolder {

    protected final Services services;
    protected final Player viewer;
    protected final Menu parent;

    private final Map<Integer, Consumer<ClickType>> actions = new HashMap<>();
    private Inventory inventory;

    protected Menu(Services services, Player viewer, Menu parent) {
        this.services = services;
        this.viewer = viewer;
        this.parent = parent;
    }

    protected abstract String id();

    protected abstract void build();

    protected int rows() {
        return layout().rows(6);
    }

    protected String titleKey() {
        return layout().title("menu-" + id() + "-title");
    }

    protected String[] titlePlaceholders() {
        return new String[0];
    }

    protected Component title() {
        return lang().component(titleKey(), titlePlaceholders());
    }

    protected boolean fillEmpty() {
        return true;
    }

    /** Live menus are redrawn by the refresh task while they are open. */
    public boolean live() {
        return false;
    }

    public Layout layout() {
        return gui().layout(id());
    }

    protected GuiConfig gui() {
        return services.guiConfig;
    }

    protected Messages lang() {
        return services.guiMessages;
    }

    protected MenuRegistry menus() {
        return services.gui();
    }

    protected Actions actions() {
        return menus().actions();
    }

    protected Lore lore() {
        return new Lore(lang());
    }

    protected Country country() {
        return services.countries.getByPlayer(viewer.getUniqueId());
    }

    public final void open() {
        inventory = Bukkit.createInventory(this, rows() * 9, title());
        render();
        viewer.openInventory(inventory);
        menus().track(viewer, this);
    }

    /** Reopens next tick; required when opening from inside a click event. */
    public final void openLater() {
        Bukkit.getScheduler().runTask(services.plugin, this::open);
    }

    public final void render() {
        actions.clear();
        inventory.clear();
        build();
        if (fillEmpty() && gui().fillerEnabled()) {
            ItemStack filler = Icons.of(gui().filler()).name(Component.empty()).build();
            for (int slot = 0; slot < inventory.getSize(); slot++) {
                if (inventory.getItem(slot) == null) {
                    inventory.setItem(slot, filler);
                }
            }
        }
    }

    public final void refresh() {
        if (inventory != null) {
            render();
        }
    }

    public final void click(int slot, ClickType type) {
        Consumer<ClickType> action = actions.get(slot);
        if (action == null) {
            return;
        }
        sound("click");
        action.accept(type);
    }

    protected void set(int slot, ItemStack item) {
        set(slot, item, (Consumer<ClickType>) null);
    }

    protected void set(int slot, ItemStack item, Runnable action) {
        set(slot, item, action == null ? null : type -> action.run());
    }

    protected void set(int slot, ItemStack item, Consumer<ClickType> action) {
        if (slot < 0 || slot >= inventory.getSize()) {
            return;
        }
        inventory.setItem(slot, item);
        if (action != null) {
            actions.put(slot, action);
        }
    }

    protected void backButton(int slot) {
        if (!gui().backButton() || parent == null) {
            set(slot, Icons.of(gui().navMaterial("close", Material.BARRIER))
                    .name(lang().component("item-close-name")).build(), this::close);
            return;
        }
        set(slot, Icons.of(gui().navMaterial("back", Material.ARROW))
                .name(lang().component("item-back-name")).build(), this::back);
    }

    protected void closeButton(int slot) {
        set(slot, Icons.of(gui().navMaterial("close", Material.BARRIER))
                .name(lang().component("item-close-name")).build(), this::close);
    }

    protected void back() {
        if (parent != null) {
            parent.openLater();
        } else {
            close();
        }
    }

    protected void close() {
        Bukkit.getScheduler().runTask(services.plugin, () -> viewer.closeInventory());
    }

    protected void sound(String key) {
        String name = gui().sound(key);
        if (name == null || name.isBlank()) {
            return;
        }
        try {
            viewer.playSound(Sound.sound(Key.key(name), Sound.Source.MASTER,
                    gui().soundVolume(), gui().soundPitch()));
        } catch (IllegalArgumentException ignored) {
            // A bad sound key must not break the menu.
        }
    }

    /** Runs an action, then redraws so the screen shows the new state. */
    protected void act(Runnable action) {
        action.run();
        refresh();
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
