package com.ucucraft.countries.menu;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.bukkit.DyeColor;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Tag;
import org.bukkit.block.banner.Pattern;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BannerMeta;
import org.bukkit.inventory.meta.SkullMeta;

import com.ucucraft.countries.menu.Ui.Block;
import com.ucucraft.countries.menu.Ui.Button;
import com.ucucraft.countries.menu.Ui.Card;
import com.ucucraft.countries.menu.Ui.Input;
import com.ucucraft.countries.menu.Ui.Note;
import com.ucucraft.countries.menu.Ui.Screen;
import com.ucucraft.countries.menu.Ui.Text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ObjectComponent;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.Style;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;
import net.kyori.adventure.text.object.SpriteObjectContents;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/**
 * Writes a screen as an HTML page for MC GUI: menu text keeps its colours, inline textures come
 * from the game's own files when the server has copied them into the pages folder (else a swatch
 * of their colour), faces are MC GUI's head pictures, and banners are drawn as SVG.
 */
final class PageMarkup {

    /** Click target ids that are not buttons. */
    static final String TYPE = "type";
    static final String EXIT = "exit";

    private static final int TILE_WIDTH = 24;

    /** CSS pixels a page takes round its content: page margin, panel padding and the title. */
    private static final int CHROME_HEIGHT = 92;
    /** One map is 128 game pixels, 64 CSS pixels. Without a size MC GUI picks, so assume 14x8. */
    private static final int MAP_CSS = 64;
    private static final int DEFAULT_ROWS = 8;
    private static final int LINE_HEIGHT = 18;
    private static final int GAP = 8;
    private static final int BUTTON_HEIGHT = 36;
    /** On 16x9 and up the theme spaces things out: larger panel padding, taller buttons. */
    private static final int ROOMY_ROWS = 9;
    private static final int ROOMY_EXTRA = 24;
    /** The most buttons the right-hand column holds; more stay under the text. */
    private static final int SIDE_BUTTONS = 12;
    private static final int TILE_MIN = 18;
    private static final int TILE_MAX = 32;

    /** Dyes by name, longest first, so light_blue_wool is not taken for blue. */
    private static final List<DyeColor> DYES_LONGEST_FIRST = java.util.Arrays.stream(DyeColor.values())
            .sorted(java.util.Comparator.comparingInt((DyeColor d) -> d.name().length()).reversed())
            .toList();

    /** The page's folder sits one level under the pages folder. */
    private final Path pagesRoot;
    private final String textures;
    private final String overlay;
    private final String size;
    /** Height in CSS pixels left for a screen's content under its title. */
    private final int room;
    private final Map<String, Boolean> present = new ConcurrentHashMap<>();
    private long presentSince = System.currentTimeMillis();

    PageMarkup(Path pagesRoot, String textures, String overlay, String size) {
        this.pagesRoot = pagesRoot;
        this.textures = textures == null ? "" : textures.replace('\\', '/').replaceAll("^/+|/+$", "");
        this.overlay = overlay;
        this.size = size;
        int rows = rows(size);
        this.room = rows * MAP_CSS - CHROME_HEIGHT - (rows >= ROOMY_ROWS ? ROOMY_EXTRA : 0);
    }

    /** The page's height in maps, from "14x8"; the default when blank or unreadable. */
    private static int rows(String size) {
        if (size != null) {
            String[] parts = size.trim().toLowerCase(Locale.ROOT).split("x");
            if (parts.length == 2) {
                try {
                    return Math.max(4, Integer.parseInt(parts[1].trim()));
                } catch (NumberFormatException ignored) {
                    // Fall through to the default.
                }
            }
        }
        return DEFAULT_ROWS;
    }

