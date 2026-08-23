package com.ucucraft.countries.gui.menu;

import java.util.List;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.gui.ConfirmMenu;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.Layout;
import com.ucucraft.countries.gui.Lore;
import com.ucucraft.countries.gui.Materials;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.path.Path;
import com.ucucraft.countries.path.PathTier;
import com.ucucraft.countries.path.buff.PathBuff;

/** A path and its tier track: the country's own path, or any other one before choosing it. */
public final class PathMenu extends Menu {

    private static final List<Integer> DEFAULT_TIERS = List.of(19, 20, 21, 22, 23, 24, 25);

    private final Path subject;

    public PathMenu(Services services, Player viewer, Menu parent, Path subject) {
        super(services, viewer, parent);
        this.subject = subject;
    }

    @Override
    protected String id() {
        return "path";
    }

    @Override
    protected String[] titlePlaceholders() {
        Path path = shown();
        return new String[]{"path", path != null ? path.getDisplay() : Texts.none(services)};
    }

    private Path shown() {
        if (subject != null) {
            return subject;
        }
        Country country = country();
        return country != null ? services.paths.pathOf(country) : null;
    }

    @Override
    protected void build() {
        if (!services.paths.enabled()) {
            close();
            return;
        }
        Layout layout = layout();
        Country country = country();
        Path path = shown();
        if (path == null) {
            set(layout.slot("pick", 22), Icons.of(layout.material("pick", Material.COMPASS))
                    .name(lang().component("item-path-pick-name"))
                    .lore(lore().add("item-path-pick-lore").build())
                    .build(), () -> new PathListMenu(services, viewer, this).openLater());
            backButton(layout.slot("back", 49));
            return;
        }

        boolean own = country != null && path.getId().equalsIgnoreCase(country.getPathId());
        set(layout.slot("header", 4), header(path, own));
        tiers(layout, path, country, own);

        if (own) {
            set(layout.slot("abilities", 40),
                    Icons.of(layout.material("abilities", gui().icon("ability-icon", Material.BLAZE_POWDER)))
                            .name(lang().component("item-abilities-name"))
                            .lore(lore().add("item-abilities-lore",
                                    "ready", String.valueOf(Texts.abilitiesReady(services, country)),
                                    "total", String.valueOf(services.paths.abilities(country).size())).build())
                            .build(), () -> new AbilitiesMenu(services, viewer, this).openLater());
            set(layout.slot("next", 38), Icons.of(layout.material("next", Material.CLOCK))
                    .name(lang().component("item-path-next-name", "tier", Texts.nextTier(services, country)))
                    .lore(lore().add("item-path-next-lore").build())
                    .build());
        } else {
            chooseButton(layout, path, country);
        }

        set(layout.slot("list", 45), Icons.of(layout.material("list", Material.BOOK))
                .name(lang().component("item-path-list-name"))
                .lore(lore().add("item-path-list-lore").build())
                .build(), () -> new PathListMenu(services, viewer, this).openLater());
        backButton(layout.slot("back", 49));
    }

    private ItemStack header(Path path, boolean own) {
        Lore lore = lore();
        for (String line : path.getDescription()) {
            lore.raw(line);
        }
        lore.blank().addIf(own, "path-current-yours");
        return Icons.of(Materials.icon(path.getIcon(), path.getId(), gui().icon("path-icon", Material.COMPASS)))
                .name(Icons.mini(path.getDisplay()))
                .lore(lore.build())
                .glow(own)
                .build();
    }

    private void tiers(Layout layout, Path path, Country country, boolean own) {
        List<Integer> slots = layout.slots("tier-slots", DEFAULT_TIERS);
        List<PathTier> tiers = path.getTiers();
        for (int i = 0; i < slots.size() && i < tiers.size(); i++) {
            PathTier tier = tiers.get(i);
            boolean unlocked = own && country != null && tier.getEraIndex() <= country.getEraIndex();
            Era era = services.eras.registry().byId(tier.getEraId());
            String eraName = era != null ? era.getDisplay() : tier.getEraId();

            Lore lore = lore().add(unlocked ? "path-tier-unlocked" : "path-tier-locked", "era", eraName);
            for (String line : tier.getDescription()) {
                lore.raw(line);
            }
            if (!tier.getBuffs().isEmpty()) {
                lore.blank();
                for (PathBuff buff : tier.getBuffs()) {
                    PathEffects.describe(lore, buff, lang());
                }
            }
            set(slots.get(i), Icons.of(Materials.of(tier.getIcon(),
                            unlocked ? layout.material("tier-unlocked", Material.LIME_DYE)
                                    : layout.material("tier-locked", Material.GRAY_DYE)))
                    .name(Icons.mini(tier.getDisplay()))
                    .lore(lore.build())
                    .glow(unlocked)
                    .build());
        }
    }

    private void chooseButton(Layout layout, Path path, Country country) {
        if (country == null) {
            return;
        }
        boolean leaderOnly = services.paths.registry().leaderOnly();
        boolean allowed = (!leaderOnly || country.isLeader(viewer.getUniqueId()))
                && (!country.hasPath() || services.paths.registry().allowChange());
        Runnable action = allowed ? () -> choose(path) : null;
        Lore lore = lore().add("item-path-choose-lore")
                .addIf(!services.paths.registry().allowChange(), "path-choose-final")
                .addIf(!allowed, leaderOnly && !country.isLeader(viewer.getUniqueId())
                        ? "gui-not-leader" : "item-path-choose-locked");
        set(layout.slot("choose", 40), Icons.of(allowed
                        ? layout.material("choose", Material.LIME_CONCRETE)
                        : layout.raw("items.choose.locked-material", Material.GRAY_CONCRETE))
                .name(lang().component("item-path-choose-name", "path", path.getDisplay()))
                .lore(lore.build())
                .build(), action);
    }

    private void choose(Path path) {
        Runnable action = () -> actions().choosePath(viewer, path.getId());
        if (services.paths.registry().allowChange()) {
            act(action);
            return;
        }
        new ConfirmMenu(services, viewer, this, header(path, false), "confirm-path", action,
                "path", path.getDisplay()).openLater();
    }
}
