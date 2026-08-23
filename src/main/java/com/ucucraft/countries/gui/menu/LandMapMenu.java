package com.ucucraft.countries.gui.menu;

import java.util.UUID;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.api.ChunkPos;
import com.ucucraft.countries.claim.ClaimManager.Result;
import com.ucucraft.countries.command.sub.Claims;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.Layout;
import com.ucucraft.countries.gui.Lore;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;

/** Chunk grid around the player: colour per owner, click to claim or release. */
public final class LandMapMenu extends Menu {

    private ChunkPos centre;

    public LandMapMenu(Services services, Player viewer, Menu parent, ChunkPos centre) {
        super(services, viewer, parent);
        this.centre = centre != null ? centre : ChunkPos.of(viewer.getLocation());
    }

    @Override
    protected String id() {
        return "land-map";
    }

    @Override
    protected String[] titlePlaceholders() {
        return new String[]{
                "world", centre.world(),
                "x", String.valueOf(centre.x()),
                "z", String.valueOf(centre.z())
        };
    }

    @Override
    protected void build() {
        Country country = country();
        if (country == null) {
            close();
            return;
        }
        Layout layout = layout();
        int width = Math.max(1, Math.min(9, layout.number("width", 9)));
        int height = Math.max(1, Math.min(rows() - 1, layout.number("height", 5)));
        int offset = (9 - width) / 2;
        ChunkPos here = ChunkPos.of(viewer.getLocation());

        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                ChunkPos pos = new ChunkPos(centre.world(),
                        centre.x() + column - width / 2, centre.z() + row - height / 2);
                set(row * 9 + column + offset, chunkIcon(pos, country, here),
                        type -> chunkClick(pos, type));
            }
        }

        int navRow = rows() * 9 - 9;
        set(layout.slot("centre", navRow), Icons.of(layout.material("centre", Material.COMPASS))
                .name(lang().component("item-map-centre-name"))
                .lore(lore().add("item-map-centre-lore").build())
                .build(), () -> act(() -> centre = ChunkPos.of(viewer.getLocation())));
        set(layout.slot("legend", navRow + 4), Icons.of(layout.material("legend", Material.FILLED_MAP))
                .name(lang().component("item-map-legend-name"))
                .lore(lore()
                        .add("land-chunk-own")
                        .add("land-chunk-ally", "country", "")
                        .add("land-chunk-war", "country", "")
                        .add("land-chunk-other", "country", "")
                        .add("land-chunk-wilderness")
                        .build())
                .build());
        set(layout.slot("refresh", navRow + 8), Icons.of(layout.material("refresh", Material.SUNFLOWER))
                .name(lang().component("item-map-refresh-name"))
                .build(), this::refresh);
        backButton(layout.slot("back", navRow + 3));
    }

    private org.bukkit.inventory.ItemStack chunkIcon(ChunkPos pos, Country country, ChunkPos here) {
        UUID owner = services.claims.ownerOf(pos);
        Country ownerCountry = owner != null ? services.countries.getById(owner) : null;
        String name = ownerCountry != null ? ownerCountry.getName() : services.messages.text("claim-wilderness");

        Material material;
        String key;
        if (ownerCountry == null) {
            material = layout().raw("colours.wilderness", Material.GRAY_STAINED_GLASS_PANE);
            key = "land-chunk-wilderness";
        } else if (ownerCountry.getId().equals(country.getId())) {
            material = layout().raw("colours.own", Material.LIME_STAINED_GLASS_PANE);
            key = "land-chunk-own";
        } else if (country.isAllied(ownerCountry.getId())) {
            material = layout().raw("colours.ally", Material.LIGHT_BLUE_STAINED_GLASS_PANE);
            key = "land-chunk-ally";
        } else if (country.isAtWar(ownerCountry.getId())) {
            material = layout().raw("colours.war", Material.RED_STAINED_GLASS_PANE);
            key = "land-chunk-war";
        } else {
            material = layout().raw("colours.other", Material.ORANGE_STAINED_GLASS_PANE);
            key = "land-chunk-other";
        }

        boolean standing = pos.equals(here);
        boolean clickable = standing || layout().flag("remote-claim", true);
        Lore lore = lore().add(key, "country", name)
                .add("item-map-chunk-lore",
                        "world", pos.world(), "x", String.valueOf(pos.x()), "z", String.valueOf(pos.z()))
                .addIf(standing, "item-map-you-are-here")
                .addIf(clickable && ownerCountry == null, "land-click-claim")
                .addIf(clickable && ownerCountry != null && ownerCountry.getId().equals(country.getId()),
                        "land-click-unclaim")
                .add("land-click-centre");
        return Icons.of(material)
                .name(lang().component("item-map-chunk-name",
                        "x", String.valueOf(pos.x()), "z", String.valueOf(pos.z())))
                .lore(lore.build())
                .glow(standing)
                .build();
    }

    private void chunkClick(ChunkPos pos, ClickType type) {
        if (type.isRightClick()) {
            act(() -> centre = pos);
            return;
        }
        if (!pos.equals(ChunkPos.of(viewer.getLocation())) && !layout().flag("remote-claim", true)) {
            return;
        }
        Country country = Claims.manager(services, viewer);
        if (country == null) {
            sound("error");
            return;
        }
        UUID owner = services.claims.ownerOf(pos);
        act(() -> {
            if (owner == null) {
                report(services.claims.claim(country, pos), pos, country, true);
            } else if (owner.equals(country.getId())) {
                report(services.claims.unclaim(country, pos), pos, country, false);
            } else {
                services.messages.send(viewer, "claim-taken",
                        "country", Claims.ownerName(services, owner));
            }
        });
    }

    /** Same result-to-message mapping the claim subcommands use. */
    private void report(Result result, ChunkPos pos, Country country, boolean claiming) {
        String used = Texts.chunks(services, country);
        String limit = Texts.limit(services, country);
        switch (result) {
            case OK -> {
                sound("success");
                services.messages.send(viewer, claiming ? "claim-success" : "unclaim-success",
                        "x", String.valueOf(pos.x()), "z", String.valueOf(pos.z()),
                        "world", pos.world(), "used", used, "limit", limit);
            }
            case WORLD_DISABLED -> services.messages.send(viewer, "claim-world-disabled", "world", pos.world());
            case ERA_LOCKED -> Claims.reportEraLocked(services, viewer);
            case ALREADY_OWNED -> services.messages.send(viewer, "claim-already-owned");
            case TAKEN -> services.messages.send(viewer, "claim-taken",
                    "country", Claims.ownerName(services, services.claims.ownerOf(pos)));
            case LIMIT_REACHED -> services.messages.send(viewer, "claim-limit-reached", "limit", limit);
            case NOT_ADJACENT -> services.messages.send(viewer, "claim-not-adjacent");
            case WILDERNESS -> services.messages.send(viewer, "unclaim-wilderness");
            case NOT_OWNER -> services.messages.send(viewer, "unclaim-not-owner",
                    "country", Claims.ownerName(services, services.claims.ownerOf(pos)));
        }
    }
}
