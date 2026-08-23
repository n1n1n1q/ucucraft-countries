package com.ucucraft.countries.gui.menu;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.ListMenu;
import com.ucucraft.countries.gui.Menu;

/** Online players without a country; clicking one invites them. */
public final class InvitePickerMenu extends ListMenu<Player> {

    public InvitePickerMenu(Services services, Player viewer, Menu parent) {
        super(services, viewer, parent);
    }

    @Override
    protected String id() {
        return "invite-picker";
    }

    @Override
    protected List<Player> values() {
        List<Player> players = new ArrayList<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (!online.equals(viewer) && !services.countries.hasCountry(online.getUniqueId())) {
                players.add(online);
            }
        }
        return players;
    }

    @Override
    protected ItemStack icon(Player player) {
        boolean invited = services.invites.hasInvite(player.getUniqueId(), viewer.getName());
        return Icons.of(Material.PLAYER_HEAD)
                .owner(player)
                .name(lang().component("item-invite-target-name", "player", player.getName()))
                .lore(lore()
                        .add("item-invite-target-lore", "world", player.getWorld().getName())
                        .addIf(invited, "invite-pending")
                        .addIf(!invited, "invite-click")
                        .build())
                .glow(invited)
                .build();
    }

    @Override
    protected void click(Player player, ClickType type) {
        act(() -> actions().invite(viewer, player.getName()));
    }
}
