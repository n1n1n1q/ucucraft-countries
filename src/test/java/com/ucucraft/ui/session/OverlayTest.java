package com.ucucraft.ui.session;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import com.ucucraft.ui.core.DrawOp.RectOp;
import com.ucucraft.ui.core.DrawOp.TextOp;
import com.ucucraft.ui.core.Label;
import com.ucucraft.ui.core.Rect;
import com.ucucraft.ui.pack.OverlayShaders;

import net.kyori.adventure.text.Component;

/**
 * The screen overlay end to end, without a client: draw ops go through the same placement as
 * the server sends, then through the Java copy of the pack's vertex shader, and must land where
 * the layout put them, inside the safe area, in front of the world and in layer order, with the
 * cursor exactly over the pixel the server thinks is pointed at.
 */
class OverlayTest {

    private static final UiConfig CONFIG = UiConfig.defaults();
    private static final Overlay OVERLAY = new Overlay(CONFIG.safe(), CONFIG.panelAspect(), 14);
    private static final int W = CONFIG.panelWidth();
    private static final int H = CONFIG.panelHeight();
    private static final double[] ASPECTS = {1.25, 4 / 3.0, 16 / 10.0, 16 / 9.0, 21 / 9.0, 32 / 9.0};

    /** A camera-relative vertex the way the client gets it: float maths, the eye a little off. */
    private static double[] vertex(double x, double y, double z, double[] eyeError) {
        return new double[]{(float) (x + eyeError[0]), (float) (y + eyeError[1]), (float) (z + eyeError[2])};
    }

    private static double[] panelVertex(PanelPose flat, double px, double py, double z, double[] eyeError) {
        return vertex(flat.localX(px), flat.localY(py) + Overlay.PANEL_BAND, z, eyeError);
    }

    /** Screen position the panel's pixel should have: the panel fitted into the safe area. */
    private static double[] expected(double px, double py, double aspect, double scale) {
        double h = OVERLAY.halfHeight(aspect) * scale;
        double nx = (px - W / 2.0) / (H / 2.0);
        double ny = (H / 2.0 - py) / (H / 2.0);
        return new double[]{OVERLAY.centerX() + nx * h / aspect, OVERLAY.centerY() + ny * h};
    }

    @Test
    void panelFillsTheSafeAreaOnEveryWindowShape() {
        PanelPose flat = PanelPose.flat(W, H, Overlay.unit(H, 1));
        for (double aspect : ASPECTS) {
            double[] tl = OVERLAY.project(panelVertex(flat, 0, 0, 0, new double[3]), aspect, new double[]{0, 0, 1}, false);
            double[] br = OVERLAY.project(panelVertex(flat, W, H, 0, new double[3]), aspect, new double[]{0, 0, 1}, false);
            assertNotNull(tl);
            assertNotNull(br);
            Viewport.Ndc onScreen = new Viewport.Ndc(tl[0], br[0], br[1], tl[1]);
            assertTrue(onScreen.within(CONFIG.safe(), 1e-6), "panel leaves the safe area at aspect " + aspect + ": " + onScreen);
            boolean fullHeight = Math.abs(onScreen.height() - CONFIG.safe().height()) < 1e-4;
            boolean fullWidth = Math.abs(onScreen.width() - CONFIG.safe().width()) < 1e-4;
            assertTrue(fullHeight || fullWidth, "panel does not fill the safe area at aspect " + aspect);
            assertEquals(W / (double) H, onScreen.width() * aspect / onScreen.height(), 1e-4, "panel is stretched");
        }
    }

    @Test
    void drawOpsLandWhereTheLayoutPutThem() {
        Random random = new Random(7);
        for (double scale : new double[]{0.5, 1, 1.5}) {
            PanelPose flat = PanelPose.flat(W, H, Overlay.unit(H, scale));
            for (int i = 0; i < 200; i++) {
                double aspect = ASPECTS[random.nextInt(ASPECTS.length)];
                float x = random.nextFloat() * (W - 40);
                float y = random.nextFloat() * (H - 20);
                float w = 4 + random.nextFloat() * 36;
                float h = 4 + random.nextFloat() * 16;
                RectOp op = new RectOp("r", new Rect(x, y, w, h), 0xFF000000, random.nextInt(40), 0);
                EntityGeometry.Placement p = EntityGeometry.rect(flat, op, CONFIG.calibration());
                double[] eye = {random.nextGaussian() * 0.01, random.nextGaussian() * 0.01, random.nextGaussian() * 0.01};
                for (int cx = 0; cx <= 1; cx++) {
                    for (int cy = 0; cy <= 1; cy++) {
                        double[] corner = EntityGeometry.rectCorner(p, cx, cy, CONFIG.calibration());
                        double[] clip = OVERLAY.project(vertex(corner[0], corner[1] + Overlay.PANEL_BAND, p.tz(), eye),
                                aspect, new double[]{0, 0, 1}, false);
                        double[] want = expected(cx == 0 ? x : x + w, cy == 0 ? y + h : y, aspect, scale);
                        assertNotNull(clip);
                        // A thousandth of the window is under two pixels on a 1080p screen.
                        assertEquals(want[0], clip[0], 1e-3, "x of corner " + cx + cy + " of " + op);
                        assertEquals(want[1], clip[1], 1e-3, "y of corner " + cx + cy + " of " + op);
                    }
                }
            }
        }
    }

