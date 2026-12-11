package com.ucucraft.countries.command.sub;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.SubCommand;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.rank.RankPermission;

public final class KickSub implements SubCommand {

    private final Services services;

    public KickSub(Services services) {
        this.services = services;
    }

    @Override
    public String name() {
        return "kick";
    }

    @Override
    public void execute(Player player, String[] args) {
        if (args.length < 1) {
            services.messages.send(player, "usage-kick");
            return;
        }
        Country country = services.countries.getByPlayer(player.getUniqueId());
        if (country == null) {
            services.messages.send(player, "not-in-country");
            return;
        }
        if (!services.ranks.can(country, player.getUniqueId(), RankPermission.KICK)) {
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
        String name = Bukkit.getOfflinePlayer(target).getName();
        services.countries.removeMember(country, target);
        services.messages.send(player, "kicked", "player", name != null ? name : args[0]);
        Player online = Bukkit.getPlayer(target);
        if (online != null) {
            services.messages.send(online, "kicked-you", "country", country.getName());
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
