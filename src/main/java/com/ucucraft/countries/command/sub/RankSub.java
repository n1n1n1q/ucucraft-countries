package com.ucucraft.countries.command.sub;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.SubCommand;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.rank.Rank;
import com.ucucraft.countries.rank.RankPermission;

/** /country promote and /country demote: one rank step up or down the hierarchy. */
public final class RankSub implements SubCommand {

    private final Services services;
    private final boolean promote;

    public RankSub(Services services, boolean promote) {
        this.services = services;
        this.promote = promote;
    }

    @Override
    public String name() {
        return promote ? "promote" : "demote";
    }

    @Override
    public void execute(Player player, String[] args) {
        if (args.length < 1) {
            services.messages.send(player, promote ? "usage-promote" : "usage-demote");
            return;
        }
        Country country = services.countries.getByPlayer(player.getUniqueId());
        if (country == null) {
            services.messages.send(player, "not-in-country");
            return;
        }
        if (!services.ranks.can(country, player.getUniqueId(), RankPermission.PROMOTE)) {
            services.messages.send(player, "rank-no-permission");
            return;
        }
        UUID target = Names.member(country, args[0]);
        if (target == null) {
            services.messages.send(player, "rank-not-member", "player", args[0]);
            return;
        }
        if (!services.ranks.outranks(country, player.getUniqueId(), target)) {
            services.messages.send(player, "rank-not-below", "player", args[0]);
            return;
        }
        Rank next = promote
                ? services.ranks.promotionFor(country, player.getUniqueId(), target)
                : services.ranks.demotionFor(country, player.getUniqueId(), target);
        if (next == null) {
            services.messages.send(player, promote ? "rank-top" : "rank-bottom", "player", args[0]);
            return;
        }
        if (next.index() == services.ranks.lowest().index()) {
            country.getRanks().remove(target);
        } else {
            country.getRanks().put(target, next.id());
        }
        services.countries.save();
        String name = Bukkit.getOfflinePlayer(target).getName();
        services.messages.send(player, promote ? "rank-promoted" : "rank-demoted",
                "player", name != null ? name : args[0], "rank", next.display());
        Player online = Bukkit.getPlayer(target);
        if (online != null) {
            services.messages.send(online, promote ? "rank-promoted-you" : "rank-demoted-you", "rank", next.display());
        }
    }

    @Override
    public List<String> complete(Player player, String[] args) {
        Country country = services.countries.getByPlayer(player.getUniqueId());
        if (args.length != 1 || country == null) {
            return List.of();
        }
        List<String> names = new ArrayList<>();
        for (UUID member : country.getMembers()) {
            String name = Bukkit.getOfflinePlayer(member).getName();
            if (name != null && services.ranks.outranks(country, player.getUniqueId(), member)
                    && name.toLowerCase().startsWith(args[0].toLowerCase())) {
                names.add(name);
            }
        }
        return names;
    }
}
