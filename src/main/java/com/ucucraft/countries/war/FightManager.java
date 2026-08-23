package com.ucucraft.countries.war;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

import com.ucucraft.countries.config.PluginConfig;
import com.ucucraft.countries.model.Country;

/** Timed skirmish windows opened on top of an active war. Runtime state only, no persistence. */
public final class FightManager {

    public enum StartResult { OK, NOT_AT_WAR, ALREADY_ACTIVE, COOLDOWN }

    private final PluginConfig config;
    private final WarManager wars;
    private final Map<String, Fight> active = new HashMap<>();
    private final Map<String, Long> cooldowns = new HashMap<>();

    public FightManager(PluginConfig config, WarManager wars) {
        this.config = config;
        this.wars = wars;
    }

    private static String pairKey(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? a + ":" + b : b + ":" + a;
    }

    public Fight activeFight(UUID a, UUID b) {
        return active.get(pairKey(a, b));
    }

    public StartResult start(Country initiator, Country target) {
        if (!wars.isAtWar(initiator.getId(), target.getId())) {
            return StartResult.NOT_AT_WAR;
        }
        String key = pairKey(initiator.getId(), target.getId());
        if (active.containsKey(key)) {
            return StartResult.ALREADY_ACTIVE;
        }
        if (cooldownRemaining(initiator.getId(), target.getId()) > 0) {
            return StartResult.COOLDOWN;
        }
        long now = System.currentTimeMillis();
        active.put(key, new Fight(initiator.getId(), target.getId(), now,
                now + config.warFightDurationSeconds() * 1000L));
        return StartResult.OK;
    }

    public long cooldownRemaining(UUID a, UUID b) {
        Long last = cooldowns.get(pairKey(a, b));
        if (last == null) {
            return 0;
        }
        long elapsed = (System.currentTimeMillis() - last) / 1000L;
        return Math.max(0, config.warFightCooldownSeconds() - elapsed);
    }

    /** Expires fights past their end time. Called from a repeating task. */
    public void tick() {
        long now = System.currentTimeMillis();
        Iterator<Map.Entry<String, Fight>> it = active.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Fight> entry = it.next();
            if (now >= entry.getValue().endsAt()) {
                cooldowns.put(entry.getKey(), now);
                it.remove();
            }
        }
    }
}
