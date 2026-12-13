package com.ucucraft.ui.session;

import com.ucucraft.ui.core.Node;

import net.kyori.adventure.text.Component;

/**
 * One page of a menu. A screen keeps its own state in fields and builds its content from
 * scratch in {@link #render}; the session redraws after every input and on the refresh timer,
 * and only what changed reaches the client.
 */
public abstract class Screen {

    /** Shown in the title bar, after the titles of the screens below it. */
    public abstract Component title();

    /**
     * The content area, {@code width} by {@code height} panel pixels. Called often, so it
     * should read state rather than compute expensive things.
     */
    public abstract Node<?> render(UiSession ui, float width, float height);

    /** Scroll wheel steps not taken by a hovered scroll area; positive is down. */
    public void onScroll(UiSession ui, int delta) {
    }

    /** Movement keys: dx is right (+) or left (-), dy is back (+) or forward (-). Repeats while held. */
    public void onMove(UiSession ui, int dx, int dy) {
    }

    /** The jump key. */
    public void onJump(UiSession ui) {
    }

    /** Ticks between automatic redraws for live data; 0 or less turns them off. */
    public int refreshTicks() {
        return 40;
    }

    /** Status bar text when nothing with a tooltip is under the crosshair; null for the default hints. */
    public Component hints() {
        return null;
    }

    public void onShow(UiSession ui) {
    }

    public void onHide(UiSession ui) {
    }
}
