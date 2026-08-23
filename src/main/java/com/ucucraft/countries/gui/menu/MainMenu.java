package com.ucucraft.countries.gui.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.Layout;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.gui.MenuRegistry;
import com.ucucraft.countries.model.Country;

public final class MainMenu extends Menu {

    public MainMenu(Services services, Player viewer) {
        super(services, viewer, null);
    }

    @Override
    protected String id() {
        return country() == null ? "main-no-country" : "main";
    }

    @Override
    protected int rows() {
        return layout().rows(country() == null ? 3 : 6);
    }

    @Override
    protected void build() {
        Country country = country();
        if (country == null) {
            buildFounder();
            return;
        }
        Layout layout = layout();

        set(layout.slot("info", 10), Icons.of(layout.material("info", Material.WHITE_BANNER))
                .name(lang().component("item-info-name", "country", country.getName()))
                .lore(lore().add("item-info-lore",
                        "country", country.getName(),
                        "leader", country.getLeaderName(),
                        "era", Texts.era(services, country),
                        "path", Texts.path(services, country),
                        "members", String.valueOf(country.getMembers().size()),
                        "chunks", Texts.chunks(services, country),
                        "limit", Texts.limit(services, country)).build())
                .build(), () -> new InfoMenu(services, viewer, this, country).openLater());

        set(layout.slot("members", 12), Icons.of(layout.material("members", Material.PLAYER_HEAD))
                .owner(services.plugin.getServer().getOfflinePlayer(country.getLeader()))
                .amount(country.getMembers().size())
                .name(lang().component("item-members-name"))
                .lore(lore().add("item-members-lore",
                        "members", String.valueOf(country.getMembers().size()),
                        "online", String.valueOf(Texts.onlineMembers(country)),
                        "trusted", String.valueOf(country.getTrusted().size())).build())
                .build(), () -> new MembersMenu(services, viewer, this, country).openLater());

        if (!services.eras.registry().isEmpty()) {
            set(layout.slot("era", 14), Icons.of(layout.material("era", gui().icon("era-icon", Material.CLOCK)))
                    .name(lang().component("item-era-name", "era", Texts.era(services, country)))
                    .lore(lore().add("item-era-lore",
                            "era", Texts.era(services, country),
                            "next", Texts.nextEra(services, country),
                            "met", String.valueOf(Texts.requirementsMet(services, country)),
                            "total", String.valueOf(Texts.requirementsTotal(services, country))).build())
                    .glow(services.eras.isReady(country))
                    .build(), () -> new EraMenu(services, viewer, this).openLater());
        }

        if (services.paths.enabled()) {
            set(layout.slot("path", 16), Icons.of(layout.material("path", gui().icon("path-icon", Material.COMPASS)))
                    .name(lang().component("item-path-name", "path", Texts.path(services, country)))
                    .lore(lore().add("item-path-lore",
                            "path", Texts.path(services, country),
                            "unlocked", String.valueOf(services.paths.registry().unlocked(country).size()),
                            "tiers", String.valueOf(Texts.tierCount(services, country)),
                            "next", Texts.nextTier(services, country)).build())
                    .build(), () -> new PathMenu(services, viewer, this, null).openLater());

            set(layout.slot("abilities", 34),
                    Icons.of(layout.material("abilities", gui().icon("ability-icon", Material.BLAZE_POWDER)))
                            .name(lang().component("item-abilities-name"))
                            .lore(lore().add("item-abilities-lore",
                                    "ready", String.valueOf(Texts.abilitiesReady(services, country)),
                                    "total", String.valueOf(services.paths.abilities(country).size())).build())
                            .build(), () -> new AbilitiesMenu(services, viewer, this).openLater());
        }

        set(layout.slot("land", 28), Icons.of(layout.material("land", Material.GRASS_BLOCK))
                .name(lang().component("item-land-name"))
                .lore(lore().add("item-land-lore",
                        "chunks", Texts.chunks(services, country),
                        "limit", Texts.limit(services, country)).build())
                .build(), () -> new LandMenu(services, viewer, this).openLater());

        set(layout.slot("vault", 30), Icons.of(layout.material("vault", Material.CHEST))
                .name(lang().component("item-vault-name"))
                .lore(lore().add("item-vault-lore",
                        "pages", String.valueOf(services.vaults.pages()),
                        "access", lang().text(country.canWithdraw(viewer.getUniqueId())
                                ? "vault-access-full" : "vault-access-deposit")).build())
                .build(), () -> {
            close();
            actions().openVault(viewer, country);
        });

        set(layout.slot("diplomacy", 32), Icons.of(layout.material("diplomacy", Material.BELL))
                .name(lang().component("item-diplomacy-name"))
                .lore(lore().add("item-diplomacy-lore",
                        "allies", String.valueOf(country.getAllies().size()),
                        "wars", String.valueOf(country.getWars().size()),
                        "offers", String.valueOf(Texts.offers(services, country).size())).build())
                .build(), () -> new DiplomacyMenu(services, viewer, this).openLater());

        set(layout.slot("countries", 45), Icons.of(layout.material("countries", Material.BOOK))
                .name(lang().component("item-countries-name"))
                .lore(lore().add("item-countries-lore",
                        "total", String.valueOf(services.countries.allSorted().size())).build())
                .build(), () -> CountryListMenu.all(services, viewer, this).openLater());

        closeButton(layout.slot("close", 49));
        adminButton(layout.slot("admin", 53));
    }

    private void buildFounder() {
        Layout layout = layout();
        set(layout.slot("create", 11), Icons.of(layout.material("create", Material.WRITABLE_BOOK))
                .name(lang().component("item-create-name"))
                .lore(lore().add("item-create-lore").build())
                .build(), () -> menus().input().request(viewer, "input-name", this,
                        text -> actions().create(viewer, text)));

        int pending = services.invites.pendingInviterNames(viewer.getUniqueId()).size();
        set(layout.slot("invites", 13), Icons.of(layout.material("invites", Material.PAPER))
                .amount(Math.max(1, pending))
                .name(lang().component("item-invites-name"))
                .lore(lore().add("item-invites-lore", "invites", String.valueOf(pending)).build())
                .glow(pending > 0)
                .build(), () -> new InvitesMenu(services, viewer, this).openLater());

        set(layout.slot("countries", 15), Icons.of(layout.material("countries", Material.BOOK))
                .name(lang().component("item-countries-name"))
                .lore(lore().add("item-countries-lore",
                        "total", String.valueOf(services.countries.allSorted().size())).build())
                .build(), () -> CountryListMenu.all(services, viewer, this).openLater());

        closeButton(layout.slot("close", 22));
        adminButton(layout.slot("admin", 26));
    }

    private void adminButton(int slot) {
        if (!viewer.hasPermission(MenuRegistry.ADMIN_PERMISSION)) {
            return;
        }
        set(slot, Icons.of(layout().material("admin", Material.COMMAND_BLOCK))
                .name(lang().component("item-admin-name"))
                .lore(lore().add("item-admin-lore").build())
                .build(), () -> new AdminMenu(services, viewer, this).openLater());
    }
}
