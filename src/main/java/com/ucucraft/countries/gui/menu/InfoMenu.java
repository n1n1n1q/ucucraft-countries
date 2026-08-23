package com.ucucraft.countries.gui.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.ConfirmMenu;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.Layout;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;

import org.bukkit.inventory.ItemStack;

/** Country sheet; own country gets the management buttons, any other one the diplomacy ones. */
public final class InfoMenu extends Menu {

    private final Country subject;

    public InfoMenu(Services services, Player viewer, Menu parent, Country subject) {
        super(services, viewer, parent);
        this.subject = subject;
    }

    @Override
    protected String id() {
        return "info";
    }

    @Override
    protected int rows() {
        return layout().rows(3);
    }

    @Override
    protected String[] titlePlaceholders() {
        return new String[]{"country", subject.getName()};
    }

    @Override
    protected void build() {
        Country current = services.countries.getById(subject.getId());
        if (current == null) {
            lang().send(viewer, "gui-country-gone");
            close();
            return;
        }
        Layout layout = layout();
        boolean own = current.isMember(viewer.getUniqueId());
        boolean leader = current.isLeader(viewer.getUniqueId());

        set(layout.slot("summary", 4), summary(current));

        if (own) {
            if (leader) {
                set(layout.slot("rename", 19), Icons.of(layout.material("rename", Material.NAME_TAG))
                        .name(lang().component("item-rename-name"))
                        .lore(lore().add("item-rename-lore").build())
                        .build(), () -> menus().input().request(viewer, "input-name", this,
                                text -> actions().rename(viewer, text)));
            }
            if (!services.config.inviteLeaderOnly() || leader) {
                set(layout.slot("invite", 21), Icons.of(layout.material("invite", Material.PLAYER_HEAD))
                        .name(lang().component("item-invite-name"))
                        .lore(lore().add("item-invite-lore").build())
                        .build(), () -> new InvitePickerMenu(services, viewer, this).openLater());
            }
            if (leader) {
                set(layout.slot("disband", 25), Icons.of(layout.material("disband", Material.TNT))
                        .name(lang().component("item-disband-name"))
                        .lore(lore().add("item-disband-lore").build())
                        .build(), () -> confirm("confirm-disband", current, () -> actions().disband(viewer)));
            } else {
                set(layout.slot("leave", 23), Icons.of(layout.material("leave", Material.OAK_DOOR))
                        .name(lang().component("item-leave-name"))
                        .lore(lore().add("item-leave-lore").build())
                        .build(), () -> confirm("confirm-leave", current, () -> actions().leave(viewer)));
            }
        } else {
            set(layout.slot("diplomacy", 22), Icons.of(layout.material("diplomacy", Material.BELL))
                    .name(lang().component("item-diplomacy-name"))
                    .lore(lore().add(Texts.relationKey(country(), current)).build())
                    .build(), () -> new DiploCountryMenu(services, viewer, this, current).openLater());
        }

        backButton(layout.slot("back", 26));
    }

    private ItemStack summary(Country current) {
        return Icons.of(layout().material("summary", gui().icon("country-icon", Material.WHITE_BANNER)))
                .name(Icons.mini(current.getName()))
                .lore(lore().add("item-info-lore",
                                "country", current.getName(),
                                "leader", current.getLeaderName(),
                                "era", Texts.era(services, current),
                                "path", Texts.path(services, current),
                                "members", String.valueOf(current.getMembers().size()),
                                "chunks", Texts.chunks(services, current),
                                "limit", Texts.limit(services, current))
                        .add("item-info-diplomacy",
                                "allies", String.valueOf(current.getAllies().size()),
                                "wars", String.valueOf(current.getWars().size()))
                        .build())
                .build();
    }

    private void confirm(String key, Country current, Runnable action) {
        new ConfirmMenu(services, viewer, this, summary(current), key, action,
                "country", current.getName()).openLater();
    }
}
