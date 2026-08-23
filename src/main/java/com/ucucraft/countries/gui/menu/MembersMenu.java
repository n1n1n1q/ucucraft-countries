package com.ucucraft.countries.gui.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.ListMenu;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;

/** Member roster; the leader toggles vault access by clicking a head. */
public final class MembersMenu extends ListMenu<UUID> {

    private final Country subject;

    public MembersMenu(Services services, Player viewer, Menu parent, Country subject) {
        super(services, viewer, parent);
        this.subject = subject;
    }

    @Override
    protected String id() {
        return "members";
    }

    private Country current() {
        return services.countries.getById(subject.getId());
    }

    @Override
    protected List<UUID> values() {
        Country current = current();
        List<UUID> members = new ArrayList<>();
        if (current == null) {
            return members;
        }
        members.add(current.getLeader());
        for (UUID uuid : current.getTrusted()) {
            if (!members.contains(uuid)) {
                members.add(uuid);
            }
        }
        for (UUID uuid : current.getMembers()) {
            if (!members.contains(uuid)) {
                members.add(uuid);
            }
        }
        return members;
    }

    @Override
    protected ItemStack icon(UUID uuid) {
        Country current = current();
        OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
        String name = player.getName() != null ? player.getName() : uuid.toString();
        boolean leader = current != null && current.isLeader(uuid);
        boolean trusted = current != null && current.getTrusted().contains(uuid);
        boolean canManage = current != null && current.isLeader(viewer.getUniqueId()) && !leader;
        return Icons.of(Material.PLAYER_HEAD)
                .owner(player)
                .name(lang().component("item-member-name", "player", name))
                .lore(lore()
                        .add(leader ? "member-role-leader" : trusted ? "member-role-trusted" : "member-role-member")
                        .add(player.isOnline() ? "member-online" : "member-offline")
                        .addIf(canManage, trusted ? "member-click-untrust" : "member-click-trust")
                        .build())
                .glow(leader)
                .build();
    }

    @Override
    protected void click(UUID uuid, ClickType type) {
        Country current = current();
        if (current == null || !current.isLeader(viewer.getUniqueId()) || current.isLeader(uuid)) {
            return;
        }
        OfflinePlayer player = Bukkit.getOfflinePlayer(uuid);
        if (player.getName() == null) {
            return;
        }
        boolean trust = !current.getTrusted().contains(uuid);
        act(() -> actions().trust(viewer, player.getName(), trust));
    }

    @Override
    protected void decorate() {
        Country current = current();
        if (current == null || !current.isMember(viewer.getUniqueId())) {
            return;
        }
        if (services.config.inviteLeaderOnly() && !current.isLeader(viewer.getUniqueId())) {
            return;
        }
        set(layout().slot("invite", rows() * 9 - 4), Icons.of(layout().material("invite", Material.PLAYER_HEAD))
                .name(lang().component("item-invite-name"))
                .lore(lore().add("item-invite-lore").build())
                .build(), () -> new InvitePickerMenu(services, viewer, this).openLater());
    }
}
