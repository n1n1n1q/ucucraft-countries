package com.ucucraft.countries.gui.menu;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.ConfirmMenu;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.Layout;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.manager.DiplomacyManager.Kind;
import com.ucucraft.countries.model.Country;

/** Everything one country can do to another; buttons follow the current relation. */
public final class DiploCountryMenu extends Menu {

    private final Country target;

    public DiploCountryMenu(Services services, Player viewer, Menu parent, Country target) {
        super(services, viewer, parent);
        this.target = target;
    }

    @Override
    protected String id() {
        return "diplo-country";
    }

    @Override
    protected int rows() {
        return layout().rows(3);
    }

    @Override
    protected String[] titlePlaceholders() {
        return new String[]{"country", target.getName()};
    }

    @Override
    protected void build() {
        Country own = country();
        Country other = services.countries.getById(target.getId());
        if (own == null || other == null) {
            lang().send(viewer, "gui-country-gone");
            close();
            return;
        }
        Layout layout = layout();
        set(layout.slot("summary", 4), summary(own, other));

        boolean allied = own.isAllied(other.getId());
        boolean atWar = own.isAtWar(other.getId());
        boolean allyOffer = services.diplomacy.has(own.getId(), Kind.ALLY, other.getId());
        boolean peaceOffer = services.diplomacy.has(own.getId(), Kind.PEACE, other.getId());
        String name = other.getName();

        if (allied) {
            set(layout.slot("ally", 11), button(layout, "ally-break", Material.GOLDEN_APPLE,
                    "diplo-action-ally-break", name), () -> confirm("confirm-ally-break", other,
                    () -> actions().allyBreak(viewer, name)));
        } else if (allyOffer) {
            set(layout.slot("ally", 11), button(layout, "ally-accept", Material.LIGHT_BLUE_BANNER,
                    "diplo-action-ally-accept", name), () -> act(() -> actions().allyAccept(viewer, name)));
        } else if (!atWar) {
            set(layout.slot("ally", 11), button(layout, "ally-invite", Material.BLUE_BANNER,
                    "diplo-action-ally-invite", name), () -> act(() -> actions().allyInvite(viewer, name)));
        }

        if (atWar) {
            set(layout.slot("peace", 15), button(layout, "peace",
                    peaceOffer ? Material.LIME_CONCRETE : Material.WHITE_BANNER,
                    peaceOffer ? "diplo-action-peace-accept" : "diplo-action-peace-offer", name),
                    () -> act(() -> actions().peace(viewer, name)));
        } else {
            set(layout.slot("war", 13), button(layout, "war", Material.NETHERITE_SWORD,
                    "diplo-action-war", name), () -> confirm("confirm-war", other,
                    () -> actions().declareWar(viewer, name)));
        }

        backButton(layout.slot("back", 26));
    }

    private ItemStack button(Layout layout, String key, Material fallback, String nameKey, String country) {
        return Icons.of(layout.material(key, fallback))
                .name(lang().component(nameKey, "country", country))
                .lore(lore().add("item-" + key + "-lore", "country", country).build())
                .build();
    }

    private ItemStack summary(Country own, Country other) {
        return Icons.of(layout().material("summary", gui().icon("country-icon", Material.WHITE_BANNER)))
                .name(Icons.mini(other.getName()))
                .lore(lore()
                        .add("item-info-lore",
                                "country", other.getName(),
                                "leader", other.getLeaderName(),
                                "era", Texts.era(services, other),
                                "path", Texts.path(services, other),
                                "members", String.valueOf(other.getMembers().size()),
                                "chunks", Texts.chunks(services, other),
                                "limit", Texts.limit(services, other))
                        .add(Texts.relationKey(own, other))
                        .build())
                .build();
    }

    private void confirm(String key, Country other, Runnable action) {
        new ConfirmMenu(services, viewer, this, summary(country(), other), key, action,
                "country", other.getName()).openLater();
    }
}
