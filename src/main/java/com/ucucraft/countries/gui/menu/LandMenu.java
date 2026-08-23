package com.ucucraft.countries.gui.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.api.ChunkPos;
import com.ucucraft.countries.command.sub.Claims;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.gui.ConfirmMenu;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.Layout;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;

/** Land summary plus the two claim buttons for the chunk under the player. */
public final class LandMenu extends Menu {

    public LandMenu(Services services, Player viewer, Menu parent) {
        super(services, viewer, parent);
    }

    @Override
    protected String id() {
        return "land";
    }

    @Override
    protected void build() {
        Country country = country();
        if (country == null) {
            close();
            return;
        }
        Layout layout = layout();
        ChunkPos here = ChunkPos.of(viewer.getLocation());
        Era era = services.eras.registry().byIndex(country.getEraIndex());
        int base = era != null && era.getBaseChunkLimit() >= 0
                ? era.getBaseChunkLimit() : services.config.claimBaseLimit();
        int perMember = era != null && era.getBaseChunkLimit() >= 0
                ? era.getAdditionalChunksPerPlayer() : services.config.claimPerEraBonus();

        set(layout.slot("summary", 4), Icons.of(layout.material("summary", Material.GRASS_BLOCK))
                .name(lang().component("item-land-name"))
                .lore(lore().add("item-land-summary-lore",
                                "chunks", Texts.chunks(services, country),
                                "limit", Texts.limit(services, country),
                                "base", String.valueOf(base),
                                "per", String.valueOf(perMember),
                                "bonus", String.valueOf(services.paths.registry().claimBonus(country)))
                        .add("item-land-here-lore",
                                "world", here.world(),
                                "x", String.valueOf(here.x()),
                                "z", String.valueOf(here.z()),
                                "owner", Claims.ownerName(services, services.claims.ownerOf(here)))
                        .addIf(services.config.claimRequireAdjacent(), "item-land-adjacent-lore")
                        .build())
                .build());

        set(layout.slot("claim", 20), Icons.of(layout.material("claim", Material.GRASS_BLOCK))
                .name(lang().component("item-claim-name"))
                .lore(lore().add("item-claim-lore").build())
                .build(), () -> act(() -> actions().claim(viewer)));

        set(layout.slot("map", 22), Icons.of(layout.material("map", Material.FILLED_MAP))
                .name(lang().component("item-map-name"))
                .lore(lore().add("item-map-lore").build())
                .build(), () -> new LandMapMenu(services, viewer, this, null).openLater());

        set(layout.slot("unclaim", 24), Icons.of(layout.material("unclaim", Material.BARRIER))
                .name(lang().component("item-unclaim-name"))
                .lore(lore().add("item-unclaim-lore").build())
                .build(), this::unclaim);

        backButton(layout.slot("back", 49));
    }

    private void unclaim() {
        Runnable action = () -> act(() -> actions().unclaim(viewer));
        if (!layout().flag("confirm-unclaim", false)) {
            action.run();
            return;
        }
        ChunkPos here = ChunkPos.of(viewer.getLocation());
        new ConfirmMenu(services, viewer, this,
                Icons.of(Material.BARRIER).name(lang().component("item-unclaim-name")).build(),
                "confirm-unclaim", action,
                "x", String.valueOf(here.x()), "z", String.valueOf(here.z())).openLater();
    }
}
