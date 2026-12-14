package com.ucucraft.ui.session;

/**
 * The screen overlay: how a menu drawn with display entities ends up fixed on the player's
 * screen instead of hanging in the world. The overlay resource pack's vertex shaders recognise
 * the menu's vertices by where they are and draw them at a place on the screen that does not
 * depend on where the camera looks. This class is the Java side of that contract; the shaders
 * are generated from the same constants ({@code OverlayShaders}), and tests run the shader maths
 * through {@link #project} to check the two agree.
 *
 * <p>Vertex positions reach the shaders relative to the camera, in world axes. Every menu entity
 * stands at the viewer's eye, so a vertex sits where its transformation put it:
 * <ul>
 *   <li><b>Panel band</b>: {@link #PANEL_BAND} blocks above the eye. x is the panel's x and y
 *       its y, {@link #HALF} units to half the panel's height (times the player's own size
 *       factor); z is depth toward the viewer. Nothing real is ever drawn that high above a
 *       camera (worlds are at most 4064 blocks tall and draw at most 512 blocks away), so these
 *       vertices are always the menu's.</li>
 *   <li><b>Cursor band</b>: {@link #CURSOR_BAND} blocks above the eye. x and z carry the view
 *       direction the menu opened with, in tenths of a degree times {@link #STEP}, plus the
 *       cursor shape's own offset; the shader puts the cursor where the current view direction
 *       meets a plane in front of that one, so it follows the mouse with no server round trip.</li>
 * </ul>
 * The panel is fitted into {@link #safe} with its own aspect, for the actual window shape the
 * shader reads from the projection matrix.
 *
 * @param safe        part of the screen the panel may cover, in normalised device coordinates
 * @param panelAspect panel width / height the fit assumes
 * @param reachDeg    degrees of view turn that move the cursor from the panel's centre to its top edge
 */
public record Overlay(Viewport.Ndc safe, double panelAspect, double reachDeg) {

    public static final double PANEL_BAND = 100_000;
    public static final double CURSOR_BAND = 200_000;
    /** Half the extent of a band on each axis (the cursor band's x and z are unbounded). */
    public static final double SPAN = 20_000;
    /** Units to half the panel's height. */
    public static final double HALF = 1000;
    /** Units per tenth of a degree in the cursor band. */
    public static final double STEP = 1000;
    /** Depth the overlay is drawn at, in normalised device coordinates, before layering. */
    public static final double DEPTH = 0.97;
    /** Depth per unit toward the viewer. */
    public static final double DEPTH_PER_UNIT = 1e-5;
    /** Units the depth term is clamped to on either side. */
    public static final double DEPTH_CLAMP = 2500;
    /** Cursor depth before its own layering: in front of every panel layer. */
    public static final double CURSOR_DEPTH = 2400;
    /** Pitch the cursor plane follows at most, so there is room to move up and down. */
    public static final double MAX_REF_PITCH = 60;
    /** Below this cosine between the reference and the view, the cursor is not drawn. */
    public static final double MIN_FACING = 0.05;
    /** The cursor stops this far inside the window edge. */
    public static final double CURSOR_EDGE = 0.98;

    /** The plane the cursor moves on, in half panel heights from the eye. */
    public double planeDistance() {
        return 1 / Math.tan(Math.toRadians(reachDeg));
    }

    /** Half the panel's height on screen in normalised device coordinates, at size factor 1. */
    public double halfHeight(double windowAspect) {
        return Math.min(safe.height() / 2, safe.width() / 2 * windowAspect / panelAspect);
    }

    public double centerX() {
        return (safe.left() + safe.right()) / 2;
    }

    public double centerY() {
        return (safe.bottom() + safe.top()) / 2;
    }

    /** Overlay units per panel pixel for a panel of this height at this size factor. */
    public static double unit(int panelHeight, double scale) {
        return 2 * HALF / panelHeight * scale;
    }

    // ---- the view the menu opened with ----

    /** A view direction as the cursor band carries it, in tenths of a degree. */
    public record Reference(int yawTenths, int pitchTenths) {

        public double yawDeg() {
            return yawTenths / 10.0;
        }

        public double pitchDeg() {
            return pitchTenths / 10.0;
        }

        /** Translation that carries this reference, before the cursor's own offset. */
        public double[] translation() {
            return new double[]{yawTenths * STEP, CURSOR_BAND, pitchTenths * STEP};
        }
    }