    /** The whole page. Clickable things carry data-id, a key into [targets], and the render number. */
    String page(Screen screen, List<Button> targets, int render, boolean customCss) {
        StringBuilder out = new StringBuilder(16_384);
        out.append("<!DOCTYPE html>\n<html><head><meta charset=\"utf-8\">\n");
        if (overlay != null && !overlay.isBlank()) {
            out.append("<meta name=\"ui:overlay\" content=\"").append(attr(overlay)).append("\">\n");
        }
        if (size != null && !size.isBlank()) {
            out.append("<meta name=\"ui:size\" content=\"").append(attr(size)).append("\">\n");
        }
        out.append("<meta name=\"ui:scroll-step\" content=\"tile\">\n");
        out.append("<link rel=\"stylesheet\" href=\"theme.css\">\n");
        if (customCss) {
            out.append("<link rel=\"stylesheet\" href=\"custom.css\">\n");
        }
        out.append("<title>").append(text(PlainTextComponentSerializer.plainText().serialize(screen.title())))
                .append("</title></head>\n");
        out.append("<body class=\"").append(screen.confirm() ? "confirm" : "screen").append("\">\n<main class=\"panel\">\n");

        out.append("<header class=\"head\"><h1>").append(html(screen.title())).append("</h1>");
        if (screen.exit() != null) {
            out.append(button(screen.exit(), EXIT, render, "btn exit"));
        }
        out.append("</header>\n");

        // What the last action said, then the fields (a search box sits at the top), then the rest.
        StringBuilder main = new StringBuilder();
        for (Block block : screen.body()) {
            if (block instanceof Note note) {
                main.append("<div class=\"note\">").append(html(note.text())).append("</div>\n");
            }
        }
        if (!screen.inputs().isEmpty()) {
            main.append("<section class=\"inputs\">\n");
            for (Input input : screen.inputs()) {
                main.append("<div class=\"field\" data-event=\"countries\" data-id=\"").append(TYPE)
                        .append("\" data-r=\"").append(render).append("\">")
                        .append("<span class=\"label\">").append(html(input.label())).append("</span>")
                        .append("<span class=\"value\">").append(input.initial().isEmpty() ? "&nbsp;" : text(input.initial()))
                        .append("</span><span class=\"pen\">✎</span></div>\n");
            }
            main.append("</section>\n");
        }

        List<Block> body = screen.body();
        for (int i = 0; i < body.size(); i++) {
            Block block = body.get(i);
            switch (block) {
                case Note ignored -> {
                }
                case Text text -> main.append("<div class=\"text\">").append(html(text.text())).append("</div>\n");
                case Card ignored -> {
                    // Cards in a row share a grid.
                    main.append("<div class=\"cards\">\n");
                    while (i < body.size() && body.get(i) instanceof Card card) {
                        main.append(card(card, targets, render));
                        i++;
                    }
                    i--;
                    main.append("</div>\n");
                }
            }
        }

        List<Button> buttons = screen.buttons();
        boolean tiles = !buttons.isEmpty() && buttons.stream().allMatch(b -> b.width() <= TILE_WIDTH);
        int rows = tiles ? (buttons.size() + screen.columns() - 1) / screen.columns() : 0;
        int stackedColumns = Math.min(screen.columns(), buttons.size() > 9 ? 4 : 3);
        // Too tall for the page with the buttons under the text: put them in a column beside it.
        boolean split = !main.isEmpty() && !buttons.isEmpty() && (tiles || buttons.size() <= SIDE_BUTTONS)
                && contentHeight(screen) + (tiles ? rows * (TILE_MAX + 2) + 12
                        : (buttons.size() + stackedColumns - 1) / stackedColumns * BUTTON_HEIGHT) > room;

        StringBuilder nav = new StringBuilder();
        if (tiles) {
            // Cells shrink so a large map still fits the page's height.
            int cell = Math.clamp((room - 24) / Math.max(1, rows) - 2, TILE_MIN, TILE_MAX);
            nav.append("<nav class=\"tiles\" style=\"grid-template-columns: repeat(").append(screen.columns())
                    .append(", ").append(cell).append("px); grid-auto-rows: ").append(cell).append("px\">\n");
        } else if (!buttons.isEmpty()) {
            nav.append("<nav class=\"buttons\" style=\"grid-template-columns: repeat(").append(split ? 1 : stackedColumns)
                    .append(", 1fr)\">\n");
        }
        for (Button button : buttons) {
            String id = String.valueOf(targets.size());
            targets.add(button);
            nav.append(tiles ? tile(button, id, render) : button(button, id, render, "btn")).append('\n');
        }
        if (!buttons.isEmpty()) {
            nav.append("</nav>\n");
        }

        if (split) {
            out.append(tiles ? "<div class=\"split map\">\n" : "<div class=\"split\">\n").append("<div class=\"main\">\n").append(main).append("</div>\n")
                    .append(nav).append("</div>\n");
        } else {
            out.append("<div class=\"stack\">\n");
            if (!main.isEmpty()) {
                out.append("<div class=\"main\">\n").append(main).append("</div>\n");
            }
            out.append(nav).append("</div>\n");
        }
        out.append("</main>\n</body></html>\n");
        return out.toString();
    }

