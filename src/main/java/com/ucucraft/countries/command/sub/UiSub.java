package com.ucucraft.countries.command.sub;

import java.util.List;
import java.util.Locale;

import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.SubCommand;

/** /country ui size &lt;0.5-1.5&gt;: how large the floating menu appears for this player. */
public final class UiSub implements SubCommand {

    private final Services services;

    public UiSub(Services services) {
        this.services = services;
    }

    @Override
    public String name() {
        return "ui";
    }

    @Override
    public void execute(Player player, String[] args) {
        var paper = services.menus.paper();
        String now = format(paper.scaleOf(player));
        if (args.length < 2 || !"size".equalsIgnoreCase(args[0])) {
            services.messages.send(player, "ui-size-usage", "scale", now);
            return;
        }
        double scale;
        try {
            scale = Double.parseDouble(args[1].replace(',', '.'));
        } catch (NumberFormatException e) {
            services.messages.send(player, "ui-size-usage", "scale", now);
            return;
        }
        if (!Double.isFinite(scale) || scale < 0.5 || scale > 1.5) {
            services.messages.send(player, "ui-size-usage", "scale", now);
            return;
        }
        paper.setScale(player, scale);
        services.messages.send(player, "ui-size-set", "scale", format(paper.scaleOf(player)));
    }

    @Override
    public List<String> complete(Player player, String[] args) {
        if (args.length == 1) {
            return List.of("size");
        }
        return args.length == 2 ? List.of("0.75", "1", "1.25") : List.of();
    }

    private static String format(double scale) {
        return String.format(Locale.ROOT, "%.2f", scale);
    }
}
