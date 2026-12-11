package com.ucucraft.countries.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.api.ChunkPos;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.rank.RankPermission;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;

/** A clickable map of the chunks around the player; north is up. */
final class LandMenu {

    private static final int CELL = 20;

    private final Menus menus;
    private final Services services;
    private final Ui ui;

    LandMenu(Menus menus) {
        this.menus = menus;
        this.services = menus.services;
        this.ui = menus.ui;
    }

    private enum Tile {
        OWN("own", "block/lime_concrete"),
        CLAIMABLE("claimable", "block/lime_stained_glass"),
        ALLY("ally", "block/light_blue_concrete"),
        ENEMY("enemy", "block/red_concrete"),
        FOREIGN("foreign", "block/orange_concrete"),
        WILD("wild", "block/sandstone_top"),
        CLOSED("closed", "block/bedrock");

        final String sprite;
        final String fallback;

        Tile(String sprite, String fallback) {
            this.sprite = "map-" + sprite;
            this.fallback = fallback;
        }
    }

    void open(Player player, List<Component> feedback) {
        Menus.Session session = menus.session(player);
        int size = Math.max(services.config.menuMapMinSize(), Math.min(services.config.menuMapMaxSize(), session.mapSize));
        session.mapSize = size;
        int radius = size / 2;
        int reach = services.config.claimRemoteRadius();
        ChunkPos here = ChunkPos.of(player.getLocation());
        Country own = menus.countryOf(player);
        boolean manager = own != null && services.ranks.can(own, player.getUniqueId(), RankPermission.CLAIM);
        boolean closedWorld = services.config.claimDisabledWorlds().contains(here.world());
        int used = own == null ? 0 : services.claims.count(own.getId());
        int limit = own == null ? 0 : services.claims.limit(own);

        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.text(header(here, own, used, limit)));
        body.add(Ui.text(legend()));

        List<ActionButton> cells = new ArrayList<>();
        for (int dz = -radius; dz <= radius; dz++) {
            for (int dx = -radius; dx <= radius; dx++) {
                ChunkPos pos = new ChunkPos(here.world(), here.x() + dx, here.z() + dz);
                boolean center = dx == 0 && dz == 0;
                boolean inReach = Math.abs(dx) <= reach && Math.abs(dz) <= reach;
                cells.add(cell(player, pos, center, inReach, closedWorld, own, manager, used, limit));
            }
        }
        // Controls share the grid so every column keeps the cell width.
        cells.add(size > services.config.menuMapMinSize()
                ? ui.button(ui.t("menu-land-smaller"), ui.t("menu-land-smaller-tip"), CELL, p -> resize(p, -2))
                : ui.inert(ui.t("menu-land-smaller"), null, CELL));
        cells.add(size < services.config.menuMapMaxSize()
                ? ui.button(ui.t("menu-land-larger"), ui.t("menu-land-larger-tip"), CELL, p -> resize(p, 2))
                : ui.inert(ui.t("menu-land-larger"), null, CELL));
        cells.add(ui.button(ui.t("menu-land-refresh"), ui.t("menu-land-refresh-tip"), CELL, p -> open(p, List.of())));

