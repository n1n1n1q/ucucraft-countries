package com.ucucraft.countries.menu.screen;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.ucucraft.countries.menu.view.MenuContext;
import com.ucucraft.countries.menu.view.MenuData.Chunk;
import com.ucucraft.countries.menu.view.MenuData.Land;
import com.ucucraft.countries.menu.view.MenuData.LandCluster;
import com.ucucraft.countries.menu.view.MenuData.Tile;
import com.ucucraft.ui.core.Argb;
import com.ucucraft.ui.core.Box;
import com.ucucraft.ui.core.FontMetrics;
import com.ucucraft.ui.core.Hit;
import com.ucucraft.ui.core.Label;
import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.core.Paragraph;
import com.ucucraft.ui.core.Pixels;
import com.ucucraft.ui.core.Rect;
import com.ucucraft.ui.core.Shape;
import com.ucucraft.ui.session.Kit;
import com.ucucraft.ui.session.Screen;
import com.ucucraft.ui.session.UiSession;

import net.kyori.adventure.text.Component;

/**
 * A map of the land, north up. Every chunk is two by two squares coloured like the ground
 * there, with claims tinted in their owner's colour on top. Hold the secondary button and move
 * to drag it, scroll to zoom, WASD to pan; "My land" jumps between the country's patches of
 * land. Clicking wild land claims it, clicking your own releases it, clicking another country
 * opens its record.
 *
 * <p>The whole map is one {@link Pixels} grid: a row of squares is a single entity, so the map
 * costs as many entities as it has rows, and dragging only changes their colours.
 */
public final class LandScreen extends Screen {

    /** Panel pixels per square (half a chunk) at each zoom step. */
    static final float[] ZOOMS = {3, 4, 6, 8};
    static final float SIDE = 116;
    static final int SQUARES = 2;

    private final MenuContext c;
    private int zoom = 1;
    /** View centre in squares (half chunks) from the world's origin; set on the first draw. */
    private double centreX = Double.NaN;
    private double centreZ = Double.NaN;
    private int cluster = -1;
    /** Map size in squares at the last draw, for clamping and pointer maths. */
    private int columns = 1;
    private int rows = 1;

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

    float cell() {
        return ZOOMS[zoom];
    }

    /** The chunk at the middle of the view. */
    public int centreChunkX() {
        ensureCentre(c.data.land(c.viewer));
        return (int) Math.floor(centreX / SQUARES);
    }

    public int centreChunkZ() {
        ensureCentre(c.data.land(c.viewer));
        return (int) Math.floor(centreZ / SQUARES);
    }

    public int zoom() {
        return zoom;
    }

    private void ensureCentre(Land land) {
        if (Double.isNaN(centreX)) {
            centre(land);
        }
    }

    private void centre(Land land) {
        centreX = land.blockX() / 8.0;
        centreZ = land.blockZ() / 8.0;
        cluster = -1;
    }

    @Override
    public void onMove(UiSession ui, int dx, int dy) {
        pan(dx * SQUARES, dy * SQUARES);
    }

    @Override
    public void onJump(UiSession ui) {
        nextCluster();
    }

    @Override
    public void onScroll(UiSession ui, int delta) {
        zoomBy(-delta);
    }

    void zoomBy(int steps) {
        zoom = Math.max(0, Math.min(ZOOMS.length - 1, zoom + steps));
    }

    /** Moves the view by squares, never further than the pan range from the player or the country's land. */
    public void pan(double dx, double dz) {
        Land land = c.data.land(c.viewer);
        ensureCentre(land);
        double x = centreX + dx;
        double z = centreZ + dz;
        double range = c.data.mapPanRange() * (double) SQUARES;
        double px = land.blockX() / 8.0;
        double pz = land.blockZ() / 8.0;
        if (!near(x, z, px, pz, range) && !nearOwnLand(x, z, range)) {
            if (!near(centreX, centreZ, px, pz, range)) {
                // Out at a patch of land beyond the range: only moves back toward it count.
                return;
            }
            x = Math.max(px - range, Math.min(px + range, x));
            z = Math.max(pz - range, Math.min(pz + range, z));
        }
        centreX = x;
        centreZ = z;
    }

    private boolean nearOwnLand(double x, double z, double range) {
        for (LandCluster patch : c.data.ownLand(c.viewer)) {
            if (near(x, z, (patch.x() + 0.5) * SQUARES, (patch.z() + 0.5) * SQUARES, range)) {
                return true;
            }
        }
        return false;
    }

    private static boolean near(double x, double z, double cx, double cz, double range) {
        return Math.abs(x - cx) <= range && Math.abs(z - cz) <= range;
    }

