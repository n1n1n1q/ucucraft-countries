package com.ucucraft.countries.menu.screen;

import java.util.List;

import com.ucucraft.countries.menu.view.MenuContext;
import com.ucucraft.ui.core.Box;
import com.ucucraft.ui.core.FontMetrics;
import com.ucucraft.ui.core.IconRef;
import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.core.Paragraph;
import com.ucucraft.ui.session.Kit;
import com.ucucraft.ui.session.Screen;
import com.ucucraft.ui.session.UiSession;

import net.kyori.adventure.text.Component;

/** Online players without a country, one click each, plus typing a name for anyone else. */
public final class InviteScreen extends Screen {

    private static final int COLUMNS = 3;
    private static final int ROWS = 7;

    private final MenuContext c;
    private final Kit.Scroll scroll = new Kit.Scroll();

    public InviteScreen(MenuContext context) {
        this.c = context;
    }

    @Override
    public Component title() {
        return c.t("ui-invite-title");
    }

    @Override
    public Node<?> render(UiSession ui, float width, float height) {
        Kit kit = c.kit;
        List<String> names = c.data.invitable(c.viewer);
        Box top = Box.row(
                        Paragraph.of(FontMetrics.plain(c.t("ui-invite-text"))).color(kit.c("text-muted")).grow(1).id("text"),
                        kit.primary("type", c.t("ui-invite-type"), c.t("ui-invite-type-tip"),
                                () -> ui.prompt(c.t("ui-invite-title"), c.t("ui-invite-label"), "", 16, name -> {
                                    if (!name.isBlank()) {
                                        c.act(ui, "invite", name);
                                    }
                                })).width(110))
                .gap(8).cross(Box.Align.CENTER).id("top");
        if (names.isEmpty()) {
            return Box.column(top, Box.column(kit.muted(c.t("ui-invite-nobody"))).center().grow(1).id("nobody"))
                    .gap(8).id("invite");
        }
        int rows = (names.size() + COLUMNS - 1) / COLUMNS;
        int first = scroll.clampTo(rows, ROWS);
        float cellW = (width - 4 * (COLUMNS - 1) - 7) / COLUMNS;
        Box grid = Box.grid(COLUMNS, cellW, 18).gap(4).id("players");
        for (String name : names.subList(first * COLUMNS, Math.min(names.size(), (first + ROWS) * COLUMNS))) {
            grid.add(kit.iconButton("p-" + name, IconRef.of("head:" + name), Component.text(name),
                    c.t("ui-invite-player-tip", "player", name), () -> c.act(ui, "invite", name)));
        }
        return Box.column(top, Box.row(grid.grow(1), kit.scrollbar(first, ROWS, rows)).gap(4).grow(1)
                        .onScroll(d -> scroll.by(d, rows, ROWS)))
                .gap(8).id("invite");
    }
}
