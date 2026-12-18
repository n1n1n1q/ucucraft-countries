package com.ucucraft.ui.paper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.ucucraft.ui.core.DrawOp;
import com.ucucraft.ui.core.DrawOp.ItemOp;
import com.ucucraft.ui.core.DrawOp.PixelsOp;
import com.ucucraft.ui.core.DrawOp.RectOp;
import com.ucucraft.ui.core.DrawOp.TextOp;
import com.ucucraft.ui.core.Label;
import com.ucucraft.ui.core.Patch;
import com.ucucraft.ui.pack.OverlayPack;
import com.ucucraft.ui.core.Rect;
import com.ucucraft.ui.session.EntityGeometry;
import com.ucucraft.ui.session.EntityGeometry.Placement;
import com.ucucraft.ui.session.Overlay;
import com.ucucraft.ui.session.PanelPose;
import com.ucucraft.ui.session.UiConfig;

import net.kyori.adventure.text.Component;

/**
 * Keeps one display entity per draw op, visible to the viewer alone. Every entity stands at the
 * panel centre facing the viewer; its transformation places it on the panel. Setters only send
 * fields whose value changed, so an update costs what actually differs.
 */
final class EntitySurface {

    private static final Component SPACE = Component.text(" ");
    private static final int NO_WRAP = 4096;
    /** Half the backdrop's size in overlay units: past the window's edge up to 32:9 at any safe area. */
    private static final double BACKDROP = 8_000;

    private final PaperUi ui;
    private final Player viewer;
    private final UiConfig config;
    private final Map<String, Display> entities = new HashMap<>();
    /** Overlay-only entities outside the frame: the backdrop and the cursor. */
    private final List<Display> extras = new ArrayList<>();
    private PanelPose pose;
    private Location anchor;
    /** Added to every placement: the overlay's panel band, or nothing in the world. */
    private double[] offset = {0, 0, 0};

    EntitySurface(PaperUi ui, Player viewer, UiConfig config) {
        this.ui = ui;
        this.viewer = viewer;
        this.config = config;
    }

    void pose(World world, PanelPose pose) {
        this.pose = pose;
        double[] c = pose.center();
        this.anchor = new Location(world, c[0], c[1], c[2], pose.entityYaw(), pose.entityPitch());
        this.offset = new double[]{0, 0, 0};
    }

    /**
     * Draws on the viewer's screen: entities stand unrotated at the eye, and the pack's shaders
     * read their place from where the transformation puts them ({@link Overlay}).
     */
    void overlay(Location eye, PanelPose flat) {
        this.pose = flat;
        this.anchor = new Location(eye.getWorld(), eye.getX(), eye.getY(), eye.getZ(), 0f, 0f);
        this.offset = new double[]{0, Overlay.PANEL_BAND, 0};
    }

    /** The overlay's backdrop over the whole window and the cursor that follows the view. */
    void decorate(Overlay.Reference ref, int backdrop, int cursorEdge, int cursorFill) {
        if (anchor == null || pose == null) {
            return;
        }
        double u = pose.unit();
        float cx = pose.width() / 2f;
        float cy = pose.height() / 2f;
        float big = (float) (BACKDROP / u);
        RectOp shade = new RectOp("backdrop", new Rect(cx - big, cy - big, 2 * big, 2 * big), backdrop, 0, 0);
        Placement p = EntityGeometry.rect(pose, shade, config.calibration());
        extras.add(spawnRect(shade, new Placement(p.tx(), (float) (p.ty() + Overlay.PANEL_BAND),
                (float) -Overlay.DEPTH_CLAMP, 0f, p.sx(), p.sy(), 1f)));
        double[] t = ref.translation();
        float[][] cursor = {{9f, 0f}, {5f, 4f}};
        int[] colors = {cursorEdge, cursorFill};
        for (int i = 0; i < cursor.length; i++) {
            float size = cursor[i][0];
            RectOp op = new RectOp("cursor-" + i, new Rect(cx - size / 2, cy - size / 2, size, size), colors[i], 0, 45);
            Placement c = EntityGeometry.rect(pose, op, config.calibration());
            extras.add(spawnRect(op, new Placement((float) (c.tx() + t[0]), (float) (c.ty() + t[1]),
                    (float) (cursor[i][1] + t[2]), c.rotZ(), c.sx(), c.sy(), 1f)));
        }
    }

