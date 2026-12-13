package com.ucucraft.ui.paper;

import java.util.HashMap;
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
import com.ucucraft.ui.core.DrawOp.RectOp;
import com.ucucraft.ui.core.DrawOp.TextOp;
import com.ucucraft.ui.core.Label;
import com.ucucraft.ui.core.Patch;
import com.ucucraft.ui.session.EntityGeometry;
import com.ucucraft.ui.session.EntityGeometry.Placement;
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

    private final PaperUi ui;
    private final Player viewer;
    private final UiConfig config;
    private final Map<String, Display> entities = new HashMap<>();
    private PanelPose pose;
    private Location anchor;

    EntitySurface(PaperUi ui, Player viewer, UiConfig config) {
        this.ui = ui;
        this.viewer = viewer;
        this.config = config;
    }

    void pose(World world, PanelPose pose) {
        this.pose = pose;
        double[] c = pose.center();
        this.anchor = new Location(world, c[0], c[1], c[2], pose.entityYaw(), pose.entityPitch());
    }

    PanelPose pose() {
        return pose;
    }

    int live() {
        return entities.size();
    }

    boolean owns(Entity entity) {
        String key = ui.keyOf(entity);
        return key != null && entities.get(key) == entity;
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
                item.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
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
                transform(entity, EntityGeometry.rect(pose, rect, config.calibration()), false);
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
                transform(entity, EntityGeometry.text(pose, textOp, config.calibration()), false);
            }
            case ItemOp itemOp -> {
                ItemDisplay item = (ItemDisplay) entity;
                ItemStack stack = ui.icons().resolve(itemOp.icon());
                ItemStack shown = item.getItemStack();
                if (shown == null || !shown.isSimilar(stack) || shown.getAmount() != stack.getAmount()) {
                    item.setItemStack(stack);
                }
                transform(entity, EntityGeometry.item(pose, itemOp, config.calibration()),
                        config.calibration().itemFlip());
            }
        }
        if (animate && config.animationTicks() > 0) {
            entity.setInterpolationDelay(0);
        }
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
