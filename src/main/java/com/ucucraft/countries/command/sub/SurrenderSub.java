package com.ucucraft.countries.command.sub;

import java.util.List;

import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.NameArgs;
import com.ucucraft.countries.command.SubCommand;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.model.War;

public final class SurrenderSub implements SubCommand {

    private final Services services;

    public SurrenderSub(Services services) {
        this.services = services;
    }

    @Override
    public String name() {
        return "surrender";
    }

    @Override
    public void execute(Player player, String[] args) {
        if (args.length < 1) {
            services.messages.send(player, "usage-surrender");
            return;
        }
        if (Diplo.denied(services, player, "war.surrender")) {
            return;
        }
        Country own = Diplo.own(services, player, true);
        if (own == null) {
            return;
        }
        Country target = Diplo.target(services, player, Names.join(args, 0));
        if (target == null) {
            return;
        }
        War war = services.wars.activeWar(own.getId(), target.getId());
        if (war == null) {
            services.messages.send(player, "peace-not-at-war", "country", target.getName());
            return;
        }
        services.wars.surrender(own, war);
        if (services.config.announce("surrender")) {
            services.messages.broadcast("announce-surrender", "a", own.getName(), "b", target.getName());
        } else {
            services.messages.send(player, "surrendered", "country", target.getName());
        }
        Diplo.notifyLeader(services, target, "surrender-received", "country", own.getName());
    }

    @Override
    public List<String> complete(Player player, String[] args) {
        Country own = services.countries.getByPlayer(player.getUniqueId());
        if (own == null) {
            return List.of();
        }
        return NameArgs.completeName(Diplo.countryNames(services, own.getWars()), args, 0);
    }
}
