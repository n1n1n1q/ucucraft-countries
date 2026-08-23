package com.ucucraft.countries.era.debuff;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import com.ucucraft.countries.config.Messages;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.era.EraManager;

/** Tells a player once per session and axis that the gradient is holding them back. */
public final class EraDebuffNotifier implements Listener {

    private final EraManager eras;
    private final Messages lang;
    private final Map<UUID, Set<String>> seen = new HashMap<>();

    public EraDebuffNotifier(EraManager eras, Messages lang) {
        this.eras = eras;
        this.lang = lang;
    }

    public void notify(Player player, String axis, double multiplier) {
        if (!eras.debuffNotify() || multiplier == 1.0) {
            return;
        }
        if (!seen.computeIfAbsent(player.getUniqueId(), id -> new HashSet<>()).add(axis)) {
            return;
        }
        Era era = eras.eraOf(player);
        lang.send(player, "era-debuff-notice",
                "axis", lang.text("era-debuff-axis-" + axis),
                "percent", String.valueOf(Math.round(multiplier * 100)),
                "era", era != null ? era.getDisplay() : "?");
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        seen.remove(event.getPlayer().getUniqueId());
    }
}
