package com.ucucraft.countries.menu.screen;

import com.ucucraft.countries.menu.view.MenuContext;
import com.ucucraft.countries.menu.view.MenuData;
import com.ucucraft.countries.menu.view.MenuData.Chunk;
import com.ucucraft.countries.menu.view.MenuData.Land;
import com.ucucraft.countries.menu.view.MenuData.Tile;
import com.ucucraft.ui.core.Argb;
import com.ucucraft.ui.core.Box;
import com.ucucraft.ui.core.FontMetrics;
import com.ucucraft.ui.core.Label;
import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.core.Paragraph;
import com.ucucraft.ui.core.Shape;
import com.ucucraft.ui.session.Kit;
import com.ucucraft.ui.session.Screen;
import com.ucucraft.ui.session.UiSession;

import net.kyori.adventure.text.Component;

/**
 * A map of the chunks around the player, north up, one square per chunk coloured by owner.
 * WASD (or the arrow buttons) scroll it a short way in any direction; clicking wild land claims
 * it, clicking your own releases it, clicking another country opens its record.
 *
 * <p>Cells are keyed by their place on screen, not by chunk, so scrolling only recolours
 * squares: the client receives one small update per square whose colour changed.
 */
public final class LandScreen extends Screen {

    public static final int COLUMNS = 17;
    public static final int ROWS = 11;
    static final float CELL = 14;
    static final float GAP = 1;

    private final MenuContext c;
    private int offsetX;
    private int offsetZ;

    public LandScreen(MenuContext context) {
        this.c = context;
    }

    @Override
    public Component title() {
        return c.t("ui-land-title");
    }

    @Override
    public int refreshTicks() {
        return 20;
    }

    public int offsetX() {
        return offsetX;
    }

    public int offsetZ() {
        return offsetZ;
    }

    @Override
    public void onMove(UiSession ui, int dx, int dy) {
        pan(dx, dy);
    }

    /** Scrolls the map, never further than the configured range from the player. */
    public void pan(int dx, int dz) {
        int range = c.data.mapPanRange();
        offsetX = Math.max(-range, Math.min(range, offsetX + dx));
        offsetZ = Math.max(-range, Math.min(range, offsetZ + dz));
    }

    @Override
    public void onScroll(UiSession ui, int delta) {
        pan(0, delta);
    }

