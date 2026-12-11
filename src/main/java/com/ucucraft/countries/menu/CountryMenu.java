package com.ucucraft.countries.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.bukkit.Bukkit;
import org.bukkit.Tag;
import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.manager.DiplomacyManager.Kind;
import com.ucucraft.countries.manager.InviteManager.Invite;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.path.Path;
import com.ucucraft.countries.rank.Rank;
import com.ucucraft.countries.rank.RankPermission;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;

/** A country's record: its flag, hierarchy and era, with management for its own members. */
final class CountryMenu {

    private static final int HEADS_PER_LINE = 3;

    private final Menus menus;
    private final Services services;
    private final Ui ui;

    CountryMenu(Menus menus) {
        this.menus = menus;
        this.services = menus.services;
        this.ui = menus.ui;
    }

    /** The viewer's own country, or the hall when they have none. */
    void overview(Player player, List<Component> feedback) {
        Country own = menus.countryOf(player);
        if (own == null) {
            menus.hub(player, feedback);
            return;
        }
        overview(player, own, feedback, p -> menus.hub(p, List.of()));
    }

    void overview(Player player, Country country, List<Component> feedback, Consumer<Player> back) {
        if (services.countries.getById(country.getId()) == null) {
            menus.hub(player, feedback);
            return;
        }
        UUID viewer = player.getUniqueId();
        boolean member = country.isMember(viewer);
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.card(Ui.flag(country), card(country)));
        if (!member) {
            body.add(Ui.text(relations(country, menus.countryOf(player))));
        }
        body.add(Ui.text(tree(country, viewer)));
        if (member && !services.eras.registry().isEmpty()) {
            body.add(Ui.text(menus.progress.strip(country)));
        }
        List<ActionButton> buttons = member ? ownButtons(player, country) : foreignButtons(player, country, back);
        Component title = ui.t(member ? "menu-country-title-own" : "menu-country-title", "country", country.getName());
        ui.show(player, title, body, List.of(), buttons, menus.back(ui.t("menu-back"), back), 2);
    }

    private Component card(Country country) {
        Path path = services.paths.enabled() ? services.paths.pathOf(country) : null;
        long online = country.getMembers().stream().filter(id -> Bukkit.getPlayer(id) != null).count();
        return Component.text()
                .append(ui.t("menu-country-card-name", "country", country.getName()))
                .appendNewline()
                .append(menus.eraBadge(country))
                .append(ui.t("menu-country-card-path", "path", path != null ? path.getDisplay() : services.messages.text("none")))
                .appendNewline()
                .append(ui.t("menu-country-card-stats",
                        "members", String.valueOf(country.getMembers().size()),
                        "online", String.valueOf(online),
                        "chunks", String.valueOf(services.claims.count(country.getId())),
                        "limit", menus.limitText(country)))
                .build();
    }

    private Component relations(Country country, Country own) {
        List<Component> lines = new ArrayList<>();
        if (own != null) {
            String key = own.isAllied(country.getId()) ? "menu-relation-ally"
                    : own.isAtWar(country.getId()) ? "menu-relation-war" : "menu-relation-neutral";
            lines.add(ui.t(key));
        }
        lines.add(ui.t("menu-country-allies", "allies", names(country.getAllies())));
        lines.add(ui.t("menu-country-wars", "wars", names(country.getWars())));
        return Ui.lines(lines);
    }

    private String names(java.util.Set<UUID> ids) {
        List<String> names = new ArrayList<>();
        for (UUID id : ids) {
            Country other = services.countries.getById(id);
            if (other != null) {
                names.add(other.getName());
            }
        }
        return names.isEmpty() ? services.messages.text("none") : String.join(", ", names);
    }

    /** The hierarchy drawn top-down: each rank, the faces holding it, and a stem to the next. */
    Component tree(Country country, UUID viewer) {
        List<Component> lines = new ArrayList<>();
        lines.add(ui.t("menu-tree-header"));
        List<Rank> ranks = services.ranks.all();
        for (Rank rank : ranks) {
            List<UUID> holders = holders(country, rank);
            if (rank.index() > 0) {
                lines.add(Component.text("│", NamedTextColor.DARK_GRAY));
            }
            String crown = rank.index() == 0 ? services.messages.text("menu-tree-crown") : "";
            lines.add(ui.t(holders.isEmpty() ? "menu-tree-rank-vacant" : "menu-tree-rank",
                    "crown", crown, "rank", rank.display(), "count", String.valueOf(holders.size())));
            for (int i = 0; i < holders.size(); i += HEADS_PER_LINE) {
                TextComponent.Builder line = Component.text();
                for (UUID id : holders.subList(i, Math.min(holders.size(), i + HEADS_PER_LINE))) {
                    if (line.children().size() > 0) {
                        line.append(Component.text("    "));
                    }
                    Component face = Ui.member(id);
                    line.append(id.equals(viewer) ? face.append(ui.t("menu-tree-you")) : face);
                }
                lines.add(line.build());
            }
        }
        return Ui.lines(lines);
    }

    /** Members holding the rank, online first, then by name. */
    private List<UUID> holders(Country country, Rank rank) {
        List<UUID> result = new ArrayList<>();
        for (UUID id : country.getMembers()) {
            if (services.ranks.of(country, id).index() == rank.index()) {
                result.add(id);
            }
        }
        result.sort(Comparator.comparing((UUID id) -> Bukkit.getPlayer(id) == null)
                .thenComparing(id -> Ui.name(id).toLowerCase()));
        return result;
    }

    private List<ActionButton> ownButtons(Player player, Country country) {
        UUID viewer = player.getUniqueId();
        boolean leader = country.isLeader(viewer);
        List<ActionButton> buttons = new ArrayList<>();
        buttons.add(ui.button(ui.iconLabel("citizens", "block/bookshelf", ui.t("menu-country-citizens")),
                ui.t("menu-country-citizens-tip"), Ui.WIDE, p -> members(p, List.of())));
        if (services.ranks.can(country, viewer, RankPermission.INVITE)) {
            buttons.add(ui.button(ui.iconLabel("invite", "block/note_block", ui.t("menu-country-invite")),
                    ui.t("menu-country-invite-tip"), Ui.WIDE, p -> invite(p, "", List.of())));
        }
        if (!services.eras.registry().isEmpty()) {
            buttons.add(ui.button(ui.iconLabel("progress", "block/enchanting_table_top", ui.t("menu-country-era")),
                    ui.t("menu-country-era-tip"), Ui.WIDE, p -> menus.progress.era(p, List.of(), q -> overview(q, List.of()))));
        }
        if (services.paths.enabled()) {
            buttons.add(ui.button(ui.iconLabel("path", "block/crafting_table_front", ui.t("menu-country-path")),
                    ui.t("menu-country-path-tip"), Ui.WIDE, p -> menus.progress.paths(p, List.of(), q -> overview(q, List.of()))));
        }
        if (leader) {
            boolean holding = Tag.ITEMS_BANNERS.isTagged(player.getInventory().getItemInMainHand().getType());
            buttons.add(ui.button(ui.iconLabel("flag", "block/loom_front", ui.t("menu-country-flag")),
                    ui.t(holding ? "menu-country-flag-tip" : "menu-country-flag-tip-empty"), Ui.WIDE,
                    p -> overview(p, menus.run(p, "flag"))));
            buttons.add(ui.button(ui.iconLabel("rename", "block/anvil_top", ui.t("menu-country-rename")),
                    ui.t("menu-country-rename-tip"), Ui.WIDE, p -> rename(p, country.getName(), List.of())));
            buttons.add(ui.button(ui.iconLabel("disband", "block/tnt_side", ui.t("menu-country-disband")),
                    ui.t("menu-country-disband-tip"), Ui.WIDE,
                    p -> ui.confirm(p, ui.t("menu-disband-title"), ui.t("menu-disband-body", "country", country.getName()),
                            ui.t("menu-disband-confirm"),
                            q -> menus.hub(q, menus.run(q, "disband")),
                            q -> overview(q, List.of()))));
        } else {
            buttons.add(ui.button(ui.iconLabel("leave", "block/oak_door_top", ui.t("menu-country-leave")),
                    ui.t("menu-country-leave-tip"), Ui.WIDE,
                    p -> ui.confirm(p, ui.t("menu-leave-title"), ui.t("menu-leave-body", "country", country.getName()),
                            ui.t("menu-leave-confirm"),
                            q -> menus.hub(q, menus.run(q, "leave")),
                            q -> overview(q, List.of()))));
        }
        return buttons;
    }

    private List<ActionButton> foreignButtons(Player player, Country country, Consumer<Player> back) {
        List<ActionButton> buttons = new ArrayList<>();
        Country own = menus.countryOf(player);
        if (own == null) {
            for (Invite invite : services.invites.pending(player.getUniqueId())) {
                if (invite.getCountryKey().equals(country.key())) {
                    buttons.add(ui.button(ui.t("menu-invitation-join", "country", country.getName()),
                            ui.t("menu-invitation-join-tip", "player", invite.getInviterName()), Ui.WIDE,
                            p -> {
                                List<Component> result = menus.run(p, "accept", invite.getInviterName());
                                if (menus.countryOf(p) != null) {
                                    overview(p, result);
                                } else {
                                    overview(p, country, result, back);
                                }
                            }));
                    break;
                }
            }
            return buttons;
        }
        boolean leader = own.isLeader(player.getUniqueId());
        String name = country.getName();
        Consumer<Player> refresh = p -> overview(p, country, List.of(), back);
        if (own.isAllied(country.getId())) {
            buttons.add(diplomacy(leader, "menu-diplo-end-alliance", "menu-diplo-end-alliance-tip",
                    p -> ui.confirm(p, ui.t("menu-diplo-end-alliance"), ui.t("menu-diplo-end-alliance-body", "country", name),
                            ui.t("menu-diplo-end-alliance"),
                            q -> overview(q, country, menus.run(q, "ally", "disband", name), back), refresh)));
        } else if (!own.isAtWar(country.getId())) {
            boolean offered = services.diplomacy.has(own.getId(), Kind.ALLY, country.getId());
            buttons.add(diplomacy(leader, offered ? "menu-diplo-accept-alliance" : "menu-diplo-propose-alliance",
                    offered ? "menu-diplo-accept-alliance-tip" : "menu-diplo-propose-alliance-tip",
                    p -> overview(p, country, menus.run(p, "ally", offered ? "accept" : "invite", name), back)));
        }
        if (own.isAtWar(country.getId())) {
            boolean offered = services.diplomacy.has(own.getId(), Kind.PEACE, country.getId());
            buttons.add(diplomacy(leader, offered ? "menu-diplo-accept-peace" : "menu-diplo-offer-peace",
                    offered ? "menu-diplo-accept-peace-tip" : "menu-diplo-offer-peace-tip",
                    p -> overview(p, country, menus.run(p, "peace", name), back)));
        } else {
            buttons.add(diplomacy(leader, "menu-diplo-war", "menu-diplo-war-tip",
                    p -> ui.confirm(p, ui.t("menu-diplo-war"), ui.t("menu-diplo-war-body", "country", name),
                            ui.t("menu-diplo-war-confirm"),
                            q -> overview(q, country, menus.run(q, "war", name), back), refresh)));
        }
        return buttons;
    }

    private ActionButton diplomacy(boolean leader, String label, String tooltip, Consumer<Player> action) {
        return leader
                ? ui.button(ui.t(label), ui.t(tooltip), Ui.WIDE, action)
                : ui.inert(ui.t(label), ui.t("menu-diplo-leader-only"), Ui.WIDE);
    }

    // ---- citizens ----

    void members(Player player, List<Component> feedback) {
        Country country = menus.countryOf(player);
        if (country == null) {
            menus.hub(player, feedback);
            return;
        }
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.text(ui.t("menu-citizens-body", "country", country.getName(),
                "count", String.valueOf(country.getMembers().size()))));
        List<ActionButton> buttons = new ArrayList<>();
        for (Rank rank : services.ranks.all()) {
            for (UUID id : holders(country, rank)) {
                boolean online = Bukkit.getPlayer(id) != null;
                buttons.add(ui.button(Ui.member(id),
                        ui.t("menu-citizen-tip", "rank", rank.display(),
                                "status", services.messages.text(online ? "menu-online" : "menu-offline")),
                        Ui.WIDE, p -> citizen(p, id, List.of())));
            }
        }
        ui.show(player, ui.t("menu-citizens-title"), body, List.of(), buttons,
                menus.back(ui.t("menu-back-country"), p -> overview(p, List.of())), 2);
    }

    void citizen(Player player, UUID target, List<Component> feedback) {
        Country country = menus.countryOf(player);
        if (country == null || !country.isMember(target)) {
            members(player, feedback);
            return;
        }
        UUID viewer = player.getUniqueId();
        String name = Ui.name(target);
        Rank rank = services.ranks.of(country, target);
        boolean online = Bukkit.getPlayer(target) != null;
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.card(Ui.headItem(target), ui.t("menu-citizen-card",
                "player", name, "rank", rank.display(),
                "status", services.messages.text(online ? "menu-online" : "menu-offline"),
                "vault", services.messages.text(services.ranks.can(country, target, RankPermission.WITHDRAW)
                        ? "menu-citizen-vault-yes" : "menu-citizen-vault-no"))));
        List<ActionButton> buttons = new ArrayList<>();
        Rank up = services.ranks.promotionFor(country, viewer, target);
        if (up != null) {
            buttons.add(ui.button(ui.t("menu-citizen-promote", "rank", up.display()), null, Ui.WIDE,
                    p -> citizen(p, target, menus.run(p, "promote", name))));
        }
        Rank down = services.ranks.demotionFor(country, viewer, target);
        if (down != null) {
            buttons.add(ui.button(ui.t("menu-citizen-demote", "rank", down.display()), null, Ui.WIDE,
                    p -> citizen(p, target, menus.run(p, "demote", name))));
        }
        if (country.isLeader(viewer) && !country.isLeader(target)) {
            boolean trusted = country.getTrusted().contains(target);
            buttons.add(ui.button(ui.t(trusted ? "menu-citizen-untrust" : "menu-citizen-trust"),
                    ui.t("menu-citizen-trust-tip"), Ui.WIDE,
                    p -> citizen(p, target, menus.run(p, "vault", trusted ? "untrust" : "trust", name))));
        }
        if (services.ranks.can(country, viewer, RankPermission.KICK) && services.ranks.outranks(country, viewer, target)) {
            buttons.add(ui.button(ui.t("menu-citizen-kick").color(NamedTextColor.RED), null, Ui.WIDE,
                    p -> ui.confirm(p, ui.t("menu-kick-title"), ui.t("menu-kick-body", "player", name),
                            ui.t("menu-kick-confirm"),
                            q -> members(q, menus.run(q, "kick", name)),
                            q -> citizen(q, target, List.of()))));
        }
        ui.show(player, ui.t("menu-citizen-title", "player", name), body, List.of(), buttons,
                menus.back(ui.t("menu-back-citizens"), p -> members(p, List.of())), 2);
    }

    // ---- forms ----

    void invite(Player player, String typed, List<Component> feedback) {
        Country country = menus.countryOf(player);
        if (country == null) {
            menus.hub(player, feedback);
            return;
        }
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.text(ui.t("menu-invite-body", "seconds", String.valueOf(services.config.inviteDurationSeconds()))));
        List<ActionButton> buttons = new ArrayList<>();
        buttons.add(ui.button(ui.t("menu-invite-send"), ui.t("menu-invite-send-tip"), Ui.WIDE, (p, response) -> {
            String name = Ui.input(response, "player");
            invite(p, name, name.isEmpty() ? List.of(ui.t("menu-name-empty")) : menus.run(p, "invite", name));
        }));
        int shown = 0;
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.equals(player) || services.countries.hasCountry(online.getUniqueId()) || !player.canSee(online)) {
                continue;
            }
            if (shown++ >= 24) {
                break;
            }
            String name = online.getName();
            buttons.add(ui.button(Ui.member(online.getUniqueId()), ui.t("menu-invite-player-tip", "player", name), Ui.WIDE,
                    p -> invite(p, "", menus.run(p, "invite", name))));
        }
        if (shown == 0) {
            body.add(Ui.text(ui.t("menu-invite-nobody")));
        }
        ui.show(player, ui.t("menu-invite-title"), body,
                List.of(Ui.textInput("player", ui.t("menu-invite-input"), typed, 16)), buttons,
                menus.back(ui.t("menu-back-country"), p -> overview(p, List.of())), 2);
    }

    void rename(Player player, String typed, List<Component> feedback) {
        if (menus.countryOf(player) == null) {
            menus.hub(player, feedback);
            return;
        }
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.text(ui.t("menu-rename-body")));
        List<ActionButton> buttons = List.of(ui.button(ui.t("menu-rename-confirm"), null, Ui.WIDE, (p, response) -> {
            String name = Ui.input(response, "name");
            if (name.isEmpty()) {
                rename(p, name, List.of(ui.t("menu-name-empty")));
                return;
            }
            List<Component> result = menus.run(p, "rename", name);
            Country now = menus.countryOf(p);
            if (now != null && now.getName().equals(name)) {
                overview(p, result);
            } else {
                rename(p, name, result);
            }
        }));
        ui.show(player, ui.t("menu-rename-title"), body,
                List.of(Ui.textInput("name", ui.t("menu-rename-input"), typed, services.config.nameMaxLength())),
                buttons, menus.back(ui.t("menu-back-country"), p -> overview(p, List.of())), 1);
    }
}
