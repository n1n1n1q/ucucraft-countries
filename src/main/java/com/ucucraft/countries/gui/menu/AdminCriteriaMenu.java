package com.ucucraft.countries.gui.menu;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.era.requirement.AdminRequirement;
import com.ucucraft.countries.era.requirement.Requirement;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.ListMenu;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;

/** Admin-approved criteria of the country's next era; clicking one toggles it. */
public final class AdminCriteriaMenu extends ListMenu<AdminRequirement> {

    private final Country target;

    public AdminCriteriaMenu(Services services, Player viewer, Menu parent, Country target) {
        super(services, viewer, parent);
        this.target = target;
    }

    @Override
    protected String id() {
        return "admin-criteria";
    }

    @Override
    protected int rows() {
        return layout().rows(3);
    }

    @Override
    protected String[] titlePlaceholders() {
        return new String[]{"country", target.getName()};
    }

    private Country current() {
        return services.countries.getById(target.getId());
    }

    @Override
    protected List<AdminRequirement> values() {
        List<AdminRequirement> list = new ArrayList<>();
        Country country = current();
        Era next = country == null ? null : services.eras.nextEra(country);
        if (next == null) {
            return list;
        }
        for (Requirement requirement : next.getRequirements()) {
            if (requirement instanceof AdminRequirement admin) {
                list.add(admin);
            }
        }
        return list;
    }

    @Override
    protected ItemStack icon(AdminRequirement requirement) {
        Country country = current();
        boolean done = country != null && requirement.isMet(country);
        return Icons.of(done
                        ? layout().material("complete", Material.LIME_DYE)
                        : layout().material("incomplete", Material.GRAY_DYE))
                .name(Icons.mini(country != null
                        ? requirement.describe(services.eraMessages, country) : requirement.getId()))
                .lore(lore()
                        .add(done ? "criteria-complete" : "criteria-incomplete")
                        .add("criteria-id", "id", requirement.getId())
                        .add(done ? "criteria-click-revoke" : "criteria-click-complete")
                        .build())
                .glow(done)
                .build();
    }

    @Override
    protected void click(AdminRequirement requirement, ClickType type) {
        Country country = current();
        if (country == null) {
            return;
        }
        String action = requirement.isMet(country) ? "revoke" : "complete";
        act(() -> viewer.performCommand("countryadmin " + action + " "
                + country.getName() + " " + requirement.getId()));
    }
}
