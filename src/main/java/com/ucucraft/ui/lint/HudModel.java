package com.ucucraft.ui.lint;

import java.util.ArrayList;
import java.util.List;

import com.ucucraft.ui.session.Viewport;

/**
 * Where the vanilla HUD draws on a given screen, from its GUI-pixel layout. The client draws the
 * HUD over the world, so anything of the panel under these areas is hidden. Hard elements are
 * always there; soft ones (chat, the action bar, titles, a sidebar) come and go.
 */
public final class HudModel {

    public record Element(String name, Viewport.Ndc area, boolean hard) {
    }

    /** A player's screen: size in pixels, GUI scale and what the HUD currently shows. */
    public record Screen(int width, int height, int guiScale, int bossBars, int effectRows, int effectsPerRow,
                         boolean sidebar, int chatLines) {

        public double aspect() {
            return width / (double) height;
        }

        @Override
        public String toString() {
            return width + "x" + height + " gui " + guiScale;
        }
    }

    private HudModel() {
    }

    public static List<Element> elements(Screen s) {
        double gw = Math.ceil(s.width() / (double) s.guiScale());
        double gh = Math.ceil(s.height() / (double) s.guiScale());
        List<Element> out = new ArrayList<>();
        double mid = (gw - 182) / 2;
        out.add(element("hotbar", s, mid, gh - 23, 182, 23, true));
        out.add(element("health and armour", s, mid, gh - 49, 182, 20, true));
        out.add(element("experience", s, mid, gh - 35, 182, 12, true));
        out.add(element("action bar", s, gw / 2 - 100, gh - 72, 200, 12, false));
        if (s.effectRows() > 0) {
            double w = 25.0 * s.effectsPerRow();
            out.add(element("potion effects", s, gw - w, 0, w, 1 + 25.0 * s.effectRows(), true));
        }
        if (s.bossBars() > 0) {
            out.add(element("boss bars", s, mid, 0, 182, 12 + 19.0 * (s.bossBars() - 1) + 7, true));
        }
        if (s.sidebar()) {
            out.add(element("sidebar", s, gw - 110, gh / 2 - 72, 110, 145, false));
        }
        if (s.chatLines() > 0) {
            double h = 9.0 * s.chatLines();
            out.add(element("chat", s, 2, gh - 40 - h, Math.min(320, gw - 4), h, false));
        }
        out.add(element("title", s, gw / 2 - 120, gh / 2 - 45, 240, 50, false));
        return out;
    }

    private static Element element(String name, Screen s, double x, double y, double w, double h, boolean hard) {
        double sx = s.guiScale() / (double) s.width();
        double sy = s.guiScale() / (double) s.height();
        Viewport.Ndc ndc = new Viewport.Ndc(x * sx * 2 - 1, (x + w) * sx * 2 - 1,
                1 - (y + h) * sy * 2, 1 - y * sy * 2);
        return new Element(name, ndc, hard);
    }

    /** The largest GUI scale the client allows for this window. */
    public static int maxGuiScale(int width, int height) {
        int scale = 1;
        while (scale < 8 && width / (scale + 1) >= 320 && height / (scale + 1) >= 240) {
            scale++;
        }
        return scale;
    }
}
