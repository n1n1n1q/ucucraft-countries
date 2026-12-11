package com.ucucraft.countries.api;

import org.bukkit.entity.Player;

/** Country era policy for player-operated BlockShips. Look up this service at the point of use. */
@FunctionalInterface
public interface ShipEraAccess {
    boolean mayUse(Player player, String vesselOrItemId);
}
