package com.ucucraft.ui.session;

/**
 * Perspective maths for a flat panel hanging in front of the camera. Positions on screen are
 * in normalised device coordinates: -1 is the left or bottom edge, +1 the right or top edge.
 */
public final class Viewport {

    private Viewport() {
    }

    /** A rectangle on screen in normalised device coordinates. */
    public record Ndc(double left, double right, double bottom, double top) {

        public double width() {
            return right - left;
        }

        public double height() {
            return top - bottom;
        }

        public boolean within(Ndc outer, double tolerance) {
            return left >= outer.left - tolerance && right <= outer.right + tolerance
                    && bottom >= outer.bottom - tolerance && top <= outer.top + tolerance;
        }

        public boolean overlaps(Ndc other) {
            return left < other.right && other.left < right && bottom < other.top && other.bottom < top;
        }
    }

    /**
     * Physical size and placement of the panel.
     *
     * @param height  panel height in blocks
     * @param width   panel width in blocks
     * @param lift    how far above the line of sight the panel centre sits, in blocks
     * @param distance from the eye to the panel plane, in blocks
     */
    public record Fit(double width, double height, double lift, double distance) {

        public double unit(int panelHeightPx) {
            return height / panelHeightPx;
        }

        /** Shrinks or grows the panel without changing where it sits relative to the crosshair. */
        public Fit scaled(double factor) {
            return new Fit(width * factor, height * factor, lift * factor, distance);
        }

        /** The same angular size at another distance. */
        public Fit at(double newDistance) {
            double k = newDistance / distance;
            return new Fit(width * k, height * k, lift * k, newDistance);
        }
    }

    /**
     * Sizes the panel to fill the safe area as far as it can on the narrowest supported screen
     * at the smallest supported field of view. Wider screens and wider views only make it
     * smaller on screen, so it fits everywhere in the supported range.
     *
     * @param panelAspect panel width / height
     * @param minFovDeg   smallest vertical field of view to fit, in degrees
     * @param minAspect   narrowest screen to fit, width / height
     */
    public static Fit fit(double panelAspect, double distance, double minFovDeg, double minAspect, Ndc safe) {
        double t = Math.tan(Math.toRadians(minFovDeg) / 2);
        double maxByHeight = safe.height();
        double maxByWidth = safe.width() * minAspect / panelAspect;
        double ndcHeight = Math.min(maxByHeight, maxByWidth);
        double height = ndcHeight * distance * t;
        double centre = (safe.top() + safe.bottom()) / 2;
        return new Fit(height * panelAspect, height, centre * distance * t, distance);
    }

    /** Where the panel lands on a screen of this aspect at this field of view. */
    public static Ndc project(Fit fit, double fovDeg, double aspect) {
        double t = Math.tan(Math.toRadians(fovDeg) / 2);
        double scaleY = 1 / (fit.distance() * t);
        double scaleX = scaleY / aspect;
        double cy = fit.lift() * scaleY;
        double halfH = fit.height() / 2 * scaleY;
        double halfW = fit.width() / 2 * scaleX;
        return new Ndc(-halfW, halfW, cy - halfH, cy + halfH);
    }

    /**
     * The field of view the client renders with while standing still: its base FOV times the
     * movement-speed factor the client applies (speed widens it, slowness narrows it).
     */
    public static double effectiveFov(double baseFovDeg, double movementSpeed, double walkSpeed, double fovEffectScale) {
        double modifier = 1;
        if (walkSpeed != 0 && !Double.isNaN(movementSpeed)) {
            modifier = (movementSpeed / walkSpeed + 1) / 2;
        }
        modifier = Math.max(0.1, Math.min(1.5, modifier));
        return baseFovDeg * (1 + (modifier - 1) * fovEffectScale);
    }
}