    /** Roughly how tall the text, notes, fields and cards come out, in CSS pixels. */
    private static int contentHeight(Screen screen) {
        int height = screen.inputs().size() * (BUTTON_HEIGHT + GAP);
        int cards = 0;
        int cardLines = 0;
        for (Block block : screen.body()) {
            switch (block) {
                case Note note -> height += lines(note.text()) * LINE_HEIGHT + 16 + GAP;
                case Text text -> height += lines(text.text()) * LINE_HEIGHT + GAP;
                case Card card -> {
                    cards++;
                    cardLines = Math.max(cardLines, lines(card.text()));
                }
            }
        }
        // Cards sit two to a row, each as tall as a flag or its text.
        return height + (cards + 1) / 2 * (Math.max(64, cardLines * LINE_HEIGHT) + 16 + GAP);
    }

    private static int lines(Component text) {
        return (int) PlainTextComponentSerializer.plainText().serialize(text).chars().filter(ch -> ch == '\n').count() + 1;
    }

    // ---- pieces ----

    private String card(Card card, List<Button> targets, int render) {
        Button action = card.action();
        StringBuilder out = new StringBuilder();
        out.append("<div class=\"card");
        if (action != null && action.enabled()) {
            String id = String.valueOf(targets.size());
            targets.add(action);
            out.append(" link\" data-event=\"countries\" data-id=\"").append(id).append("\" data-r=\"").append(render);
        }
        out.append("\"><div class=\"pic\">").append(picture(card.item())).append("</div>")
                .append("<div class=\"desc\">").append(html(card.text())).append("</div>");
        if (action != null && action.tooltip() != null) {
            out.append("<div class=\"tip\">").append(html(action.tooltip())).append("</div>");
        }
        return out.append("</div>\n").toString();
    }

    private String button(Button button, String id, int render, String classes) {
        StringBuilder out = new StringBuilder("<div class=\"").append(classes);
        if (button.enabled()) {
            out.append("\" data-event=\"countries\" data-id=\"").append(id).append("\" data-r=\"").append(render).append("\">");
        } else {
            out.append(" off\">");
        }
        out.append("<span class=\"label\">").append(html(button.label())).append("</span>");
        if (button.tooltip() != null) {
            out.append("<div class=\"tip\">").append(html(button.tooltip())).append("</div>");
        }
        return out.append("</div>").toString();
    }

    /** A map cell: a texture or colour filling the square, a face, or a short label. */
    private String tile(Button button, String id, int render) {
        StringBuilder out = new StringBuilder("<div class=\"tile");
        if (button.enabled()) {
            out.append("\" data-event=\"countries\" data-id=\"").append(id).append("\" data-r=\"").append(render).append("\">");
        } else {
            out.append(" off\">");
        }
        ObjectComponent only = soleObject(button.label());
        if (only != null && only.contents() instanceof SpriteObjectContents sprite) {
            String path = sprite.sprite().value();
            if (hasTexture(path)) {
                out.append("<img class=\"fill\" src=\"").append(texture(path)).append("\">");
            } else {
                out.append("<span class=\"fill\" style=\"").append(swatchStyle(path)).append("\"></span>");
            }
        } else if (only != null && only.contents() instanceof PlayerHeadObjectContents head) {
            out.append("<img class=\"fill face\" src=\"head:").append(attr(headId(head))).append("\">");
        } else {
            out.append("<span class=\"label\">").append(html(button.label())).append("</span>");
        }
        if (button.tooltip() != null) {
            out.append("<div class=\"tip\">").append(html(button.tooltip())).append("</div>");
        }
        return out.append("</div>").toString();
    }

    /** The one object in a label made of nothing else (blank text aside), or null. */
    private static ObjectComponent soleObject(Component label) {
        List<ObjectComponent> objects = new ArrayList<>();
        boolean[] words = {false};
        walk(label, objects, words);
        return objects.size() == 1 && !words[0] ? objects.getFirst() : null;
    }

    private static void walk(Component component, List<ObjectComponent> objects, boolean[] words) {
        if (component instanceof ObjectComponent object) {
            objects.add(object);
        } else if (component instanceof TextComponent text && !text.content().isBlank()) {
            words[0] = true;
        } else if (component instanceof TranslatableComponent) {
            words[0] = true;
        }
        for (Component child : component.children()) {
            walk(child, objects, words);
        }
    }

