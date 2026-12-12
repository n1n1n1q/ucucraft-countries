package com.ucucraft.countries.menu;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.menu.Ui.Button;
import com.ucucraft.countries.menu.Ui.Input;
import com.ucucraft.countries.menu.Ui.Screen;

import ai.resourcepack.ui.MCGUI;
import ai.resourcepack.ui.event.PageClickEvent;
import ai.resourcepack.ui.event.PageCloseEvent;

/**
 * Menu screens as MC GUI pages. Each player has one page file, countries/&lt;uuid&gt;.html in MC GUI's
 * pages folder, written again for every screen; MC GUI shows the new file in the open view. Clicks
 * come back as {@link PageClickEvent}s naming a button of the screen last written.
 *
 * <p>Only loaded when MC GUI is enabled, so nothing else touches its classes.
 */
final class McGuiPages implements Ui.Pages, Listener {

    private static final String FOLDER = "countries";

    /** The screen a player's page shows, and the buttons its data-ids name. */
    private record View(Screen screen, List<Button> targets, int render) {
    }

    private final Services services;
    private final Ui ui;
    private final Path pagesRoot;
    private final Path folder;
    private final PageMarkup markup;
    private final Map<UUID, View> views = new HashMap<>();
    private int renders;

    private volatile Field instanceField;
    private volatile Method pagesMethod;
    private volatile boolean reloadBroken;

    private McGuiPages(Services services, Ui ui, Path pagesRoot) {
        this.services = services;
        this.ui = ui;
        this.pagesRoot = pagesRoot;
        this.folder = pagesRoot.resolve(FOLDER);
        this.markup = new PageMarkup(pagesRoot, services.config.menuPageTextures(), services.config.menuPageOverlay(),
                services.config.menuPageSize());
    }

    /** Hooks the menus up to MC GUI, or returns null when it is missing or turned off. */
    static McGuiPages attach(Services services, Ui ui) {
        if (!services.config.menuPagesEnabled()) {
            return null;
        }
        Plugin mcgui = Bukkit.getPluginManager().getPlugin("MCGUI");
        if (mcgui == null || !mcgui.isEnabled()) {
            return null;
        }
        Path root = mcgui.getDataFolder().toPath()
                .resolve(mcgui.getConfig().getString("pages-folder", "pages")).normalize();
        McGuiPages pages = new McGuiPages(services, ui, root);
        try {
            Files.createDirectories(pages.folder);
            pages.writeTheme();
        } catch (IOException e) {
            services.plugin.getLogger().log(Level.WARNING, "Could not write menu pages into " + pages.folder
                    + "; menus stay dialogs", e);
            return null;
        }
        if (!mcgui.getConfig().getBoolean("live-reload", true)) {
            services.plugin.getLogger().warning("MC GUI's live-reload is off: menu pages will not change while open. "
                    + "Set live-reload: true in plugins/MCGUI/config.yml.");
        }
        services.plugin.getServer().getPluginManager().registerEvents(pages, services.plugin);
        services.plugin.getLogger().info("Menus are drawn as MC GUI pages in " + pages.folder);
        return pages;
    }

