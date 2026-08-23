package com.ucucraft.countries.gui.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.sub.Claims;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.manager.DiplomacyManager.Kind;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.path.Path;
import com.ucucraft.countries.path.PathTier;
import com.ucucraft.countries.path.buff.AbilityBuff;

/** Values several screens put into item names and lore. */
public final class Texts {

    public record PendingOffer(Country from, Kind kind) {
    }

    private Texts() {
    }

    public static String none(Services services) {
        return services.messages.text("none");
    }

    public static String era(Services services, Country country) {
        Era era = services.eras.registry().isEmpty() ? null : services.eras.eraOf(country);
        return era != null ? era.getDisplay() : none(services);
    }

    public static String nextEra(Services services, Country country) {
        Era next = services.eras.registry().isEmpty() ? null : services.eras.nextEra(country);
        return next != null ? next.getDisplay() : none(services);
    }

    public static String path(Services services, Country country) {
        Path path = services.paths.enabled() ? services.paths.pathOf(country) : null;
        return path != null ? path.getDisplay() : none(services);
    }

    public static int tierCount(Services services, Country country) {
        Path path = services.paths.pathOf(country);
        return path == null ? 0 : path.getTiers().size();
    }

    public static String nextTier(Services services, Country country) {
        PathTier tier = services.paths.registry().next(country);
        return tier != null ? tier.getDisplay() : none(services);
    }

    public static String limit(Services services, Country country) {
        return Claims.limitText(services, services.claims.limit(country));
    }

    public static String chunks(Services services, Country country) {
        return String.valueOf(services.claims.count(country.getId()));
    }

    public static int onlineMembers(Country country) {
        int online = 0;
        for (UUID member : country.getMembers()) {
            if (Bukkit.getOfflinePlayer(member).isOnline()) {
                online++;
            }
        }
        return online;
    }

    public static int requirementsMet(Services services, Country country) {
        Era next = services.eras.nextEra(country);
        if (next == null) {
            return 0;
        }
        return next.getRequirements().size() - services.eras.unmet(country).size();
    }

    public static int requirementsTotal(Services services, Country country) {
        Era next = services.eras.nextEra(country);
        return next == null ? 0 : next.getRequirements().size();
    }

    public static int abilitiesReady(Services services, Country country) {
        int ready = 0;
        for (AbilityBuff ability : services.paths.abilities(country)) {
            if (services.paths.cooldownLeft(country, ability) <= 0) {
                ready++;
            }
        }
        return ready;
    }

    public static List<PendingOffer> offers(Services services, Country country) {
        List<PendingOffer> offers = new ArrayList<>();
        for (Country other : services.countries.allSorted()) {
            if (other.getId().equals(country.getId())) {
                continue;
            }
            if (services.diplomacy.has(country.getId(), Kind.ALLY, other.getId())) {
                offers.add(new PendingOffer(other, Kind.ALLY));
            }
            if (services.diplomacy.has(country.getId(), Kind.PEACE, other.getId())) {
                offers.add(new PendingOffer(other, Kind.PEACE));
            }
        }
        return offers;
    }

    /** Language key describing how the two countries stand to each other. */
    public static String relationKey(Country own, Country other) {
        if (own == null || own.getId().equals(other.getId())) {
            return own == null ? "diplo-relation-neutral" : "diplo-relation-self";
        }
        if (own.isAllied(other.getId())) {
            return "diplo-relation-ally";
        }
        return own.isAtWar(other.getId()) ? "diplo-relation-war" : "diplo-relation-neutral";
    }

    public static String time(long seconds) {
        if (seconds >= 3600) {
            return (seconds / 3600) + "h " + ((seconds % 3600) / 60) + "m";
        }
        if (seconds >= 60) {
            return (seconds / 60) + "m " + (seconds % 60) + "s";
        }
        return seconds + "s";
    }

    public static String pretty(Material material) {
        return pretty(material.name());
    }

    public static String pretty(String enumName) {
        return enumName.toLowerCase().replace('_', ' ');
    }
}
