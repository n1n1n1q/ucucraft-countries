package com.ucucraft.countries.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.manager.DiplomacyManager.Kind;
import com.ucucraft.countries.manager.DiplomacyManager.Offer;
import com.ucucraft.countries.model.Country;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;

/** Offers waiting for an answer, current allies and enemies, each a click from its record. */
final class EmbassyMenu {

    private final Menus menus;
    private final Services services;
    private final Ui ui;

    EmbassyMenu(Menus menus) {
        this.menus = menus;
        this.services = menus.services;
        this.ui = menus.ui;
    }

    void open(Player player, List<Component> feedback) {
        Country own = menus.countryOf(player);
        if (own == null) {
            menus.hub(player, feedback);
            return;
        }
        boolean leader = own.isLeader(player.getUniqueId());
        List<Offer> offers = services.diplomacy.pending(own.getId());
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.text(ui.t("menu-embassy-body", "allies", String.valueOf(own.getAllies().size()),
                "wars", String.valueOf(own.getWars().size()), "offers", String.valueOf(offers.size()))));
        if (!leader) {
            body.add(Ui.text(ui.t("menu-diplo-leader-only")));
        }

        List<ActionButton> buttons = new ArrayList<>();
        for (Offer offer : offers) {
            Country from = services.countries.getById(offer.getFrom());
            if (from == null) {
                continue;
            }
            boolean ally = offer.getKind() == Kind.ALLY;
            Component label = ui.iconLabel(ally ? "map-ally" : "peace", ally ? "block/light_blue_concrete" : "block/white_wool",
                    ui.t(ally ? "menu-embassy-accept-alliance" : "menu-embassy-accept-peace", "country", from.getName()));
            buttons.add(leader
                    ? ui.button(label, null, Ui.WIDE, p -> open(p, ally
                            ? menus.run(p, "ally", "accept", from.getName())
                            : menus.run(p, "peace", from.getName())))
                    : ui.inert(label, ui.t("menu-diplo-leader-only"), Ui.WIDE));
        }
        relation(buttons, own.getAllies(), "map-ally", "block/light_blue_concrete", "menu-embassy-ally");
        relation(buttons, own.getWars(), "map-enemy", "block/red_concrete", "menu-embassy-war");
        buttons.add(ui.button(ui.iconLabel("registry", "block/bookshelf", ui.t("menu-embassy-browse")),
                ui.t("menu-embassy-browse-tip"), Ui.WIDE, menus::registry));
        ui.show(player, ui.t("menu-embassy-title"), body, List.of(), buttons, menus.backToHall(), 2);
    }

    private void relation(List<ActionButton> buttons, java.util.Set<UUID> ids, String sprite, String fallback, String tip) {
        for (UUID id : ids) {
            Country other = services.countries.getById(id);
            if (other != null) {
                buttons.add(ui.button(ui.iconLabel(sprite, fallback, Component.text(other.getName())), ui.t(tip), Ui.WIDE,
                        p -> menus.country.overview(p, other, List.of(), q -> open(q, List.of()))));
            }
        }
    }
}
