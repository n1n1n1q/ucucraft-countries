package com.ucucraft.ui.session;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import com.ucucraft.ui.core.DrawOp.RectOp;
import com.ucucraft.ui.core.Rect;
import com.ucucraft.ui.lint.HudModel;

/**
 * Where the panel ends up: on screen for every common window, GUI scale and field of view, and
 * in the world for every look direction.
 */
class GeometryTest {

    private static final UiConfig CONFIG = UiConfig.defaults();
    private static final double EPS = 1e-4;

    // ---- on screen ----

    static List<HudModel.Screen> screens() {
        int[][] sizes = {{1280, 720}, {1366, 768}, {1600, 900}, {1920, 1080}, {2560, 1440}, {3840, 2160},
                {1440, 900}, {1680, 1050}, {1920, 1200}, {2560, 1080}, {3440, 1440}, {854, 480}};
        List<HudModel.Screen> out = new ArrayList<>();
        for (int[] size : sizes) {
            for (int gui = 1; gui <= HudModel.maxGuiScale(size[0], size[1]); gui++) {
                for (int bosses = 0; bosses <= 2; bosses++) {
                    out.add(new HudModel.Screen(size[0], size[1], gui, bosses, 2, 8, true, 10));
                }
            }
        }
        return out;
    }

    @Test
    void panelStaysInSafeAreaAndClearOfHud() {
        Viewport.Fit fit = CONFIG.fit();
        List<String> problems = new ArrayList<>();
        for (HudModel.Screen screen : screens()) {
            for (double fov : new double[]{CONFIG.minFov(), 70, 90, 110}) {
                for (double scale : new double[]{0.5, 1.0, 1.5}) {
                    Viewport.Ndc panel = Viewport.project(fit.scaled(scale), fov, screen.aspect());
                    if (scale <= 1 && !panel.within(CONFIG.safe(), 1e-6)) {
                        problems.add(screen + " fov " + fov + ": outside safe area " + panel);
                    }
                    if (!panel.within(new Viewport.Ndc(-1, 1, -1, 1), 1e-6)) {
                        problems.add(screen + " fov " + fov + " scale " + scale + ": off screen " + panel);
                    }
                    if (scale > 1) {
                        continue;
                    }
                    for (HudModel.Element element : HudModel.elements(screen)) {
                        if (element.hard() && panel.overlaps(element.area())) {
                            problems.add(screen + " fov " + fov + ": covers " + element.name());
                        }
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), String.join("\n", problems));
    }

    @Test
    void panelIsLargeEnoughToRead() {
        // At the default size on a 1080p screen the panel's 10 px text line must be at least 9 real pixels.
        Viewport.Ndc panel = Viewport.project(CONFIG.fit(), 70, 16 / 9.0);
        double pixelsPerPanelPixel = panel.height() / 2 * 1080 / CONFIG.panelHeight();
        assertTrue(pixelsPerPanelPixel * 10 >= 9, "text line is " + pixelsPerPanelPixel * 10 + " px");
    }

    @Test
    void movingCloserKeepsAngularSize() {
        Viewport.Fit fit = CONFIG.fit();
        Viewport.Ndc far = Viewport.project(fit, 70, 1.6);
        Viewport.Ndc near = Viewport.project(fit.at(CONFIG.minDistance()), 70, 1.6);
        assertEquals(far.left(), near.left(), EPS);
        assertEquals(far.top(), near.top(), EPS);
    }

    @Test
    void fovLevelling() {
        assertEquals(70, Viewport.effectiveFov(70, 0.1, 0.1, 1), EPS, "speed equal to walking speed leaves the view alone");
        assertTrue(Viewport.effectiveFov(70, 0.14, 0.1, 1) > 70, "speed widens");
        assertTrue(Viewport.effectiveFov(70, 0.05, 0.1, 1) < 70, "slowness narrows");
        assertEquals(70, Viewport.effectiveFov(70, 0.3, 0.1, 0), EPS, "FOV effects off in the client");
    }

    // ---- in the world ----

    private static PanelPose pose(float yaw, float pitch) {
        return PanelPose.create(10.5, 64.62, -3.25, yaw, pitch, CONFIG.fit(), CONFIG.panelWidth(), CONFIG.panelHeight(), 50);
    }

    @Test
    void lookingStraightAheadPointsBelowCentreByTheLift() {
        Random random = new Random(7);
        for (int i = 0; i < 200; i++) {
            float yaw = random.nextFloat() * 360 - 180;
            float pitch = random.nextFloat() * 100 - 50;
            PanelPose pose = pose(yaw, pitch);
            float[] p = pose.pointer(10.5, 64.62, -3.25, yaw, pitch);
            assertNotNull(p);
            assertEquals(CONFIG.panelWidth() / 2.0, p[0], 1e-2);
            assertEquals(CONFIG.panelHeight() / 2.0 + CONFIG.fit().lift() / pose.unit(), p[1], 1e-2);
        }
    }

    @Test
    void pointerFindsEveryPixel() {
        Random random = new Random(11);
        for (int i = 0; i < 500; i++) {
            float yaw = random.nextFloat() * 360 - 180;
            float pitch = random.nextFloat() * 120 - 60;
            PanelPose pose = pose(yaw, pitch);
            float px = random.nextFloat() * CONFIG.panelWidth();
            float py = random.nextFloat() * CONFIG.panelHeight();
            double[] target = pose.world(px, py, 0);
            double[] eye = pose.eye();
            double dx = target[0] - eye[0];
            double dy = target[1] - eye[1];
            double dz = target[2] - eye[2];
            float lookYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float lookPitch = (float) Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)));
            float[] p = pose.pointer(eye[0], eye[1], eye[2], lookYaw, lookPitch);
            assertNotNull(p);
            assertEquals(px, p[0], 0.05);
            assertEquals(py, p[1], 0.05);
        }
    }

    @Test
    void lookingAwayHitsNothing() {
        PanelPose pose = pose(30, 0);
        assertNull(pose.pointer(10.5, 64.62, -3.25, 210, 0));
    }

    /**
     * The entity frame: a display entity with yaw Y and pitch P is rotated by
     * rotationYXZ(-Y, P, 0) on the client. Local x must run along the panel to the viewer's right,
     * y up the panel and z toward the viewer, or every transformation lands in the wrong place.
     */
    @Test
    void entityFrameMatchesPanel() {
        Random random = new Random(3);
        for (int i = 0; i < 200; i++) {
            float yaw = random.nextFloat() * 360 - 180;
            float pitch = random.nextFloat() * 100 - 50;
            PanelPose pose = pose(yaw, pitch);
            Quaternionf q = new Quaternionf().rotationYXZ((float) Math.toRadians(-pose.entityYaw()),
                    (float) Math.toRadians(pose.entityPitch()), 0);
            float px = random.nextFloat() * CONFIG.panelWidth();
            float py = random.nextFloat() * CONFIG.panelHeight();
            double z = random.nextFloat() * 0.01;
            Vector3f local = q.transform(new Vector3f((float) pose.localX(px), (float) pose.localY(py), (float) z));
            double[] expected = pose.world(px, py, z);
            double[] c = pose.center();
            assertEquals(expected[0], c[0] + local.x, 1e-3);
            assertEquals(expected[1], c[1] + local.y, 1e-3);
            assertEquals(expected[2], c[2] + local.z, 1e-3);
            // z points from the panel to the eye
            double[] toEye = {pose.eye()[0] - c[0], pose.eye()[1] - c[1], pose.eye()[2] - c[2]};
            Vector3f n = q.transform(new Vector3f(0, 0, 1));
            assertTrue(n.x * toEye[0] + n.y * toEye[1] + n.z * toEye[2] > 0);
        }
    }

    @Test
    void rectanglesCoverExactlyTheirBounds() {
        PanelPose pose = pose(0, 0);
        UiConfig.Calibration cal = CONFIG.calibration();
        Random random = new Random(5);
        for (int i = 0; i < 200; i++) {
            float x = random.nextFloat() * 380;
            float y = random.nextFloat() * 200;
            float w = 0.5f + random.nextFloat() * 60;
            float h = 0.5f + random.nextFloat() * 30;
            RectOp op = new RectOp("r", new Rect(x, y, w, h), 0xFF000000, 2, 0);
            EntityGeometry.Placement p = EntityGeometry.rect(pose, op, cal);
            double[] bottomLeft = EntityGeometry.rectCorner(p, 0, 0, cal);
            double[] topRight = EntityGeometry.rectCorner(p, 1, 1, cal);
            assertEquals(pose.localX(x), bottomLeft[0], 1e-5);
            assertEquals(pose.localY(y + h), bottomLeft[1], 1e-5);
            assertEquals(pose.localX(x + w), topRight[0], 1e-5);
            assertEquals(pose.localY(y), topRight[1], 1e-5);
        }
    }

    @Test
    void rotatedRectanglesKeepTheirCentre() {
        PanelPose pose = pose(0, 0);
        UiConfig.Calibration cal = CONFIG.calibration();
        RectOp op = new RectOp("d", new Rect(100, 50, 10, 10), 0xFF000000, 2, 45);
        EntityGeometry.Placement p = EntityGeometry.rect(pose, op, cal);
        double[] a = EntityGeometry.rectCorner(p, 0, 0, cal);
        double[] b = EntityGeometry.rectCorner(p, 1, 1, cal);
        assertEquals(pose.localX(105), (a[0] + b[0]) / 2, 1e-5);
        assertEquals(pose.localY(55), (a[1] + b[1]) / 2, 1e-5);
    }

    @Test
    void layersStayThinnerThanAPixel() {
        PanelPose pose = pose(0, 0);
        // Deepest layer the screens use (modal ~ depth 8 * 3 + 150) stays a few millimetres off the panel.
        double depth = EntityGeometry.depth(pose, 200, CONFIG.calibration());
        assertTrue(depth < 0.05, "layers stack " + depth + " blocks deep");
        assertTrue(EntityGeometry.depth(pose, 1, CONFIG.calibration()) > 1e-5, "layers too close to sort");
    }
}
