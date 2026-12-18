package com.ucucraft.ui.core;

import java.util.ArrayList;
import java.util.List;

import com.ucucraft.ui.core.DrawOp.ItemOp;
import com.ucucraft.ui.core.DrawOp.PixelsOp;
import com.ucucraft.ui.core.DrawOp.RectOp;
import com.ucucraft.ui.core.DrawOp.TextOp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Measures and places a node tree, then flattens it into draw ops and hit areas. Pure and
 * deterministic: the same tree and hover state always give the same frame, which is what lets
 * the reconciler skip everything that did not change.
 */
public final class Layout {

    /** Layers per tree level: border, background, content. */
    static final int LAYERS_PER_DEPTH = 3;

    private Layout() {
    }

    /** Lays the tree out to fill area and returns its frame. */
    public static Frame render(Node<?> root, Rect area, String hovered) {
        List<DrawOp> ops = new ArrayList<>();
        List<Hit> hits = new ArrayList<>();
        place(root, area, "");
        emit(root, 0, hovered, ops, hits);
        return new Frame(area, ops, hits);
    }

    /** Assigns keys, measures and arranges the tree inside area. */
    public static void place(Node<?> root, Rect area, String keyPrefix) {
        assignKeys(root, keyPrefix, 0);
        measure(root, area.w());
        arrange(root, area);
    }

    // ---- keys ----

    private static void assignKeys(Node<?> node, String parent, int index) {
        String own = node.id != null ? node.id : kindLetter(node) + index;
        node.key = parent + "/" + own;
        if (node instanceof Box box) {
            for (int i = 0; i < box.children.size(); i++) {
                assignKeys(box.children.get(i), node.key, i);
            }
        }
    }

    private static String kindLetter(Node<?> node) {
        return switch (node) {
            case Box ignored -> "b";
            case Label ignored -> "l";
            case Paragraph ignored -> "p";
            case Icon ignored -> "i";
            case Shape ignored -> "s";
            case Pixels ignored -> "x";
            default -> "n";
        };
    }

    // ---- measure ----

    private static float fixedOr(float fixed, float content) {
        return fixed != Node.AUTO ? fixed : content;
    }

    static void measure(Node<?> node, float available) {
        switch (node) {
            case Label label -> {
                label.measuredW = fixedOr(label.width, FontMetrics.width(label.text) * label.scale);
                label.measuredH = fixedOr(label.height, FontMetrics.lines(label.text) * FontMetrics.LINE_HEIGHT * label.scale);
            }
            case Paragraph p -> {
                float wrapWidth = p.width != Node.AUTO ? p.width : Math.min(p.preferredWidth, Math.max(1, available));
                List<String> lines = wrapped(p, wrapWidth);
                float widest = 0;
                for (String line : lines) {
                    widest = Math.max(widest, FontMetrics.width(line, p.bold) * p.scale);
                }
                p.measuredW = fixedOr(p.width, widest);
                p.measuredH = fixedOr(p.height, lines.size() * FontMetrics.LINE_HEIGHT * p.scale);
            }
            case Box box -> measureBox(box, available);
            default -> {
                node.measuredW = fixedOr(node.width, 0);
                node.measuredH = fixedOr(node.height, 0);
            }
        }
    }