    private Display spawnRect(RectOp op, Placement placement) {
        TextDisplay entity = anchor.getWorld().spawn(anchor, TextDisplay.class, e -> {
            ui.tag(e, viewer, op.key());
            e.setBillboard(Display.Billboard.FIXED);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setShadowRadius(0);
            e.setShadowStrength(0);
            e.setViewRange(0.5f);
            e.setLineWidth(NO_WRAP);
            e.setDefaultBackground(false);
            e.setSeeThrough(false);
            e.text(SPACE);
            e.setBackgroundColor(Color.fromARGB(op.argb()));
            transform(e, placement, false);
        });
        viewer.showEntity(ui.plugin(), entity);
        return entity;
    }

    PanelPose pose() {
        return pose;
    }

    int live() {
        return entities.size();
    }

    boolean owns(Entity entity) {
        String key = ui.keyOf(entity);
        return key != null && (entities.get(key) == entity || extras.contains(entity));
    }

    void apply(Patch patch) {
        if (anchor == null) {
            return;
        }
        for (String key : patch.removed()) {
            Display old = entities.remove(key);
            if (old != null) {
                old.remove();
            }
        }
        for (DrawOp op : patch.added()) {
            Display old = entities.remove(op.key());
            if (old != null) {
                old.remove();
            }
            entities.put(op.key(), spawn(op));
        }
        for (DrawOp op : patch.changed()) {
            Display entity = entities.get(op.key());
            if (entity == null || !entity.isValid()) {
                entities.put(op.key(), spawn(op));
            } else {
                update(entity, op, true);
            }
        }
    }

    void clear() {
        for (Display entity : entities.values()) {
            if (entity.isValid()) {
                entity.remove();
            }
        }
        entities.clear();
        for (Display entity : extras) {
            if (entity.isValid()) {
                entity.remove();
            }
        }
        extras.clear();
    }

    int extras() {
        return extras.size();
    }

