package com.ucucraft.ui.core;

import java.util.function.IntConsumer;

import net.kyori.adventure.text.Component;

/** An area that reacts to the crosshair: hover, click, tooltip or scroll. */
public record Hit(String key, Rect bounds, int layer, Node.Action action, Component tooltip, boolean disabled,
                  IntConsumer scroll, String sound) {

    public boolean clickable() {
        return action != null && !disabled;
    }
}
