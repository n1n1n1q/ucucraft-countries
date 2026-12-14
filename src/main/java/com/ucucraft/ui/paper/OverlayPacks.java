package com.ucucraft.ui.paper;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.Plugin;

import com.ucucraft.ui.pack.OverlayPack;
import com.ucucraft.ui.pack.PackServer;
import com.ucucraft.ui.session.Overlay;

import net.kyori.adventure.resource.ResourcePackInfo;
import net.kyori.adventure.resource.ResourcePackRequest;
import net.kyori.adventure.text.Component;

/**
 * Offers the overlay pack to every player who joins, alongside whatever packs other plugins send,
 * and remembers who loaded it. Menus are drawn on the screen for those players and in the world
 * for everyone else, so declining the pack or failing to download it only changes how menus look.
 */
final class OverlayPacks implements Listener {

    static final UUID PACK_ID = UUID.nameUUIDFromBytes("ucucraft-countries:ui-overlay".getBytes(StandardCharsets.UTF_8));

    private final Plugin plugin;
    private final OverlaySettings settings;
    private final Overlay overlay;
    private final OverlayPack pack;
    private final Map<UUID, PlayerResourcePackStatusEvent.Status> status = new ConcurrentHashMap<>();
    private PackServer server;

    private final PaperUi ui;

    OverlayPacks(PaperUi ui, Plugin plugin, OverlaySettings settings, Overlay overlay) {
        this.ui = ui;
        this.plugin = plugin;
        this.settings = settings;
        this.overlay = overlay;
        this.pack = OverlayPack.build(overlay);
        if (!settings.enabled()) {
            return;
        }
        if (settings.url().isBlank()) {
            try {
                server = new PackServer(settings.bind(), settings.port(), () -> pack, plugin.getLogger());
                plugin.getLogger().info("Serving the menu overlay pack on port " + server.port() + ".");
            } catch (IOException e) {
                plugin.getLogger().log(Level.WARNING, "Could not serve the menu overlay pack on port " + settings.port()
                        + "; menus stay in the world. Set overlay.pack.url or another port in ui.yml.", e);
            }
        }
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        for (Player player : plugin.getServer().getOnlinePlayers()) {
            send(player);
        }
    }

    Overlay overlay() {
        return overlay;
    }

    OverlayPack pack() {
        return pack;
    }

    OverlaySettings settings() {
        return settings;
    }

    /** Whether the pack is offered at all: enabled, with somewhere to download it from. */
    boolean offered() {
        return settings.enabled() && (!settings.url().isBlank() || server != null);
    }

    PackServer server() {
        return server;
    }

    /** Whether this player's client has the overlay pack loaded right now. */
    boolean ready(Player player) {
        return offered() && status.get(player.getUniqueId()) == PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED;
    }

    PlayerResourcePackStatusEvent.Status status(Player player) {
        return status.get(player.getUniqueId());
    }

    /** Where this player downloads the pack, or null when there is no address to give. */
    String url(Player player) {
        String base;
        if (!settings.url().isBlank()) {
            base = settings.url();
        } else if (server != null) {
            String host = settings.host();
            if (host.isBlank()) {
                InetSocketAddress joined = player.getVirtualHost();
                host = joined == null ? "" : joined.getHostString();
            }
            if (host.isBlank()) {
                host = plugin.getServer().getIp();
            }
            if (host == null || host.isBlank()) {
                return null;
            }
            if (host.indexOf(':') >= 0 && !host.startsWith("[")) {
                host = "[" + host + "]";
            }
            base = "http://" + host + ":" + server.port() + PackServer.PATH;
        } else {
            return null;
        }
        return base + (base.contains("?") ? "&" : "?") + "v=" + pack.sha1();
    }

    void send(Player player) {
        if (!offered()) {
            return;
        }
        String url = url(player);
        if (url == null) {
            plugin.getLogger().warning("No address to offer the menu overlay pack to " + player.getName()
                    + " from; set overlay.pack.host in ui.yml.");
            return;
        }
        try {
            ResourcePackInfo info = ResourcePackInfo.resourcePackInfo(PACK_ID, URI.create(url), pack.sha1());
            ResourcePackRequest.Builder request = ResourcePackRequest.resourcePackRequest()
                    .packs(info).required(false).replace(false);
            if (!settings.prompt().isBlank()) {
                request.prompt(Component.text(settings.prompt()));
            }
            player.sendResourcePacks(request.build());
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Bad menu overlay pack address " + url + ": " + e.getMessage());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        status.remove(event.getPlayer().getUniqueId());
        send(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onStatus(PlayerResourcePackStatusEvent event) {
        if (PACK_ID.equals(event.getID())) {
            status.put(event.getPlayer().getUniqueId(), event.getStatus());
            ui.packChanged(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        status.remove(event.getPlayer().getUniqueId());
    }

    void close() {
        if (server != null) {
            server.close();
            server = null;
        }
    }
}