    private static void measureBox(Box box, float available) {
        box.measuredFor = available;
        float outer = box.width != Node.AUTO ? box.width : available;
        float inner = Math.max(0, outer - box.padding.horizontal());
        List<Node<?>> children = box.children;
        float w = 0;
        float h = 0;
        switch (box.dir) {
            case ROW -> {
                float fixedSum = 0;
                for (Node<?> child : children) {
                    if (child.width != Node.AUTO) {
                        fixedSum += child.width;
                    }
                }
                for (Node<?> child : children) {
                    measure(child, child.width != Node.AUTO ? child.width : Math.max(0, inner - fixedSum));
                    w += child.measuredW;
                    h = Math.max(h, child.measuredH);
                }
                w += gaps(box, children.size());
            }
            case COLUMN -> {
                for (Node<?> child : children) {
                    measure(child, inner);
                    w = Math.max(w, child.measuredW);
                    h += child.measuredH;
                }
                h += gaps(box, children.size());
            }
            case STACK -> {
                for (Node<?> child : children) {
                    measure(child, inner);
                    w = Math.max(w, child.measuredW);
                    h = Math.max(h, child.measuredH);
                }
            }
            case GRID -> {
                for (Node<?> child : children) {
                    measure(child, box.cellW);
                }
                int cols = Math.min(box.columns, Math.max(1, children.size()));
                int rows = (children.size() + box.columns - 1) / box.columns;
                w = cols * box.cellW + Math.max(0, cols - 1) * box.gap;
                h = rows * box.cellH + Math.max(0, rows - 1) * box.gap;
            }
        }
        box.measuredW = fixedOr(box.width, w + box.padding.horizontal());
        box.measuredH = fixedOr(box.height, h + box.padding.vertical());
    }

    private static float gaps(Box box, int count) {
        return Math.max(0, count - 1) * box.gap;
    }

    // ---- arrange ----

    static void arrange(Node<?> node, Rect rect) {
        node.bounds = rect;
        if (node instanceof Box box) {
            // Children were measured before this box's final width was known; text wraps by width.
            if (box.width == Node.AUTO && box.measuredFor != rect.w()) {
                measureBox(box, rect.w());
            }
            Rect inner = rect.inset(box.padding);
            switch (box.dir) {
                case ROW -> line(box, inner, true);
                case COLUMN -> line(box, inner, false);
                case STACK -> stack(box, inner);
                case GRID -> grid(box, inner);
            }
        }
    }

    private static void line(Box box, Rect inner, boolean row) {
        List<Node<?>> children = box.children;
        int n = children.size();
        if (n == 0) {
            return;
        }
        float length = row ? inner.w() : inner.h();
        float[] sizes = new float[n];
        float total = gaps(box, n);
        float growSum = 0;
        for (int i = 0; i < n; i++) {
            Node<?> child = children.get(i);
            sizes[i] = row ? child.measuredW : child.measuredH;
            total += sizes[i];
            growSum += child.grow;
        }
        float free = length - total;
        float lead = 0;
        float between = box.gap;
        if (free > 0 && growSum > 0) {
            for (int i = 0; i < n; i++) {
                sizes[i] += free * children.get(i).grow / growSum;
            }
        } else if (free > 0) {
            switch (box.main) {
                case CENTER -> lead = free / 2;
                case END -> lead = free;
                case BETWEEN -> between = n > 1 ? box.gap + free / (n - 1) : box.gap;
                default -> {
                }
            }
            if (box.main == Box.Align.BETWEEN && n == 1) {
                lead = free / 2;
            }
        } else if (free < 0) {
            // Flexible children (growing or shrinkable) give way, in proportion to their size.
            float shrinkable = 0;
            for (int i = 0; i < n; i++) {
                if (flexible(children.get(i))) {
                    shrinkable += sizes[i];
                }
            }
            if (shrinkable > 0) {
                float cut = Math.min(-free, shrinkable);
                for (int i = 0; i < n; i++) {
                    if (flexible(children.get(i))) {
                        sizes[i] = Math.max(0, sizes[i] - cut * sizes[i] / shrinkable);
                    }
                }
            }
        }
        float cursor = (row ? inner.x() : inner.y()) + lead;
        float crossLength = row ? inner.h() : inner.w();
        float crossStart = row ? inner.y() : inner.x();
        for (int i = 0; i < n; i++) {
            Node<?> child = children.get(i);
            if (row && child.width == Node.AUTO && child instanceof Paragraph && child.measuredW != sizes[i]) {
                measure(child, sizes[i]);
            }
            float fixedCross = row ? child.height : child.width;
            float measuredCross = row ? child.measuredH : child.measuredW;
            float crossSize = box.cross == Box.Align.STRETCH && fixedCross == Node.AUTO ? crossLength : measuredCross;
            if (child.shrink && crossSize > crossLength) {
                crossSize = crossLength;
            }
            float offset = switch (box.cross) {
                case CENTER -> (crossLength - crossSize) / 2;
                case END -> crossLength - crossSize;
                default -> 0;
            };
            Rect slot = row
                    ? new Rect(cursor, crossStart + offset, sizes[i], crossSize)
                    : new Rect(crossStart + offset, cursor, crossSize, sizes[i]);
            arrange(child, slot);
            cursor += sizes[i] + between;
        }
    }