    /** The theme ships with the plugin and is replaced on every start; custom.css beside it is the server's own. */
    private void writeTheme() throws IOException {
        try (InputStream in = services.plugin.getResource("mcgui/theme.css")) {
            if (in == null) {
                throw new IOException("theme.css is missing from the plugin jar");
            }
            write(folder.resolve("theme.css"), new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static String pageName(Player player) {
        return FOLDER + "/" + player.getUniqueId();
    }

    private boolean ours(Player player) {
        return pageName(player).equals(MCGUI.page(player));
    }

    @Override
    public boolean show(Player player, Screen screen) {
        // Bedrock players (Floodgate ids) cannot load MC GUI's pack.
        if (player.getUniqueId().getMostSignificantBits() == 0) {
            return false;
        }
        List<Button> targets = new ArrayList<>();
        int render = ++renders;
        String html = markup.page(screen, targets, render, Files.isRegularFile(folder.resolve("custom.css")));
        Path file = folder.resolve(player.getUniqueId() + ".html");
        try {
            write(file, html);
        } catch (IOException e) {
            services.plugin.getLogger().log(Level.WARNING, "Could not write " + file, e);
            return false;
        }
        views.put(player.getUniqueId(), new View(screen, targets, render));
        player.closeDialog();
        boolean open = ours(player);
        // MC GUI checks page files once a second; asking now shows the new screen at once.
        Bukkit.getScheduler().runTaskAsynchronously(services.plugin, () -> {
            reloadNow();
            if (!open) {
                Bukkit.getScheduler().runTask(services.plugin, () -> openPage(player, render));
            }
        });
        return true;
    }

    private void openPage(Player player, int render) {
        View view = views.get(player.getUniqueId());
        if (!player.isOnline() || view == null || view.render() != render || ours(player)) {
            return;
        }
        boolean opened;
        try {
            opened = MCGUI.open(player, pageName(player));
        } catch (RuntimeException e) {
            // No room for a view where they stand, and the like.
            opened = false;
        }
        if (!opened) {
            views.remove(player.getUniqueId());
            ui.dialog(player, view.screen());
        }
    }

    @Override
    public boolean close(Player player) {
        views.remove(player.getUniqueId());
        if (ours(player)) {
            MCGUI.close(player);
            return true;
        }
        return false;
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(PageClickEvent event) {
        Player player = event.getPlayer();
        if (event.getScreen() != null || !pageName(player).equals(event.getPage())
                || !"countries".equals(event.getEvent())) {
            return;
        }
        event.setCancelled(true);
        View view = views.get(player.getUniqueId());
        if (view == null || !String.valueOf(view.render()).equals(event.getAttribute("data-r"))) {
            return; // a click on a picture of an older screen
        }
        String id = event.getAttribute("data-id");
        if (PageMarkup.TYPE.equals(id)) {
            ui.typing(player, view.screen());
            return;
        }
        Button button;
        if (PageMarkup.EXIT.equals(id)) {
            button = view.screen().exit();
        } else {
            try {
                int index = Integer.parseInt(id);
                button = index >= 0 && index < view.targets().size() ? view.targets().get(index) : null;
            } catch (NumberFormatException e) {
                button = null;
            }
        }
        if (button != null && button.readsInput() && !view.screen().inputs().isEmpty()) {
            // A page has no typing: a button that reads the fields opens them in a dialog.
            ui.typing(player, view.screen());
        } else if (button != null) {
            Map<String, String> initial = new HashMap<>();
            for (Input input : view.screen().inputs()) {
                initial.put(input.key(), input.initial());
            }
            ui.run(player, button, initial::get);
        }
    }

    @EventHandler
    public void onClose(PageCloseEvent event) {
        Player player = event.getPlayer();
        if (pageName(player).equals(event.getPage())) {
            views.remove(player.getUniqueId());
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        views.remove(event.getPlayer().getUniqueId());
    }

    // ---- files ----

    /** Writes the file whole, and always gives it a new time so MC GUI sees the change. */
    private static void write(Path file, String content) throws IOException {
        long before = Files.isRegularFile(file) ? Files.getLastModifiedTime(file).toMillis() : 0;
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, content, StandardCharsets.UTF_8);
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        }
        Files.setLastModifiedTime(file, FileTime.fromMillis(Math.max(System.currentTimeMillis(), before + 1)));
    }

    /**
     * Asks MC GUI to look at its page files now rather than at its next once-a-second check. MC GUI has
     * no API for this, so it is reached by reflection; when that fails, its own check still comes.
     */
    private void reloadNow() {
        if (reloadBroken) {
            return;
        }
        try {
            if (instanceField == null) {
                instanceField = MCGUI.class.getDeclaredField("instance");
                instanceField.setAccessible(true);
            }
            Object plugin = instanceField.get(null);
            if (plugin == null) {
                return;
            }
            if (pagesMethod == null) {
                pagesMethod = plugin.getClass().getDeclaredMethod("pages");
                pagesMethod.setAccessible(true);
            }
            Object store = pagesMethod.invoke(plugin);
            store.getClass().getMethod("checkForChanges").invoke(store);
        } catch (ReflectiveOperationException | RuntimeException e) {
            reloadBroken = true;
            services.plugin.getLogger().info("MC GUI pages will update on its own once-a-second check ("
                    + e.getClass().getSimpleName() + ")");
        }
    }
}
