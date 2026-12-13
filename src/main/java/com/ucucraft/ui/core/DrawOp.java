package com.ucucraft.ui.core;

import net.kyori.adventure.text.Component;

/**
 * One drawable the renderer keeps alive as a single entity. The key is stable across renders,
 * so an op whose fields did not change costs nothing, and one that did is updated in place.
 * Layers stack toward the viewer: higher layers are drawn in front.
 */
public sealed interface DrawOp permits DrawOp.RectOp, DrawOp.TextOp, DrawOp.ItemOp {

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
}
