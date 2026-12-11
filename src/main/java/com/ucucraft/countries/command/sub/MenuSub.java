package com.ucucraft.countries.command.sub;

import java.util.function.BiConsumer;

import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.SubCommand;
import com.ucucraft.countries.menu.Menus;

/** A subcommand that only opens a menu screen, such as /country map. */
public final class MenuSub implements SubCommand {

    private final Services services;
    private final String name;
    private final BiConsumer<Menus, Player> open;

    public MenuSub(Services services, String name, BiConsumer<Menus, Player> open) {
        this.services = services;
        this.name = name;
        this.open = open;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public void execute(Player player, String[] args) {
        open.accept(services.menus, player);
    }
}