    /** The item of a card: a drawn banner, a face, or its texture. */
    private String picture(ItemStack item) {
        if (item == null) {
            return "";
        }
        if (Tag.ITEMS_BANNERS.isTagged(item.getType())) {
            return banner(item);
        }
        if (item.getType() == Material.PLAYER_HEAD && item.getItemMeta() instanceof SkullMeta skull) {
            OfflinePlayer owner = skull.getOwningPlayer();
            if (owner != null) {
                return "<img class=\"face big\" src=\"head:" + owner.getUniqueId() + "\">";
            }
        }
        String key = item.getType().getKey().getKey();
        for (String path : List.of("item/" + key, "block/" + key, "block/" + key + "_front", "block/" + key + "_top")) {
            if (hasTexture(path)) {
                return "<img class=\"item\" src=\"" + texture(path) + "\">";
            }
        }
        String letter = key.isEmpty() ? "?" : key.substring(0, 1).toUpperCase(Locale.ROOT);
        return "<span class=\"item letter\">" + letter + "</span>";
    }

    // ---- banners ----

    /** The banner as SVG on its 20 x 40 cloth, each pattern drawn as a shape in its dye. */
    static String banner(ItemStack banner) {
        String type = banner.getType().name();
        DyeColor base = dye(type.endsWith("_BANNER") ? type.substring(0, type.length() - "_BANNER".length()) : "WHITE");
        StringBuilder svg = new StringBuilder("<svg class=\"flag\" viewBox=\"0 0 20 40\" width=\"30\" height=\"60\">");
        svg.append("<rect x=\"0\" y=\"0\" width=\"20\" height=\"40\" fill=\"").append(hex(base)).append("\"/>");
        if (banner.getItemMeta() instanceof BannerMeta meta) {
            for (Pattern pattern : meta.getPatterns()) {
                org.bukkit.NamespacedKey key = io.papermc.paper.registry.RegistryAccess.registryAccess()
                        .getRegistry(io.papermc.paper.registry.RegistryKey.BANNER_PATTERN).getKey(pattern.getPattern());
                if (key != null) {
                    svg.append(shape(key.getKey(), hex(pattern.getColor())));
                }
            }
        }
        return svg.append("</svg>").toString();
    }

    private static DyeColor dye(String name) {
        try {
            return DyeColor.valueOf(name);
        } catch (IllegalArgumentException e) {
            return DyeColor.WHITE;
        }
    }

    private static String hex(DyeColor dye) {
        return String.format("#%06x", dye.getColor().asRGB());
    }