    private static boolean flexible(Node<?> node) {
        return node.shrink || node.grow > 0;
    }

    private static void stack(Box box, Rect inner) {
        for (Node<?> child : box.children) {
            float w = box.main == Box.Align.STRETCH && child.width == Node.AUTO ? inner.w() : child.measuredW;
            float h = box.cross == Box.Align.STRETCH && child.height == Node.AUTO ? inner.h() : child.measuredH;
            if (child.shrink) {
                w = Math.min(w, inner.w());
                h = Math.min(h, inner.h());
            }
            float x = inner.x() + switch (box.main) {
                case CENTER, BETWEEN -> (inner.w() - w) / 2;
                case END -> inner.w() - w;
                default -> 0;
            };
            float y = inner.y() + switch (box.cross) {
                case CENTER, BETWEEN -> (inner.h() - h) / 2;
                case END -> inner.h() - h;
                default -> 0;
            };
            arrange(child, new Rect(x, y, w, h));
        }
    }

    private static void grid(Box box, Rect inner) {
        for (int i = 0; i < box.children.size(); i++) {
            int col = i % box.columns;
            int row = i / box.columns;
            arrange(box.children.get(i), new Rect(inner.x() + col * (box.cellW + box.gap),
                    inner.y() + row * (box.cellH + box.gap), box.cellW, box.cellH));
        }
    }

    // ---- emit ----

    static void emit(Node<?> node, int depth, String hovered, List<DrawOp> ops, List<Hit> hits) {
        emit(node, depth, 0, hovered, ops, hits);
    }

    private static void emit(Node<?> node, int depth, int boost, String hovered, List<DrawOp> ops, List<Hit> hits) {
        int layerBoost = boost + (node instanceof Box box ? box.layerBoost : 0);
        int layer = depth * LAYERS_PER_DEPTH + layerBoost;
        boolean hover = node.clickable() && node.key.equals(hovered);
        Rect b = node.bounds;
        switch (node) {
            case Box box -> {
                emitBox(box, layer, hover, ops);
                for (Node<?> child : box.children) {
                    emit(child, depth + 1, layerBoost, hovered, ops, hits);
                }
                if (hover && box.hoverAccent != 0) {
                    float t = Math.min(1.5f, b.h() / 6);
                    ops.add(new RectOp(box.key + "#accent", new Rect(b.x(), b.bottom() - t, b.w(), t),
                            box.hoverAccent, layer + 2, 0));
                }
            }
            case Label label -> emitLabel(label, layer + 2, ops);
            case Paragraph p -> emitParagraph(p, layer + 2, ops);
            case Icon icon -> {
                float size = Math.min(b.w(), b.h());
                ops.add(new ItemOp(icon.key + "#i", new Rect(b.cx() - size / 2, b.cy() - size / 2, size, size),
                        icon.ref, layer + 2));
            }
            case Shape shape -> emitShape(shape.key + "#s", b, shape.kind,
                    hover && shape.hoverColor != 0 ? shape.hoverColor : shape.color,
                    shape.thickness, shape.rising, shape.radius, layer + 1, ops);
            case Pixels pixels -> {
                for (int row = 0; row < pixels.rows; row++) {
                    int[] colors = pixels.row(row);
                    boolean any = false;
                    for (int color : colors) {
                        any |= Argb.alpha(color) > 0;
                    }
                    if (any) {
                        ops.add(new PixelsOp(pixels.key + "#r" + row, new Rect(b.x(), b.y() + row * pixels.cell,
                                pixels.columns * pixels.cell, pixels.cell), colors, pixels.cell, layer + 1));
                    }
                }
            }
            default -> {
            }
        }
        if (node.hasHit()) {
            hits.add(new Hit(node.key, b, layer, node.disabled ? null : node.onClick, node.tooltip, node.disabled,
                    node.onScroll, node.sound, node.onDrag, node.tracksPointer));
        }
    }

