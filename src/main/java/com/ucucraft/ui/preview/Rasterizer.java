package com.ucucraft.ui.preview;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.ucucraft.ui.core.DrawOp;
import com.ucucraft.ui.core.DrawOp.ItemOp;
import com.ucucraft.ui.core.DrawOp.PixelsOp;
import com.ucucraft.ui.core.DrawOp.RectOp;
import com.ucucraft.ui.core.DrawOp.TextOp;
import com.ucucraft.ui.core.FontMetrics;
import com.ucucraft.ui.core.Frame;
import com.ucucraft.ui.core.Hit;
import com.ucucraft.ui.lint.HudModel;
import com.ucucraft.ui.session.UiConfig;
import com.ucucraft.ui.session.Viewport;

/**
 * Draws a frame to an image the way the client will: fills by layer, text, flat item squares.
 * {@link Mode#INK} draws each glyph as a solid block of its advance, which is the same on every
 * machine and so suits snapshot tests; {@link Mode#TEXT} uses a real font for people to read.
 */
public final class Rasterizer {

    public enum Mode { INK, TEXT }

    private Rasterizer() {
    }

    public static BufferedImage panel(Frame frame, int scale, Mode mode, boolean showTargets) {
        int w = Math.round(frame.panel().w() * scale);
        int h = Math.round(frame.panel().h() * scale);
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setColor(new Color(0xFF6B7A5A, true));
        g.fillRect(0, 0, w, h);
        g.scale(scale, scale);
        draw(g, frame, mode);
        if (showTargets) {
            g.setStroke(new BasicStroke(0.5f));
            for (Hit hit : frame.hits()) {
                if (hit.clickable()) {
                    g.setColor(new Color(255, 0, 255, 120));
                    g.draw(new Rectangle2D.Float(hit.bounds().x(), hit.bounds().y(), hit.bounds().w(), hit.bounds().h()));
                }
            }
        }
        g.dispose();
        return image;
    }

