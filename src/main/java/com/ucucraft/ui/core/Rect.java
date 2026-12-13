package com.ucucraft.ui.core;

/** Axis-aligned rectangle in panel pixels. The origin is the panel's top-left corner and y grows downward. */
public record Rect(float x, float y, float w, float h) {

    public static final Rect EMPTY = new Rect(0, 0, 0, 0);

    public float right() {
        return x + w;
    }

    public float bottom() {
        return y + h;
    }

    public float cx() {
        return x + w / 2;
    }

    public float cy() {
        return y + h / 2;
    }

    public boolean contains(float px, float py) {
        return px >= x && py >= y && px < x + w && py < y + h;
    }

    /** True when the two share area larger than the tolerance on both axes; touching edges do not count. */
    public boolean overlaps(Rect other, float tolerance) {
        return x + tolerance < other.right() && other.x + tolerance < right()
                && y + tolerance < other.bottom() && other.y + tolerance < bottom();
    }

    /** True when this rectangle lies inside the other, allowing the tolerance on every edge. */
    public boolean within(Rect outer, float tolerance) {
        return x >= outer.x - tolerance && y >= outer.y - tolerance
                && right() <= outer.right() + tolerance && bottom() <= outer.bottom() + tolerance;
    }

    public Rect inset(Insets insets) {
        return new Rect(x + insets.left(), y + insets.top(),
                Math.max(0, w - insets.left() - insets.right()), Math.max(0, h - insets.top() - insets.bottom()));
    }

    public Rect translate(float dx, float dy) {
        return new Rect(x + dx, y + dy, w, h);
    }

    public float area() {
        return Math.max(0, w) * Math.max(0, h);
    }

    @Override
    public String toString() {
        return String.format(java.util.Locale.ROOT, "[%.1f,%.1f %.1fx%.1f]", x, y, w, h);
    }
}