    private static void emitBox(Box box, int layer, boolean hover, List<DrawOp> ops) {
        Rect b = box.bounds;
        int bg = box.disabled && box.disabledBackground != 0 ? box.disabledBackground
                : hover && box.hoverBackground != 0 ? box.hoverBackground : box.background;
        boolean bordered = box.border != 0 && box.borderWidth > 0;
        if (bordered && Argb.alpha(bg) == 255 && box.shape == Shape.Kind.RECT) {
            // An opaque fill over a slightly larger border rectangle: two entities instead of five.
            ops.add(new RectOp(box.key + "#border", b, box.border, layer, 0));
            float t = box.borderWidth;
            ops.add(new RectOp(box.key + "#bg", new Rect(b.x() + t, b.y() + t, b.w() - 2 * t, b.h() - 2 * t),
                    bg, layer + 1, 0));
            return;
        }
        if (bg != 0) {
            emitShape(box.key + "#bg", b, box.shape, bg, 1, true, box.radius, layer, ops);
        }
        if (bordered) {
            float t = box.borderWidth;
            ops.add(new RectOp(box.key + "#bt", new Rect(b.x(), b.y(), b.w(), t), box.border, layer + 1, 0));
            ops.add(new RectOp(box.key + "#bb", new Rect(b.x(), b.bottom() - t, b.w(), t), box.border, layer + 1, 0));
            ops.add(new RectOp(box.key + "#bl", new Rect(b.x(), b.y() + t, t, b.h() - 2 * t), box.border, layer + 1, 0));
            ops.add(new RectOp(box.key + "#br", new Rect(b.right() - t, b.y() + t, t, b.h() - 2 * t), box.border, layer + 1, 0));
        }
    }

    static void emitShape(String key, Rect b, Shape.Kind kind, int color, float thickness, boolean rising,
                          float radius, int layer, List<DrawOp> ops) {
        if (color == 0 || b.w() <= 0 || b.h() <= 0) {
            return;
        }
        switch (kind) {
            case RECT -> ops.add(new RectOp(key, b, color, layer, 0));
            case ROUNDED -> {
                float r = Math.min(radius, Math.min(b.w(), b.h()) / 2);
                ops.add(new RectOp(key, new Rect(b.x() + r, b.y(), b.w() - 2 * r, b.h()), color, layer, 0));
                ops.add(new RectOp(key + "l", new Rect(b.x(), b.y() + r, r, b.h() - 2 * r), color, layer, 0));
                ops.add(new RectOp(key + "r", new Rect(b.right() - r, b.y() + r, r, b.h() - 2 * r), color, layer, 0));
            }
            case DIAMOND -> {
                float side = (float) (Math.min(b.w(), b.h()) / Math.sqrt(2));
                ops.add(new RectOp(key, new Rect(b.cx() - side / 2, b.cy() - side / 2, side, side), color, layer, 45));
            }
            case CIRCLE -> {
                int strips = Math.max(3, Math.min(9, Math.round(b.h() / 2)));
                float stripH = b.h() / strips;
                for (int i = 0; i < strips; i++) {
                    double yc = (i + 0.5) / strips * 2 - 1;
                    float half = (float) (Math.sqrt(Math.max(0, 1 - yc * yc)) * b.w() / 2);
                    ops.add(new RectOp(key + i, new Rect(b.cx() - half, b.y() + i * stripH, 2 * half, stripH),
                            color, layer, 0));
                }
            }
            case LINE -> {
                if (b.h() <= thickness || b.w() <= thickness) {
                    ops.add(new RectOp(key, b, color, layer, 0));
                    return;
                }
                float length = (float) Math.hypot(b.w(), b.h());
                float angle = (float) Math.toDegrees(Math.atan2(rising ? -b.h() : b.h(), b.w()));
                ops.add(new RectOp(key, new Rect(b.cx() - length / 2, b.cy() - thickness / 2, length, thickness),
                        color, layer, angle));
            }
        }
    }

