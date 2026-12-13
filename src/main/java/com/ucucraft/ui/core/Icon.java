package com.ucucraft.ui.core;

/** An item drawn flat, such as a banner, a block or a player head. */
public final class Icon extends Node<Icon> {

    final IconRef ref;

    private Icon(IconRef ref, float size) {
        this.ref = ref;
        this.width = size;
        this.height = size;
    }

    public static Icon of(IconRef ref, float size) {
        return new Icon(ref, size);
    }

    @Override
    protected Icon self() {
        return this;
    }

    @Override
    public String toString() {
        return "Icon(" + ref.key() + ")";
    }
}
