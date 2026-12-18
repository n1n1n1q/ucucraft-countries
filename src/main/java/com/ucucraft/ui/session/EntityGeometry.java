package com.ucucraft.ui.session;

import com.ucucraft.ui.core.DrawOp.ItemOp;
import com.ucucraft.ui.core.DrawOp.PixelsOp;
import com.ucucraft.ui.core.DrawOp.RectOp;
import com.ucucraft.ui.core.DrawOp.TextOp;
import com.ucucraft.ui.core.FontMetrics;

/**
 * Turns draw ops into display-entity transformations in the panel's local frame (x right, y
 * up, z toward the viewer, in blocks). All entities of a panel stand at its centre, so this is
 * the only place geometry is decided.
 *
 * <p>How the vanilla client draws a text display: glyphs are {@code textPixel} blocks per font
 * pixel; the background spans from half the text width left of the anchor to one pixel past
 * half the width right of it, and from the anchor up by ten pixels per line. A single space
 * therefore gives a background-only rectangle {@code spaceAdvance + 1} pixels wide whose centre
 * sits half a pixel right of the anchor and five pixels above it.
 */
public final class EntityGeometry {

    /** Translation, then rotation about z (radians, counter-clockwise seen by the viewer), then scale. */
    public record Placement(float tx, float ty, float tz, float rotZ, float sx, float sy, float sz) {
    }

    private EntityGeometry() {
    }

    public static double depth(PanelPose pose, int layer, UiConfig.Calibration cal) {
        return layer * cal.layerDepth() * pose.unit();
    }

    public static Placement rect(PanelPose pose, RectOp op, UiConfig.Calibration cal) {
        double u = pose.unit();
        double unitW = (cal.spaceAdvance() + 1) * cal.textPixel();
        double unitH = FontMetrics.LINE_HEIGHT * cal.textPixel();
        double sx = op.bounds().w() * u / unitW;
        double sy = op.bounds().h() * u / unitH;
        double theta = -Math.toRadians(op.rotation());
        double ox = 0.5 * cal.textPixel() * sx;
        double oy = FontMetrics.LINE_HEIGHT / 2.0 * cal.textPixel() * sy;
        double rx = ox * Math.cos(theta) - oy * Math.sin(theta);
        double ry = ox * Math.sin(theta) + oy * Math.cos(theta);
        return new Placement(
                (float) (pose.localX(op.bounds().cx()) - rx),
                (float) (pose.localY(op.bounds().cy()) - ry),
                (float) depth(pose, op.layer(), cal),
                (float) theta, (float) sx, (float) sy, 1f);
    }

    public static Placement text(PanelPose pose, TextOp op, UiConfig.Calibration cal) {
        double u = pose.unit();
        double f = op.scale() * u / cal.textPixel();
        double x = pose.localX(op.bounds().cx()) - cal.textShift() * op.scale() * u;
        double y = pose.localY(op.bounds().bottom());
        return new Placement((float) x, (float) y, (float) depth(pose, op.layer(), cal), 0f, (float) f, (float) f, 1f);
    }

    /** Font pixels per side of the square glyph a {@link PixelsOp} is drawn with (see the overlay pack). */
    public static final int PIXEL_GLYPH = 8;

    /**
     * A row of square glyphs placed like one line of text: the glyph's top is the line's top,
     * so the line box starts at the row and is a text line tall at the glyph's scale.
     */
    public static Placement pixels(PanelPose pose, PixelsOp op, UiConfig.Calibration cal) {
        double u = pose.unit();
        double scale = op.cell() / PIXEL_GLYPH;
        double f = scale * u / cal.textPixel();
        double x = pose.localX(op.bounds().cx()) - cal.textShift() * scale * u;
        double y = pose.localY(op.bounds().y() + FontMetrics.LINE_HEIGHT * scale);
        return new Placement((float) x, (float) y, (float) depth(pose, op.layer(), cal), 0f, (float) f, (float) f, 1f);
    }

    public static Placement item(PanelPose pose, ItemOp op, UiConfig.Calibration cal) {
        double u = pose.unit();
        double s = op.bounds().w() * u / cal.itemUnit();
        double z = depth(pose, op.layer(), cal) + op.bounds().w() * u * cal.itemDepth();
        return new Placement((float) pose.localX(op.bounds().cx()), (float) pose.localY(op.bounds().cy()),
                (float) z, 0f, (float) s, (float) s, (float) (s * cal.itemDepth()));
    }

    /**
     * Where the unit background rectangle's corner ends up after a placement, for checks: cx and
     * cy pick the corner (0 or 1 for left/right and bottom/top).
     */
    public static double[] rectCorner(Placement p, int cx, int cy, UiConfig.Calibration cal) {
        double half = cal.spaceAdvance() / 2.0;
        double x = (cx == 0 ? -half : half + 1) * cal.textPixel() * p.sx();
        double y = (cy == 0 ? 0 : FontMetrics.LINE_HEIGHT) * cal.textPixel() * p.sy();
        double c = Math.cos(p.rotZ());
        double s = Math.sin(p.rotZ());
        return new double[]{p.tx() + x * c - y * s, p.ty() + x * s + y * c};
    }
}
