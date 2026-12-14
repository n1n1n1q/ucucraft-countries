package com.ucucraft.ui.core;

import java.util.Arrays;

/**
 * A grid of square cells, each its own colour: a map or a picture. Each row is drawn as one
 * entity however many cells it has, so a grid of hundreds of cells costs only as many
 * entities as it has rows. Needs the overlay pack, whose font holds the square glyph.
 */
public final class Pixels extends Node<Pixels> {

    final int columns;
    final int rows;
    final float cell;
    final int[] colors;

    private Pixels(int columns, int rows, float cell) {
        this.columns = columns;
        this.rows = rows;
        this.cell = cell;
        this.colors = new int[columns * rows];
        this.width = columns * cell;
        this.height = rows * cell;
    }

    /** An empty (transparent) grid of columns by rows cells, each cell panel pixels square. */
    public static Pixels of(int columns, int rows, float cell) {
        return new Pixels(Math.max(1, columns), Math.max(1, rows), cell);
    }

    @Override
    protected Pixels self() {
        return this;
    }

    public Pixels set(int column, int row, int argb) {
        if (column >= 0 && column < columns && row >= 0 && row < rows) {
            colors[row * columns + column] = argb;
        }
        return this;
    }

    public int get(int column, int row) {
        return colors[row * columns + column];
    }

    public int columns() {
        return columns;
    }

    public int rows() {
        return rows;
    }

    public float cell() {
        return cell;
    }

    int[] row(int row) {
        return Arrays.copyOfRange(colors, row * columns, (row + 1) * columns);
    }

    @Override
    public String toString() {
        return "Pixels(" + columns + "x" + rows + ")";
    }
}
