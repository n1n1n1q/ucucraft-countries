package com.ucucraft.ui.core;

/** Colours packed as 0xAARRGGBB ints, the format display entities use for backgrounds. */
public final class Argb {

    public static final int TRANSPARENT = 0;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int BLACK = 0xFF000000;

    private Argb() {
    }

    public static int of(int a, int r, int g, int b) {
        return (clamp(a) << 24) | (clamp(r) << 16) | (clamp(g) << 8) | clamp(b);
    }

    public static int alpha(int argb) {
        return argb >>> 24;
    }

    public static int red(int argb) {
        return (argb >> 16) & 0xFF;
    }

    public static int green(int argb) {
        return (argb >> 8) & 0xFF;
    }

    public static int blue(int argb) {
        return argb & 0xFF;
    }

    public static int withAlpha(int argb, int alpha) {
        return (clamp(alpha) << 24) | (argb & 0xFFFFFF);
    }

    /** Linear blend from a to b; t = 0 gives a, t = 1 gives b. */
    public static int mix(int a, int b, double t) {
        double k = Math.max(0, Math.min(1, t));
        return of((int) Math.round(alpha(a) + (alpha(b) - alpha(a)) * k),
                (int) Math.round(red(a) + (red(b) - red(a)) * k),
                (int) Math.round(green(a) + (green(b) - green(a)) * k),
                (int) Math.round(blue(a) + (blue(b) - blue(a)) * k));
    }

    /** A brighter (positive) or darker (negative) version, keeping alpha. */
    public static int shade(int argb, double amount) {
        int target = amount >= 0 ? WHITE : BLACK;
        return withAlpha(mix(argb, target, Math.abs(amount)), alpha(argb));
    }

    /** Paints fg over bg with fg's alpha; the result is opaque when bg is. */
    public static int over(int fg, int bg) {
        double a = alpha(fg) / 255.0;
        double ab = alpha(bg) / 255.0;
        double out = a + ab * (1 - a);
        if (out <= 0) {
            return TRANSPARENT;
        }
        return of((int) Math.round(out * 255),
                (int) Math.round((red(fg) * a + red(bg) * ab * (1 - a)) / out),
                (int) Math.round((green(fg) * a + green(bg) * ab * (1 - a)) / out),
                (int) Math.round((blue(fg) * a + blue(bg) * ab * (1 - a)) / out));
    }

    /** WCAG relative luminance of the colour's RGB part. */
    public static double luminance(int argb) {
        return 0.2126 * channel(red(argb)) + 0.7152 * channel(green(argb)) + 0.0722 * channel(blue(argb));
    }

    /** WCAG contrast ratio between two opaque colours, from 1 (none) to 21. */
    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /**
     * Reads #RRGGBB or #AARRGGBB (the hash is optional). Six digits mean opaque.
     *
     * @throws IllegalArgumentException when the text is not a colour
     */
    public static int parse(String text) {
        String hex = text.trim();
        if (hex.startsWith("#")) {
            hex = hex.substring(1);
        }
        if (hex.length() != 6 && hex.length() != 8) {
            throw new IllegalArgumentException("Not a colour: " + text);
        }
        long value = Long.parseLong(hex, 16);
        return hex.length() == 6 ? (int) (0xFF000000L | value) : (int) value;
    }

    public static String format(int argb) {
        return String.format("#%08X", argb);
    }

    private static double channel(int value) {
        double c = value / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(255, value));
    }
}
