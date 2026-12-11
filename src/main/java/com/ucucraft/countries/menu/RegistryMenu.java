package com.ucucraft.countries.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.path.Path;
import com.ucucraft.countries.rank.RankPermission;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/** Every country as a banner on a chest grid, with one search box for countries and players. */
final class RegistryMenu {

    enum Sort {
        CITIZENS, ERA, LAND, NAME;

        Sort next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private static final int GRID_START = 9;
    private static final int GRID_SIZE = 36;

    private final Menus menus;
    private final Services services;
    private final Ui ui;

    RegistryMenu(Menus menus) {
        this.menus = menus;
        this.services = menus.services;
        this.ui = menus.ui;
    }

    /** One grid cell: a country, possibly found through a member's name, or a stateless player. */
    private record Entry(Country country, List<UUID> matchedMembers, Player loner) {
    }

    void open(Player player) {
        Menus.Session session = menus.session(player);
        String query = session.registryQuery;
        List<Entry> entries = search(player, query, session.registrySort);
        int pages = Math.max(1, (entries.size() + GRID_SIZE - 1) / GRID_SIZE);
        session.registryPage = Math.max(0, Math.min(session.registryPage, pages - 1));
        int page = session.registryPage;

        Component title = query.isEmpty() ? ui.t("menu-registry-title")
                : ui.t("menu-registry-title-search", "query", query);
        ChestMenu menu = new ChestMenu(6, title);
        Country own = menus.countryOf(player);

        menu.set(0, Ui.item(Material.DARK_OAK_DOOR, ui.t("menu-back-hall"), List.of()), p -> menus.hub(p, List.of()));
        List<Component> searchLore = new ArrayList<>();
        searchLore.add(ui.t("menu-registry-search-lore"));
        if (!query.isEmpty()) {
            searchLore.add(ui.t("menu-registry-search-current", "query", query));
        }
        menu.set(4, Ui.item(Material.SPYGLASS, ui.t("menu-registry-search"), searchLore), this::searchForm);
        if (!query.isEmpty()) {
            menu.set(5, Ui.item(Material.BARRIER, ui.t("menu-registry-clear"), List.of()), p -> {
                Menus.Session s = menus.session(p);
                s.registryQuery = "";
                s.registryPage = 0;
                open(p);
            });
        }
        if (own != null) {
            menu.set(8, named(Ui.flag(own), ui.t("menu-registry-own", "country", own.getName()), List.of()),
                    p -> menus.country.overview(p, List.of()));
        } else {
            menu.set(8, Ui.item(Material.WRITABLE_BOOK, ui.t("menu-hub-found"), List.of(ui.t("menu-hub-found-tip"))),
                    p -> menus.found(p, "", List.of()));
        }

        int from = page * GRID_SIZE;
        for (int i = 0; i < GRID_SIZE && from + i < entries.size(); i++) {
            Entry entry = entries.get(from + i);
            if (entry.country() != null) {
                Country country = entry.country();
                menu.set(GRID_START + i, countryItem(country, own, entry.matchedMembers()), p -> {
                    p.closeInventory();
                    menus.country.overview(p, country, List.of(), this::open);
                });
            } else {
                Player loner = entry.loner();
                boolean invite = own != null && services.ranks.can(own, player.getUniqueId(), RankPermission.INVITE);
                menu.set(GRID_START + i, lonerItem(loner, invite), invite ? p -> {
                    p.closeInventory();
                    menus.notice(p, ui.t("menu-invite-title"), menus.run(p, "invite", loner.getName()), this::open);
                } : null);
            }
        }
        if (entries.isEmpty()) {
            menu.set(GRID_START + 13, Ui.item(Material.PAPER,
                    ui.t(query.isEmpty() ? "menu-registry-empty" : "menu-registry-no-match", "query", query), List.of()), null);
        }

        if (page > 0) {
            menu.set(45, Ui.item(Material.ARROW, ui.t("menu-page-previous"), List.of()), p -> {
                menus.session(p).registryPage--;
                open(p);
            });
        }
        if (page < pages - 1) {
            menu.set(53, Ui.item(Material.ARROW, ui.t("menu-page-next"), List.of()), p -> {
                menus.session(p).registryPage++;
                open(p);
            });
        }
        menu.set(49, Ui.item(Material.BOOK, ui.t("menu-registry-page", "page", String.valueOf(page + 1),
                "pages", String.valueOf(pages)), List.of(ui.t("menu-registry-count",
                "count", String.valueOf(services.countries.allSorted().size())))), null);
        menu.set(47, Ui.item(Material.COMPARATOR, ui.t("menu-registry-sort"), sortLore(session.registrySort)), p -> {
            Menus.Session s = menus.session(p);
            s.registrySort = s.registrySort.next();
            s.registryPage = 0;
            open(p);
        });

        ItemStack frame = Ui.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int slot = 0; slot < 9; slot++) {
            if (menu.getInventory().getItem(slot) == null) menu.set(slot, frame, null);
            if (menu.getInventory().getItem(45 + slot) == null) menu.set(45 + slot, frame, null);
        }
        menu.open(player);
    }