    @Test
    void textBaselineSitsAtTheBottomOfItsBox() {
        PanelPose flat = PanelPose.flat(W, H, Overlay.unit(H, 1));
        TextOp op = new TextOp("t", new Rect(100, 50, 60, 9), new Rect(100, 50, 60, 9), Component.text("Hello"),
                Label.Align.CENTER, 1f, false, 3, 0xFFFFFFFF);
        EntityGeometry.Placement p = EntityGeometry.text(flat, op, CONFIG.calibration());
        double[] clip = OVERLAY.project(vertex(p.tx(), p.ty() + Overlay.PANEL_BAND, p.tz(), new double[3]),
                16 / 9.0, new double[]{0, 0, 1}, false);
        double[] want = expected(130 - CONFIG.calibration().textShift(), 59, 16 / 9.0, 1);
        assertEquals(want[0], clip[0], 1e-4);
        assertEquals(want[1], clip[1], 1e-4);
    }

    @Test
    void layersStackInFrontOfTheWorldInBothDepthConventions() {
        PanelPose flat = PanelPose.flat(W, H, Overlay.unit(H, 1));
        for (boolean reversed : new boolean[]{false, true}) {
            double previous = Double.NaN;
            for (int layer = 0; layer <= 400; layer += 20) {
                double z = EntityGeometry.depth(flat, layer, CONFIG.calibration());
                double[] clip = OVERLAY.project(panelVertex(flat, 10, 10, z, new double[3]), 16 / 9.0,
                        new double[]{0, 0, 1}, reversed);
                if (!Double.isNaN(previous)) {
                    assertTrue(reversed ? clip[2] > previous : clip[2] < previous, "layer " + layer + " is not in front");
                }
                previous = clip[2];
                assertTrue(reversed ? clip[2] > 0.9 && clip[2] < 1 : clip[2] < -0.9 && clip[2] > -1,
                        "overlay is not near the camera: " + clip[2]);
            }
            double[] cursor = OVERLAY.project(new double[]{0, Overlay.CURSOR_BAND, 0}, 16 / 9.0, new double[]{0, 0, 1}, reversed);
            assertTrue(reversed ? cursor[2] > previous : cursor[2] < previous, "cursor is behind the panel");
            double[] backdrop = OVERLAY.project(new double[]{0, Overlay.PANEL_BAND, -Overlay.DEPTH_CLAMP}, 16 / 9.0,
                    new double[]{0, 0, 1}, reversed);
            double[] bottom = OVERLAY.project(panelVertex(flat, 10, 10, 0, new double[3]), 16 / 9.0, new double[]{0, 0, 1}, reversed);
            assertTrue(reversed ? backdrop[2] < bottom[2] : backdrop[2] > bottom[2], "backdrop is in front of the panel");
        }
    }

    @Test
    void worldGeometryIsNeverTakenForTheOverlay() {
        Random random = new Random(3);
        for (int i = 0; i < 100_000; i++) {
            double[] p = {(random.nextDouble() * 2 - 1) * 1024, (random.nextDouble() * 2 - 1) * 4100,
                    (random.nextDouble() * 2 - 1) * 1024};
            assertNull(OVERLAY.project(p, 16 / 9.0, new double[]{0, 0, 1}, false), "world vertex " + p[0] + " " + p[1] + " " + p[2]);
        }
    }

