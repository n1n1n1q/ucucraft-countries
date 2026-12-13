package com.ucucraft.countries.menu.screen;

import java.util.List;

import com.ucucraft.countries.menu.view.MenuContext;
import com.ucucraft.countries.menu.view.MenuData;
import com.ucucraft.countries.menu.view.MenuData.CountryCard;
import com.ucucraft.countries.menu.view.MenuData.Offer;
import com.ucucraft.ui.core.Box;
import com.ucucraft.ui.core.Label;
import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.session.Kit;
import com.ucucraft.ui.session.Screen;
import com.ucucraft.ui.session.UiSession;

import net.kyori.adventure.text.Component;

/** Offers waiting for an answer, then allies and enemies, each a click from its record. */
public final class DiplomacyScreen extends Screen {

    private static final int SHOWN = 5;

    private final MenuContext c;

    public DiplomacyScreen(MenuContext context) {
        this.c = context;
    }

    @Override
    public Component title() {
        return c.t("ui-diplomacy-title");
    }

    @Override
    public Node<?> render(UiSession ui, float width, float height) {
        Kit kit = c.kit;
        MenuData.Me me = c.me();
        List<CountryCard> all = c.data.countries(c.viewer);
        float column = (width - 12) / 3;

        Box offers = section("offers", c.t("ui-diplomacy-offers"), column);
        List<Offer> pending = c.data.offers(c.viewer);
        for (Offer offer : pending.subList(0, Math.min(SHOWN, pending.size()))) {
            Component label = c.t(offer.alliance() ? "ui-diplomacy-accept-alliance" : "ui-diplomacy-accept-peace",
                    "country", offer.name());
            offers.add(me.leader()
                    ? kit.primary("o-" + offer.from(), label, c.t("ui-diplomacy-offer-tip", "country", offer.name()), () -> {
                        if (offer.alliance()) {
                            c.act(ui, "ally", "accept", offer.name());
                        } else {
                            c.act(ui, "peace", offer.name());
                        }
                    })
                    : kit.button("o-" + offer.from(), label, c.t("ui-leader-only"), null));
        }
        if (pending.isEmpty()) {
            offers.add(kit.dim(c.raw("ui-diplomacy-no-offers")).id("none"));
        }

        Box allies = section("allies", c.t("ui-diplomacy-allies"), column);
        Box wars = section("wars", c.t("ui-diplomacy-wars"), column);
        for (CountryCard card : all) {
            Box target = card.relation() == MenuData.Relation.ALLY ? allies
                    : card.relation() == MenuData.Relation.WAR ? wars : null;
            if (target != null && target.children().size() <= SHOWN) {
                target.add(kit.button("c-" + card.id(), Component.text(card.name()),
                        c.t("ui-card-tip", "country", card.name(), "relation", c.raw(Parts.relationKey(card.relation()))),
                        () -> ui.push(new CountryScreen(c, card.id()))));
            }
        }
        if (allies.children().size() == 1) {
            allies.add(kit.dim(c.raw("ui-diplomacy-no-allies")).id("none"));
        }
        if (wars.children().size() == 1) {
            wars.add(kit.dim(c.raw("ui-diplomacy-no-wars")).id("none"));
        }
        return Box.column(
                        Box.row(offers, allies, wars).gap(6).grow(1).id("sections"),
                        kit.button("browse", c.t("ui-diplomacy-browse"), c.t("ui-diplomacy-browse-tip"),
                                () -> ui.push(new CountriesScreen(c))))
                .gap(6).id("diplomacy");
    }

    private Box section(String id, Component title, float width) {
        return Box.column(Label.of(title).color(c.kit.c("title")).height(12).id("title"))
                .id(id).width(width).padding(4).gap(4).background(c.kit.c("surface-sunken"));
    }
}
