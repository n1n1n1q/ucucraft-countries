package com.ucucraft.ui.session;

/**
 * Where a panel hangs in the world and how panel pixels map onto it. Built from the viewer's
 * eye and view direction; everything is plain doubles so it can be tested without a server.
 *
 * <p>Axes follow Minecraft: yaw 0 looks toward +Z, yaw grows clockwise seen from above, and
 * positive pitch looks down. The panel's local frame has x to the viewer's right, y up and z
 * toward the viewer; display entities get that frame from {@link #entityYaw()} and
 * {@link #entityPitch()}.
 */
public final class PanelPose {

    private final double[] eye;
    private final double[] center;
    private final double[] right;
    private final double[] up;
    private final double[] normal;
    private final float entityYaw;
    private final float entityPitch;
    private final double unit;
    private final int width;
    private final int height;
    private final double distance;

    private PanelPose(double[] eye, double[] center, double[] right, double[] up, double[] normal,
                      float entityYaw, float entityPitch, double unit, int width, int height, double distance) {
        this.eye = eye;
        this.center = center;
        this.right = right;
        this.up = up;
        this.normal = normal;
        this.entityYaw = entityYaw;
        this.entityPitch = entityPitch;
        this.unit = unit;
        this.width = width;
        this.height = height;
        this.distance = distance;
    }

    /**
     * Hangs a panel in the line of sight.
     *
     * @param maxPitch the panel tilts with the view up to this many degrees, so looking at
     *                 the floor when opening still puts it at a readable angle
     */
    public static PanelPose create(double ex, double ey, double ez, float yaw, float pitch, Viewport.Fit fit,
                                   int panelWidth, int panelHeight, double maxPitch) {
        double p = Math.toRadians(Math.max(-maxPitch, Math.min(maxPitch, pitch)));
        double y = Math.toRadians(yaw);
        double[] forward = direction(y, p);
        double[] right = {-Math.cos(y), 0, -Math.sin(y)};
        double[] up = {-Math.sin(y) * Math.sin(p), Math.cos(p), Math.cos(y) * Math.sin(p)};
        double[] eye = {ex, ey, ez};
        double[] center = new double[3];
        for (int i = 0; i < 3; i++) {
            center[i] = eye[i] + forward[i] * fit.distance() + up[i] * fit.lift();
        }
        double[] normal = {-forward[0], -forward[1], -forward[2]};
        return new PanelPose(eye, center, right, up, normal, wrap(yaw + 180f), (float) -Math.toDegrees(p),
                fit.unit(panelHeight), panelWidth, panelHeight, fit.distance());
    }

    /**
     * A panel in its own frame, centred on the origin with x right, y up and z toward the
     * viewer, for the screen overlay: entities stand unrotated and their transformations carry
     * the overlay's coordinates ({@link Overlay}).
     *
     * @param unit overlay units per panel pixel
     */
    public static PanelPose flat(int panelWidth, int panelHeight, double unit) {
        return new PanelPose(new double[]{0, 0, 1}, new double[]{0, 0, 0}, new double[]{1, 0, 0},
                new double[]{0, 1, 0}, new double[]{0, 0, 1}, 0f, 0f, unit, panelWidth, panelHeight, 0);
    }

    /** Unit vector of a view direction. */
    public static double[] direction(double yawRad, double pitchRad) {
        return new double[]{-Math.sin(yawRad) * Math.cos(pitchRad), -Math.sin(pitchRad), Math.cos(yawRad) * Math.cos(pitchRad)};
    }

    private static float wrap(float degrees) {
        float d = degrees % 360f;
        if (d >= 180f) {
            d -= 360f;
        } else if (d < -180f) {
            d += 360f;
        }
        return d;
    }

    /**
     * Where a look from this eye position hits the panel, in panel pixels, or null when the
     * look points away from it. Points outside the panel are returned too.
     */
    public float[] pointer(double ex, double ey, double ez, float yaw, float pitch) {
        double[] d = direction(Math.toRadians(yaw), Math.toRadians(pitch));
        double denom = dot(d, normal);
        if (denom > -1e-6) {
            return null;
        }
        double[] toCenter = {center[0] - ex, center[1] - ey, center[2] - ez};
        double t = dot(toCenter, normal) / denom;
        if (t <= 0) {
            return null;
        }
        double[] rel = {ex + d[0] * t - center[0], ey + d[1] * t - center[1], ez + d[2] * t - center[2]};
        double lx = dot(rel, right);
        double ly = dot(rel, up);
        return new float[]{(float) (width / 2.0 + lx / unit), (float) (height / 2.0 - ly / unit)};
    }

    /** World position of a panel pixel, z layers toward the viewer. */
    public double[] world(float px, float py, double z) {
        double lx = (px - width / 2.0) * unit;
        double ly = (height / 2.0 - py) * unit;
        double[] out = new double[3];
        for (int i = 0; i < 3; i++) {
            out[i] = center[i] + right[i] * lx + up[i] * ly + normal[i] * z;
        }
        return out;
    }

    /** Panel pixel x to the local x the entity transformation uses. */
    public double localX(double px) {
        return (px - width / 2.0) * unit;
    }

    /** Panel pixel y (down) to the local y (up) the entity transformation uses. */
    public double localY(double py) {
        return (height / 2.0 - py) * unit;
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    public double[] eye() {
        return eye.clone();
    }

    public double[] center() {
        return center.clone();
    }

    public double[] right() {
        return right.clone();
    }

    public double[] up() {
        return up.clone();
    }

    public double[] normal() {
        return normal.clone();
    }

    public float entityYaw() {
        return entityYaw;
    }

    public float entityPitch() {
        return entityPitch;
    }

    /** Blocks per panel pixel. */
    public double unit() {
        return unit;
    }

    public double distance() {
        return distance;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }
}
