package com.ucucraft.countries.command.sub;

import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.SubCommand;

public final class MenuSub implements SubCommand {

    private final Services services;

    public MenuSub(Services services) {
        this.services = services;
    }

    @Override
    public String name() {
        return "menu";
    }

    @Override
    public void execute(Player player, String[] args) {
        services.gui().openMain(player);
    }
}
