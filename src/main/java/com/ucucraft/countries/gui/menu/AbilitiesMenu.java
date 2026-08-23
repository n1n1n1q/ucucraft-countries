package com.ucucraft.countries.gui.menu;

import java.util.List;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.ListMenu;
import com.ucucraft.countries.gui.Lore;
import com.ucucraft.countries.gui.Materials;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.path.buff.AbilityBuff;

/** Unlocked path abilities with live cooldowns; clicking fires one. */
public final class AbilitiesMenu extends ListMenu<AbilityBuff> {

    public AbilitiesMenu(Services services, Player viewer, Menu parent) {
        super(services, viewer, parent);
    }

    @Override
    protected String id() {
        return "abilities";
    }

    @Override
    protected int rows() {
        return layout().rows(3);
    }

    @Override
    public boolean live() {
        return true;
    }

    @Override
    protected List<AbilityBuff> values() {
        Country country = country();
        return country == null ? List.of() : services.paths.abilities(country);
    }

    @Override
    protected ItemStack icon(AbilityBuff ability) {
        Country country = country();
        long cooldown = country == null ? 0 : services.paths.cooldownLeft(country, ability);
        boolean available = country != null
                && ability.scope().test(services.paths.context(viewer, country));
        boolean ready = cooldown <= 0 && available;

        Lore lore = lore();
        for (AbilityBuff.TimedPotion potion : ability.effects()) {
            lore.add("ability-effect",
                    "potion", Texts.pretty(potion.type().getKey().getKey()),
                    "level", String.valueOf(potion.amplifier() + 1),
                    "seconds", String.valueOf(potion.seconds()));
        }
        lore.add(switch (ability.target()) {
            case SELF -> "ability-target-self";
            case NEARBY -> "ability-target-nearby";
            case COUNTRY -> "ability-target-country";
        }, "radius", String.valueOf((int) ability.radius()));
        lore.add("ability-cooldown-line", "time", Texts.time(ability.cooldownSeconds()));
        lore.add("ability-scope", "scope", PathEffects.scope(ability.scope(), lang()));
        lore.blank();
        if (!available) {
            lore.add("ability-out-of-scope");
        } else if (ready) {
            lore.add("ability-ready");
        } else {
            lore.add("ability-cooling", "time", Texts.time(cooldown));
        }

        Material material = ready
                ? Materials.of(ability.icon(), gui().icon("ability-icon", Material.BLAZE_POWDER))
                : available ? layout().material("cooling", Material.GRAY_DYE)
                : layout().material("unavailable", Material.BARRIER);
        return Icons.of(material)
                .amount(cooldown > 0 ? (int) Math.min(64, cooldown) : 1)
                .name(Icons.mini(ability.display()))
                .lore(lore.build())
                .glow(ready)
                .build();
    }

    @Override
    protected void click(AbilityBuff ability, ClickType type) {
        close();
        actions().useAbility(viewer, ability.id());
    }
}
