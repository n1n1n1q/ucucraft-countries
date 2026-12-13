package com.ucucraft.ui.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What must change on the client to go from one frame to the next: ops to create, ops whose
 * fields differ, and keys to drop. Unchanged ops are absent, so a re-render that changes one
 * hover colour sends one entity update.
 */
public record Patch(List<DrawOp> added, List<DrawOp> changed, List<String> removed) {

    public static final Patch NONE = new Patch(List.of(), List.of(), List.of());

    public boolean isEmpty() {
        return added.isEmpty() && changed.isEmpty() && removed.isEmpty();
    }

    public int size() {
        return added.size() + changed.size() + removed.size();
    }

    /**
     * Compares what is on screen with the next frame. An op whose key now names a different kind
     * of drawable is removed and added, since it needs a different entity.
     *
     * @throws IllegalArgumentException when the next frame repeats a key
     */
    public static Patch diff(Map<String, DrawOp> live, List<DrawOp> next) {
        List<DrawOp> added = new ArrayList<>();
        List<DrawOp> changed = new ArrayList<>();
        List<String> removed = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (DrawOp op : next) {
            if (!seen.add(op.key())) {
                throw new IllegalArgumentException("Duplicate draw key " + op.key());
            }
            DrawOp old = live.get(op.key());
            if (old == null) {
                added.add(op);
            } else if (old.getClass() != op.getClass()) {
                removed.add(op.key());
                added.add(op);
            } else if (!old.equals(op)) {
                changed.add(op);
            }
        }
        for (String key : live.keySet()) {
            if (!seen.contains(key)) {
                removed.add(key);
            }
        }
        return new Patch(added, changed, removed);
    }
}