    private List<Entry> search(Player viewer, String query, Sort sort) {
        String needle = query.toLowerCase();
        List<Entry> result = new ArrayList<>();
        for (Country country : services.countries.allSorted()) {
            if (needle.isEmpty() || country.getName().toLowerCase().contains(needle)) {
                result.add(new Entry(country, List.of(), null));
                continue;
            }
            List<UUID> matched = new ArrayList<>();
            for (UUID member : country.getMembers()) {
                if (Ui.name(member).toLowerCase().contains(needle)) {
                    matched.add(member);
                }
            }
            if (!matched.isEmpty()) {
                result.add(new Entry(country, matched, null));
            }
        }
        result.sort(Comparator.comparing(Entry::country, comparator(sort)));
        if (!needle.isEmpty()) {
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (!services.countries.hasCountry(online.getUniqueId()) && viewer.canSee(online)
                        && online.getName().toLowerCase().contains(needle)) {
                    result.add(new Entry(null, List.of(), online));
                }
            }
        }
        return result;
    }

    private Comparator<Country> comparator(Sort sort) {
        Comparator<Country> byName = Comparator.comparing(c -> c.getName().toLowerCase());
        return switch (sort) {
            case NAME -> byName;
            case CITIZENS -> Comparator.comparingInt((Country c) -> -c.getMembers().size()).thenComparing(byName);
            case ERA -> Comparator.comparingInt((Country c) -> -c.getEraIndex()).thenComparing(byName);
            case LAND -> Comparator.comparingInt((Country c) -> -services.claims.count(c.getId())).thenComparing(byName);
        };
    }

    private List<Component> sortLore(Sort current) {
        List<Component> lore = new ArrayList<>();
        for (Sort sort : Sort.values()) {
            Component label = ui.t("menu-registry-sort-" + sort.name().toLowerCase());
            lore.add(sort == current
                    ? Component.text("▶ ", NamedTextColor.GOLD).append(label.colorIfAbsent(NamedTextColor.YELLOW))
                    : Component.text("   ").append(label.colorIfAbsent(NamedTextColor.GRAY)));
        }
        lore.add(Component.empty());
        lore.add(ui.t("menu-registry-sort-hint"));
        return lore;
    }

    private ItemStack countryItem(Country country, Country own, List<UUID> matched) {
        TextColor color;
        String relation;
        if (own == null) {
            color = NamedTextColor.GOLD;
            relation = null;
        } else if (own.getId().equals(country.getId())) {
            color = NamedTextColor.GREEN;
            relation = "menu-relation-own";
        } else if (own.isAllied(country.getId())) {
            color = NamedTextColor.AQUA;
            relation = "menu-relation-ally";
        } else if (own.isAtWar(country.getId())) {
            color = NamedTextColor.RED;
            relation = "menu-relation-war";
        } else {
            color = NamedTextColor.GOLD;
            relation = "menu-relation-neutral";
        }
        Path path = services.paths.enabled() ? services.paths.pathOf(country) : null;
        long online = country.getMembers().stream().filter(id -> Bukkit.getPlayer(id) != null).count();
        List<Component> lore = new ArrayList<>();
        lore.add(ui.t("menu-entry-leader", "leader", country.getLeaderName()));
        if (!services.eras.registry().isEmpty()) {
            lore.add(ui.t("menu-entry-era", "era", menus.eraName(country)));
        }
        if (services.paths.enabled()) {
            lore.add(ui.t("menu-entry-path", "path", path != null ? path.getDisplay() : services.messages.text("none")));
        }
        lore.add(ui.t("menu-entry-citizens", "count", String.valueOf(country.getMembers().size()),
                "online", String.valueOf(online)));
        lore.add(ui.t("menu-entry-land", "chunks", String.valueOf(services.claims.count(country.getId()))));
        if (relation != null) {
            lore.add(ui.t(relation));
        }
        for (UUID member : matched) {
            lore.add(ui.t("menu-entry-match", "player", Ui.name(member)));
        }
        lore.add(Component.empty());
        lore.add(ui.t("menu-entry-click"));
        return named(Ui.flag(country),
                Component.text(country.getName(), color).decorate(TextDecoration.BOLD), lore);
    }

    private ItemStack lonerItem(Player loner, boolean canInvite) {
        List<Component> lore = new ArrayList<>();
        lore.add(ui.t("menu-entry-stateless"));
        if (canInvite) {
            lore.add(Component.empty());
            lore.add(ui.t("menu-entry-invite"));
        }
        ItemStack head = Ui.headItem(loner.getUniqueId());
        return named(head, Component.text(loner.getName(), NamedTextColor.YELLOW), lore);
    }

    private static ItemStack named(ItemStack item, Component name, List<Component> lore) {
        ItemStack copy = item.clone();
        copy.editMeta(meta -> {
            meta.itemName(name);
            meta.customName(null);
            List<Component> upright = new ArrayList<>();
            for (Component line : lore) {
                upright.add(line.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            }
            meta.lore(upright);
            meta.addItemFlags(org.bukkit.inventory.ItemFlag.values());
        });
        return copy;
    }

    private void searchForm(Player player) {
        player.closeInventory();
        Menus.Session session = menus.session(player);
        List<DialogBody> body = List.of(Ui.text(ui.t("menu-search-body")));
        List<ActionButton> buttons = new ArrayList<>();
        buttons.add(ui.button(ui.t("menu-search-confirm"), null, Ui.WIDE, (p, response) -> {
            Menus.Session s = menus.session(p);
            s.registryQuery = Ui.input(response, "query");
            s.registryPage = 0;
            open(p);
        }));
        buttons.add(ui.button(ui.t("menu-registry-clear"), null, Ui.WIDE, p -> {
            Menus.Session s = menus.session(p);
            s.registryQuery = "";
            s.registryPage = 0;
            open(p);
        }));
        ui.show(player, ui.t("menu-search-title"), body,
                List.of(Ui.textInput("query", ui.t("menu-search-input"), session.registryQuery, 24)),
                buttons, menus.back(ui.t("menu-back-registry"), this::open), 2);
    }
}
