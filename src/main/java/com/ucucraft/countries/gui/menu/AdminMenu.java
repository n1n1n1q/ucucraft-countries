package com.ucucraft.countries.gui.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.ConfirmMenu;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.Layout;
import com.ucucraft.countries.gui.Menu;

/** Admin hub; every button runs the matching /countryadmin action. */
public final class AdminMenu extends Menu {

    public AdminMenu(Services services, Player viewer, Menu parent) {
        super(services, viewer, parent);
    }

    @Override
    protected String id() {
        return "admin";
    }

    @Override
    protected void build() {
        Layout layout = layout();

        set(layout.slot("countries", 11), Icons.of(layout.material("countries", Material.BOOK))
                .name(lang().component("item-admin-countries-name"))
                .lore(lore().add("item-admin-countries-lore",
                        "total", String.valueOf(services.countries.allSorted().size())).build())
                .build(), () -> countries().openLater());

        set(layout.slot("eras", 13), Icons.of(layout.material("eras", Material.CLOCK))
                .name(lang().component("item-admin-eras-name"))
                .lore(lore().add("item-admin-eras-lore").build())
                .build(), () -> new EraListMenu(services, viewer, this).openLater());

        set(layout.slot("paths", 15), Icons.of(layout.material("paths", Material.COMPASS))
                .name(lang().component("item-admin-paths-name"))
                .lore(lore().add("item-admin-paths-lore").build())
                .build(), () -> new PathListMenu(services, viewer, this).openLater());

        set(layout.slot("reload", 31), Icons.of(layout.material("reload", Material.COMMAND_BLOCK))
                .name(lang().component("item-admin-reload-name"))
                .lore(lore().add("item-admin-reload-lore").build())
                .build(), () -> new ConfirmMenu(services, viewer, this,
                        Icons.of(Material.COMMAND_BLOCK)
                                .name(lang().component("item-admin-reload-name")).build(),
                        "confirm-reload",
                        () -> viewer.performCommand("countryadmin reload")).openLater());

        closeButton(layout.slot("close", 49));
    }

    private CountryListMenu countries() {
        CountryListMenu[] holder = new CountryListMenu[1];
        holder[0] = new CountryListMenu(services, viewer, this, "menu-admin-countries-title",
                services.countries::allSorted,
                country -> new AdminCountryMenu(services, viewer, holder[0], country).openLater(), true);
        return holder[0];
    }
}
