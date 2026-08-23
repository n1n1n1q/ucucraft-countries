package com.ucucraft.countries.war;

import java.util.UUID;

import com.ucucraft.countries.config.PluginConfig;

/** Resolves the war/fight permission override between two countries for a given claim-protection flag. */
public final class WarPermissionGate {

    private final PluginConfig config;
    private final WarManager wars;
    private final FightManager fights;

    public WarPermissionGate(PluginConfig config, WarManager wars, FightManager fights) {
        this.config = config;
        this.wars = wars;
        this.fights = fights;
    }

    /** Null when no war/fight override applies between the two countries; otherwise the override value. */
    public Boolean permission(UUID a, UUID b, String flag) {
        if (a == null || b == null || a.equals(b)) {
            return null;
        }
        if (fights.activeFight(a, b) != null) {
            return config.warFightPermission(flag);
        }
        if (wars.isAtWar(a, b)) {
            return config.warAtWarPermission(flag);
        }
        return null;
    }
}
