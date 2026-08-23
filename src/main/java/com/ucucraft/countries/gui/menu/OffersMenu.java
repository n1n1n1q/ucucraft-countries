package com.ucucraft.countries.gui.menu;

import java.util.List;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.ListMenu;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.manager.DiplomacyManager.Kind;
import com.ucucraft.countries.model.Country;

/** Alliance and peace offers waiting for an answer. */
public final class OffersMenu extends ListMenu<Texts.PendingOffer> {

    public OffersMenu(Services services, Player viewer, Menu parent) {
        super(services, viewer, parent);
    }

    @Override
    protected String id() {
        return "offers";
    }

    @Override
    protected int rows() {
        return layout().rows(3);
    }

    @Override
    public boolean live() {
        return true;
    }

    @Override
    protected List<Texts.PendingOffer> values() {
        Country country = country();
        return country == null ? List.of() : Texts.offers(services, country);
    }

    @Override
    protected ItemStack icon(Texts.PendingOffer offer) {
        boolean ally = offer.kind() == Kind.ALLY;
        return Icons.of(layout().material(ally ? "ally-offer" : "peace-offer",
                        ally ? Material.BLUE_BANNER : Material.WHITE_BANNER))
                .name(Icons.mini(offer.from().getName()))
                .lore(lore()
                        .add(ally ? "offer-ally" : "offer-peace", "country", offer.from().getName())
                        .add("offer-click")
                        .build())
                .glow(true)
                .build();
    }

    @Override
    protected void click(Texts.PendingOffer offer, ClickType type) {
        act(() -> {
            if (offer.kind() == Kind.ALLY) {
                actions().allyAccept(viewer, offer.from().getName());
            } else {
                actions().peace(viewer, offer.from().getName());
            }
        });
    }
}
