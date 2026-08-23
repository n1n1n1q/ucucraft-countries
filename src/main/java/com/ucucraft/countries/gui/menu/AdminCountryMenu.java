package com.ucucraft.countries.gui.menu;

import java.util.List;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.Layout;
import com.ucucraft.countries.gui.ListMenu;
import com.ucucraft.countries.gui.Materials;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.path.Path;

/** One country seen by an admin: era, path, criteria and its vault. */
public final class AdminCountryMenu extends Menu {

    private final Country target;

    public AdminCountryMenu(Services services, Player viewer, Menu parent, Country target) {
        super(services, viewer, parent);
        this.target = target;
    }

    @Override
    protected String id() {
        return "admin-country";
    }

    @Override
    protected String[] titlePlaceholders() {
        return new String[]{"country", target.getName()};
    }

    private Country current() {
        return services.countries.getById(target.getId());
    }

    @Override
    protected void build() {
        Country country = current();
        if (country == null) {
            lang().send(viewer, "gui-country-gone");
            close();
            return;
        }
        Layout layout = layout();

        set(layout.slot("summary", 4),
                Icons.of(layout.material("summary", gui().icon("country-icon", Material.WHITE_BANNER)))
                        .name(Icons.mini(country.getName()))
                        .lore(lore().add("item-info-lore",
                                        "country", country.getName(),
                                        "leader", country.getLeaderName(),
                                        "era", Texts.era(services, country),
                                        "path", Texts.path(services, country),
                                        "members", String.valueOf(country.getMembers().size()),
                                        "chunks", Texts.chunks(services, country),
                                        "limit", Texts.limit(services, country))
                                .add("item-info-diplomacy",
                                        "allies", String.valueOf(country.getAllies().size()),
                                        "wars", String.valueOf(country.getWars().size()))
                                .build())
                        .build());

        eraControls(layout, country);

        set(layout.slot("path", 22), Icons.of(layout.material("path", gui().icon("path-icon", Material.COMPASS)))
                .name(lang().component("item-admin-path-name", "path", Texts.path(services, country)))
                .lore(lore().add("item-admin-path-lore").build())
                .build(), () -> pathPicker(country).openLater());

        set(layout.slot("criteria", 24), Icons.of(layout.material("criteria", Material.WRITTEN_BOOK))
                .name(lang().component("item-admin-criteria-name"))
                .lore(lore().add("item-admin-criteria-lore").build())
                .build(), () -> new AdminCriteriaMenu(services, viewer, this, country).openLater());

        set(layout.slot("vault", 40), Icons.of(layout.material("vault", Material.CHEST))
                .name(lang().component("item-admin-vault-name"))
                .lore(lore().add("item-admin-vault-lore").build())
                .build(), () -> {
            close();
            actions().openVault(viewer, country);
        });

        backButton(layout.slot("back", 49));
    }

    private void eraControls(Layout layout, Country country) {
        List<Era> eras = services.eras.registry().all();
        if (eras.isEmpty()) {
            return;
        }
        Era era = services.eras.eraOf(country);
        set(layout.slot("era", 20), Icons.of(Materials.icon(era.getIcon(), era.getId(),
                        gui().icon("era-icon", Material.AMETHYST_SHARD)))
                .name(lang().component("item-admin-era-name", "era", era.getDisplay()))
                .lore(lore().add("item-admin-era-lore").build())
                .build(), () -> eraPicker(country).openLater());

        if (era.getIndex() > 0) {
            set(layout.slot("era-previous", 19), Icons.of(layout.material("era-previous", Material.ARROW))
                    .name(lang().component("item-admin-era-previous-name"))
                    .build(), () -> act(() -> setEra(country, eras.get(era.getIndex() - 1))));
        }
        if (era.getIndex() < eras.size() - 1) {
            set(layout.slot("era-next", 21), Icons.of(layout.material("era-next", Material.ARROW))
                    .name(lang().component("item-admin-era-next-name"))
                    .build(), () -> act(() -> setEra(country, eras.get(era.getIndex() + 1))));
        }
    }

    private ListMenu<Era> eraPicker(Country country) {
        return ListMenu.of(services, viewer, this, "era-list",
                () -> services.eras.registry().all(),
                era -> Icons.of(Materials.icon(era.getIcon(), era.getId(),
                                gui().icon("era-icon", Material.AMETHYST_SHARD)))
                        .name(Icons.mini(era.getDisplay()))
                        .lore(lore().add("item-admin-era-set-lore").build())
                        .glow(era.getIndex() == country.getEraIndex())
                        .build(),
                (era, type) -> {
                    setEra(country, era);
                    back();
                });
    }

    private ListMenu<Path> pathPicker(Country country) {
        return new ListMenu<Path>(services, viewer, this) {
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
                return Icons.of(Materials.icon(path.getIcon(), path.getId(),
                                gui().icon("path-icon", Material.COMPASS)))
                        .name(Icons.mini(path.getDisplay()))
                        .lore(lore().add("item-admin-path-set-lore").build())
                        .glow(path.getId().equalsIgnoreCase(country.getPathId()))
                        .build();
            }

            @Override
            protected void click(Path path, ClickType type) {
                setPath(country, path.getId());
                back();
            }

            @Override
            protected void decorate() {
                set(layout().slot("clear", rows() * 9 - 4),
                        Icons.of(layout().material("clear", Material.BARRIER))
                                .name(lang().component("item-admin-path-clear-name"))
                                .build(), () -> {
                            setPath(country, "none");
                            back();
                        });
            }
        };
    }

    private void setEra(Country country, Era era) {
        viewer.performCommand("countryadmin setera " + country.getName() + " " + era.getId());
    }

    private void setPath(Country country, String pathId) {
        viewer.performCommand("countryadmin setpath " + country.getName() + " " + pathId);
    }
}
