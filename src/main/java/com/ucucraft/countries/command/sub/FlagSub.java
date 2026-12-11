package com.ucucraft.countries.command.sub;

import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.SubCommand;
import com.ucucraft.countries.model.Country;

/** /country flag: the banner in the leader's main hand becomes the country's flag. */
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
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (!Tag.ITEMS_BANNERS.isTagged(hand.getType())) {
            services.messages.send(player, "flag-no-banner");
            return;
        }
        country.setFlag(hand);
        services.countries.save();
        services.messages.send(player, "flag-set", "country", country.getName());
    }
}
