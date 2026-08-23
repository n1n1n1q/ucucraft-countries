package com.ucucraft.countries.gui.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.Layout;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;

/** Diplomacy hub: allies, wars, pending offers and every other country. */
public final class DiplomacyMenu extends Menu {

    public DiplomacyMenu(Services services, Player viewer, Menu parent) {
        super(services, viewer, parent);
    }

    @Override
    protected String id() {
        return "diplomacy";
    }

    @Override
    protected void build() {
        Country country = country();
        if (country == null) {
            close();
            return;
        }
        Layout layout = layout();
        int offers = Texts.offers(services, country).size();

        set(layout.slot("allies", 10), Icons.of(layout.material("allies", Material.BLUE_BANNER))
                .amount(Math.max(1, country.getAllies().size()))
                .name(lang().component("item-allies-name"))
                .lore(lore().add("item-allies-lore",
                        "allies", String.valueOf(country.getAllies().size())).build())
                .build(), () -> list("menu-allies-title", country.getAllies()).openLater());

        set(layout.slot("wars", 12), Icons.of(layout.material("wars", Material.RED_BANNER))
                .amount(Math.max(1, country.getWars().size()))
                .name(lang().component("item-wars-name"))
                .lore(lore().add("item-wars-lore",
                        "wars", String.valueOf(country.getWars().size())).build())
                .build(), () -> list("menu-wars-title", country.getWars()).openLater());

        set(layout.slot("offers", 14), Icons.of(layout.material("offers", Material.PAPER))
                .amount(Math.max(1, offers))
                .name(lang().component("item-offers-name"))
                .lore(lore().add("item-offers-lore", "offers", String.valueOf(offers)).build())
                .glow(offers > 0)
                .build(), () -> new OffersMenu(services, viewer, this).openLater());

        set(layout.slot("countries", 16), Icons.of(layout.material("countries", Material.BOOK))
                .name(lang().component("item-countries-name"))
                .lore(lore().add("item-countries-lore",
                        "total", String.valueOf(services.countries.allSorted().size())).build())
                .build(), () -> CountryListMenu.all(services, viewer, this).openLater());

        backButton(layout.slot("back", 49));
    }

    private CountryListMenu list(String titleKey, Set<UUID> ids) {
        CountryListMenu[] holder = new CountryListMenu[1];
        holder[0] = new CountryListMenu(services, viewer, this, titleKey, () -> {
            List<Country> countries = new ArrayList<>();
            for (UUID id : ids) {
                Country other = services.countries.getById(id);
                if (other != null) {
                    countries.add(other);
                }
            }
            return countries;
        }, other -> new DiploCountryMenu(services, viewer, holder[0], other).openLater(), false);
        return holder[0];
    }
}
