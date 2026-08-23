package com.ucucraft.countries.war;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.ucucraft.countries.config.Messages;
import com.ucucraft.countries.config.PluginConfig;
import com.ucucraft.countries.manager.CountryManager;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.model.War;
import com.ucucraft.countries.model.WarStatus;
import com.ucucraft.countries.storage.WarStorage;

/** War as a continuous state: active wars, their duration and how they end. */
public final class WarManager {

    private final PluginConfig config;
    private final CountryManager countries;
    private final WarStorage storage;
    private final WarEffectManager effects;
    private final Messages messages;
    private final Map<UUID, War> byId = new HashMap<>();
    private final Map<String, War> activeByPair = new HashMap<>();
    private final Map<String, Long> declareCooldowns = new HashMap<>();

    public WarManager(PluginConfig config, CountryManager countries, WarStorage storage, WarEffectManager effects,
                      Messages messages) {
        this.config = config;
        this.countries = countries;
        this.storage = storage;
        this.effects = effects;
        this.messages = messages;
    }

    private static String pairKey(UUID a, UUID b) {
        return a.compareTo(b) < 0 ? a + ":" + b : b + ":" + a;
    }

    public void load() {
        byId.clear();
        activeByPair.clear();
        declareCooldowns.clear();
        for (War war : storage.loadAll()) {
            byId.put(war.getId(), war);
            if (war.isActive()) {
                activeByPair.put(pairKey(war.getCountryA(), war.getCountryB()), war);
            } else if (war.getEndedAt() != null) {
                declareCooldowns.merge(pairKey(war.getCountryA(), war.getCountryB()), war.getEndedAt(), Math::max);
            }
        }
    }

    public void save() {
        storage.saveAll(byId.values());
    }

    public boolean isAtWar(UUID a, UUID b) {
        return activeByPair.containsKey(pairKey(a, b));
    }

    public War activeWar(UUID a, UUID b) {
        return activeByPair.get(pairKey(a, b));
    }

    public List<War> warsFor(UUID countryId) {
        List<War> result = new ArrayList<>();
        for (War war : activeByPair.values()) {
            if (war.involves(countryId)) {
                result.add(war);
            }
        }
        return result;
    }

    public War declareWar(Country declarer, Country target) {
        War war = new War(UUID.randomUUID(), declarer.getId(), target.getId(), declarer.getId(),
                System.currentTimeMillis(), WarStatus.ACTIVE, null, null);
        byId.put(war.getId(), war);
        activeByPair.put(pairKey(declarer.getId(), target.getId()), war);
        declarer.getWars().add(target.getId());
        target.getWars().add(declarer.getId());
        countries.save();
        save();
        return war;
    }

    public void endWar(War war, WarStatus status, UUID winner) {
        long now = System.currentTimeMillis();
        war.end(status, now, winner);
        activeByPair.remove(pairKey(war.getCountryA(), war.getCountryB()));
        declareCooldowns.put(pairKey(war.getCountryA(), war.getCountryB()), now);
        Country a = countries.getById(war.getCountryA());
        Country b = countries.getById(war.getCountryB());
        if (a != null) {
            a.getWars().remove(war.getCountryB());
        }
        if (b != null) {
            b.getWars().remove(war.getCountryA());
        }
        countries.save();
        save();
        if (winner != null) {
            effects.apply(a, b, winner);
        }
    }

    public void surrender(Country surrendering, War war) {
        UUID winner = war.other(surrendering.getId());
        endWar(war, WarStatus.ENDED_SURRENDER, winner);
    }

    /** Ends any war that has run past the configured max duration. Called from a repeating task. */
    public void checkExpirations() {
        long max = config.warMaxDurationSeconds();
        if (max <= 0) {
            return;
        }
        long now = System.currentTimeMillis();
        for (War war : new ArrayList<>(activeByPair.values())) {
            if (now - war.getStartedAt() < max * 1000L) {
                continue;
            }
            UUID winner = switch (config.warTimeoutOutcome()) {
                case "ATTACKER_WIN" -> war.getDeclaredBy();
                case "DEFENDER_WIN" -> war.other(war.getDeclaredBy());
                default -> null;
            };
            Country a = countries.getById(war.getCountryA());
            Country b = countries.getById(war.getCountryB());
            endWar(war, WarStatus.ENDED_TIMEOUT, winner);
            if (a != null && b != null) {
                messages.broadcast("announce-war-timeout", "a", a.getName(), "b", b.getName());
            }
        }
    }

    /** Seconds left before these two countries may declare war on each other again; 0 when ready. */
    public long declareCooldownRemaining(UUID a, UUID b) {
        Long last = declareCooldowns.get(pairKey(a, b));
        if (last == null) {
            return 0;
        }
        long elapsed = (System.currentTimeMillis() - last) / 1000L;
        return Math.max(0, config.warDeclareCooldownSeconds() - elapsed);
    }
}