    @Override
    public Node<?> render(UiSession ui, float width, float height) {
        Land land = c.data.land(c.viewer);
        Kit kit = c.kit;
        int originX = land.x() + offsetX - COLUMNS / 2;
        int originZ = land.z() + offsetZ - ROWS / 2;

        Chunk hovered = null;
        Box grid = Box.grid(COLUMNS, CELL, CELL).gap(GAP).id("map").padding(GAP).background(kit.c("surface-sunken"))
                .size(COLUMNS * (CELL + GAP) + GAP, ROWS * (CELL + GAP) + GAP);
        String hoverKey = ui.hovered();
        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLUMNS; col++) {
                Chunk chunk = c.data.chunk(c.viewer, land, originX + col, originZ + row);
                Box cell = cell(ui, land, chunk, col, row);
                grid.add(cell);
                if (hoverKey != null && hoverKey.endsWith("/" + cell.id())) {
                    hovered = chunk;
                }
            }
        }
        if (hovered == null) {
            hovered = c.data.chunk(c.viewer, land, land.x(), land.z());
        }
        Box side = Box.column(info(land, hovered), allowance(land), legend(), controls(ui))
                .gap(5).grow(1).id("side");
        return Box.row(Box.column(grid).cross(Box.Align.START).main(Box.Align.CENTER).id("map-frame"), side)
                .gap(6).id("land");
    }

    private Box cell(UiSession ui, Land land, Chunk chunk, int col, int row) {
        Kit kit = c.kit;
        boolean here = chunk.x() == land.x() && chunk.z() == land.z();
        boolean inReach = Math.abs(chunk.x() - land.x()) <= land.reach() && Math.abs(chunk.z() - land.z()) <= land.reach();
        int color = kit.c(token(chunk.tile()));
        if (land.manager() && !inReach && (chunk.tile() == Tile.WILD || chunk.tile() == Tile.OWN)) {
            color = Argb.mix(color, kit.c("map-far"), 0.55);
        }
        Box cell = Box.stack().id("c" + col + "_" + row).center().background(color)
                .hover(Argb.mix(color, kit.c("map-cursor"), 0.45))
                .tooltip(c.t("ui-land-cell", "x", String.valueOf(chunk.x()), "z", String.valueOf(chunk.z()),
                        "owner", owner(chunk)));
        if (here) {
            cell.add(Shape.of(Shape.Kind.DIAMOND, kit.c("map-you")).size(9, 9).id("you"));
        }
        Runnable action = action(ui, land, chunk, inReach);
        if (action != null) {
            cell.onClick(action);
        }
        return cell;
    }

    private Runnable action(UiSession ui, Land land, Chunk chunk, boolean inReach) {
        String x = String.valueOf(chunk.x());
        String z = String.valueOf(chunk.z());
        return switch (chunk.tile()) {
            case ALLY, ENEMY, FOREIGN -> chunk.ownerId() == null ? null : () -> ui.push(new CountryScreen(c, chunk.ownerId()));
            case OWN -> land.manager() && inReach ? () -> ui.confirm(c.t("ui-release-title"),
                    c.t("ui-release-body", "x", x, "z", z), c.t("ui-release-confirm"), true,
                    () -> c.act(ui, "unclaim", x, z)) : null;
            case CLAIMABLE, WILD -> land.manager() && inReach ? () -> c.act(ui, "claim", x, z) : null;
            case CLOSED -> null;
        };
    }

    private String owner(Chunk chunk) {
        return chunk.owner() != null ? chunk.owner()
                : c.raw(chunk.tile() == Tile.CLOSED ? "ui-land-closed" : "ui-land-wild");
    }

    static String token(Tile tile) {
        return switch (tile) {
            case OWN -> "map-own";
            case CLAIMABLE -> "map-claimable";
            case ALLY -> "map-ally";
            case ENEMY -> "map-enemy";
            case FOREIGN -> "map-foreign";
            case WILD -> "map-wild";
            case CLOSED -> "map-closed";
        };
    }

    private Box info(Land land, Chunk chunk) {
        Kit kit = c.kit;
        boolean inReach = Math.abs(chunk.x() - land.x()) <= land.reach() && Math.abs(chunk.z() - land.z()) <= land.reach();
        String hint = switch (chunk.tile()) {
            case ALLY, ENEMY, FOREIGN -> "ui-land-hint-view";
            case OWN -> land.manager() ? (inReach ? "ui-land-hint-release" : "ui-land-hint-far") : "ui-land-hint-own";
            case CLAIMABLE -> land.manager() ? (inReach ? "ui-land-hint-claim" : "ui-land-hint-far") : "ui-land-hint-wild";
            case WILD -> !land.hasCountry() ? "ui-land-hint-wanderer" : land.manager()
                    ? (inReach ? "ui-land-hint-try" : "ui-land-hint-far") : "ui-land-hint-wild";
            case CLOSED -> "ui-land-hint-closed";
        };
        return Box.column(
                        Label.of(c.t("ui-land-chunk", "x", String.valueOf(chunk.x()), "z", String.valueOf(chunk.z())))
                                .color(kit.c("title")).id("coords"),
                        Box.row(Shape.rect(kit.c(token(chunk.tile()))).size(7, 7),
                                        Label.of(owner(chunk)).color(kit.c("text")).grow(1).id("owner"))
                                .gap(4).cross(Box.Align.CENTER).height(10),
                        Paragraph.of(FontMetrics.plain(c.t(hint))).color(kit.c("text-muted")).maxLines(2).id("hint"))
                .id("info").height(56).padding(4).gap(3).background(kit.c("surface"));
    }

    private Box allowance(Land land) {
        Kit kit = c.kit;
        if (!land.hasCountry()) {
            return Box.column(kit.muted(c.t("ui-land-no-country"))).id("allowance").height(22);
        }
        return Box.column(
                        Parts.stat(kit, c.t("ui-land-allowance"),
                                Component.text(land.used() + " / " + Parts.limit(c, land.limit()))),
                        kit.bar(Parts.landShare(land.used(), land.limit()), 3, "bar-fill").id("bar"))
                .id("allowance").gap(3).height(22);
    }

    private Box legend() {
        Kit kit = c.kit;
        Box legend = Box.grid(2, 60, 9).gap(3).id("legend");
        Tile[] shown = {Tile.OWN, Tile.CLAIMABLE, Tile.ALLY, Tile.ENEMY, Tile.FOREIGN, Tile.WILD};
        for (Tile tile : shown) {
            legend.add(Box.row(Shape.rect(kit.c(token(tile))).size(6, 6),
                            Label.of(c.t("ui-land-legend-" + tile.name().toLowerCase())).color(kit.c("text-muted")).grow(1))
                    .id("l-" + tile.name().toLowerCase()).gap(3).cross(Box.Align.CENTER));
        }
        return legend;
    }

    private Box controls(UiSession ui) {
        Kit kit = c.kit;
        int range = c.data.mapPanRange();
        Box arrows = Box.row(
                        arrow("west", "◀", offsetX > -range, () -> pan(-1, 0)),
                        arrow("north", "▲", offsetZ > -range, () -> pan(0, -1)),
                        arrow("south", "▼", offsetZ < range, () -> pan(0, 1)),
                        arrow("east", "▶", offsetX < range, () -> pan(1, 0)))
                .gap(3).id("arrows");
        return Box.column(arrows,
                        kit.button("center", c.t("ui-land-center"), c.t("ui-land-center-tip"),
                                offsetX != 0 || offsetZ != 0 ? () -> {
                                    offsetX = 0;
                                    offsetZ = 0;
                                } : null))
                .gap(3).id("controls");
    }

    private Box arrow(String id, String glyph, boolean enabled, Runnable action) {
        return c.kit.button(id, Component.text(glyph), c.t("ui-land-pan-tip"), enabled ? action : null).grow(1);
    }

    @Override
    public Component hints() {
        return c.t("ui-land-hints");
    }
}
