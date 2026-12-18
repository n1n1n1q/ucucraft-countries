package com.ucucraft.countries.command.sub;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.bukkit.DyeColor;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.SubCommand;
import com.ucucraft.countries.menu.view.MenuData;
import com.ucucraft.countries.model.Country;
import com.ucucraft.ui.paper.Icons;

/**
 * /country flag: the banner in the leader's main hand becomes the country's flag.
 * /country flag design &lt;base dye&gt; [pattern:dye]...: the flag menu's editor, no banner needed.
 */
public final class FlagSub implements SubCommand {

    private final Services services;

    public FlagSub(Services services) {
        this.services = services;
    }

    @Override
    public String name() {
        return "flag";
    }

    @Override
    public void execute(Player player, String[] args) {
        Country country = services.countries.getByPlayer(player.getUniqueId());
        if (country == null) {
            services.messages.send(player, "not-in-country");
            return;
        }
        if (!country.isLeader(player.getUniqueId())) {
            services.messages.send(player, "not-leader");
            return;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("design")) {
            design(player, country, args);
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!Tag.ITEMS_BANNERS.isTagged(hand.getType())) {
            services.messages.send(player, "flag-no-banner");
            return;
        }
        country.setFlag(hand);
        services.countries.save();
        services.messages.send(player, "flag-set", "country", country.getName());
    }

    private void design(Player player, Country country, String[] args) {
        if (args.length < 2 || args.length - 2 > MenuData.MAX_FLAG_LAYERS) {
            services.messages.send(player, "flag-design-usage", "max", String.valueOf(MenuData.MAX_FLAG_LAYERS));
            return;
        }
        StringBuilder spec = new StringBuilder(args[1]);
        for (int i = 2; i < args.length; i++) {
            int colon = args[i].lastIndexOf(':');
            if (colon <= 0) {
                services.messages.send(player, "flag-design-usage", "max", String.valueOf(MenuData.MAX_FLAG_LAYERS));
                return;
            }
            spec.append(';').append(args[i], 0, colon).append('-').append(args[i].substring(colon + 1));
        }
        ItemStack banner = Icons.banner(spec.toString().toLowerCase(Locale.ROOT));
        if (banner == null) {
            services.messages.send(player, "flag-design-invalid");
            return;
        }
        country.setFlag(banner);
        services.countries.save();
        services.messages.send(player, "flag-set", "country", country.getName());
    }

    @Override
    public List<String> complete(Player player, String[] args) {
        if (args.length == 1) {
            return List.of("design");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("design")) {
            return Arrays.stream(DyeColor.values()).map(d -> d.name().toLowerCase(Locale.ROOT)).toList();
        }
        return List.of();
    }
}
