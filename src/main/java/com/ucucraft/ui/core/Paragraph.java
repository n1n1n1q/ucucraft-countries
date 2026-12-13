package com.ucucraft.ui.core;

/**
 * Plain text in one colour, wrapped to the width it is given. Lines beyond {@link #maxLines}
 * are dropped and the last kept line ends with an ellipsis.
 */
public final class Paragraph extends Node<Paragraph> {

    final String text;
    int color = Argb.WHITE;
    float scale = 1;
    int maxLines = Integer.MAX_VALUE;
    boolean bold;
    Label.Align align = Label.Align.LEFT;
    /** Width used to measure before the parent assigns one. */
    float preferredWidth = 160;

    private Paragraph(String text) {
        this.text = text == null ? "" : text;
        this.shrink = true;
    }

    public static Paragraph of(String text) {
        return new Paragraph(text);
    }

    @Override
    protected Paragraph self() {
        return this;
    }

    public Paragraph color(int argb) {
        this.color = argb;
        return this;
    }

    public Paragraph scale(float scale) {
        this.scale = scale;
        return this;
    }

    public Paragraph maxLines(int maxLines) {
        this.maxLines = Math.max(1, maxLines);
        return this;
    }

    public Paragraph bold(boolean bold) {
        this.bold = bold;
        return this;
    }

    public Paragraph align(Label.Align align) {
        this.align = align;
        return this;
    }

    public Paragraph preferredWidth(float width) {
        this.preferredWidth = width;
        return this;
    }

    @Override
    public String toString() {
        return "Paragraph(" + text + ")";
    }
}
