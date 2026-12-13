package com.ucucraft.ui.core;

import java.util.Objects;

/**
 * What an icon shows. The key identifies the picture (two refs with the same key draw the
 * same), the handle is whatever the renderer needs to draw it, such as an ItemStack. Layout and
 * tests only ever look at the key.
 */
public final class IconRef {

    private final String key;
    private final Object handle;

    public IconRef(String key, Object handle) {
        this.key = Objects.requireNonNull(key);
        this.handle = handle;
    }

    public static IconRef of(String key) {
        return new IconRef(key, null);
    }

    public String key() {
        return key;
    }

    public Object handle() {
        return handle;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof IconRef other && other.key.equals(key);
    }

    @Override
    public int hashCode() {
        return key.hashCode();
    }

    @Override
    public String toString() {
        return key;
    }
}
