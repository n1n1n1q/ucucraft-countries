package com.ucucraft.countries.gui.menu;

import java.util.List;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.ConfirmMenu;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.ListMenu;
import com.ucucraft.countries.gui.Lore;
import com.ucucraft.countries.gui.Materials;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.path.Path;

/** Every path; click for details, shift-click to take it. */
public final class PathListMenu extends ListMenu<Path> {

    public PathListMenu(Services services, Player viewer, Menu parent) {
        super(services, viewer, parent);
    }

    @Override
    protected String id() {
        return "path-list";
    }

    @Override
    protected List<Path> values() {
        return services.paths.registry().all();
    }

    @Override
    protected ItemStack icon(Path path) {
        Country country = country();
        boolean own = country != null && path.getId().equalsIgnoreCase(country.getPathId());
        Lore lore = lore();
        for (String line : path.getDescription()) {
            lore.raw(line);
        }
        lore.blank()
                .add("path-list-tiers", "tiers", String.valueOf(path.getTiers().size()))
                .addIf(own, "path-current-yours")
                .add("path-list-click");
        return Icons.of(Materials.icon(path.getIcon(), path.getId(), gui().icon("path-icon", Material.COMPASS)))
                .name(Icons.mini(path.getDisplay()))
                .lore(lore.build())
                .glow(own)
                .build();
    }

    @Override
    protected void click(Path path, ClickType type) {
        if (type.isShiftClick()) {
            choose(path);
            return;
        }
        new PathMenu(services, viewer, this, path).openLater();
    }

    /** The subcommand still enforces leader-only and the final-choice rule. */
    private void choose(Path path) {
        Runnable action = () -> actions().choosePath(viewer, path.getId());
        if (services.paths.registry().allowChange()) {
            act(action);
            return;
        }
        new ConfirmMenu(services, viewer, this, icon(path), "confirm-path", action,
                "path", path.getDisplay()).openLater();
    }
}
