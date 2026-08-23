package com.ucucraft.countries.command.sub;

import java.util.List;

import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.NameArgs;
import com.ucucraft.countries.command.SubCommand;
import com.ucucraft.countries.manager.DiplomacyManager.Kind;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.model.War;
import com.ucucraft.countries.model.WarStatus;

public final class PeaceSub implements SubCommand {

    private final Services services;

    public PeaceSub(Services services) {
        this.services = services;
    }

    @Override
    public String name() {
        return "peace";
    }

    @Override
    public void execute(Player player, String[] args) {
        if (args.length < 1) {
            services.messages.send(player, "usage-peace");
            return;
        }
        if (Diplo.denied(services, player, "war.peace")) {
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
        if (target.getId().equals(own.getId())) {
            services.messages.send(player, "diplo-self");
            return;
        }
        if (!own.isAtWar(target.getId())) {
            services.messages.send(player, "peace-not-at-war", "country", target.getName());
            return;
        }
        // The other side already offered peace -> both agree, war ends.
        if (services.diplomacy.has(own.getId(), Kind.PEACE, target.getId())) {
            services.diplomacy.take(own.getId(), Kind.PEACE, target.getId());
            services.diplomacy.take(target.getId(), Kind.PEACE, own.getId());
            War war = services.wars.activeWar(own.getId(), target.getId());
            if (war != null) {
                services.wars.endWar(war, WarStatus.ENDED_PEACE, null);
            }
            if (services.config.announce("peace")) {
                services.messages.broadcast("announce-peace", "a", own.getName(), "b", target.getName());
            } else {
                services.messages.send(player, "peace-made", "country", target.getName());
            }
            return;
        }
        if (services.diplomacy.has(target.getId(), Kind.PEACE, own.getId())) {
            services.messages.send(player, "peace-already", "country", target.getName());
            return;
        }
        services.diplomacy.offer(target.getId(), Kind.PEACE, own.getId(), own.getName());
        services.messages.send(player, "peace-offered", "country", target.getName(),
                "seconds", String.valueOf(services.config.diplomacyDurationSeconds()));
        Diplo.notifyLeader(services, target, "peace-received", "country", own.getName());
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
