package com.ucucraft.countries.command.sub;

import java.util.List;

import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.NameArgs;
import com.ucucraft.countries.command.SubCommand;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.war.FightManager.StartResult;

public final class FightSub implements SubCommand {

    private final Services services;

    public FightSub(Services services) {
        this.services = services;
    }

    @Override
    public String name() {
        return "fight";
    }

    @Override
    public void execute(Player player, String[] args) {
        if (args.length < 1) {
            services.messages.send(player, "usage-fight");
            return;
        }
        if (Diplo.denied(services, player, "war.fight")) {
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
        int minOnline = services.config.warFightMinOnlinePlayers();
        if (services.paths.online(own).size() < minOnline) {
            services.messages.send(player, "fight-min-online", "players", String.valueOf(minOnline));
            return;
        }
        if (services.paths.online(target).size() < minOnline) {
            services.messages.send(player, "fight-target-min-online",
                    "country", target.getName(), "players", String.valueOf(minOnline));
            return;
        }
        StartResult result = services.fights.start(own, target);
        switch (result) {
            case NOT_AT_WAR -> services.messages.send(player, "peace-not-at-war", "country", target.getName());
            case ALREADY_ACTIVE -> services.messages.send(player, "fight-already", "country", target.getName());
            case COOLDOWN -> services.messages.send(player, "fight-cooldown",
                    "seconds", String.valueOf(services.fights.cooldownRemaining(own.getId(), target.getId())));
            case OK -> {
                long seconds = services.config.warFightDurationSeconds();
                if (services.config.announce("fight")) {
                    services.messages.broadcast("announce-fight", "a", own.getName(), "b", target.getName(),
                            "seconds", String.valueOf(seconds));
                } else {
                    services.messages.send(player, "fight-started", "country", target.getName(),
                            "seconds", String.valueOf(seconds));
                    Diplo.notifyLeader(services, target, "fight-started", "country", own.getName(),
                            "seconds", String.valueOf(seconds));
                }
            }
        }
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
