package com.ucucraft.ui.core;

import net.kyori.adventure.text.Component;

/**
 * One line of styled text. When the box is too narrow the text first shrinks (down to
 * {@link #minScale}) and then, if it is a single run of plain text, gets an ellipsis.
 */
public final class Label extends Node<Label> {

    public enum Align { LEFT, CENTER, RIGHT }

    final Component text;
    float scale = 1;
    float minScale = 1f;
    Align align = Align.LEFT;
    boolean shadow;
    int color = Argb.WHITE;
    boolean colorSet;

    private Label(Component text) {
        this.text = text;
        this.shrink = true;
    }

    public static Label of(Component text) {
        return new Label(text);
    }

    public static Label of(String text) {
        return new Label(Component.text(text));
    }

    @Override
    protected Label self() {
        return this;
    }

    public Label scale(float scale) {
        this.scale = scale;
        return this;
    }

    /** Smallest scale the label may shrink to before it is cut instead. */
    public Label minScale(float minScale) {
        this.minScale = minScale;
        return this;
    }

    public Label align(Align align) {
        this.align = align;
        return this;
    }

    public Label center() {
        this.align = Align.CENTER;
        return this;
    }

    public Label right() {
        this.align = Align.RIGHT;
        return this;
    }

    public Label shadow(boolean shadow) {
        this.shadow = shadow;
        return this;
    }

    /** Colour for the parts of the text that do not set their own. */
    public Label color(int argb) {
        this.color = argb;
        this.colorSet = true;
        return this;
    }

    public Component text() {
        return text;
    }

    @Override
    public String toString() {
        return "Label(" + FontMetrics.plain(text) + ")";
    }
}
