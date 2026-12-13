package com.ucucraft.ui.core;

/** Space inside a box's edges, in panel pixels. */
public record Insets(float top, float right, float bottom, float left) {

    public static final Insets NONE = new Insets(0, 0, 0, 0);

    public static Insets all(float value) {
        return new Insets(value, value, value, value);
    }

    public static Insets of(float vertical, float horizontal) {
        return new Insets(vertical, horizontal, vertical, horizontal);
    }

    public float horizontal() {
        return left + right;
    }

    public float vertical() {
        return top + bottom;
    }
}
