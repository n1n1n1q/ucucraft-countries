package com.ucucraft.countries.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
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

/**
 * Every country as a flag card in a dialog, with one search box for countries and players,
 * a sort order and pages.
 */
final class RegistryMenu {

    enum Sort {
        CITIZENS, ERA, LAND, NAME;

        Sort next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    private static final int PAGE_SIZE = 6;

    private final Menus menus;
    private final Services services;
    private final Ui ui;

    RegistryMenu(Menus menus) {
        this.menus = menus;
        this.services = menus.services;
        this.ui = menus.ui;
    }

    /** One card: a country, possibly found through a member's name, or a stateless player. */
    private record Entry(Country country, List<UUID> matchedMembers, Player loner) {
    }

    void open(Player player) {
        open(player, List.of());
    }

    void open(Player player, List<Component> feedback) {
        Menus.Session session = menus.session(player);
        String query = session.registryQuery;
        List<Entry> entries = search(player, query, session.registrySort);
        int pages = Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        session.registryPage = Math.max(0, Math.min(session.registryPage, pages - 1));
        int page = session.registryPage;
        Country own = menus.countryOf(player);
        boolean canInvite = own != null && services.ranks.can(own, player.getUniqueId(), RankPermission.INVITE);

        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.text(header(query, entries, session.registrySort, page, pages)));
        List<ActionButton> buttons = new ArrayList<>();
        List<Entry> shown = entries.subList(page * PAGE_SIZE, Math.min(entries.size(), (page + 1) * PAGE_SIZE));
        for (Entry entry : shown) {
            if (entry.country() != null) {
                Country country = entry.country();
                body.add(Ui.card(Ui.flag(country), card(country, own, entry.matchedMembers())));
                buttons.add(ui.button(Component.text().append(swatch(country)).append(Component.text("  "))
                                .append(Component.text(country.getName(), relationColor(country, own))).build(),
                        ui.t("menu-registry-open-tip", "country", country.getName()), Ui.WIDE,
                        p -> menus.country.overview(p, country, List.of(), this::open)));
            } else {
                Player loner = entry.loner();
                body.add(Ui.card(Ui.headItem(loner.getUniqueId()), ui.t("menu-registry-loner", "player", loner.getName())));
                Component label = Component.text().append(Ui.head(loner.getUniqueId()))
                        .append(Component.text("  " + loner.getName(), NamedTextColor.YELLOW)).build();
                buttons.add(canInvite
                        ? ui.button(label, ui.t("menu-registry-invite-tip", "player", loner.getName()), Ui.WIDE,
                                p -> open(p, menus.run(p, "invite", loner.getName())))
                        : ui.inert(label, ui.t("menu-entry-stateless"), Ui.WIDE));
            }
        }
        if (entries.isEmpty()) {
            body.add(Ui.text(ui.t(query.isEmpty() ? "menu-registry-empty" : "menu-registry-no-match", "query", query)));
        }

        buttons.add(ui.button(ui.iconLabel("search", "item/spyglass", ui.t("menu-registry-search")),
                ui.t("menu-registry-search-tip"), Ui.WIDE, (p, response) -> {
                    Menus.Session s = menus.session(p);
                    s.registryQuery = Ui.input(response, "query").replace("<", "").replace(">", "");
                    s.registryPage = 0;
                    open(p);
                }));
        buttons.add(ui.button(ui.iconLabel("sort", "item/comparator", ui.t("menu-registry-sort",
                        "sort", ui.raw("menu-registry-sort-" + session.registrySort.name().toLowerCase()))),
                ui.t("menu-registry-sort-tip", "next",
                        ui.raw("menu-registry-sort-" + session.registrySort.next().name().toLowerCase())), Ui.WIDE, p -> {
                    Menus.Session s = menus.session(p);
                    s.registrySort = s.registrySort.next();
                    s.registryPage = 0;
                    open(p);
                }));
        if (!query.isEmpty()) {
            buttons.add(ui.button(ui.iconLabel("clear", "item/barrier", ui.t("menu-registry-clear")), null, Ui.WIDE, p -> {
                Menus.Session s = menus.session(p);
                s.registryQuery = "";
                s.registryPage = 0;
                open(p);
            }));
        }
        if (page > 0) {
            buttons.add(ui.button(ui.t("menu-page-previous"), null, Ui.WIDE, p -> {
                menus.session(p).registryPage--;
                open(p);
            }));
        }
        if (page < pages - 1) {
            buttons.add(ui.button(ui.t("menu-page-next"), null, Ui.WIDE, p -> {
                menus.session(p).registryPage++;
                open(p);
            }));
        }
        if (own != null) {
            buttons.add(ui.button(ui.iconLabel("my-country", "block/lodestone_top", ui.t("menu-hub-country")),
                    ui.t("menu-hub-country-tip"), Ui.WIDE, p -> menus.country.overview(p, List.of())));
        } else {
            buttons.add(ui.button(ui.iconLabel("found", "block/smithing_table_front", ui.t("menu-hub-found")),
                    ui.t("menu-hub-found-tip"), Ui.WIDE, p -> menus.found(p, "", List.of())));
        }

