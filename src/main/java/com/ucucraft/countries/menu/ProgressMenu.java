package com.ucucraft.countries.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.era.requirement.Requirement;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.path.Path;
import com.ucucraft.countries.path.PathTier;
import com.ucucraft.countries.path.buff.AbilityBuff;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;

/** Era ladder, the next era's requirements, and the country's path. */
final class ProgressMenu {

    private static final int UNLOCKS_SHOWN = 8;

    private final Menus menus;
    private final Services services;
    private final Ui ui;

    ProgressMenu(Menus menus) {
        this.menus = menus;
        this.services = menus.services;
        this.ui = menus.ui;
    }

    // ---- eras ----

    /** Every era's icon in order, joined by a gold line up to the current one. */
    Component ladder(Country country) {
        TextComponent.Builder line = Component.text();
        int current = country.getEraIndex();
        for (Era era : services.eras.registry().all()) {
            if (era.getIndex() > 0) {
                line.append(era.getIndex() <= current
                        ? Component.text(" ━ ", NamedTextColor.GOLD)
                        : Component.text(" ┄ ", NamedTextColor.DARK_GRAY));
            }
            Component icon = Ui.spritePath(era.getSprite());
            line.append(era.getIndex() == current
                    ? Component.text("[", NamedTextColor.GOLD).append(icon).append(Component.text("]", NamedTextColor.GOLD))
                    : icon);
        }
        return line.build();
    }

    /** Average completion of the next era's requirements. */
    double readiness(Country country) {
        Era next = services.eras.nextEra(country);
        if (next == null || next.getRequirements().isEmpty()) {
            return 1;
        }
        double sum = 0;
        for (Requirement requirement : next.getRequirements()) {
            sum += requirement.fraction(country);
        }
        return sum / next.getRequirements().size();
    }

    /** Compact era summary for the country record. */
    Component strip(Country country) {
        Era next = services.eras.nextEra(country);
        TextComponent.Builder text = Component.text()
                .append(ui.t("menu-era-strip-header"))
                .appendNewline()
                .append(ladder(country))
                .appendNewline();
        if (next == null) {
            return text.append(ui.t("menu-era-final")).build();
        }
        double ready = readiness(country);
        return text.append(ui.t("menu-era-strip-next", "era", next.getDisplay(), "percent", Ui.percent(ready)))
                .appendNewline()
                .append(Ui.bar(ready, 30))
                .build();
    }

    void era(Player player, List<Component> feedback, Consumer<Player> back) {
        Country country = menus.countryOf(player);
        if (country == null || services.eras.registry().isEmpty()) {
            menus.hub(player, feedback.isEmpty() ? menus.run(player, "era") : feedback);
            return;
        }
        Era current = services.eras.eraOf(country);
        Era next = services.eras.nextEra(country);
        int total = services.eras.registry().size();
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.text(Component.text().append(ladder(country)).appendNewline()
                .append(ui.t("menu-era-ladder-caption", "index", String.valueOf(current.getIndex() + 1),
                        "total", String.valueOf(total)))
                .build()));
        body.add(Ui.card(ItemStack.of(current.getIcon()), ui.t("menu-era-current", "era", current.getDisplay(),
                "time", duration(System.currentTimeMillis() - country.getEraSince()))));

