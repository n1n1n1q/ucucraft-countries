package com.ucucraft.countries.gui;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiFunction;

import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.menu.AbilitiesMenu;
import com.ucucraft.countries.gui.menu.AdminMenu;
import com.ucucraft.countries.gui.menu.CountryListMenu;
import com.ucucraft.countries.gui.menu.DiplomacyMenu;
import com.ucucraft.countries.gui.menu.EraListMenu;
import com.ucucraft.countries.gui.menu.EraMenu;
import com.ucucraft.countries.gui.menu.InfoMenu;
import com.ucucraft.countries.gui.menu.InvitePickerMenu;
import com.ucucraft.countries.gui.menu.InvitesMenu;
import com.ucucraft.countries.gui.menu.LandMapMenu;
import com.ucucraft.countries.gui.menu.LandMenu;
import com.ucucraft.countries.gui.menu.MainMenu;
import com.ucucraft.countries.gui.menu.MembersMenu;
import com.ucucraft.countries.gui.menu.PathListMenu;
import com.ucucraft.countries.gui.menu.PathMenu;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.vault.VaultListener;

/** Opens menus by id and keeps track of what is on screen so live menus can be redrawn. */
public final class MenuRegistry {

    public static final String PERMISSION = "countries.gui";
    public static final String ADMIN_PERMISSION = "countries.gui.admin";

    private final Services services;
    private final Actions actions;
    private final TextInput input;
    private final Map<UUID, Menu> open = new HashMap<>();
    private final Map<String, BiFunction<Player, Menu, Menu>> factories = new LinkedHashMap<>();

    public MenuRegistry(Services services, VaultListener vaultGui) {
        this.services = services;
        this.actions = new Actions(services, vaultGui);
        this.input = new TextInput(services);
        registerDefaults();
    }

    private void registerDefaults() {
        register("main", (player, parent) -> new MainMenu(services, player));
        register("info", (player, parent) -> withCountry(player, parent,
                country -> new InfoMenu(services, player, parent, country)));
        register("members", (player, parent) -> withCountry(player, parent,
                country -> new MembersMenu(services, player, parent, country)));
        register("invites", (player, parent) -> new InvitesMenu(services, player, parent));
        register("invite-picker", (player, parent) -> new InvitePickerMenu(services, player, parent));
        register("era", (player, parent) -> new EraMenu(services, player, parent));
        register("era-list", (player, parent) -> new EraListMenu(services, player, parent));
        register("path", (player, parent) -> new PathMenu(services, player, parent, null));
        register("path-list", (player, parent) -> new PathListMenu(services, player, parent));
        register("abilities", (player, parent) -> new AbilitiesMenu(services, player, parent));
        register("land", (player, parent) -> new LandMenu(services, player, parent));
        register("land-map", (player, parent) -> new LandMapMenu(services, player, parent, null));
        register("diplomacy", (player, parent) -> new DiplomacyMenu(services, player, parent));
        register("country-list", (player, parent) -> CountryListMenu.all(services, player, parent));
        register("admin", (player, parent) -> player.hasPermission(ADMIN_PERMISSION)
                ? new AdminMenu(services, player, parent) : null);
    }

    private Menu withCountry(Player player, Menu parent, java.util.function.Function<Country, Menu> factory) {
        Country country = services.countries.getByPlayer(player.getUniqueId());
        return country != null ? factory.apply(country) : new MainMenu(services, player);
    }

    public void register(String id, BiFunction<Player, Menu, Menu> factory) {
        factories.put(id, factory);
    }

    public Actions actions() {
        return actions;
    }

    public TextInput input() {
        return input;
    }

    /** Opens the menu registered under that id; false when the id is unknown or denied. */
    public boolean open(Player player, String id, Menu parent) {
        BiFunction<Player, Menu, Menu> factory = factories.get(id);
        if (factory == null) {
            return false;
        }
        Menu menu = factory.apply(player, parent);
        if (menu == null) {
            services.guiMessages.send(player, "gui-no-permission");
            return true;
        }
        menu.open();
        return true;
    }

    public boolean openMain(Player player) {
        if (!services.guiConfig.enabled()) {
            services.guiMessages.send(player, "gui-disabled");
            return false;
        }
        if (!player.hasPermission(PERMISSION)) {
            services.guiMessages.send(player, "gui-no-permission");
            return false;
        }
        new MainMenu(services, player).open();
        return true;
    }

    public void track(Player player, Menu menu) {
        open.put(player.getUniqueId(), menu);
    }

    public void untrack(Player player) {
        open.remove(player.getUniqueId());
    }

    public void tick() {
        for (Menu menu : open.values()) {
            if (menu.live()) {
                menu.refresh();
            }
        }
    }
}