    public static Reference reference(float yaw, float pitch) {
        double y = yaw % 360;
        if (y >= 180) {
            y -= 360;
        } else if (y < -180) {
            y += 360;
        }
        double p = Math.max(-MAX_REF_PITCH, Math.min(MAX_REF_PITCH, pitch));
        return new Reference((int) Math.round(y * 10), (int) Math.round(p * 10));
    }

    // ---- the pointer ----

    /**
     * Where the view points, in half panel heights from the panel's centre on screen (x right,
     * y up), or null when it faces away from the reference.
     */
    public double[] aim(Reference ref, double[] look) {
        double yaw = Math.toRadians(ref.yawDeg());
        double pitch = Math.toRadians(ref.pitchDeg());
        double[] fwd = PanelPose.direction(yaw, pitch);
        double[] right = {-Math.cos(yaw), 0, -Math.sin(yaw)};
        double[] up = {-Math.sin(yaw) * Math.sin(pitch), Math.cos(pitch), Math.cos(yaw) * Math.sin(pitch)};
        double len = Math.sqrt(dot(look, look));
        double[] d = {look[0] / len, look[1] / len, look[2] / len};
        double facing = dot(d, fwd);
        if (facing < MIN_FACING) {
            return null;
        }
        double t = planeDistance() / facing;
        double[] hit = {d[0] * t, d[1] * t, d[2] * t};
        return new double[]{dot(hit, right), dot(hit, up)};
    }

    /**
     * The panel pixel under the cursor for a view direction, or null when the view faces away.
     * The window's shape does not enter: the panel and the cursor scale with it alike. Only where
     * the shader stops the cursor at the window's edge do the two differ, and that is always
     * outside the panel, which stays inside the safe area.
     */
    public float[] pointer(Reference ref, float yaw, float pitch, int width, int height, double scale) {
        double[] aim = aim(ref, PanelPose.direction(Math.toRadians(yaw), Math.toRadians(pitch)));
        if (aim == null) {
            return null;
        }
        double nx = aim[0] / scale;
        double ny = aim[1] / scale;
        return new float[]{(float) (width / 2.0 + nx * height / 2.0), (float) (height / 2.0 - ny * height / 2.0)};
    }

    // ---- the shader, in Java ----

    /**
     * What the overlay vertex shader does with one camera-relative vertex position: the clip
     * position it writes (w is 1), or null when the vertex is not the overlay's and goes through
     * the game's own transform.
     *
     * @param look       the camera's view direction (any length)
     * @param reversedZ  whether the client uses reversed depth (near is 1)
     */
    public double[] project(double[] p, double windowAspect, double[] look, boolean reversedZ) {
        double h = halfHeight(windowAspect);
        double cx = centerX();
        double cy = centerY();
        double qx = p[0];
        double qy = p[1] - PANEL_BAND;
        double qz = p[2];
        if (Math.abs(qx) < SPAN && Math.abs(qy) < SPAN && Math.abs(qz) < SPAN) {
            return new double[]{cx + qx / HALF * h / windowAspect, cy + qy / HALF * h, depth(qz, reversedZ)};
        }
        qy = p[1] - CURSOR_BAND;
        if (Math.abs(qy) < SPAN) {
            double yawT = Math.floor(qx / STEP + 0.5);
            double pitchT = Math.floor(qz / STEP + 0.5);
            double ox = qx - yawT * STEP;
            double oz = qz - pitchT * STEP;
            double[] aim = aim(new Reference((int) yawT, (int) pitchT), look);
            if (aim == null) {
                return new double[]{2, 2, 2};
            }
            double sx = clamp(cx + aim[0] * h / windowAspect, -CURSOR_EDGE, CURSOR_EDGE);
            double sy = clamp(cy + aim[1] * h, -CURSOR_EDGE, CURSOR_EDGE);
            return new double[]{sx + ox / HALF * h / windowAspect, sy + qy / HALF * h,
                    depth(CURSOR_DEPTH + oz, reversedZ)};
        }
        return null;
    }

    static double depth(double towardViewer, boolean reversedZ) {
        double k = clamp(towardViewer, -DEPTH_CLAMP, DEPTH_CLAMP) * DEPTH_PER_UNIT;
        return reversedZ ? DEPTH + k : -DEPTH - k;
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }
}
