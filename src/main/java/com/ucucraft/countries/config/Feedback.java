package com.ucucraft.countries.config;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.Component;

/**
 * Collects the plugin messages a player would get while a menu action runs, so the menu can
 * show them instead of chat. Everything runs on the main thread, so a plain map is enough.
 */
public final class Feedback {

    private static final Map<UUID, List<Component>> ACTIVE = new HashMap<>();

    private Feedback() {
    }

    public static List<Component> capture(Player player, Runnable action) {
        List<Component> lines = new ArrayList<>();
        List<Component> outer = ACTIVE.put(player.getUniqueId(), lines);
        try {
            action.run();
        } finally {
            if (outer != null) {
                outer.addAll(lines);
                ACTIVE.put(player.getUniqueId(), outer);
            } else {
                ACTIVE.remove(player.getUniqueId());
            }
        }
        return lines;
    }

    /** Takes the message when the recipient is being captured; false means send it normally. */
    static boolean offer(CommandSender sender, Component message) {
        if (!(sender instanceof Player player)) {
            return false;
        }
        List<Component> lines = ACTIVE.get(player.getUniqueId());
        if (lines == null) {
            return false;
        }
        lines.add(message);
        return true;
    }

    /** Broadcasts still reach chat; captured players also see them in their menu. */
    static void echo(Component message) {
        for (List<Component> lines : ACTIVE.values()) {
            lines.add(message);
        }
    }
}
