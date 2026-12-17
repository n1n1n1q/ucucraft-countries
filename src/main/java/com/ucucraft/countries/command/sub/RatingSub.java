package com.ucucraft.countries.command.sub;

import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.SubCommand;
import com.ucucraft.countries.model.Country;

/** /country rating [player]: a player's social rating and their country's. */
public final class RatingSub implements SubCommand {

    private final Services services;

    public RatingSub(Services services) {
        this.services = services;
    }

    @Override
    public String name() {
        return "rating";
    }

    @Override
    public void execute(Player player, String[] args) {
        if (!services.ratings.enabled()) {
            services.messages.send(player, "rating-disabled");
            return;
        }
        OfflinePlayer target = player;
        if (args.length >= 1) {
            target = Bukkit.getOfflinePlayerIfCached(args[0]);
            if (target == null) {
                services.messages.send(player, "player-not-found", "player", args[0]);
                return;
            }
        }
        var ratings = services.ratings;
        String name = target.getName() != null ? target.getName() : args[0];
        services.messages.sendRaw(player, "rating-player", "player", name,
                "rating", String.valueOf(Math.round(ratings.get(target.getUniqueId()))),
                "max", String.valueOf(Math.round(ratings.settings().max())),
                "tier", ratings.tier(target.getUniqueId()).display());
        Country country = services.countries.getByPlayer(target.getUniqueId());
        if (country != null) {
            services.messages.sendRaw(player, "rating-country", "country", country.getName(),
                    "rating", String.valueOf(Math.round(ratings.country(country))),
                    "tier", ratings.countryTier(country).display());
        }
    }

    @Override
    public List<String> complete(Player player, String[] args) {
        if (args.length != 1) {
            return List.of();
        }
        return Bukkit.getOnlinePlayers().stream().map(Player::getName)
                .filter(n -> n.toLowerCase().startsWith(args[0].toLowerCase())).toList();
    }
}
