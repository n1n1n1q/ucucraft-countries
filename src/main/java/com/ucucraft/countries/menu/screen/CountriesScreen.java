package com.ucucraft.countries.menu.screen;

import java.util.List;

import com.ucucraft.countries.menu.view.MenuContext;
import com.ucucraft.countries.menu.view.MenuData.CountryCard;
import com.ucucraft.ui.core.Box;
import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.core.Paragraph;
import com.ucucraft.ui.session.Kit;
import com.ucucraft.ui.session.Screen;
import com.ucucraft.ui.session.UiSession;

import net.kyori.adventure.text.Component;

/**
 * Every country as a card, three to a row. Servers have a handful of countries, so there is
 * no search or sorting: your own first, then by size, and the wheel scrolls if there are more.
 */
public final class CountriesScreen extends Screen {

    static final int COLUMNS = 3;
    static final int ROWS = 3;

    private final MenuContext c;
    private final Kit.Scroll scroll = new Kit.Scroll();

    public CountriesScreen(MenuContext context) {
        this.c = context;
    }

    @Override
    public Component title() {
        return c.t("ui-countries-title");
    }

    @Override
    public Node<?> render(UiSession ui, float width, float height) {
        List<CountryCard> all = c.data.countries(c.viewer);
        if (all.isEmpty()) {
            return Box.column(Paragraph.of(c.raw("ui-countries-empty")).color(c.kit.c("text-muted")))
                    .center().id("empty");
        }
        int rows = (all.size() + COLUMNS - 1) / COLUMNS;
        int first = scroll.clampTo(rows, ROWS);
        float gap = 5;
        float barW = rows > ROWS ? 3 + gap : 0;
        float cardW = (width - barW - gap * (COLUMNS - 1)) / COLUMNS;
        float cardH = (height - gap * (ROWS - 1)) / ROWS;
        Box grid = Box.grid(COLUMNS, cardW, cardH).gap(gap).id("cards");
        List<CountryCard> shown = all.subList(first * COLUMNS, Math.min(all.size(), (first + ROWS) * COLUMNS));
        for (CountryCard card : shown) {
            grid.add(Parts.countryCard(c, card, cardW, cardH, () -> ui.push(new CountryScreen(c, card.id()))));
        }
        Box root = Box.row(grid.grow(1)).gap(gap).id("countries").onScroll(d -> scroll.by(d, rows, ROWS));
        if (rows > ROWS) {
            root.add(c.kit.scrollbar(first, ROWS, rows).id("scrollbar"));
        }
        return root;
    }

    @Override
    public void onScroll(UiSession ui, int delta) {
        int rows = (c.data.countries(c.viewer).size() + COLUMNS - 1) / COLUMNS;
        scroll.by(delta, rows, ROWS);
    }

    @Override
    public Component hints() {
        return c.t("ui-countries-hints");
    }
}
