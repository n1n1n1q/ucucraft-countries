package com.ucucraft.ui.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A container: lays out children in a row, a column, a grid, or stacked on top of each other,
 * and optionally paints a background, a border and a hover colour.
 */
public final class Box extends Node<Box> {

    public enum Dir { ROW, COLUMN, STACK, GRID }

    public enum Align { START, CENTER, END, STRETCH, BETWEEN }

    final Dir dir;
    float measuredFor = -1;
    final List<Node<?>> children = new ArrayList<>();
    float gap;
    Insets padding = Insets.NONE;
    Align main = Align.START;
    Align cross = Align.STRETCH;
    int background;
    int hoverBackground;
    int disabledBackground;
    int border;
    float borderWidth = 1;
    Shape.Kind shape = Shape.Kind.RECT;
    float radius = 2;
    int hoverAccent;
    int columns = 1;
    float cellW;
    float cellH;
    int layerBoost;

    private Box(Dir dir, Node<?>... children) {
        this.dir = dir;
        add(children);
    }

    public static Box row(Node<?>... children) {
        return new Box(Dir.ROW, children);
    }

    public static Box column(Node<?>... children) {
        return new Box(Dir.COLUMN, children);
    }

    /** Children drawn over each other, each aligned inside the box. */
    public static Box stack(Node<?>... children) {
        return new Box(Dir.STACK, children);
    }

    /** Fixed-size cells filled row by row. */
    public static Box grid(int columns, float cellW, float cellH) {
        Box box = new Box(Dir.GRID);
        box.columns = Math.max(1, columns);
        box.cellW = cellW;
        box.cellH = cellH;
        return box;
    }

    @Override
    protected Box self() {
        return this;
    }

    public Box add(Node<?>... nodes) {
        for (Node<?> node : nodes) {
            if (node != null) {
                children.add(node);
            }
        }
        return this;
    }

    public Box add(List<? extends Node<?>> nodes) {
        return add(nodes.toArray(Node<?>[]::new));
    }

    public Box gap(float gap) {
        this.gap = gap;
        return this;
    }

    public Box padding(float all) {
        this.padding = Insets.all(all);
        return this;
    }

    public Box padding(float vertical, float horizontal) {
        this.padding = Insets.of(vertical, horizontal);
        return this;
    }

    public Box padding(float top, float right, float bottom, float left) {
        this.padding = new Insets(top, right, bottom, left);
        return this;
    }

    public Box padding(Insets padding) {
        this.padding = padding;
        return this;
    }

    /** Placement along the layout direction; STRETCH is treated as START there. */
    public Box main(Align align) {
        this.main = align;
        return this;
    }

    /** Placement across the layout direction. */
    public Box cross(Align align) {
        this.cross = align;
        return this;
    }

    /** Centres children both ways. */
    public Box center() {
        this.main = Align.CENTER;
        this.cross = Align.CENTER;
        return this;
    }

    public Box background(int argb) {
        this.background = argb;
        return this;
    }

    public Box hover(int argb) {
        this.hoverBackground = argb;
        return this;
    }

    public Box disabledBackground(int argb) {
        this.disabledBackground = argb;
        return this;
    }

    /** A thin strip along the bottom edge while hovered. */
    public Box hoverAccent(int argb) {
        this.hoverAccent = argb;
        return this;
    }

    public Box border(int argb, float width) {
        this.border = argb;
        this.borderWidth = width;
        return this;
    }

    /** Background corners cut by radius pixels; costs two extra entities. */
    public Box rounded(float radius) {
        this.shape = Shape.Kind.ROUNDED;
        this.radius = radius;
        return this;
    }

    /** Draws this subtree above siblings, for overlays such as modals. */
    public Box layerBoost(int layers) {
        this.layerBoost = layers;
        return this;
    }

    public List<Node<?>> children() {
        return children;
    }

    @Override
    public String toString() {
        return "Box" + dir + Arrays.toString(children.toArray());
    }
}
