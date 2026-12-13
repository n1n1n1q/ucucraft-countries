package com.ucucraft.countries.menu.screen;

import com.ucucraft.countries.menu.view.MenuContext;
import com.ucucraft.countries.menu.view.MenuData;
import com.ucucraft.countries.menu.view.MenuData.CountryCard;
import com.ucucraft.ui.core.Box;
import com.ucucraft.ui.core.Icon;
import com.ucucraft.ui.core.IconRef;
import com.ucucraft.ui.core.Label;
import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.session.Kit;

import net.kyori.adventure.text.Component;

/** Country-specific pieces several screens use. */
final class Parts {

    private Parts() {
    }

    static String relationToken(MenuData.Relation relation) {
        return switch (relation) {
            case OWN -> "relation-own";
            case ALLY -> "relation-ally";
            case WAR -> "relation-war";
            case NEUTRAL, NONE -> "relation-neutral";
        };
    }

    static String relationKey(MenuData.Relation relation) {
        return switch (relation) {
            case OWN -> "ui-relation-own";
            case ALLY -> "ui-relation-ally";
            case WAR -> "ui-relation-war";
            case NEUTRAL -> "ui-relation-neutral";
            case NONE -> "ui-relation-none";
        };
    }

    static String limit(MenuContext c, int limit) {
        return limit < 0 ? c.raw("ui-unlimited") : String.valueOf(limit);
    }

    static double landShare(int used, int limit) {
        return limit < 0 ? 0 : used / (double) Math.max(1, limit);
    }

    /** A label/value line: the label muted on the left, the value on the right. */
    static Box stat(Kit kit, Component label, Component value) {
        return Box.row(kit.muted(label).grow(1), Label.of(value).color(kit.c("text")).right())
                .height(10).cross(Box.Align.CENTER).gap(4);
    }

    /** A clickable country card: flag, name in its relation colour, citizens, land and era. */
    static Box countryCard(MenuContext c, CountryCard card, float width, float height, Runnable onClick) {
        Kit kit = c.kit;
        int color = kit.c(relationToken(card.relation()));
        Box text = Box.column(
                        Label.of(card.name()).color(color).id("name"),
                        kit.muted(c.t("ui-card-stats", "members", String.valueOf(card.members()),
                                "chunks", String.valueOf(card.chunks()))).id("stats"),
                        Label.of(card.era()).color(kit.c("text-dim")).id("era"))
                .gap(2).grow(1).shrink(true);
        return Box.row(Icon.of(card.flag(), 24), text)
                .id("country-" + card.id()).size(width, height).padding(4, 5).gap(6).cross(Box.Align.CENTER)
                .background(kit.c("surface")).hover(kit.c("surface-hover")).hoverAccent(color)
                .tooltip(c.t("ui-card-tip", "country", card.name(), "relation", c.raw(relationKey(card.relation()))))
                .onClick(onClick);
    }

    static Node<?> flag(IconRef flag, float size) {
        return Icon.of(flag, size);
    }
}
