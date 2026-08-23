package com.ucucraft.countries.era;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;

import com.ucucraft.countries.config.Messages;
import com.ucucraft.countries.era.requirement.AdminRequirement;
import com.ucucraft.countries.era.requirement.Requirement;
import com.ucucraft.countries.manager.CountryManager;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.path.PathManager;

public final class EraManager {

    private final EraRegistry registry;
    private final CountryManager countries;
    private final Messages lang;
    private PathManager paths;

    public EraManager(EraRegistry registry, CountryManager countries, Messages lang) {
        this.registry = registry;
        this.countries = countries;
        this.lang = lang;
    }

    /** Set once at startup; ascension then reports the path tier the new era unlocks. */
    public void setPaths(PathManager paths) {
        this.paths = paths;
    }

    public EraRegistry registry() {
        return registry;
    }

    public Era eraOf(Country country) {
        return registry.byIndex(country.getEraIndex());
    }

    public int indexOf(UUID playerId) {
        Country country = countries.getByPlayer(playerId);
        return country != null ? country.getEraIndex() : countrylessIndex();
    }

    public int indexOf(Player player) {
        return indexOf(player.getUniqueId());
    }

    /** Era a player without a country counts as (settings.no-country-era). */
    private int countrylessIndex() {
        if (registry.isEmpty()) {
            return 0;
        }
        String mode = registry.config().getString("settings.no-country-era", "first")
                .toLowerCase(Locale.ROOT);
        return switch (mode) {
            case "last" -> registry.size() - 1;
            case "average" -> averageIndex();
            default -> 0;
        };
    }

    private int averageIndex() {
        List<Country> all = countries.allSorted();
        if (all.isEmpty()) {
            return 0;
        }
        double sum = 0;
        for (Country country : all) {
            sum += country.getEraIndex();
        }
        return (int) Math.round(sum / all.size());
    }

    public Era eraOf(Player player) {
        return registry.byIndex(indexOf(player));
    }

    public Era nextEra(Country country) {
        int next = country.getEraIndex() + 1;
        return next < registry.size() ? registry.byIndex(next) : null;
    }

    public boolean isAllowed(Player player, Material material) {
        return indexOf(player) >= registry.requiredIndex(material);
    }

    public boolean canTame(Player player, EntityType type) {
        return indexOf(player) >= registry.tames().requiredIndex(type);
    }

    public boolean canBreed(Player player, EntityType type) {
        return indexOf(player) >= registry.breeds().requiredIndex(type);
    }

    public boolean canTrade(Player player, EntityType type) {
        return indexOf(player) >= registry.trades().requiredIndex(type);
    }

    /** Era that gates the entity interaction, for the "locked until" notice. */
    public Era eraGating(EraGate<EntityType> gate, EntityType type) {
        return registry.byIndex(gate.requiredIndex(type));
    }

    /** Multiplier the player's era applies to the axis; 1.00 is vanilla. */
    public double debuff(UUID playerId, String axis) {
        if (!debuffsEnabled()) {
            return 1.0;
        }
        Era era = registry.byIndex(indexOf(playerId));
        return era != null ? era.getDebuffs().of(axis) : 1.0;
    }

    public double debuff(Player player, String axis) {
        return debuff(player.getUniqueId(), axis);
    }

    /** Skill classes unlocked up to the era index, accumulated over every era reached. */
    public Set<String> unlockedClasses(int eraIndex) {
        Set<String> unlocked = new LinkedHashSet<>();
        for (Era era : registry.all()) {
            if (era.getIndex() > eraIndex) {
                break;
            }
            unlocked.addAll(era.getClasses().unlocks());
        }
        return unlocked;
    }

    public Set<String> unlockedClasses(Country country) {
        return unlockedClasses(country.getEraIndex());
    }

