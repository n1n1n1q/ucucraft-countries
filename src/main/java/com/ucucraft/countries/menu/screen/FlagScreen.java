package com.ucucraft.countries.menu.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.ucucraft.countries.menu.view.MenuContext;
import com.ucucraft.countries.menu.view.MenuData;
import com.ucucraft.countries.menu.view.MenuData.CountryCard;
import com.ucucraft.countries.menu.view.MenuData.Dye;
import com.ucucraft.countries.menu.view.MenuData.Flag;
import com.ucucraft.countries.menu.view.MenuData.FlagLayer;
import com.ucucraft.ui.core.Argb;
import com.ucucraft.ui.core.Box;
import com.ucucraft.ui.core.Icon;
import com.ucucraft.ui.core.Label;
import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.core.Paragraph;
import com.ucucraft.ui.core.Shape;
import com.ucucraft.ui.session.Kit;
import com.ucucraft.ui.session.Screen;
import com.ucucraft.ui.session.UiSession;

import net.kyori.adventure.text.Component;

/**
 * A country's flag, and for its ruler a banner designer: pick the base colour, then add up to
 * six pattern layers, each with its own pattern and colour, watching the banner change as you
 * go. Saving makes the design the country's flag; a banner held in hand can be taken over too.
 */
public final class FlagScreen extends Screen {

    static final int PATTERN_COLUMNS = 6;
    static final int PATTERN_ROWS = 3;
    static final float PATTERN_CELL = 22;
    static final float SWATCH = 13;

    private final MenuContext c;
    private final UUID country;
    private String base;
    private final List<FlagLayer> layers = new ArrayList<>();
    /** -1 is the base, otherwise a layer index. */
    private int selected = -1;
    private final Kit.Scroll patternScroll = new Kit.Scroll();
    private Flag saved;

    public FlagScreen(MenuContext context, UUID country) {
        this.c = context;
        this.country = country;
        reload();
    }

    /** Starts the draft over from the country's flag as it is saved now. */
    void reload() {
        saved = c.data.flag(country);
        layers.clear();
        if (saved == null) {
            base = "white";
        } else {
            base = saved.base();
            layers.addAll(saved.layers());
        }
        selected = -1;
    }

    Flag draft() {
        return new Flag(base, List.copyOf(layers));
    }

    public int selected() {
        return selected;
    }

    public int layerCount() {
        return layers.size();
    }

    private boolean editable() {
        MenuData.Me me = c.me();
        return me.leader() && me.country() != null && me.country().id().equals(country);
    }

    @Override
    public Component title() {
        CountryCard card = c.data.country(c.viewer, country);
        return card == null ? c.t("ui-flag-title-none") : c.t("ui-flag-title", "country", card.name());
    }

    @Override
    public Node<?> render(UiSession ui, float width, float height) {
        Kit kit = c.kit;
        if (c.data.country(c.viewer, country) == null) {
            return Box.column(kit.muted(c.t("ui-country-gone"))).center().id("gone");
        }
        boolean edit = editable();
        Box preview = Box.column(
                        Box.stack(Icon.of(draft().icon(), 56)).center().height(66).background(kit.c("surface-sunken"))
                                .id("banner"),
                        edit ? actions(ui) : Paragraph.of(c.raw("ui-flag-view-only")).color(kit.c("text-muted"))
                                .maxLines(3).id("note"))
                .width(104).gap(5).id("preview");
        Box list = layerList(ui, edit).width(118);
        if (!edit) {
            return Box.row(preview, list).gap(6).id("flag");
        }
        Box picker = Box.column(palette(), selected >= 0 ? patterns() : Paragraph.of(c.raw("ui-flag-base-help"))
                        .color(kit.c("text-muted")).maxLines(3).id("base-help"))
                .gap(5).grow(1).padding(4).background(kit.c("surface-sunken")).id("picker");
        return Box.row(preview, list, picker).gap(6).id("flag");
    }

    private Box actions(UiSession ui) {
        Kit kit = c.kit;
        boolean changed = !draft().equals(saved == null ? new Flag("white", List.of()) : saved);
        return Box.column(
                        kit.primary("save", c.t("ui-flag-save"), c.t(changed ? "ui-flag-save-tip" : "ui-flag-saved"),
                                changed ? () -> save(ui) : null),
                        kit.button("reset", c.t("ui-flag-reset"), c.t("ui-flag-reset-tip"), changed ? this::reload : null),
                        kit.button("held", c.t("ui-flag-held"),
                                c.t(c.me().holdingBanner() ? "ui-flag-held-tip" : "ui-flag-held-tip-empty"),
                                c.me().holdingBanner() ? () -> {
                                    c.act(ui, "flag");
                                    reload();
                                } : null))
                .gap(3).id("actions");
    }

    private void save(UiSession ui) {
        List<String> args = new ArrayList<>(List.of("flag", "design", base));
        for (FlagLayer layer : layers) {
            args.add(layer.pattern() + ":" + layer.color());
        }
        c.act(ui, args.toArray(String[]::new));
        saved = c.data.flag(country);
    }

    private Box layerList(UiSession ui, boolean edit) {
        Kit kit = c.kit;
        Box list = Box.column(Label.of(c.t("ui-flag-layers")).color(kit.c("title")).height(10).id("title"))
                .gap(2).padding(4).background(kit.c("surface-sunken")).id("layers");
        list.add(layerRow(ui, edit, -1, c.raw("ui-flag-base"), base));
        for (int i = 0; i < layers.size(); i++) {
            list.add(layerRow(ui, edit, i, pretty(layers.get(i).pattern()), layers.get(i).color()));
        }
        if (edit && layers.size() < MenuData.MAX_FLAG_LAYERS) {
            List<String> patterns = c.data.flagPatterns();
            list.add(kit.button("add", c.t("ui-flag-add"), c.t("ui-flag-add-tip"), patterns.isEmpty() ? null : () -> {
                layers.add(new FlagLayer(patterns.getFirst(), base.equals("black") ? "white" : "black"));
                selected = layers.size() - 1;
            }).height(14));
        }
        return list;
    }