    private static void emitLabel(Label label, int layer, List<DrawOp> ops) {
        Rect b = label.bounds;
        Component text = label.colorSet || FontMetrics.dominantColor(label.text) == null
                ? label.text.colorIfAbsent(TextColor.color(label.color & 0xFFFFFF)) : label.text;
        float scale = label.scale;
        float natural = FontMetrics.width(text) * scale;
        if (natural > b.w() + 0.01f && natural > 0) {
            scale = Math.max(label.scale * label.minScale, label.scale * b.w() / natural);
            if (FontMetrics.width(text) * scale > b.w() + 0.01f && FontMetrics.isSimple(text)) {
                boolean bold = text.decoration(TextDecoration.BOLD) == TextDecoration.State.TRUE;
                String cut = FontMetrics.ellipsize(FontMetrics.plain(text), (int) Math.floor(b.w() / scale), bold);
                text = Component.text(cut).style(text.style());
            }
        }
        int lines = FontMetrics.lines(text);
        float w = FontMetrics.width(text) * scale;
        float h = lines * FontMetrics.LINE_HEIGHT * scale;
        float x = switch (label.align) {
            case LEFT -> b.x();
            case CENTER -> b.cx() - w / 2;
            case RIGHT -> b.right() - w;
        };
        TextColor dominant = FontMetrics.dominantColor(text);
        int color = dominant != null ? 0xFF000000 | dominant.value() : label.color;
        ops.add(new TextOp(label.key + "#t", new Rect(x, b.cy() - h / 2, w, h), b, text, label.align, scale,
                label.shadow, layer, color));
    }

    private static List<String> wrapped(Paragraph p, float width) {
        List<String> lines = FontMetrics.wrap(p.text, (int) Math.floor(width / p.scale), p.bold);
        if (lines.size() > p.maxLines) {
            List<String> kept = new ArrayList<>(lines.subList(0, p.maxLines));
            int last = kept.size() - 1;
            kept.set(last, FontMetrics.ellipsize(kept.get(last) + " …", (int) Math.floor(width / p.scale), p.bold));
            return kept;
        }
        return lines;
    }

    private static void emitParagraph(Paragraph p, int layer, List<DrawOp> ops) {
        Rect b = p.bounds;
        List<String> lines = wrapped(p, b.w());
        float widest = 0;
        for (String line : lines) {
            widest = Math.max(widest, FontMetrics.width(line, p.bold) * p.scale);
        }
        if (lines.isEmpty() || widest == 0) {
            return;
        }
        Component text = Component.text(String.join("\n", lines), TextColor.color(p.color & 0xFFFFFF));
        if (p.bold) {
            text = text.decorate(TextDecoration.BOLD);
        }
        float x = switch (p.align) {
            case LEFT -> b.x();
            case CENTER -> b.cx() - widest / 2;
            case RIGHT -> b.right() - widest;
        };
        ops.add(new TextOp(p.key + "#t", new Rect(x, b.y(), widest, lines.size() * FontMetrics.LINE_HEIGHT * p.scale),
                b, text, p.align, p.scale, false, layer, p.color));
    }
}
