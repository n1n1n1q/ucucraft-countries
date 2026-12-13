package com.ucucraft.ui.core;

/** Empty space: a fixed gap, or with {@link #grow} a spring that pushes siblings apart. */
public final class Spacer extends Node<Spacer> {

    private Spacer() {
    }

    public static Spacer of(float size) {
        Spacer spacer = new Spacer();
        spacer.width = size;
        spacer.height = size;
        return spacer;
    }

    public static Spacer fill() {
        Spacer spacer = new Spacer();
        spacer.width = 0;
        spacer.height = 0;
        spacer.grow = 1;
        return spacer;
    }

    @Override
    protected Spacer self() {
        return this;
    }

    @Override
    public String toString() {
        return "Spacer";
    }
}