    /** Cap of the era, or of the last era before it that defined one; -1 when none does. */
    public int classLevelCap(int eraIndex) {
        int cap = -1;
        for (Era era : registry.all()) {
            if (era.getIndex() > eraIndex) {
                break;
            }
            if (era.getClasses().maxLevel() >= 0) {
                cap = era.getClasses().maxLevel();
            }
        }
        return cap;
    }

    public int classLevelCap(Country country) {
        return classLevelCap(country.getEraIndex());
    }

    /** Earliest era that allows land claims, for the "not yet" notice. */
    public Era firstClaimingEra() {
        for (Era era : registry.all()) {
            if (era.allowsClaiming()) {
                return era;
            }
        }
        return null;
    }

    public boolean autoAdvance() {
        return registry.config().getBoolean("settings.auto-advance", true);
    }

    public boolean broadcastEnabled() {
        return registry.config().getBoolean("settings.broadcast", true);
    }

    public boolean gateEnabled(String what) {
        return registry.config().getBoolean("settings.gate." + what, true);
    }

    public long gateCooldownMs() {
        return registry.config().getLong("settings.gate.message-cooldown-ms", 2000);
    }

    public boolean debuffsEnabled() {
        return registry.config().getBoolean("settings.debuffs.enabled", true);
    }

    public long debuffRefreshTicks() {
        return Math.max(1L, registry.config().getLong("settings.debuffs.refresh-ticks", 40));
    }

    public int bowCooldownTicks() {
        return registry.config().getInt("settings.debuffs.bow-cooldown-ticks", 20);
    }

    public int hoeCooldownTicks() {
        return registry.config().getInt("settings.debuffs.hoe-cooldown-ticks", 10);
    }

    public boolean debuffNotify() {
        return registry.config().getBoolean("settings.debuffs.notify", true);
    }

    /** Era index a freshly created country starts at. */
    public int startingIndex() {
        if (registry.isEmpty()) {
            return 0;
        }
        String mode = registry.config().getString("settings.starting-era.mode", "relative");
        if ("fixed".equalsIgnoreCase(mode)) {
            Era era = registry.byId(registry.config().getString("settings.starting-era.fixed", ""));
            return era != null ? era.getIndex() : 0;
        }
        if (!"relative".equalsIgnoreCase(mode)) {
            return 0;
        }
        if (countries.allSorted().isEmpty()) {
            return 0;
        }
        int offset = registry.config().getInt("settings.starting-era.offset", 3);
        int start = averageIndex() - offset;
        return Math.max(0, Math.min(start, registry.size() - 1));
    }

    public List<Requirement> unmet(Country country) {
        Era next = nextEra(country);
        List<Requirement> list = new ArrayList<>();
        if (next == null) {
            return list;
        }
        for (Requirement requirement : next.getRequirements()) {
            if (!requirement.isMet(country)) {
                list.add(requirement);
            }
        }
        return list;
    }

    public boolean isReady(Country country) {
        return nextEra(country) != null && unmet(country).isEmpty();
    }

    /** Advances when every requirement is met. Returns true when the country ascended. */
    public boolean tryAdvance(Country country) {
        Era next = nextEra(country);
        if (next == null || !unmet(country).isEmpty()) {
            return false;
        }
        for (Requirement requirement : next.getRequirements()) {
            requirement.consume(country);
            if (requirement instanceof AdminRequirement admin) {
                country.getCompletedCriteria().remove(admin.getId());
            }
        }
        country.setEraIndex(next.getIndex());
        country.setEraSince(System.currentTimeMillis());
        countries.save();
        if (broadcastEnabled()) {
            lang.broadcast("era-ascended-broadcast",
                    "country", country.getName(), "era", next.getDisplay());
        }
        if (paths != null) {
            paths.announceUnlock(country);
        }
        return true;
    }

    /** Re-checks ascension after a deposit or an admin approval. */
    public void checkAuto(Country country) {
        if (autoAdvance()) {
            tryAdvance(country);
        }
    }
}
