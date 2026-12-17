package com.ucucraft.countries.api;

import org.bukkit.entity.Player;

/**
 * Lets another plugin weaken the intrusion alert a player sets off on foreign land. Register an
 * implementation with the Bukkit {@code ServicesManager}; Countries asks every registered
 * provider and adds their delays. Any provider saying {@code silent} makes entry silent.
 */
public interface IntrusionStealth {

    /**
     * @param delaySeconds how long after entering the alert waits
     * @param silent       no alert on entry at all, only when the intruder breaks, places or opens something
     */
    record Stealth(int delaySeconds, boolean silent) {
        public static final Stealth NONE = new Stealth(0, false);
    }

    Stealth stealth(Player intruder);
}