        Component title = query.isEmpty() ? ui.t("menu-registry-title") : ui.t("menu-registry-title-search", "query", query);
        ui.show(player, title, body,
                List.of(Ui.textInput("query", ui.t("menu-registry-search-input"), query, 24)),
                buttons, menus.backToHall(), 2);
    }

    private Component header(String query, List<Entry> entries, Sort sort, int page, int pages) {
        long countries = entries.stream().filter(e -> e.country() != null).count();
        long wanderers = entries.size() - countries;
        String sortName = ui.raw("menu-registry-sort-" + sort.name().toLowerCase());
        if (query.isEmpty()) {
            return ui.t("menu-registry-header", "count", String.valueOf(countries), "sort", sortName,
                    "page", String.valueOf(page + 1), "pages", String.valueOf(pages));
        }
        return ui.t("menu-registry-header-search", "query", query, "count", String.valueOf(countries),
                "players", String.valueOf(wanderers), "page", String.valueOf(page + 1), "pages", String.valueOf(pages));
    }

    private Component card(Country country, Country own, List<UUID> matched) {
        List<Component> lines = new ArrayList<>();
        Component name = Component.text(country.getName(), relationColor(country, own)).decorate(TextDecoration.BOLD);
        String relation = relation(country, own);
        lines.add(relation == null ? name : name.append(Component.text("  ")).append(ui.t(relation)));
        Component ruler = ui.t("menu-entry-leader", "leader", country.getLeaderName());
        if (!services.eras.registry().isEmpty()) {
            ruler = ruler.append(Component.text("  ·  ", NamedTextColor.DARK_GRAY)).append(menus.eraBadge(country));
        }
        lines.add(ruler);
        long online = country.getMembers().stream().filter(id -> Bukkit.getPlayer(id) != null).count();
        Component stats = ui.t("menu-entry-citizens", "count", String.valueOf(country.getMembers().size()),
                        "online", String.valueOf(online))
                .append(Component.text("  ·  ", NamedTextColor.DARK_GRAY))
                .append(ui.t("menu-entry-land", "chunks", String.valueOf(services.claims.count(country.getId()))));
        lines.add(stats);
        if (services.paths.enabled()) {
            Path path = services.paths.pathOf(country);
            lines.add(ui.t("menu-entry-path", "path", path != null ? path.getDisplay() : services.messages.text("none")));
        }
        for (UUID member : matched) {
            lines.add(Component.text().append(Ui.head(member)).append(Component.text(" "))
                    .append(ui.t("menu-entry-match", "player", Ui.name(member))).build());
        }
        return Ui.lines(lines);
    }

    /** A wool texture in the flag's base colour, as a small swatch on the button. */
    private static Component swatch(Country country) {
        ItemStack flag = Ui.flag(country);
        String type = flag.getType().name();
        String color = type.endsWith("_BANNER") ? type.substring(0, type.length() - "_BANNER".length()).toLowerCase() : "white";
        return Ui.spritePath("block/" + color + "_wool");
    }

    private static String relation(Country country, Country own) {
        if (own == null) {
            return null;
        }
        if (own.getId().equals(country.getId())) {
            return "menu-relation-own";
        }
        if (own.isAllied(country.getId())) {
            return "menu-relation-ally";
        }
        return own.isAtWar(country.getId()) ? "menu-relation-war" : "menu-relation-neutral";
    }

    private static TextColor relationColor(Country country, Country own) {
        if (own == null) {
            return NamedTextColor.GOLD;
        }
        if (own.getId().equals(country.getId())) {
            return NamedTextColor.GREEN;
        }
        if (own.isAllied(country.getId())) {
            return NamedTextColor.AQUA;
        }
        return own.isAtWar(country.getId()) ? NamedTextColor.RED : NamedTextColor.GOLD;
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
}
