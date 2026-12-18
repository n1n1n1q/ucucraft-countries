package com.ucucraft.ui.core;

import java.util.function.IntConsumer;

import net.kyori.adventure.text.Component;

/**
 * One element of a screen. Screens build a fresh tree on every render; layout measures and
 * places it, and the reconciler turns the result into the few entity changes that differ from
 * what the player already sees. Give interactive or frequently changing nodes an {@link #id},
 * so their key survives siblings being added or removed.
 */
public abstract class Node<T extends Node<T>> {

    /** Size chosen by the content. */
    public static final float AUTO = -1;

    String id;
    float width = AUTO;
    float height = AUTO;
    float grow;
    boolean shrink;
    Action onClick;
    Component tooltip;
    boolean disabled;
    IntConsumer onScroll;
    String sound;
    Drag onDrag;
    boolean tracksPointer;

    // Layout results, filled in by Layout.
    float measuredW;
    float measuredH;
    Rect bounds = Rect.EMPTY;
    String key;

    protected abstract T self();

    /** Stable identity among siblings; also what hover and clicks are matched by. */
    public T id(String id) {
        this.id = id;
        return self();
    }

    public T width(float width) {
        this.width = width;
        return self();
    }

    public T height(float height) {
        this.height = height;
        return self();
    }

    public T size(float width, float height) {
        this.width = width;
        this.height = height;
        return self();
    }

    /** Share of the parent's spare main-axis space this node takes. */
    public T grow(float weight) {
        this.grow = weight;
        return self();
    }

    /** Whether the node may be narrowed below its content when the parent runs out of room. */
    public T shrink(boolean shrink) {
        this.shrink = shrink;
        return self();
    }

    public T onClick(Action action) {
        this.onClick = action;
        return self();
    }

    public T onClick(Runnable action) {
        this.onClick = action == null ? null : click -> action.run();
        return self();
    }

    /** Shown in the status bar while the crosshair is over this node. */
    public T tooltip(Component tooltip) {
        this.tooltip = tooltip;
        return self();
    }

    /** Drawn muted and ignores clicks; the tooltip still explains why. */
    public T disabled(boolean disabled) {
        this.disabled = disabled;
        return self();
    }

    /** Receives scroll-wheel steps while hovered: positive is down. */
    public T onScroll(IntConsumer handler) {
        this.onScroll = handler;
        return self();
    }

    /**
     * Receives pointer movement, in panel pixels, while the secondary button is held over this
     * node (and after the pointer leaves it, until the button is let go).
     */
    public T onDrag(Drag handler) {
        this.onDrag = handler;
        return self();
    }

    /** Redraw whenever the pointer moves over this node, not only when it enters or leaves. */
    public T trackPointer(boolean track) {
        this.tracksPointer = track;
        return self();
    }

    /** Sound key played on click instead of the default. */
    public T sound(String sound) {
        this.sound = sound;
        return self();
    }

    public String id() {
        return id;
    }

    public Rect bounds() {
        return bounds;
    }

    public String key() {
        return key;
    }

    boolean hasHit() {
        return onClick != null || tooltip != null || onScroll != null || disabled || onDrag != null || tracksPointer;
    }

    boolean clickable() {
        return onClick != null && !disabled;
    }

    /** What a node does when clicked. */
    @FunctionalInterface
    public interface Action {
        void run(Click click);
    }

    /** Pointer movement during a drag, in panel pixels: right and down are positive. */
    @FunctionalInterface
    public interface Drag {
        void by(float dx, float dy);
    }

    public enum Click {
        PRIMARY, SECONDARY
    }
}
