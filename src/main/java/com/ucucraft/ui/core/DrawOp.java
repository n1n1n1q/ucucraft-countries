package com.ucucraft.ui.core;

import net.kyori.adventure.text.Component;

/**
 * One drawable the renderer keeps alive as a single entity. The key is stable across renders,
 * so an op whose fields did not change costs nothing, and one that did is updated in place.
 * Layers stack toward the viewer: higher layers are drawn in front.
 */
public sealed interface DrawOp permits DrawOp.RectOp, DrawOp.TextOp, DrawOp.ItemOp, DrawOp.PixelsOp {

    String key();

    Rect bounds();

    int layer();

    /**
     * A filled rectangle.
     *
     * @param rotation degrees clockwise on screen, about the rectangle's centre
     */
    record RectOp(String key, Rect bounds, int argb, int layer, float rotation) implements DrawOp {
    }

    /**
     * Text placed so its glyph box fills bounds.
     *
     * @param box   the space layout gave the text; overflowing it is a visual bug
     * @param scale font pixels to panel pixels
     * @param color colour most of the text is in, for contrast checks and previews
     */
    record TextOp(String key, Rect bounds, Rect box, Component text, Label.Align align, float scale, boolean shadow,
                  int layer, int color) implements DrawOp {
    }

    /** An item drawn flat, filling bounds. */
    record ItemOp(String key, Rect bounds, IconRef icon, int layer) implements DrawOp {
    }

    /**
     * One row of square cells, each filled with its own colour, drawn as a single entity (a line
     * of square glyphs from the overlay pack's font). Transparent cells are left empty.
     *
     * @param bounds the row: one cell high, one cell per colour wide
     * @param cell   side of a cell in panel pixels
     */
    record PixelsOp(String key, Rect bounds, int[] colors, float cell, int layer) implements DrawOp {

        @Override
        public boolean equals(Object o) {
            return o instanceof PixelsOp other && other.key.equals(key) && other.bounds.equals(bounds)
                    && other.cell == cell && other.layer == layer && java.util.Arrays.equals(other.colors, colors);
        }

        @Override
        public int hashCode() {
            return key.hashCode() * 31 + java.util.Arrays.hashCode(colors);
        }

        @Override
        public String toString() {
            return "PixelsOp[" + key + ", " + bounds + ", " + colors.length + " cells]";
        }
    }
}