    @Test
    void cursorIsDrawnOverThePixelTheServerPointsAt() {
        Random random = new Random(11);
        for (int i = 0; i < 2000; i++) {
            float yaw0 = (random.nextFloat() * 2 - 1) * 180;
            float pitch0 = (random.nextFloat() * 2 - 1) * 70;
            Overlay.Reference ref = Overlay.reference(yaw0, pitch0);
            float yaw = (float) (ref.yawDeg() + random.nextGaussian() * 15);
            float pitch = (float) Math.max(-90, Math.min(90, ref.pitchDeg() + random.nextGaussian() * 10));
            double scale = new double[]{0.5, 1, 1.5}[random.nextInt(3)];
            double aspect = ASPECTS[random.nextInt(ASPECTS.length)];
            float[] at = OVERLAY.pointer(ref, yaw, pitch, W, H, scale);
            double[] look = PanelPose.direction(Math.toRadians(yaw), Math.toRadians(pitch));
            double[] t = ref.translation();
            double[] cursor = OVERLAY.project(vertex(t[0], t[1], t[2], new double[]{0.003, -0.002, 0.001}), aspect, look, false);
            if (at == null) {
                assertArrayEquals(new double[]{2, 2, 2}, cursor, "cursor shown while looking away");
                continue;
            }
            double[] want = expected(at[0], at[1], aspect, scale);
            if (Math.abs(want[0]) >= Overlay.CURSOR_EDGE || Math.abs(want[1]) >= Overlay.CURSOR_EDGE) {
                continue; // stopped at the window edge, far outside the panel
            }
            assertEquals(want[0], cursor[0], 2e-4, "cursor x at yaw " + yaw + " pitch " + pitch);
            assertEquals(want[1], cursor[1], 2e-4, "cursor y at yaw " + yaw + " pitch " + pitch);
        }
    }

    @Test
    void lookingAlongTheReferencePointsAtThePanelCentre() {
        for (float yaw : new float[]{-179.96f, -90, 0, 45.04f, 179.99f}) {
            for (float pitch : new float[]{-55, 0, 30.02f, 59}) {
                Overlay.Reference ref = Overlay.reference(yaw, pitch);
                float[] at = OVERLAY.pointer(ref, yaw, pitch, W, H, 1);
                assertNotNull(at);
                // The reference is kept to a tenth of a degree: under half a pixel.
                assertEquals(W / 2.0, at[0], 0.5, "x at " + yaw + "/" + pitch);
                assertEquals(H / 2.0, at[1], 0.5, "y at " + yaw + "/" + pitch);
            }
        }
        Overlay.Reference steep = Overlay.reference(0, 85);
        assertEquals(Overlay.MAX_REF_PITCH, steep.pitchDeg(), 1e-9);
    }

    @Test
    void turningByTheReachMovesTheCursorToThePanelEdge() {
        Overlay.Reference ref = Overlay.reference(30, 0);
        float[] up = OVERLAY.pointer(ref, 30, -14, W, H, 1);
        assertEquals(0, up[1], 0.5, "turning up by the reach reaches the top edge");
        float[] upSmall = OVERLAY.pointer(ref, 30, -14, W, H, 0.5);
        assertTrue(upSmall[1] < -H / 2.0 + 1, "a smaller panel is left sooner");
    }

    @Test
    void cursorOffsetsSurviveTheReferenceEncoding() {
        Overlay.Reference ref = Overlay.reference(-179.95f, 59.95f);
        double[] t = ref.translation();
        double[] look = PanelPose.direction(Math.toRadians(ref.yawDeg()), Math.toRadians(ref.pitchDeg()));
        double[] centre = OVERLAY.project(vertex(t[0], t[1], t[2], new double[3]), 16 / 9.0, look, false);
        double[] shifted = OVERLAY.project(vertex(t[0] + 80, t[1] + 80, t[2] + 4, new double[3]), 16 / 9.0, look, false);
        double h = OVERLAY.halfHeight(16 / 9.0);
        assertEquals(80 / Overlay.HALF * h / (16 / 9.0), shifted[0] - centre[0], 1e-4);
        assertEquals(80 / Overlay.HALF * h, shifted[1] - centre[1], 1e-4);
        assertTrue(shifted[2] < centre[2], "the cursor's inner part is in front of its edge");
    }

    @Test
    void cameraFlagIsCloseAndOnlyOnPurpose() {
        Random random = new Random(5);
        int accidental = 0;
        for (int i = 0; i < 100_000; i++) {
            double v = (random.nextDouble() * 2 - 1) * 30_000_000 / 1000;
            double f = OverlayShaders.flagged(v);
            assertTrue(Math.abs(f - v) <= 1 / 32.0 + 1e-9, "moved too far: " + v + " -> " + f);
            assertTrue(OverlayShaders.isFlagged(f), "not flagged: " + f);
            if (OverlayShaders.isFlagged(v)) {
                accidental++;
            }
        }
        // One coordinate in 250 by chance; all three of an eye at once about one in 16 million.
        assertTrue(accidental < 100_000 / 150, "too many ordinary positions carry the flag: " + accidental);
    }
}