        List<ActionButton> buttons = new ArrayList<>();
        if (next == null) {
            body.add(Ui.text(ui.t("menu-era-final")));
        } else {
            double ready = readiness(country);
            body.add(Ui.card(ItemStack.of(next.getIcon()), Component.text()
                    .append(ui.t("menu-era-next", "era", next.getDisplay(), "percent", Ui.percent(ready)))
                    .appendNewline()
                    .append(Ui.bar(ready, 24))
                    .build()));
            body.add(Ui.text(requirements(country, next)));
            List<Material> unlocks = services.eras.registry().unlocks(next.getIndex());
            if (!unlocks.isEmpty()) {
                List<String> names = new ArrayList<>();
                for (Material material : unlocks.subList(0, Math.min(UNLOCKS_SHOWN, unlocks.size()))) {
                    names.add(material.name().toLowerCase().replace('_', ' '));
                }
                String more = unlocks.size() > UNLOCKS_SHOWN
                        ? services.messages.text("menu-era-unlocks-more", "count", String.valueOf(unlocks.size() - UNLOCKS_SHOWN))
                        : "";
                body.add(Ui.text(ui.t("menu-era-unlocks", "items", String.join(", ", names), "more", more)));
            }
            boolean leader = country.isLeader(player.getUniqueId());
            boolean readyNow = services.eras.isReady(country);
            if (leader && readyNow) {
                buttons.add(ui.button(ui.iconLabel("advance", "block/beacon", ui.t("menu-era-advance")),
                        ui.t("menu-era-advance-tip"), Ui.WIDE, p -> era(p, menus.run(p, "era", "advance"), back)));
            } else {
                buttons.add(ui.inert(ui.iconLabel("advance", "block/beacon", ui.t("menu-era-advance")),
                        ui.t(leader ? "menu-era-advance-not-ready" : "menu-era-advance-leader"), Ui.WIDE));
            }
        }
        buttons.add(ui.button(ui.iconLabel("treasury", "block/barrel_top", ui.t("menu-hub-treasury")),
                ui.t("menu-era-treasury-tip"), Ui.WIDE, menus::treasury));
        if (services.paths.enabled()) {
            buttons.add(ui.button(ui.iconLabel("path", "block/crafting_table_front", ui.t("menu-country-path")),
                    ui.t("menu-country-path-tip"), Ui.WIDE, p -> paths(p, List.of(), q -> era(q, List.of(), back))));
        }
        ui.show(player, ui.t("menu-era-title"), body, List.of(), buttons, menus.back(ui.t("menu-back"), back), 2);
    }

    private Component requirements(Country country, Era next) {
        List<Component> lines = new ArrayList<>();
        lines.add(ui.t("menu-era-requirements"));
        if (next.getRequirements().isEmpty()) {
            lines.add(ui.t("menu-era-requirements-none"));
        }
        for (Requirement requirement : next.getRequirements()) {
            boolean met = requirement.isMet(country);
            double fraction = requirement.fraction(country);
            lines.add(Component.text()
                    .append(met ? Component.text("✔ ", NamedTextColor.GREEN) : Component.text("✘ ", NamedTextColor.RED))
                    .append(ui.mm(requirement.describe(services.eraMessages, country)).colorIfAbsent(Ui.BODY))
                    .build());
            lines.add(Component.text().append(Ui.bar(fraction, 20))
                    .append(Component.text(" " + Ui.percent(fraction), met ? NamedTextColor.GREEN : NamedTextColor.GRAY))
                    .build());
        }
        return Ui.lines(lines);
    }

    private static String duration(long millis) {
        long minutes = Math.max(0, millis / 60000);
        long days = minutes / 1440;
        long hours = minutes / 60 % 24;
        if (days > 0) {
            return days + "d " + hours + "h";
        }
        return hours > 0 ? hours + "h " + minutes % 60 + "m" : minutes % 60 + "m";
    }

    // ---- paths ----

    void paths(Player player, List<Component> feedback, Consumer<Player> back) {
        Country country = menus.countryOf(player);
        if (country == null || !services.paths.enabled()) {
            menus.hub(player, feedback.isEmpty() ? menus.run(player, "path") : feedback);
            return;
        }
        Path own = services.paths.pathOf(country);
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        List<Component> intro = new ArrayList<>();
        if (own == null) {
            intro.add(ui.t("menu-path-none"));
        } else {
            intro.add(ui.t("menu-path-current", "path", own.getDisplay()));
            for (String line : own.getDescription()) {
                intro.add(ui.mm(line).colorIfAbsent(Ui.BODY));
            }
            PathTier next = services.paths.registry().next(country);
            if (next != null) {
                Era era = services.eras.registry().byId(next.getEraId());
                intro.add(ui.t("menu-path-next-tier", "tier", next.getDisplay(),
                        "era", era != null ? era.getDisplay() : next.getEraId()));
            }
        }
        body.add(Ui.text(Ui.lines(intro)));

        List<ActionButton> buttons = new ArrayList<>();
        for (Path path : services.paths.registry().all()) {
            boolean mine = own != null && own.getId().equalsIgnoreCase(path.getId());
            List<Component> tip = new ArrayList<>();
            for (String line : path.getDescription()) {
                tip.add(ui.mm(line));
            }
            Component label = ui.mm(path.getDisplay());
            buttons.add(ui.button(mine ? label.append(ui.t("menu-path-yours")) : label, Ui.lines(tip), Ui.WIDE,
                    p -> path(p, path.getId(), List.of(), back)));
        }
        for (AbilityBuff ability : services.paths.abilities(country)) {
            long left = services.paths.cooldownLeft(country, ability);
            Component label = ui.iconLabel("ability", "block/end_portal_frame_eye", ui.mm(ability.display()));
            buttons.add(left <= 0
                    ? ui.button(label, ui.t("menu-path-ability-ready"), Ui.WIDE,
                            p -> paths(p, menus.run(p, "path", "use", ability.id()), back))
                    : ui.inert(label, ui.t("menu-path-ability-cooling", "time", time(left)), Ui.WIDE));
        }
        ui.show(player, ui.t("menu-path-title"), body, List.of(), buttons, menus.back(ui.t("menu-back"), back), 2);
    }

    void path(Player player, String id, List<Component> feedback, Consumer<Player> back) {
        Country country = menus.countryOf(player);
        Path path = services.paths.registry().byId(id);
        if (country == null || path == null) {
            paths(player, feedback, back);
            return;
        }
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        List<Component> lines = new ArrayList<>();
        for (String line : path.getDescription()) {
            lines.add(ui.mm(line).colorIfAbsent(Ui.BODY));
        }
        body.add(Ui.text(Ui.lines(lines)));
        for (PathTier tier : path.getTiers()) {
            Era era = services.eras.registry().byId(tier.getEraId());
            boolean unlocked = tier.getEraIndex() <= country.getEraIndex();
            List<Component> tierLines = new ArrayList<>();
            tierLines.add(ui.t(unlocked ? "menu-path-tier-unlocked" : "menu-path-tier-locked",
                    "tier", tier.getDisplay(), "era", era != null ? era.getDisplay() : tier.getEraId()));
            for (String line : tier.getDescription()) {
                tierLines.add(ui.mm(line).colorIfAbsent(NamedTextColor.GRAY));
            }
            ItemStack icon = ItemStack.of(era != null ? era.getIcon() : Material.BOOK);
            body.add(Ui.card(icon, Ui.lines(tierLines)));
        }

        List<ActionButton> buttons = new ArrayList<>();
        Path own = services.paths.pathOf(country);
        boolean mine = own != null && own.getId().equalsIgnoreCase(path.getId());
        boolean allowed = !services.paths.registry().leaderOnly() || country.isLeader(player.getUniqueId());
        boolean open = own == null || services.paths.registry().allowChange();
        if (!mine) {
            if (allowed && open) {
                buttons.add(ui.button(ui.t("menu-path-choose"), ui.t(services.paths.registry().allowChange()
                                ? "menu-path-choose-tip" : "menu-path-choose-final"), Ui.WIDE,
                        p -> ui.confirm(p, ui.t("menu-path-choose"), ui.t("menu-path-choose-body", "path", path.getDisplay()),
                                ui.t("menu-path-choose-confirm"),
                                q -> paths(q, menus.run(q, "path", "choose", path.getId()), back),
                                q -> path(q, id, List.of(), back))));
            } else {
                buttons.add(ui.inert(ui.t("menu-path-choose"),
                        ui.t(allowed ? "menu-path-choose-locked" : "menu-path-choose-leader"), Ui.WIDE));
            }
        }
        ui.show(player, ui.mm(path.getDisplay()), body, List.of(), buttons,
                menus.back(ui.t("menu-back-paths"), p -> paths(p, List.of(), back)), 1);
    }

    private static String time(long seconds) {
        long minutes = seconds / 60;
        return minutes > 0 ? minutes + "m " + seconds % 60 + "s" : seconds + "s";
    }
}
