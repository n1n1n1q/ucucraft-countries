package com.ucucraft.countries.gui;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import com.ucucraft.countries.Services;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;

/** Asks for free text in chat, then reopens the menu the player came from. */
public final class TextInput implements Listener {

    private record Request(Consumer<String> handler, Menu reopen, long expiresAt) {
    }

    private final Services services;
    private final Map<UUID, Request> pending = new ConcurrentHashMap<>();

    public TextInput(Services services) {
        this.services = services;
    }

    public void request(Player player, String promptKey, Menu reopen, Consumer<String> handler) {
        long expiresAt = System.currentTimeMillis() + services.guiConfig.inputTimeoutSeconds() * 1000L;
        pending.put(player.getUniqueId(), new Request(handler, reopen, expiresAt));
        Bukkit.getScheduler().runTask(services.plugin, () -> player.closeInventory());
        services.guiMessages.send(player, promptKey);
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        Player player = event.getPlayer();
        Request request = pending.remove(player.getUniqueId());
        if (request == null) {
            return;
        }
        event.setCancelled(true);
        String text = PlainTextComponentSerializer.plainText().serialize(event.message()).trim();
        Bukkit.getScheduler().runTask(services.plugin, () -> apply(player, request, text));
    }

    private void apply(Player player, Request request, String text) {
        if (System.currentTimeMillis() > request.expiresAt()) {
            services.guiMessages.send(player, "input-timeout");
        } else if (text.isEmpty() || text.equalsIgnoreCase("cancel")) {
            services.guiMessages.send(player, "input-cancelled");
        } else {
            request.handler().accept(text);
        }
        if (request.reopen() != null) {
            request.reopen().open();
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pending.remove(event.getPlayer().getUniqueId());
    }
}
