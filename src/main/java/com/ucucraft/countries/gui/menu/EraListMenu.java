package com.ucucraft.countries.gui.menu;

import java.util.List;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.era.requirement.Requirement;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.ListMenu;
import com.ucucraft.countries.gui.Lore;
import com.ucucraft.countries.gui.Materials;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;

/** The whole era ladder, with the country's position on it. */
public final class EraListMenu extends ListMenu<Era> {

    public EraListMenu(Services services, Player viewer, Menu parent) {
        super(services, viewer, parent);
    }

    @Override
    protected String id() {
        return "era-list";
    }

    @Override
    protected List<Era> values() {
        return services.eras.registry().all();
    }

    @Override
    protected ItemStack icon(Era era) {
        Country country = country();
        int index = country != null ? country.getEraIndex() : -1;
        boolean reached = index >= era.getIndex();
        boolean current = index == era.getIndex();
        // Locked eras show their own icon by default, so the whole ladder reads as a preview;
        // the enchanted glint is what marks an era as already held.
        Material material = reached || layout().flag("show-locked-icons", true)
                ? Materials.icon(era.getIcon(), era.getId(), gui().icon("era-icon", Material.AMETHYST_SHARD))
                : layout().material("locked", Material.GRAY_STAINED_GLASS_PANE);

        Lore lore = lore().add(current ? "era-list-current" : reached ? "era-list-passed" : "era-list-locked");
        if (era.getBaseChunkLimit() >= 0) {
            lore.add("era-list-chunks",
                    "base", String.valueOf(era.getBaseChunkLimit()),
                    "per", String.valueOf(era.getAdditionalChunksPerPlayer()));
        }
        if (!era.getRequirements().isEmpty()) {
            lore.blank().add("era-list-requirements");
            for (Requirement requirement : era.getRequirements()) {
                lore.raw("<gray>- " + (country != null
                        ? requirement.describe(services.eraMessages, country)
                        : requirement.type()));
            }
        }
        return Icons.of(material)
                .name(Icons.mini(era.getDisplay()))
                .lore(lore.build())
                .glow(layout().flag("glow-obtained", true) ? reached : current)
                .build();
    }

    @Override
    protected void click(Era era, ClickType type) {
    }
}