    private static String shape(String id, String c) {
        return switch (id) {
            case "stripe_bottom" -> rect(0, 27, 20, 13, c);
            case "stripe_top" -> rect(0, 0, 20, 13, c);
            case "stripe_left" -> rect(0, 0, 7, 40, c);
            case "stripe_right" -> rect(13, 0, 7, 40, c);
            case "stripe_center" -> rect(7, 0, 6, 40, c);
            case "stripe_middle" -> rect(0, 17, 20, 6, c);
            case "stripe_downright" -> poly(c, 0, 0, 5, 0, 20, 34, 20, 40, 15, 40, 0, 6);
            case "stripe_downleft" -> poly(c, 20, 0, 15, 0, 0, 34, 0, 40, 5, 40, 20, 6);
            case "small_stripes" -> rect(1, 0, 2, 40, c) + rect(6, 0, 2, 40, c) + rect(12, 0, 2, 40, c) + rect(17, 0, 2, 40, c);
            case "cross" -> poly(c, 0, 0, 4, 0, 20, 36, 20, 40, 16, 40, 0, 4) + poly(c, 20, 0, 16, 0, 0, 36, 0, 40, 4, 40, 20, 4);
            case "straight_cross" -> rect(8, 0, 4, 40, c) + rect(0, 18, 20, 4, c);
            case "triangle_bottom" -> poly(c, 0, 40, 10, 30, 20, 40);
            case "triangle_top" -> poly(c, 0, 0, 10, 10, 20, 0);
            case "triangles_bottom" -> poly(c, 0, 40, 0, 36, 2.5, 33, 5, 36, 7.5, 33, 10, 36, 12.5, 33, 15, 36, 17.5, 33, 20, 36, 20, 40);
            case "triangles_top" -> poly(c, 0, 0, 0, 4, 2.5, 7, 5, 4, 7.5, 7, 10, 4, 12.5, 7, 15, 4, 17.5, 7, 20, 4, 20, 0);
            case "diagonal_left" -> poly(c, 0, 0, 20, 0, 0, 40);
            case "diagonal_right" -> poly(c, 0, 0, 20, 0, 20, 40);
            case "diagonal_up_left" -> poly(c, 0, 0, 0, 40, 20, 40);
            case "diagonal_up_right" -> poly(c, 20, 0, 20, 40, 0, 40);
            case "half_vertical" -> rect(0, 0, 10, 40, c);
            case "half_vertical_right" -> rect(10, 0, 10, 40, c);
            case "half_horizontal" -> rect(0, 0, 20, 20, c);
            case "half_horizontal_bottom" -> rect(0, 20, 20, 20, c);
            case "square_top_left" -> rect(0, 0, 10, 13, c);
            case "square_top_right" -> rect(10, 0, 10, 13, c);
            case "square_bottom_left" -> rect(0, 27, 10, 13, c);
            case "square_bottom_right" -> rect(10, 27, 10, 13, c);
            case "circle" -> circle(10, 20, 4.5, c);
            case "rhombus" -> poly(c, 10, 9, 17, 20, 10, 31, 3, 20);
            case "border" -> frame(c, 1.5);
            case "curly_border" -> frame(c, 2.5);
            case "gradient" -> fade(c, true);
            case "gradient_up" -> fade(c, false);
            case "bricks" -> bricks(c);
            case "globe" -> circle(10, 20, 6, c) + rect(4, 19.5, 12, 1, "#00000033") + rect(9.5, 14, 1, 12, "#00000033");
            case "creeper" -> rect(4, 12, 4, 4, c) + rect(12, 12, 4, 4, c) + rect(8, 16, 4, 6, c)
                    + rect(6, 18, 2, 6, c) + rect(12, 18, 2, 6, c);
            case "skull" -> circle(10, 17, 5, c) + rect(7, 21, 6, 4, c) + rect(3, 27, 14, 2, c);
            case "flower" -> circle(10, 14.5, 2.5, c) + circle(10, 25.5, 2.5, c) + circle(4.5, 20, 2.5, c)
                    + circle(15.5, 20, 2.5, c) + circle(10, 20, 2, c);
            case "mojang" -> poly(c, 4, 26, 4, 14, 10, 19, 16, 14, 16, 26, 13, 26, 13, 20, 10, 23, 7, 20, 7, 26);
            case "piglin" -> rect(5, 17, 10, 7, c) + rect(7, 19, 2, 3, "#00000055") + rect(11, 19, 2, 3, "#00000055");
            case "flow" -> ring(10, 20, 5.5, 1.6, c) + circle(10, 20, 1.6, c);
            case "guster" -> ring(10, 20, 6, 1.4, c) + ring(10, 20, 2.8, 1.2, c);
            default -> "";
        };
    }

    private static String rect(double x, double y, double w, double h, String c) {
        return "<rect x=\"" + n(x) + "\" y=\"" + n(y) + "\" width=\"" + n(w) + "\" height=\"" + n(h) + "\" fill=\"" + c + "\"/>";
    }

    private static String circle(double x, double y, double r, String c) {
        return "<circle cx=\"" + n(x) + "\" cy=\"" + n(y) + "\" r=\"" + n(r) + "\" fill=\"" + c + "\"/>";
    }

    private static String ring(double x, double y, double r, double width, String c) {
        return "<circle cx=\"" + n(x) + "\" cy=\"" + n(y) + "\" r=\"" + n(r) + "\" fill=\"none\" stroke=\"" + c
                + "\" stroke-width=\"" + n(width) + "\"/>";
    }

    private static String poly(String c, double... xy) {
        StringBuilder points = new StringBuilder();
        for (int i = 0; i + 1 < xy.length; i += 2) {
            if (!points.isEmpty()) {
                points.append(' ');
            }
            points.append(n(xy[i])).append(',').append(n(xy[i + 1]));
        }
        return "<polygon points=\"" + points + "\" fill=\"" + c + "\"/>";
    }

    private static String frame(String c, double w) {
        return rect(0, 0, 20, w, c) + rect(0, 40 - w, 20, w, c) + rect(0, 0, w, 40, c) + rect(20 - w, 0, w, 40, c);
    }

