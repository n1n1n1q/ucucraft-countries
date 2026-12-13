package com.ucucraft.ui.core;

/**
 * A filled shape that takes its box. Each is built from a few rectangles, since a rectangle is
 * what a display entity can draw: rounded uses three, a circle stacks strips, a diamond and a
 * line are rotated rectangles.
 */
public final class Shape extends Node<Shape> {

    public enum Kind {
        RECT, ROUNDED, DIAMOND, CIRCLE,
        /** From the bottom-left corner to the top-right (rising) or top-left to bottom-right. */
        LINE
    }

    final Kind kind;
    int color;
    int hoverColor;
    float thickness = 1;
    boolean rising = true;
    float radius = 2;

    private Shape(Kind kind, int color) {
        this.kind = kind;
        this.color = color;
    }

    public static Shape of(Kind kind, int color) {
        return new Shape(kind, color);
    }

    public static Shape rect(int color) {
        return new Shape(Kind.RECT, color);
    }

    @Override
    protected Shape self() {
        return this;
    }

    public Shape hover(int argb) {
        this.hoverColor = argb;
        return this;
    }

    public Shape thickness(float thickness) {
        this.thickness = thickness;
        return this;
    }

    public Shape rising(boolean rising) {
        this.rising = rising;
        return this;
    }

    public Shape radius(float radius) {
        this.radius = radius;
        return this;
    }

    @Override
    public String toString() {
        return "Shape(" + kind + ")";
    }
}
