package com.ucucraft.ui.core;

import java.util.ArrayList;
import java.util.List;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ObjectComponent;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/**
 * Widths of the vanilla default font, in font pixels, so layout can place and fit text without
 * the client. Advances include the one-pixel gap after each glyph, as the client counts them;
 * bold adds one more. Characters outside the table are measured on the wide side, because
 * guessing short is what makes text spill out of its box.
 */
public final class FontMetrics {

    /** Height of one line, background included, as text displays draw it. */
    public static final int LINE_HEIGHT = 10;

    private static final int[] ASCII = new int[128];

    static {
        java.util.Arrays.fill(ASCII, 6);
        set(" ", 4);
        set("!.,:;|i'", 2);
        set("l`", 3);
        set("\"[]I", 4);
        set("()<>{}*fkt", 5);
        set("@~", 7);
    }

    private FontMetrics() {
    }

    private static void set(String chars, int advance) {
        for (char c : chars.toCharArray()) {
            ASCII[c] = advance;
        }
    }

    /** Advance of one character; bold glyphs are a pixel wider. */
    public static int advance(int codePoint, boolean bold) {
        int base;
        if (codePoint < 128) {
            base = codePoint < 32 ? 0 : ASCII[codePoint];
        } else if (codePoint < 0x0590) {
            // Latin supplements, Greek and Cyrillic come from the same 5-pixel bitmaps as ASCII.
            base = 6;
        } else {
            // Symbols, box drawing and everything from the unifont fallback.
            base = 9;
        }
        return base + (bold && base > 0 ? 1 : 0);
    }

    public static int width(String text, boolean bold) {
        int width = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            width += advance(cp, bold);
            i += Character.charCount(cp);
        }
        return width;
    }

    public static int width(String text) {
        return width(text, false);
    }

    /** Width of the widest line of a component, following bold through its children. */
    public static int width(Component component) {
        int widest = 0;
        for (int line : lineWidths(component)) {
            widest = Math.max(widest, line);
        }
        return widest;
    }

    public static int lines(Component component) {
        return lineWidths(component).size();
    }

    private static List<Integer> lineWidths(Component component) {
        List<Integer> lines = new ArrayList<>();
        lines.add(0);
        walk(component, false, lines);
        return lines;
    }

    private static void walk(Component component, boolean inheritedBold, List<Integer> lines) {
        TextDecoration.State state = component.decoration(TextDecoration.BOLD);
        boolean bold = state == TextDecoration.State.TRUE || (state == TextDecoration.State.NOT_SET && inheritedBold);
        String content = switch (component) {
            case TextComponent text -> text.content();
            case TranslatableComponent translatable -> translatable.fallback() != null
                    ? translatable.fallback() : translatable.key();
            case ObjectComponent ignored -> ""; // sprites and heads draw one 8px glyph
            default -> "";
        };
        for (int i = 0; i < content.length(); ) {
            int cp = content.codePointAt(i);
            i += Character.charCount(cp);
            if (cp == '\n') {
                lines.add(0);
                continue;
            }
            int last = lines.size() - 1;
            lines.set(last, lines.get(last) + advance(cp, bold));
        }
        for (Component child : component.children()) {
            walk(child, bold, lines);
        }
    }

    /** Everything a component says, without styling; used for wrapping and truncation. */
    public static String plain(Component component) {
        StringBuilder out = new StringBuilder();
        collect(component, out);
        return out.toString();
    }

    private static void collect(Component component, StringBuilder out) {
        switch (component) {
            case TextComponent text -> out.append(text.content());
            case TranslatableComponent translatable -> out.append(
                    translatable.fallback() != null ? translatable.fallback() : translatable.key());
            default -> {
            }
        }
        for (Component child : component.children()) {
            collect(child, out);
        }
    }

    /** True when a component is a single run of text with one style, so it can be cut and rewrapped safely. */
    public static boolean isSimple(Component component) {
        return component instanceof TextComponent && component.children().isEmpty();
    }

    /** The colour a reader sees first: the component's own, else its first coloured child's. */
    public static TextColor dominantColor(Component component) {
        if (component.color() != null) {
            return component.color();
        }
        for (Component child : component.children()) {
            TextColor color = dominantColor(child);
            if (color != null) {
                return color;
            }
        }
        return null;
    }

    /** Cuts text to fit, with an ellipsis, measuring as the client does. */
    public static String ellipsize(String text, int maxWidth, boolean bold) {
        if (width(text, bold) <= maxWidth) {
            return text;
        }
        String dots = "…";
        int budget = maxWidth - width(dots, bold);
        StringBuilder out = new StringBuilder();
        int used = 0;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            int w = advance(cp, bold);
            if (used + w > budget) {
                break;
            }
            out.appendCodePoint(cp);
            used += w;
            i += Character.charCount(cp);
        }
        return out.toString().stripTrailing() + dots;
    }

    /**
     * Breaks text into lines no wider than maxWidth at spaces, splitting words only when one
     * word alone is too wide. Explicit newlines are kept.
     */
    public static List<String> wrap(String text, int maxWidth, boolean bold) {
        List<String> out = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            int lineWidth = 0;
            for (String word : paragraph.split(" ", -1)) {
                int wordWidth = width(word, bold);
                int space = line.isEmpty() ? 0 : advance(' ', bold);
                if (lineWidth + space + wordWidth <= maxWidth) {
                    if (!line.isEmpty()) {
                        line.append(' ');
                    }
                    line.append(word);
                    lineWidth += space + wordWidth;
                    continue;
                }
                if (!line.isEmpty()) {
                    out.add(line.toString());
                    line.setLength(0);
                    lineWidth = 0;
                }
                while (wordWidth > maxWidth && maxWidth > 0) {
                    int cut = fit(word, maxWidth, bold);
                    out.add(word.substring(0, cut));
                    word = word.substring(cut);
                    wordWidth = width(word, bold);
                }
                line.append(word);
                lineWidth = wordWidth;
            }
            out.add(line.toString());
        }
        return out;
    }

    private static int fit(String word, int maxWidth, boolean bold) {
        int used = 0;
        int i = 0;
        while (i < word.length()) {
            int cp = word.codePointAt(i);
            int w = advance(cp, bold);
            if (used + w > maxWidth) {
                break;
            }
            used += w;
            i += Character.charCount(cp);
        }
        return Math.max(Character.charCount(word.codePointAt(0)), i);
    }
}
