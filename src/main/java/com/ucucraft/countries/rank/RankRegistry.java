package com.ucucraft.countries.rank;

import com.ucucraft.countries.config.ConfigText;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import com.ucucraft.countries.config.Sections;
import com.ucucraft.countries.model.Country;

/** Ranks from config.yml, ordered from the leader down to the rank new members join at. */
public final class RankRegistry {

    private final List<Rank> ranks = new ArrayList<>();

    public void load(FileConfiguration config, Logger logger) {
        ranks.clear();
        for (Map<?, ?> entry : config.getMapList("ranks")) {
            ConfigurationSection section = Sections.of(entry);
            String id = section.getString("id");
            if (id == null || id.isBlank() || byId(id) != null) {
                logger.warning("Skipping a rank without a unique id in config.yml");
                continue;
            }
            Set<RankPermission> permissions = EnumSet.noneOf(RankPermission.class);
            for (String raw : section.getStringList("permissions")) {
                RankPermission permission = RankPermission.parse(raw);
                if (permission == null) {
                    logger.warning("Unknown permission '" + raw + "' on rank " + id);
                } else {
                    permissions.add(permission);
                }
            }
            if (ranks.isEmpty()) {
                permissions = EnumSet.allOf(RankPermission.class);
            }
            ranks.add(new Rank(id.toLowerCase(), ranks.size(), ConfigText.display("rank." + id.toLowerCase(), section.getString("display", id)), Set.copyOf(permissions)));
        }
        if (ranks.size() < 2) {
            logger.warning("config.yml needs at least two ranks; using leader and member");
            ranks.clear();
            ranks.add(new Rank("leader", 0, "<gold>Leader</gold>", Set.copyOf(EnumSet.allOf(RankPermission.class))));
            ranks.add(new Rank("member", 1, "<gray>Member</gray>", Set.of()));
        }
    }

    public List<Rank> all() {
        return ranks;
    }

    public Rank top() {
        return ranks.getFirst();
    }

    /** The rank new members join at. */
    public Rank lowest() {
        return ranks.getLast();
    }

    public Rank byId(String id) {
        if (id == null) {
            return null;
        }
        for (Rank rank : ranks) {
            if (rank.id().equalsIgnoreCase(id)) {
                return rank;
            }
        }
        return null;
    }

    public Rank byIndex(int index) {
        return index >= 0 && index < ranks.size() ? ranks.get(index) : null;
    }

    public Rank of(Country country, UUID member) {
        if (country.isLeader(member)) {
            return top();
        }
        Rank rank = byId(country.getRanks().get(member));
        return rank == null || rank.index() == 0 ? lowest() : rank;
    }

    public boolean can(Country country, UUID member, RankPermission permission) {
        if (!country.isMember(member)) {
            return false;
        }
        if (country.isLeader(member) || of(country, member).has(permission)) {
            return true;
        }
        return permission == RankPermission.WITHDRAW && country.getTrusted().contains(member);
    }

    /** True when actor sits strictly above target, so kick and promote may reach them. */
    public boolean outranks(Country country, UUID actor, UUID target) {
        return of(country, actor).index() < of(country, target).index();
    }

    /** Highest rank the actor may hand out: the one below their own, or below the leader. */
    public int highestGrantable(Country country, UUID actor) {
        return Math.max(1, of(country, actor).index() + 1);
    }

    /** Next rank up the actor may grant, or null when promotion is not possible. */
    public Rank promotionFor(Country country, UUID actor, UUID target) {
        if (!can(country, actor, RankPermission.PROMOTE) || !outranks(country, actor, target)) {
            return null;
        }
        Rank next = byIndex(of(country, target).index() - 1);
        return next != null && next.index() >= highestGrantable(country, actor) ? next : null;
    }

    /** Next rank down, or null when demotion is not possible. */
    public Rank demotionFor(Country country, UUID actor, UUID target) {
        if (!can(country, actor, RankPermission.PROMOTE) || !outranks(country, actor, target)) {
            return null;
        }
        return byIndex(of(country, target).index() + 1);
    }
}