    private Box layerRow(UiSession ui, boolean edit, int index, String name, String color) {
        Kit kit = c.kit;
        boolean chosen = edit && index == selected;
        Box row = Box.row(Shape.rect(dyeColor(color)).size(8, 8),
                        Label.of(Component.text(name)).color(kit.c(chosen ? "title" : "text")).grow(1).id("name"))
                .id(index < 0 ? "base" : "layer" + index).height(14).padding(0, 3).gap(4).cross(Box.Align.CENTER)
                .background(kit.c(chosen ? "surface-active" : "surface"));
        if (!edit) {
            return row.tooltip(Component.text(name + " · " + pretty(color)));
        }
        row.hover(kit.c("surface-hover")).tooltip(c.t("ui-flag-select-tip", "layer", name, "color", pretty(color)))
                .onClick(() -> selected = index);
        if (index >= 0) {
            int at = index;
            row.add(Box.row(Label.of(Component.text("×")).color(kit.c("text")).center().grow(1))
                    .id("remove").size(11, 11).cross(Box.Align.CENTER).background(kit.c("danger-surface"))
                    .hover(kit.c("danger-hover"))
                    .tooltip(c.t("ui-flag-remove-tip")).onClick(() -> {
                        layers.remove(at);
                        selected = Math.min(selected, layers.size() - 1);
                    }));
        }
        return row;
    }

    private Box palette() {
        Kit kit = c.kit;
        List<Dye> dyes = c.data.dyes();
        Box grid = Box.grid(8, SWATCH, SWATCH).gap(2).id("palette");
        String current = selected < 0 ? base : layers.get(selected).color();
        for (int i = 0; i < dyes.size(); i++) {
            Dye dye = dyes.get(i);
            Box swatch = Box.stack().id("d-" + dye.id()).background(0xFF000000 | dye.argb())
                    .hover(Argb.mix(0xFF000000 | dye.argb(), 0xFFFFFFFF, 0.35))
                    .tooltip(c.t("ui-flag-color-tip", "color", pretty(dye.id())))
                    .onClick(() -> paint(dye.id()));
            if (dye.id().equals(current)) {
                swatch.border(kit.c("accent"), 1);
            }
            grid.add(swatch);
        }
        return Box.column(kit.muted(c.t(selected < 0 ? "ui-flag-pick-base" : "ui-flag-pick-color")).height(10)
                .id("palette-title"), grid).gap(2);
    }

    private void paint(String dye) {
        if (selected < 0) {
            base = dye;
        } else {
            FlagLayer layer = layers.get(selected);
            layers.set(selected, new FlagLayer(layer.pattern(), dye));
        }
    }

    private Box patterns() {
        Kit kit = c.kit;
        List<String> all = c.data.flagPatterns();
        FlagLayer layer = layers.get(selected);
        int rowsTotal = (all.size() + PATTERN_COLUMNS - 1) / PATTERN_COLUMNS;
        int firstRow = patternScroll.clampTo(rowsTotal, PATTERN_ROWS);
        Box grid = Box.grid(PATTERN_COLUMNS, PATTERN_CELL, PATTERN_CELL).gap(2).id("patterns");
        for (int i = firstRow * PATTERN_COLUMNS; i < Math.min(all.size(), (firstRow + PATTERN_ROWS) * PATTERN_COLUMNS); i++) {
            String pattern = all.get(i);
            Flag sample = new Flag(base, List.of(new FlagLayer(pattern, layer.color())));
            Box cell = Box.stack(Icon.of(sample.icon(), 18)).center().id("p-" + pattern)
                    .background(kit.c(pattern.equals(layer.pattern()) ? "surface-active" : "surface"))
                    .hover(kit.c("surface-hover")).tooltip(c.t("ui-flag-pattern-tip", "pattern", pretty(pattern)))
                    .onClick(() -> layers.set(selected, new FlagLayer(pattern, layers.get(selected).color())));
            grid.add(cell);
        }
        grid.onScroll(d -> patternScroll.by(d, rowsTotal, PATTERN_ROWS));
        return Box.column(Box.row(kit.muted(c.t("ui-flag-pick-pattern")).grow(1),
                                rowsTotal > PATTERN_ROWS ? kit.dim(c.raw("ui-flag-scroll", "page",
                                        String.valueOf(firstRow / PATTERN_ROWS + 1), "pages",
                                        String.valueOf((rowsTotal + PATTERN_ROWS - 1) / PATTERN_ROWS))) : null)
                        .height(10).id("patterns-title"), grid)
                .gap(2);
    }

    @Override
    public void onScroll(UiSession ui, int delta) {
        int rowsTotal = (c.data.flagPatterns().size() + PATTERN_COLUMNS - 1) / PATTERN_COLUMNS;
        patternScroll.by(delta * PATTERN_ROWS, rowsTotal, PATTERN_ROWS);
    }

    private int dyeColor(String id) {
        for (Dye dye : c.data.dyes()) {
            if (dye.id().equals(id)) {
                return 0xFF000000 | dye.argb();
            }
        }
        return c.kit.c("text-dim");
    }

    /** "light_blue" as "Light blue". */
    static String pretty(String id) {
        String spaced = id.replace('_', ' ');
        return spaced.isEmpty() ? spaced : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    @Override
    public Component hints() {
        return c.t(editable() ? "ui-flag-hints" : "ui-hints");
    }
}