    /** Jumps to the next patch of the country's land, largest first, round and round. */
    public void nextCluster() {
        List<LandCluster> patches = c.data.ownLand(c.viewer);
        if (patches.isEmpty()) {
            centre(c.data.land(c.viewer));
            return;
        }
        cluster = cluster + 1 >= patches.size() ? 0 : cluster + 1;
        LandCluster patch = patches.get(cluster);
        centreX = (patch.x() + 0.5) * SQUARES;
        centreZ = (patch.z() + 0.5) * SQUARES;
    }

    // ---- drawing ----

    /** The square at a panel position, from the map's place in the last frame; null when off the map. */
    private int[] squareAt(UiSession ui, float px, float py) {
        Hit map = ui.frame().hitById("map");
        if (map == null || !map.bounds().contains(px, py)) {
            return null;
        }
        float cell = cell();
        int col = (int) Math.floor((px - map.bounds().x()) / cell);
        int row = (int) Math.floor((py - map.bounds().y()) / cell);
        return new int[]{originX() + col, originZ() + row};
    }

    private int originX() {
        return (int) Math.floor(centreX - columns / 2.0);
    }

    private int originZ() {
        return (int) Math.floor(centreZ - rows / 2.0);
    }

    private Chunk chunkAtPointer(UiSession ui, Land land) {
        if (!ui.pointerValid()) {
            return null;
        }
        int[] square = squareAt(ui, ui.pointerX(), ui.pointerY());
        return square == null ? null : c.data.chunk(c.viewer, land, Math.floorDiv(square[0], SQUARES),
                Math.floorDiv(square[1], SQUARES));
    }

    @Override
    public Node<?> render(UiSession ui, float width, float height) {
        Land land = c.data.land(c.viewer);
        ensureCentre(land);
        float cell = cell();
        columns = Math.max(4, (int) Math.floor((width - SIDE - 6) / cell));
        rows = Math.max(4, (int) Math.floor(height / cell));
        Chunk hovered = chunkAtPointer(ui, land);
        Pixels map = draw(land, hovered);
        map.id("map").trackPointer(true)
                .tooltip(hovered == null ? c.t("ui-land-map-tip") : c.t("ui-land-cell", "x", String.valueOf(hovered.x()),
                        "z", String.valueOf(hovered.z()), "owner", owner(hovered)))
                .onClick(click -> click(ui, land))
                .onDrag((dx, dy) -> pan(-dx / cell(), -dy / cell()))
                .onScroll(delta -> zoomBy(-delta));
        Chunk shown = hovered != null ? hovered : c.data.chunk(c.viewer, land, land.x(), land.z());
        Box side = Box.column(info(land, shown), allowance(land), legend(), controls(land))
                .width(SIDE).gap(4).id("side");
        Box frame = Box.column(map).main(Box.Align.CENTER).cross(Box.Align.CENTER).grow(1)
                .background(c.kit.c("surface-sunken")).id("map-frame");
        return Box.row(frame, side).gap(6).id("land");
    }

