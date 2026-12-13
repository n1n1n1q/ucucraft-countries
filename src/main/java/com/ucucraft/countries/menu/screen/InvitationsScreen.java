package com.ucucraft.countries.menu.screen;

import java.util.List;

import com.ucucraft.countries.menu.view.MenuContext;
import com.ucucraft.countries.menu.view.MenuData;
import com.ucucraft.countries.menu.view.MenuData.Invitation;
import com.ucucraft.ui.core.Box;
import com.ucucraft.ui.core.Icon;
import com.ucucraft.ui.core.Label;
import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.session.Kit;
import com.ucucraft.ui.session.Screen;
import com.ucucraft.ui.session.UiSession;

import net.kyori.adventure.text.Component;

/** Countries that invited a wanderer: join, or look at their record first. */
public final class InvitationsScreen extends Screen {

    private final MenuContext c;

    public InvitationsScreen(MenuContext context) {
        this.c = context;
    }

    @Override
    public Component title() {
        return c.t("ui-invitations-title");
    }

    @Override
    public Node<?> render(UiSession ui, float width, float height) {
        Kit kit = c.kit;
        List<Invitation> invitations = c.data.invitations(c.viewer);
        if (invitations.isEmpty()) {
            return Box.column(kit.muted(c.t("ui-invitations-none"))).center().id("none");
        }
        Box list = Box.column().gap(4).id("invitations");
        for (Invitation invitation : invitations.subList(0, Math.min(6, invitations.size()))) {
            MenuData.CountryCard card = c.data.country(c.viewer, invitation.country());
            if (card == null) {
                continue;
            }
            list.add(Box.row(Icon.of(card.flag(), 20),
                            Box.column(Label.of(card.name()).color(kit.c("title")),
                                    kit.muted(c.t("ui-invitations-from", "player", invitation.inviter()))).gap(2).grow(1)
                                    .shrink(true),
                            kit.button("view", c.t("ui-invitations-view"), () -> ui.push(new CountryScreen(c, card.id())))
                                    .width(70),
                            kit.primary("join", c.t("ui-invitations-join"), null,
                                    () -> c.act(ui, "accept", invitation.inviter())).width(70))
                    .id("inv-" + card.id()).height(26).padding(0, 5).gap(6).cross(Box.Align.CENTER)
                    .background(kit.c("surface")));
        }
        return list;
    }
}
