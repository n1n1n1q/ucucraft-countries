package com.ucucraft.countries.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;

/** Paginated list screen; every browsable menu is one of these with its own icon and click. */
public abstract class ListMenu<T> extends Menu {

    public interface Icon<T> {
        ItemStack build(T value);
    }

    public interface Click<T> {
        void run(T value, ClickType type);
    }

    private int page;

    protected ListMenu(Services services, Player viewer, Menu parent) {
        super(services, viewer, parent);
    }

    protected abstract List<T> values();

    protected abstract ItemStack icon(T value);

    protected abstract void click(T value, ClickType type);

    /** Lambda form for lists that need no state of their own. */
    public static <T> ListMenu<T> of(Services services, Player viewer, Menu parent, String id,
                                     Supplier<List<T>> source, Icon<T> icon, Click<T> click) {
        return new ListMenu<T>(services, viewer, parent) {
            @Override
            protected String id() {
                return id;
            }

            @Override
            protected List<T> values() {
                return source.get();
            }

            @Override
            protected ItemStack icon(T value) {
                return icon.build(value);
            }

            @Override
            protected void click(T value, ClickType type) {
                click.run(value, type);
            }
        };
    }

    protected List<Integer> contentSlots() {
        List<Integer> slots = new ArrayList<>();
        for (int slot = 0; slot < rows() * 9 - 9; slot++) {
            slots.add(slot);
        }
        return layout().slots("content-slots", slots);
    }

    /** Extra buttons on the navigation row. */
    protected void decorate() {
    }

    protected int page() {
        return page;
    }

    private int pages(int size) {
        int perPage = Math.max(1, contentSlots().size());
        return Math.max(1, (size + perPage - 1) / perPage);
    }

    @Override
    protected String[] titlePlaceholders() {
        return new String[]{
                "page", String.valueOf(page + 1),
                "pages", String.valueOf(pages(values().size()))
        };
    }

    @Override
    protected void build() {
        List<T> values = values();
        List<Integer> slots = contentSlots();
        int pages = pages(values.size());
        page = Math.max(0, Math.min(page, pages - 1));

        int from = page * slots.size();
        for (int i = 0; i < slots.size() && from + i < values.size(); i++) {
            T value = values.get(from + i);
            set(slots.get(i), icon(value), type -> click(value, type));
        }

        int navRow = rows() * 9 - 9;
        if (page > 0) {
            set(navSlot("previous", navRow, 0), Icons.of(gui().navMaterial("previous", Material.ARROW))
                    .name(lang().component("item-previous-name")).build(), () -> turn(-1));
        }
        if (page < pages - 1) {
            set(navSlot("next", navRow, 8), Icons.of(gui().navMaterial("next", Material.ARROW))
                    .name(lang().component("item-next-name")).build(), () -> turn(1));
        }
        set(navSlot("page", navRow, 4), Icons.of(gui().navMaterial("page", Material.PAPER))
                .name(lang().component("item-page-name",
                        "page", String.valueOf(page + 1), "pages", String.valueOf(pages)))
                .build());
        backButton(navSlot("back", navRow, 3));
        decorate();
    }

    /** Bottom-row slot: the menu may pin it absolutely, otherwise it is a shared column. */
    protected int navSlot(String key, int navRow, int column) {
        return layout().slot(key, navRow + gui().navColumn(key, column));
    }

    private void turn(int delta) {
        page += delta;
        openLater();
    }
}
