package com.ucucraft.ui.core;

import java.util.function.IntConsumer;

import net.kyori.adventure.text.Component;

/** An area that reacts to the crosshair: hover, click, tooltip or scroll. */
public record Hit(String key, Rect bounds, int layer, Node.Action action, Component tooltip, boolean disabled,
                  IntConsumer scroll, String sound, Node.Drag drag, boolean tracks) {

    public Hit(String key, Rect bounds, int layer, Node.Action action, Component tooltip, boolean disabled,
               IntConsumer scroll, String sound) {
        this(key, bounds, layer, action, tooltip, disabled, scroll, sound, null, false);
    }

    public boolean clickable() {
        return action != null && !disabled;
    }
}
