package com.ucucraft.ui.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.ucucraft.ui.lint.VisualLint;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;

/** Text measuring, layout and the diff that decides what is sent to the client. */
class CoreTest {

    private static final Rect AREA = new Rect(0, 0, 200, 100);

    private static DrawOp op(Frame frame, String suffix) {
        return frame.ops().stream().filter(o -> o.key().endsWith(suffix)).findFirst()
                .orElseThrow(() -> new AssertionError("no op " + suffix + " in " + frame.ops()));
    }

    // ---- text ----

    @Test
    void measuresLikeTheDefaultFont() {
        assertEquals(24, FontMetrics.width("Hello"));
        assertEquals(0, FontMetrics.width(""));
    }

    @Test
    void knownAdvances() {
        assertEquals(4, FontMetrics.advance(' ', false));
        assertEquals(2, FontMetrics.advance('i', false));
        assertEquals(3, FontMetrics.advance('l', false));
        assertEquals(6, FontMetrics.advance('W', false));
        assertEquals(7, FontMetrics.advance('W', true));
        assertEquals(FontMetrics.width("ab"), FontMetrics.width(Component.text("a").append(Component.text("b"))));
        assertEquals(FontMetrics.width("ab", true),
                FontMetrics.width(Component.text("ab").decorate(TextDecoration.BOLD)));
    }

    @Test
    void ellipsizeFits() {
        String text = "The Most Serene Republic of Somewhere";
        for (int max = 10; max < 200; max += 7) {
            String cut = FontMetrics.ellipsize(text, max, false);
            assertTrue(FontMetrics.width(cut) <= max, cut + " wider than " + max);
        }
        assertEquals(text, FontMetrics.ellipsize(text, 1000, false));
    }

    @Test
    void wrapFits() {
        String text = "Every line of this paragraph must fit the width it is given, even supercalifragilisticexpialidocious.";
        for (int max = 30; max < 200; max += 13) {
            for (String line : FontMetrics.wrap(text, max, false)) {
                assertTrue(FontMetrics.width(line) <= max, "'" + line + "' wider than " + max);
            }
        }
    }

    // ---- layout ----

    @Test
    void rowSharesSpaceByGrowWeight() {
        Box root = Box.row(Spacer.of(20).id("fixed"), Box.row().id("one").grow(1), Box.row().id("three").grow(3))
                .id("root").size(200, 20).background(0xFF000000);
        Layout.place(root, AREA, "");
        Box one = (Box) root.children().get(1);
        Box three = (Box) root.children().get(2);
        assertEquals(45, one.bounds().w(), 0.01);
        assertEquals(135, three.bounds().w(), 0.01);
        assertEquals(20, one.bounds().x(), 0.01);
    }

    @Test
    void paddingGapAndAlignment() {
        Box root = Box.column(Spacer.of(10).id("a"), Spacer.of(10).id("b")).id("root").size(100, 100)
                .padding(5).gap(4).main(Box.Align.END).cross(Box.Align.CENTER);
        Layout.place(root, AREA, "");
        Rect b = root.children().get(1).bounds();
        assertEquals(95, b.bottom(), 0.01);
        Rect a = root.children().get(0).bounds();
        assertEquals(b.y() - 4, a.bottom(), 0.01);
    }

    @Test
    void gridPlacesCells() {
        Box grid = Box.grid(3, 20, 10).gap(2).id("g");
        for (int i = 0; i < 7; i++) {
            grid.add(Box.row().id("c" + i));
        }
        Layout.place(grid, AREA, "");
        Rect c4 = grid.children().get(4).bounds();
        assertEquals(22, c4.x(), 0.01);
        assertEquals(12, c4.y(), 0.01);
    }

    @Test
    void keysAreStableAndUnique() {
        Box a = Box.column(Label.of("x").id("title"), Box.row(Label.of("y")).background(0xFF101010)).id("r")
                .background(0xFF202020);
        Box b = Box.column(Label.of("x changed").id("title"), Box.row(Label.of("y")).background(0xFF101010)).id("r")
                .background(0xFF202020);
        Frame fa = Layout.render(a, AREA, null);
        Frame fb = Layout.render(b, AREA, null);
        assertEquals(fa.ops().stream().map(DrawOp::key).toList(), fb.ops().stream().map(DrawOp::key).toList());
        assertEquals(fa.ops().size(), fa.ops().stream().map(DrawOp::key).distinct().count());
    }

    @Test
    void labelsThatDoNotFitShrinkThenEllipsize() {
        String long_ = "A label that is much too long for its little box";
        Frame frame = Layout.render(Box.column(Box.row(Label.of(long_).id("l").grow(1)).id("r").size(80, 12)).id("root"),
                AREA, null);
        DrawOp.TextOp text = (DrawOp.TextOp) op(frame, "/l#t");
        assertTrue(text.bounds().w() <= 80.01, "text overflows: " + text.bounds());
        assertTrue(FontMetrics.plain(text.text()).endsWith("…") || text.scale() < 1);
        assertTrue(VisualLint.errors(VisualLint.check(frame, VisualLint.Rules.defaults(100))).isEmpty());
    }