    private Display spawn(DrawOp op) {
        Class<? extends Display> type = op instanceof ItemOp ? ItemDisplay.class : TextDisplay.class;
        Display entity = anchor.getWorld().spawn(anchor, type, e -> {
            ui.tag(e, viewer, op.key());
            e.setBillboard(Display.Billboard.FIXED);
            e.setBrightness(new Display.Brightness(15, 15));
            e.setShadowRadius(0);
            e.setShadowStrength(0);
            e.setViewRange(0.5f);
            e.setTeleportDuration(0);
            e.setInterpolationDuration(config.animationTicks());
            if (e instanceof TextDisplay text) {
                text.setLineWidth(NO_WRAP);
                text.setDefaultBackground(false);
                text.setSeeThrough(false);
                text.setTextOpacity((byte) -1);
            }
            if (e instanceof ItemDisplay item) {
                item.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.GUI);
            }
            update(e, op, false);
        });
        viewer.showEntity(ui.plugin(), entity);
        return entity;
    }

    private void update(Display entity, DrawOp op, boolean animate) {
        switch (op) {
            case RectOp rect -> {
                TextDisplay text = (TextDisplay) entity;
                text.text(SPACE);
                text.setBackgroundColor(Color.fromARGB(rect.argb()));
                place(entity, EntityGeometry.rect(pose, rect, config.calibration()), false);
            }
            case TextOp textOp -> {
                TextDisplay text = (TextDisplay) entity;
                text.text(textOp.text());
                text.setBackgroundColor(Color.fromARGB(0));
                text.setShadowed(textOp.shadow());
                text.setAlignment(switch (textOp.align()) {
                    case LEFT -> TextDisplay.TextAlignment.LEFT;
                    case CENTER -> TextDisplay.TextAlignment.CENTER;
                    case RIGHT -> TextDisplay.TextAlignment.RIGHT;
                });
                place(entity, EntityGeometry.text(pose, textOp, config.calibration()), false);
            }
            case PixelsOp pixels -> {
                TextDisplay text = (TextDisplay) entity;
                text.text(pixelRow(pixels.colors()));
                text.setBackgroundColor(Color.fromARGB(0));
                text.setShadowed(false);
                text.setAlignment(TextDisplay.TextAlignment.LEFT);
                place(entity, EntityGeometry.pixels(pose, pixels, config.calibration()), false);
            }
            case ItemOp itemOp -> {
                ItemDisplay item = (ItemDisplay) entity;
                ItemStack stack = ui.icons().resolve(itemOp.icon());
                ItemStack shown = item.getItemStack();
                if (shown == null || !shown.isSimilar(stack) || shown.getAmount() != stack.getAmount()) {
                    item.setItemStack(stack);
                }
                place(entity, EntityGeometry.item(pose, itemOp, config.calibration()),
                        turnsItems(config.calibration()));
            }
        }
        if (animate && config.animationTicks() > 0) {
            entity.setInterpolationDelay(0);
        }
    }

    /**
     * A row of cells as text in the overlay pack's map font: each cell is the square glyph and
     * a one-pixel back step (glyphs advance one pixel past their width), runs of one colour
     * share a component, and transparent cells are a blank of the same width.
     */
    static Component pixelRow(int[] colors) {
        net.kyori.adventure.text.TextComponent.Builder row = Component.text().font(OverlayPack.MAP_FONT);
        StringBuilder run = new StringBuilder();
        int runColor = 0;
        for (int i = 0; i <= colors.length; i++) {
            int color = i < colors.length ? colors[i] : 0;
            boolean blank = i < colors.length && (color >>> 24) == 0;
            boolean flush = i == colors.length || blank || (run.length() > 0 && color != runColor);
            if (flush && run.length() > 0) {
                row.append(Component.text(run.toString(), net.kyori.adventure.text.format.TextColor.color(runColor & 0xFFFFFF)));
                run.setLength(0);
            }
            if (i == colors.length) {
                break;
            }
            if (blank) {
                row.append(Component.text(OverlayPack.MAP_BLANK));
            } else {
                runColor = color;
                run.append(OverlayPack.MAP_SQUARE).append(OverlayPack.MAP_BACK);
            }
        }
        return row.build();
    }

    /**
     * Whether item displays get a half turn about y. The client's item display renderer turns
     * every item half a turn before drawing it (26.4 {@code DisplayRenderer.ItemDisplayRenderer}),
     * which leaves an item in its inventory pose facing away from the panel's viewer: flat items
     * mirrored, blocks and heads seen from behind. The panel undoes that turn; the item-flip
     * calibration adds one back for packs whose models face the other way.
     */
    static boolean turnsItems(UiConfig.Calibration cal) {
        return !cal.itemFlip();
    }

    private void place(Display entity, Placement p, boolean flipY) {
        transform(entity, new Placement((float) (p.tx() + offset[0]), (float) (p.ty() + offset[1]),
                (float) (p.tz() + offset[2]), p.rotZ(), p.sx(), p.sy(), p.sz()), flipY);
    }

    private static void transform(Display entity, Placement p, boolean flipY) {
        Quaternionf left = new Quaternionf().rotateZ(p.rotZ());
        if (flipY) {
            left.rotateY((float) Math.PI);
        }
        entity.setTransformation(new Transformation(new Vector3f(p.tx(), p.ty(), p.tz()), left,
                new Vector3f(p.sx(), p.sy(), p.sz()), new Quaternionf()));
    }

    /** Label alignment as the display entity names it; exposed for the self test. */
    static TextDisplay.TextAlignment alignment(Label.Align align) {
        return switch (align) {
            case LEFT -> TextDisplay.TextAlignment.LEFT;
            case CENTER -> TextDisplay.TextAlignment.CENTER;
            case RIGHT -> TextDisplay.TextAlignment.RIGHT;
        };
    }

    Map<String, Display> entities() {
        return entities;
    }
}