    /** A dye fading out, drawn as bands so no SVG gradient support is needed. */
    private static String fade(String c, boolean fromTop) {
        StringBuilder out = new StringBuilder();
        int bands = 10;
        for (int i = 0; i < bands; i++) {
            double opacity = 1 - i / (double) bands;
            double y = fromTop ? i * 4 : 36 - i * 4;
            out.append("<rect x=\"0\" y=\"").append(n(y)).append("\" width=\"20\" height=\"4\" fill=\"").append(c)
                    .append("\" fill-opacity=\"").append(n(opacity)).append("\"/>");
        }
        return out.toString();
    }

    private static String bricks(String c) {
        StringBuilder out = new StringBuilder();
        for (int row = 0; row < 10; row++) {
            double y = row * 4;
            out.append(rect(0, y, 20, 0.8, c));
            double offset = row % 2 == 0 ? 0 : 2.5;
            for (double x = offset; x < 20; x += 5) {
                out.append(rect(x, y, 0.8, 4, c));
            }
        }
        return out.toString();
    }

    private static String n(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    // ---- textures ----

    /** Whether the server copied this game texture into the pages folder. */
    private boolean hasTexture(String path) {
        if (textures.isEmpty() || path.contains("..")) {
            return false;
        }
        long now = System.currentTimeMillis();
        if (now - presentSince > 30_000) {
            present.clear();
            presentSince = now;
        }
        return present.computeIfAbsent(path, p -> Files.isRegularFile(pagesRoot.resolve(textures).resolve(p + ".png")));
    }

    private String texture(String path) {
        return "../" + textures + "/" + path + ".png";
    }

    /** A swatch for a texture that is not there: its dye or block colour, else nothing. */
    private static String swatchStyle(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        String color = colorOf(name);
        if (color == null) {
            color = "#7d8a84";
        }
        boolean glass = name.contains("glass");
        return "background:" + color + (glass ? ";opacity:0.55" : "");
    }

    private static String colorOf(String name) {
        for (DyeColor dye : DYES_LONGEST_FIRST) {
            if (name.startsWith(dye.name().toLowerCase(Locale.ROOT) + "_")) {
                return hex(dye);
            }
        }
        return switch (name) {
            case "sandstone_top", "sandstone", "sand" -> "#d8cb9b";
            case "bedrock" -> "#3b3b3b";
            case "stone" -> "#7f7f7f";
            case "grass_block_top", "moss_block" -> "#6a9a3c";
            case "beacon" -> "#7fe3dc";
            case "barrel_top", "bookshelf", "lectern_top", "crafting_table_front", "cartography_table_top",
                 "smithing_table_front", "oak_door_top", "loom_front", "note_block" -> "#9c7a4b";
            case "lodestone_top", "anvil_top" -> "#6b6e75";
            case "enchanting_table_top", "end_portal_frame_eye" -> "#3e7a77";
            case "tnt_side" -> "#c43a2e";
            default -> null;
        };
    }

    /** The colour an item or block is mostly made of, from its name: ingots, gems, wood, stone. */
    private static String materialColor(String name) {
        String[][] table = {
                {"netherite", "#4a3f3f"}, {"diamond", "#4de8e0"}, {"emerald", "#41f384"}, {"gold", "#f5d64b"},
                {"iron", "#d8d8d8"}, {"copper", "#e07b4f"}, {"amethyst", "#9a5cc6"}, {"lapis", "#2f5bd1"},
                {"redstone", "#c43a2e"}, {"quartz", "#e8e2d8"}, {"obsidian", "#2a1f3b"}, {"coal", "#2b2b2b"},
                {"nether_star", "#f3f2c4"}, {"stone", "#8a8a8a"}, {"cobble", "#8a8a8a"}, {"flint", "#4b4b4b"},
                {"wood", "#9c7a4b"}, {"oak", "#9c7a4b"}, {"stick", "#9c7a4b"}, {"log", "#9c7a4b"}, {"plank", "#9c7a4b"},
                {"book", "#8b5a2b"}, {"paper", "#e8e2d8"}, {"map", "#d8cb9b"}, {"spyglass", "#c9893d"},
                {"comparator", "#b0aaa6"}, {"barrier", "#c43a2e"}, {"bread", "#c99a4b"}, {"wheat", "#d8b84b"},
        };
        for (String[] entry : table) {
            if (name.contains(entry[0])) {
                return entry[1];
            }
        }
        return null;
    }

    private String sprite(String path) {
        if (hasTexture(path)) {
            return "<img class=\"sprite\" src=\"" + texture(path) + "\">";
        }
        String name = path.substring(path.lastIndexOf('/') + 1);
        String color = colorOf(name);
        if (color != null) {
            return "<i class=\"swatch\" style=\"" + swatchStyle(path) + "\"></i>";
        }
        String material = materialColor(name);
        return "<i class=\"gem\" style=\"background:" + (material != null ? material : "#c9a45c") + "\"></i>";
    }

    private static String headId(PlayerHeadObjectContents head) {
        if (head.id() != null) {
            return head.id().toString();
        }
        return head.name() != null ? head.name() : "MHF_Steve";
    }

    // ---- text ----

    /** Menu text as HTML: colours, weight and decorations kept, the game's shadow under each colour. */
    String html(Component component) {
        StringBuilder out = new StringBuilder();
        append(out, component, Style.empty());
        return out.toString();
    }

    private void append(StringBuilder out, Component component, Style inherited) {
        Style style = component.style().merge(inherited, Style.Merge.Strategy.IF_ABSENT_ON_TARGET);
        switch (component) {
            case TextComponent text -> span(out, text.content(), style);
            case ObjectComponent object -> {
                if (object.contents() instanceof SpriteObjectContents sprite) {
                    out.append(sprite(sprite.sprite().value()));
                } else if (object.contents() instanceof PlayerHeadObjectContents head) {
                    out.append("<img class=\"face\" src=\"head:").append(attr(headId(head))).append("\">");
                }
            }
            case TranslatableComponent translatable -> span(out,
                    translatable.fallback() != null ? translatable.fallback() : translatable.key(), style);
            default -> span(out, PlainTextComponentSerializer.plainText().serialize(component.children(List.of())), style);
        }
        for (Component child : component.children()) {
            append(out, child, style);
        }
    }

    private static void span(StringBuilder out, String content, Style style) {
        if (content.isEmpty()) {
            return;
        }
        // A run of heavy dashes is a progress bar: draw it as one.
        if (content.chars().allMatch(ch -> ch == '━')) {
            TextColor color = style.color();
            out.append("<i class=\"dash\" style=\"width:").append(content.length() * 5).append("px;background:")
                    .append(color == null ? "#555555" : color.asHexString()).append("\"></i>");
            return;
        }
        StringBuilder css = new StringBuilder();
        TextColor color = style.color();
        if (color != null) {
            css.append("color:").append(color.asHexString()).append(";text-shadow:2px 2px 0 ")
                    .append(shadow(color)).append(';');
        }
        if (style.decoration(TextDecoration.BOLD) == TextDecoration.State.TRUE) {
            css.append("font-weight:bold;");
        }
        if (style.decoration(TextDecoration.ITALIC) == TextDecoration.State.TRUE) {
            css.append("font-style:italic;");
        }
        boolean under = style.decoration(TextDecoration.UNDERLINED) == TextDecoration.State.TRUE;
        boolean strike = style.decoration(TextDecoration.STRIKETHROUGH) == TextDecoration.State.TRUE;
        if (under || strike) {
            css.append("text-decoration:").append(under ? "underline " : "").append(strike ? "line-through" : "").append(';');
        }
        if (css.isEmpty()) {
            out.append(text(content));
        } else {
            out.append("<span style=\"").append(css).append("\">").append(text(content)).append("</span>");
        }
    }

    /** The game's text shadow: the colour at a quarter of its brightness. */
    private static String shadow(TextColor color) {
        return String.format("#%02x%02x%02x", color.red() / 4, color.green() / 4, color.blue() / 4);
    }

    /**
     * Escaped text. MC GUI fills {player} and %placeholder% in text, so every { and % sits in a
     * span of its own, where no placeholder can form across it.
     */
    static String text(String raw) {
        StringBuilder out = new StringBuilder(raw.length() + 16);
        for (int i = 0; i < raw.length(); i++) {
            char ch = raw.charAt(i);
            switch (ch) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\n' -> out.append("<br>");
                case '%' -> out.append("<span>%</span>");
                case '{' -> out.append("<span>{</span>");
                default -> out.append(ch);
            }
        }
        return out.toString();
    }

    static String attr(String raw) {
        return raw.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("%", "&#37;").replace("{", "&#123;");
    }
}