        ui.show(player, ui.t("menu-land-title"), body, List.of(), cells, menus.backToHall(), size);
    }

    private void resize(Player player, int delta) {
        menus.session(player).mapSize += delta;
        open(player, List.of());
    }

    private Component header(ChunkPos here, Country own, int used, int limit) {
        List<Component> lines = new ArrayList<>();
        UUID owner = services.claims.ownerOf(here);
        Country standing = owner == null ? null : services.countries.getById(owner);
        lines.add(ui.t("menu-land-here", "world", here.world(), "x", String.valueOf(here.x()), "z", String.valueOf(here.z()),
                "owner", standing != null ? standing.getName() : services.messages.text("claim-wilderness")));
        if (own == null) {
            lines.add(ui.t("menu-land-no-country"));
        } else if (limit == Integer.MAX_VALUE) {
            lines.add(ui.t("menu-land-limit-unlimited", "used", String.valueOf(used)));
        } else {
            lines.add(Component.text()
                    .append(ui.t("menu-land-limit", "used", String.valueOf(used), "limit", String.valueOf(limit),
                            "free", String.valueOf(Math.max(0, limit - used))))
                    .appendNewline()
                    .append(Ui.bar(used / (double) Math.max(1, limit), 30))
                    .build());
        }
        return Ui.lines(lines);
    }

    private Component legend() {
        var line = Component.text();
        Tile[] shown = {Tile.OWN, Tile.CLAIMABLE, Tile.ALLY, Tile.ENEMY, Tile.FOREIGN, Tile.WILD};
        for (Tile tile : shown) {
            if (!line.children().isEmpty()) {
                line.append(Component.text("   "));
            }
            line.append(ui.sprite(tile.sprite, tile.fallback)).append(Component.text(" "))
                    .append(ui.t("menu-land-legend-" + tile.name().toLowerCase()));
        }
        return line.append(Component.text("   ")).append(ui.t("menu-land-legend-you")).build();
    }

    private ActionButton cell(Player player, ChunkPos pos, boolean center, boolean inReach, boolean closedWorld,
                              Country own, boolean manager, int used, int limit) {
        String x = String.valueOf(pos.x());
        String z = String.valueOf(pos.z());
        UUID ownerId = services.claims.ownerOf(pos);
        Country owner = ownerId == null ? null : services.countries.getById(ownerId);
        Tile tile;
        List<Component> tip = new ArrayList<>();
        if (center) {
            tip.add(ui.t("menu-land-tip-you"));
        }
        tip.add(ui.t("menu-land-tip-chunk", "x", x, "z", z));
        java.util.function.Consumer<Player> action = null;

        if (closedWorld) {
            tile = Tile.CLOSED;
            tip.add(ui.t("menu-land-tip-closed"));
        } else if (owner != null && own != null && owner.getId().equals(own.getId())) {
            tile = Tile.OWN;
            tip.add(ui.t("menu-land-tip-own", "country", own.getName()));
            if (manager && inReach) {
                tip.add(ui.t("menu-land-tip-release"));
                action = p -> ui.confirm(p, ui.t("menu-release-title"), ui.t("menu-release-body", "x", x, "z", z),
                        ui.t("menu-release-confirm"),
                        q -> open(q, menus.run(q, "unclaim", x, z)),
                        q -> open(q, List.of()));
            }
        } else if (owner != null) {
            tile = own != null && own.isAllied(owner.getId()) ? Tile.ALLY
                    : own != null && own.isAtWar(owner.getId()) ? Tile.ENEMY : Tile.FOREIGN;
            tip.add(ui.t("menu-land-tip-" + tile.name().toLowerCase(), "country", owner.getName()));
            tip.add(ui.t("menu-land-tip-view"));
            action = p -> menus.country.overview(p, owner, List.of(), q -> open(q, List.of()));
        } else {
            boolean claimable = manager && inReach && used < limit && (!services.config.claimRequireAdjacent()
                    || used == 0 || touchesOwn(pos, own));
            tile = claimable ? Tile.CLAIMABLE : Tile.WILD;
            tip.add(ui.t("menu-land-tip-wild"));
            if (manager && inReach) {
                tip.add(ui.t(claimable ? "menu-land-tip-claim"
                        : used >= limit ? "menu-land-tip-limit" : "menu-land-tip-adjacent"));
                action = p -> open(p, menus.run(p, "claim", x, z));
            }
        }
        if (!inReach && manager && !closedWorld && tile != Tile.ALLY && tile != Tile.ENEMY && tile != Tile.FOREIGN) {
            tip.add(ui.t("menu-land-tip-reach"));
        }
        Component label = center ? Ui.head(player.getUniqueId()) : ui.sprite(tile.sprite, tile.fallback);
        Component tooltip = Ui.lines(tip);
        return action != null ? ui.button(label, tooltip, CELL, action) : ui.inert(label, tooltip, CELL);
    }

    private boolean touchesOwn(ChunkPos pos, Country own) {
        for (ChunkPos neighbour : pos.neighbours()) {
            if (own.getId().equals(services.claims.ownerOf(neighbour))) {
                return true;
            }
        }
        return false;
    }
}