    @Test
    void childrenDrawAboveParents() {
        Frame frame = Layout.render(Box.stack(Box.row().id("in").background(0xFF00FF00).size(10, 10)).id("out")
                .background(0xFFFF0000).size(50, 50), AREA, null);
        assertTrue(op(frame, "/in#bg").layer() > op(frame, "/out#bg").layer());
    }

    @Test
    void hoverChangesOnlyTheHoveredNode() {
        Box root = Box.row(Box.row().id("a").size(20, 20).background(0xFF000000).hover(0xFF333333).onClick(() -> { }),
                Box.row().id("b").size(20, 20).background(0xFF000000).hover(0xFF333333).onClick(() -> { })).id("r");
        Frame plain = Layout.render(root, AREA, null);
        String a = plain.hitById("a").key();
        Frame hovered = Layout.render(root, AREA, a);
        Patch patch = Patch.diff(map(plain), hovered.ops());
        assertTrue(patch.added().isEmpty() && patch.removed().isEmpty());
        assertTrue(patch.changed().stream().allMatch(o -> o.key().startsWith(a)), patch.toString());
        assertTrue(!patch.changed().isEmpty());
    }

    @Test
    void hitsPreferTheTopLayer() {
        Box root = Box.stack(Box.row().id("under").size(100, 100).onClick(() -> { }),
                Box.stack(Box.row().id("over").size(20, 20).onClick(() -> { })).layerBoost(5)).id("r").size(100, 100);
        Frame frame = Layout.render(root, AREA, null);
        assertTrue(frame.hitAt(5, 5).key().endsWith("/over"));
        assertTrue(frame.hitAt(50, 50).key().endsWith("/under"));
        assertNull(frame.hitAt(150, 50));
    }

    @Test
    void scrollAreasAreFound() {
        int[] scrolled = {0};
        Box root = Box.column(Box.column().id("list").size(50, 50).onScroll(d -> scrolled[0] += d)).id("r");
        Frame frame = Layout.render(root, AREA, null);
        assertNotNull(frame.scrollAt(10, 10));
        frame.scrollAt(10, 10).scroll().accept(2);
        assertEquals(2, scrolled[0]);
    }

    // ---- diff ----

    private static Map<String, DrawOp> map(Frame frame) {
        Map<String, DrawOp> live = new HashMap<>();
        for (DrawOp op : frame.ops()) {
            live.put(op.key(), op);
        }
        return live;
    }

    @Test
    void diffSendsOnlyWhatChanged() {
        DrawOp a = new DrawOp.RectOp("a", new Rect(0, 0, 1, 1), 0xFF000000, 0, 0);
        DrawOp b = new DrawOp.RectOp("b", new Rect(0, 0, 1, 1), 0xFF000000, 0, 0);
        DrawOp b2 = new DrawOp.RectOp("b", new Rect(0, 0, 2, 1), 0xFF000000, 0, 0);
        DrawOp c = new DrawOp.RectOp("c", new Rect(0, 0, 1, 1), 0xFF000000, 0, 0);
        Map<String, DrawOp> live = new HashMap<>(Map.of("a", a, "b", b));
        Patch patch = Patch.diff(live, List.of(a, b2, c));
        assertEquals(List.of(c), patch.added());
        assertEquals(List.of(b2), patch.changed());
        assertTrue(patch.removed().isEmpty());
        assertTrue(Patch.diff(Map.of("a", a, "b", b2, "c", c), List.of(a, b2, c)).isEmpty());
        assertEquals(List.of("a"), Patch.diff(Map.of("a", a), List.of()).removed());
    }

    @Test
    void diffReplacesWhenTheKindChanges() {
        DrawOp rect = new DrawOp.RectOp("x", new Rect(0, 0, 1, 1), 0xFF000000, 0, 0);
        DrawOp item = new DrawOp.ItemOp("x", new Rect(0, 0, 1, 1), IconRef.of("minecraft:stone"), 0);
        Patch patch = Patch.diff(Map.of("x", rect), List.of(item));
        assertEquals(List.of("x"), patch.removed());
        assertEquals(List.of(item), patch.added());
    }

    @Test
    void diffRejectsDuplicateKeys() {
        DrawOp a = new DrawOp.RectOp("a", new Rect(0, 0, 1, 1), 0xFF000000, 0, 0);
        assertThrows(IllegalArgumentException.class, () -> Patch.diff(Map.of(), List.of(a, a)));
    }

    // ---- colours ----

    @Test
    void colours() {
        assertEquals(0xFF102030, Argb.parse("#102030"));
        assertEquals(0x80102030, Argb.parse("#80102030"));
        assertEquals(0x80102030, Argb.parse(Argb.format(0x80102030)));
        assertTrue(Argb.contrast(0xFFFFFFFF, 0xFF000000) > 20);
        Theme theme = Theme.withOverrides(Map.of("accent", 0xFF00FF00));
        assertEquals(0xFF00FF00, theme.color("accent"));
        assertThrows(IllegalArgumentException.class, () -> theme.color("no-such-token"));
    }
}
