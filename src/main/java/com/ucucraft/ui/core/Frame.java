package com.ucucraft.ui.core;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The result of laying out a screen: what to draw and where the crosshair can act. */
public final class Frame {

    public static final Frame EMPTY = new Frame(Rect.EMPTY, List.of(), List.of());

    private final Rect panel;
    private final List<DrawOp> ops;
    private final List<Hit> hits;

    public Frame(Rect panel, List<DrawOp> ops, List<Hit> hits) {
        this.panel = panel;
        this.ops = Collections.unmodifiableList(new ArrayList<>(ops));
        this.hits = Collections.unmodifiableList(new ArrayList<>(hits));
    }

    public Rect panel() {
        return panel;
    }

    public List<DrawOp> ops() {
        return ops;
    }

    public List<Hit> hits() {
        return hits;
    }

    /** The front-most area under the point; ties go to the one laid out last (the innermost). */
    public Hit hitAt(float x, float y) {
        Hit best = null;
        for (Hit hit : hits) {
            if (hit.bounds().contains(x, y) && (best == null || hit.layer() >= best.layer())) {
                best = hit;
            }
        }
        return best;
    }

    /** The front-most scrollable area under the point. */
    public Hit scrollAt(float x, float y) {
        Hit best = null;
        for (Hit hit : hits) {
            if (hit.scroll() != null && hit.bounds().contains(x, y) && (best == null || hit.layer() >= best.layer())) {
                best = hit;
            }
        }
        return best;
    }

    public Hit hit(String key) {
        for (Hit hit : hits) {
            if (hit.key().equals(key)) {
                return hit;
            }
        }
        return null;
    }

    /** The first hit whose key ends with this id, for tests and diagnostics. */
    public Hit hitById(String id) {
        for (Hit hit : hits) {
            if (hit.key().endsWith("/" + id)) {
                return hit;
            }
        }
        return null;
    }
}