    static void draw(Graphics2D g, Frame frame, Mode mode) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
        g.setComposite(AlphaComposite.SrcOver);
        List<DrawOp> ops = new ArrayList<>(frame.ops());
        ops.sort(Comparator.comparingInt(DrawOp::layer));
        for (DrawOp op : ops) {
            switch (op) {
                case RectOp rect -> {
                    g.setColor(new Color(rect.argb(), true));
                    AffineTransform before = g.getTransform();
                    if (rect.rotation() != 0) {
                        g.rotate(Math.toRadians(rect.rotation()), rect.bounds().cx(), rect.bounds().cy());
                    }
                    g.fill(new Rectangle2D.Float(rect.bounds().x(), rect.bounds().y(), rect.bounds().w(), rect.bounds().h()));
                    g.setTransform(before);
                }
                case TextOp text -> text(g, text, mode);
                case PixelsOp pixels -> {
                    for (int i = 0; i < pixels.colors().length; i++) {
                        int color = pixels.colors()[i];
                        if ((color >>> 24) == 0) {
                            continue;
                        }
                        g.setColor(new Color(0xFF000000 | color, true));
                        g.fill(new Rectangle2D.Float(pixels.bounds().x() + i * pixels.cell(), pixels.bounds().y(),
                                pixels.cell(), pixels.cell()));
                    }
                }
                case ItemOp item -> {
                    int hash = item.icon().key().hashCode();
                    g.setColor(new Color(0xFF000000 | (hash & 0x7F7F7F) | 0x404040, true));
                    g.fill(new Rectangle2D.Float(item.bounds().x(), item.bounds().y(), item.bounds().w(), item.bounds().h()));
                    g.setColor(new Color(0x60FFFFFF, true));
                    g.fill(new Rectangle2D.Float(item.bounds().x(), item.bounds().y(), item.bounds().w(), item.bounds().h() / 4));
                }
            }
        }
    }

    private static void text(Graphics2D g, TextOp text, Mode mode) {
        g.setColor(new Color(text.color(), true));
        String[] lines = FontMetrics.plain(text.text()).split("\n", -1);
        float s = text.scale();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            float lineW = FontMetrics.width(line) * s;
            float x = switch (text.align()) {
                case LEFT -> text.bounds().x();
                case CENTER -> text.bounds().cx() - lineW / 2;
                case RIGHT -> text.bounds().right() - lineW;
            };
            float top = text.bounds().y() + (i * FontMetrics.LINE_HEIGHT + 1) * s;
            if (mode == Mode.INK) {
                float cursor = x;
                for (int k = 0; k < line.length(); ) {
                    int cp = line.codePointAt(k);
                    k += Character.charCount(cp);
                    int advance = FontMetrics.advance(cp, false);
                    if (cp != ' ') {
                        g.fill(new Rectangle2D.Float(cursor, top + 1 * s, (advance - 1) * s, 6 * s));
                    }
                    cursor += advance * s;
                }
            } else {
                Font font = new Font(Font.MONOSPACED, Font.PLAIN, 1).deriveFont(8.2f * s);
                g.setFont(font);
                AffineTransform before = g.getTransform();
                float natural = (float) font.getStringBounds(line, g.getFontRenderContext()).getWidth();
                g.translate(x, top + 7 * s);
                if (natural > 0) {
                    g.scale(lineW / natural, 1);
                }
                g.drawString(line, 0, 0);
                g.setTransform(before);
            }
        }
    }

    /**
     * The panel as it lands on a whole screen at a field of view, with the HUD drawn over it,
     * to check by eye that nothing important is covered.
     */
    public static BufferedImage onScreen(Frame frame, UiConfig config, HudModel.Screen screen, double fov) {
        BufferedImage image = new BufferedImage(screen.width(), screen.height(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setPaint(new java.awt.GradientPaint(0, 0, new Color(0x7FA7D9), 0, screen.height(), new Color(0x5D7A44)));
        g.fillRect(0, 0, screen.width(), screen.height());
        Viewport.Ndc ndc = Viewport.project(config.fit(), fov, screen.aspect());
        double px = (ndc.left() + 1) / 2 * screen.width();
        double py = (1 - ndc.top()) / 2 * screen.height();
        double scale = ndc.width() / 2 * screen.width() / frame.panel().w();
        AffineTransform before = g.getTransform();
        g.translate(px, py);
        g.scale(scale, scale);
        draw(g, frame, Mode.TEXT);
        g.setTransform(before);
        for (HudModel.Element element : HudModel.elements(screen)) {
            Viewport.Ndc a = element.area();
            int x = (int) ((a.left() + 1) / 2 * screen.width());
            int y = (int) ((1 - a.top()) / 2 * screen.height());
            int w = (int) (a.width() / 2 * screen.width());
            int h = (int) (a.height() / 2 * screen.height());
            g.setColor(element.hard() ? new Color(20, 20, 20, 170) : new Color(255, 255, 255, 60));
            g.fillRect(x, y, w, h);
            g.setColor(Color.WHITE);
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            g.drawString(element.name(), x + 3, y + 13);
        }
        g.setColor(Color.WHITE);
        g.drawLine(screen.width() / 2 - 8, screen.height() / 2, screen.width() / 2 + 8, screen.height() / 2);
        g.drawLine(screen.width() / 2, screen.height() / 2 - 8, screen.width() / 2, screen.height() / 2 + 8);
        g.dispose();
        return image;
    }

    /** Share of pixels that differ by more than tolerance in any channel. */
    public static double difference(BufferedImage a, BufferedImage b, int tolerance) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) {
            return 1;
        }
        long differing = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                int p = a.getRGB(x, y);
                int q = b.getRGB(x, y);
                for (int shift = 0; shift < 32; shift += 8) {
                    if (Math.abs(((p >>> shift) & 0xFF) - ((q >>> shift) & 0xFF)) > tolerance) {
                        differing++;
                        break;
                    }
                }
            }
        }
        return differing / (double) (a.getWidth() * a.getHeight());
    }
}