    private Pixels draw(Land land, Chunk hovered) {
        Kit kit = c.kit;
        Pixels map = Pixels.of(columns, rows, cell());
        int ox = originX();
        int oz = originZ();
        Map<Long, Chunk> chunks = new HashMap<>();
        Map<Long, int[]> ground = new HashMap<>();
        int unknown = kit.c("map-unknown");
        int far = kit.c("map-far");
        int cursor = kit.c("map-cursor");
        int youX = (int) Math.floor(land.blockX() / 8.0);
        int youZ = (int) Math.floor(land.blockZ() / 8.0);
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < columns; col++) {
                int sx = ox + col;
                int sz = oz + row;
                int cx = Math.floorDiv(sx, SQUARES);
                int cz = Math.floorDiv(sz, SQUARES);
                long id = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
                Chunk chunk = chunks.computeIfAbsent(id, k -> c.data.chunk(c.viewer, land, cx, cz));
                int[] colors = ground.computeIfAbsent(id, k -> {
                    int[] t = land.closedWorld() ? null : c.data.terrain(c.viewer, land.world(), cx, cz);
                    return t == null || t.length != 4 ? new int[0] : t;
                });
                int quarter = Math.floorMod(sx, SQUARES) + Math.floorMod(sz, SQUARES) * SQUARES;
                // Unknown ground: a faint checker, so it reads as "not seen" rather than as land.
                int color = colors.length == 4 ? colors[quarter]
                        : Argb.shade(unknown, (quarter == 0 || quarter == 3) ? 0.08 : -0.08);
                if (chunk.tile() != Tile.WILD) {
                    color = Argb.mix(color, kit.c(token(chunk.tile())), tintStrength(chunk.tile()));
                }
                if (land.manager() && !inReach(land, cx, cz)) {
                    color = Argb.mix(color, far, 0.3);
                }
                if (hovered != null && hovered.x() == cx && hovered.z() == cz) {
                    color = Argb.mix(color, cursor, 0.45);
                }
                if (sx == youX && sz == youZ) {
                    color = kit.c("map-you");
                }
                map.set(col, row, 0xFF000000 | color);
            }
        }
        return map;
    }

    private static double tintStrength(Tile tile) {
        return switch (tile) {
            case OWN, ENEMY -> 0.55;
            case ALLY, FOREIGN -> 0.5;
            case CLAIMABLE -> 0.35;
            case CLOSED -> 0.7;
            case WILD -> 0;
        };
    }

    private void click(UiSession ui, Land land) {
        Chunk chunk = chunkAtPointer(ui, land);
        Runnable action = chunk == null ? null : action(ui, land, chunk);
        if (action != null) {
            action.run();
        }
    }

    private static boolean inReach(Land land, int x, int z) {
        return Math.abs(x - land.x()) <= land.reach() && Math.abs(z - land.z()) <= land.reach();
    }

    private Runnable action(UiSession ui, Land land, Chunk chunk) {
        String x = String.valueOf(chunk.x());
        String z = String.valueOf(chunk.z());
        boolean inReach = inReach(land, chunk.x(), chunk.z());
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

    // ---- side panel ----

    private Box info(Land land, Chunk chunk) {
        Kit kit = c.kit;
        boolean inReach = inReach(land, chunk.x(), chunk.z());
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
            return Box.column(kit.muted(c.t("ui-land-no-country"))).id("allowance").height(20);
        }
        return Box.column(
                        Parts.stat(kit, c.t("ui-land-allowance"),
                                Component.text(land.used() + " / " + Parts.limit(c, land.limit()))),
                        kit.bar(Parts.landShare(land.used(), land.limit()), 3, "bar-fill").id("bar"))
                .id("allowance").gap(3).height(20);
    }

    private Box legend() {
        Kit kit = c.kit;
        Box legend = Box.grid(2, (SIDE - 3) / 2, 9).gap(3).id("legend");
        Tile[] shown = {Tile.OWN, Tile.CLAIMABLE, Tile.ALLY, Tile.ENEMY, Tile.FOREIGN, Tile.WILD};
        for (Tile tile : shown) {
            legend.add(Box.row(Shape.rect(kit.c(token(tile))).size(6, 6),
                            Label.of(c.t("ui-land-legend-" + tile.name().toLowerCase())).color(kit.c("text-muted")).grow(1))
                    .id("l-" + tile.name().toLowerCase()).gap(3).cross(Box.Align.CENTER));
        }
        return legend;
    }

    private Box controls(Land land) {
        Kit kit = c.kit;
        List<LandCluster> patches = c.data.ownLand(c.viewer);
        Component mine;
        Component mineTip;
        if (patches.isEmpty()) {
            mine = c.t("ui-land-mine");
            mineTip = c.t("ui-land-mine-none");
        } else {
            int next = cluster + 1 >= patches.size() ? 0 : cluster + 1;
            mine = cluster < 0 ? c.t("ui-land-mine")
                    : c.t("ui-land-mine-count", "n", String.valueOf(cluster + 1), "count", String.valueOf(patches.size()));
            mineTip = c.t("ui-land-mine-tip", "chunks", String.valueOf(patches.get(next).chunks()),
                    "x", String.valueOf(patches.get(next).x() * 16 + 8), "z", String.valueOf(patches.get(next).z() * 16 + 8));
        }
        return Box.column(
                        Box.row(kit.button("mine", mine, mineTip, patches.isEmpty() ? null : this::nextCluster).grow(1),
                                kit.button("center", c.t("ui-land-center"), c.t("ui-land-center-tip"),
                                        () -> centre(land)).grow(1))
                                .gap(3),
                        Box.row(kit.button("zoom-out", Component.text("-"), c.t("ui-land-zoom-tip"),
                                        zoom > 0 ? () -> zoomBy(-1) : null).grow(1),
                                Label.of(c.t("ui-land-zoom", "zoom", String.valueOf(zoom + 1))).color(kit.c("text-muted"))
                                        .center().width(40).id("zoom"),
                                kit.button("zoom-in", Component.text("+"), c.t("ui-land-zoom-tip"),
                                        zoom < ZOOMS.length - 1 ? () -> zoomBy(1) : null).grow(1))
                                .gap(3).cross(Box.Align.CENTER))
                .gap(3).id("controls");
    }

    @Override
    public Component hints() {
        return c.t("ui-land-hints");
    }

    /** The panel position of the middle of a chunk in the last frame, or null when it is off the map. */
    public float[] positionOf(UiSession ui, int chunkX, int chunkZ) {
        Hit map = ui.frame().hitById("map");
        if (map == null) {
            return null;
        }
        Rect b = map.bounds();
        float cell = cell();
        float x = b.x() + ((chunkX * SQUARES + 1) - originX()) * cell;
        float y = b.y() + ((chunkZ * SQUARES + 1) - originZ()) * cell;
        return b.contains(x, y) ? new float[]{x, y} : null;
    }
}
