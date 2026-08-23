package com.ucucraft.countries.gui.menu;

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

/** Invites waiting for the viewer; clicking one accepts it. */
public final class InvitesMenu extends ListMenu<String> {

    public InvitesMenu(Services services, Player viewer, Menu parent) {
        super(services, viewer, parent);
    }

    @Override
    protected String id() {
        return "invites";
    }

    @Override
    protected int rows() {
        return layout().rows(3);
    }

    @Override
    protected List<String> values() {
        return services.invites.pendingInviterNames(viewer.getUniqueId());
    }

    @Override
    protected ItemStack icon(String inviter) {
        Player online = Bukkit.getPlayerExact(inviter);
        Icons.Builder builder = Icons.of(Material.PLAYER_HEAD)
                .name(lang().component("item-pending-invite-name", "player", inviter))
                .lore(lore().add("item-pending-invite-lore", "player", inviter).build());
        if (online != null) {
            builder.owner(online);
        }
        return builder.build();
    }

    @Override
    protected void click(String inviter, ClickType type) {
        act(() -> actions().acceptInvite(viewer, inviter));
    }

    @Override
    public boolean live() {
        return true;
    }
}
