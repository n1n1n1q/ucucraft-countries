package com.ucucraft.countries.gui.menu;

import java.util.List;
import java.util.Map;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.era.requirement.Requirement;
import com.ucucraft.countries.era.requirement.ResourceRequirement;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.Layout;
import com.ucucraft.countries.gui.Materials;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.vault.CountryVault;

/** Era progress: what the next era needs, and the two ways to move it forward. */
public final class EraMenu extends Menu {

    private static final List<Integer> DEFAULT_SLOTS = List.of(28, 29, 30, 31, 32, 33, 34);

    public EraMenu(Services services, Player viewer, Menu parent) {
        super(services, viewer, parent);
    }

    @Override
    protected String id() {
        return "era";
    }

    @Override
    protected void build() {
        Country country = country();
        if (country == null || services.eras.registry().isEmpty()) {
            close();
            return;
        }
        Layout layout = layout();
        Era current = services.eras.eraOf(country);
        Era next = services.eras.nextEra(country);

        set(layout.slot("current", 4), Icons.of(eraMaterial(current, layout, "current"))
                .name(Icons.mini(current.getDisplay()))
                .lore(lore().add("item-era-current-lore",
                        "era", current.getDisplay(),
                        "chunks", Texts.chunks(services, country),
                        "limit", Texts.limit(services, country)).build())
                .glow(true)
                .build());

        if (next == null) {
            set(layout.slot("next", 13), Icons.of(layout.material("next", Material.NETHER_STAR))
                    .name(lang().component("item-era-max-name"))
                    .lore(lore().add("item-era-max-lore").build())
                    .build());
        } else {
            set(layout.slot("next", 13), Icons.of(eraMaterial(next, layout, "next"))
                    .name(lang().component("item-era-next-name", "era", next.getDisplay()))
                    .lore(lore().add("item-era-next-lore",
                            "era", next.getDisplay(),
                            "met", String.valueOf(Texts.requirementsMet(services, country)),
                            "total", String.valueOf(next.getRequirements().size())).build())
                    .build());
            requirements(country, next, layout);
            ascend(country, layout);
        }

        set(layout.slot("ladder", 45), Icons.of(layout.material("ladder", Material.BOOK))
                .name(lang().component("item-era-ladder-name"))
                .lore(lore().add("item-era-ladder-lore").build())
                .build(), () -> new EraListMenu(services, viewer, this).openLater());
        backButton(layout.slot("back", 49));
    }

    private void requirements(Country country, Era next, Layout layout) {
        List<Integer> slots = layout.slots("requirement-slots", DEFAULT_SLOTS);
        List<Requirement> requirements = next.getRequirements();
        for (int i = 0; i < slots.size() && i < requirements.size(); i++) {
            Requirement requirement = requirements.get(i);
            boolean deposit = requirement instanceof ResourceRequirement
                    && layout.flag("deposit-on-click", true);
            Runnable action = deposit
                    ? () -> act(() -> deposit((ResourceRequirement) requirement, country))
                    : null;
            set(slots.get(i), requirementIcon(requirement, country, layout, deposit), action);
        }
    }

    private ItemStack requirementIcon(Requirement requirement, Country country, Layout layout, boolean deposit) {
        boolean met = requirement.isMet(country);
        Material material = layout.raw("requirement-icons." + requirement.type(), fallbackIcon(requirement));
        int amount = 1;
        var lore = lore();
        if (requirement instanceof ResourceRequirement resource) {
            CountryVault vault = services.vaults.get(country);
            for (Map.Entry<Material, Integer> entry : resource.getItems().entrySet()) {
                int needed = resource.required(country, entry.getValue());
                int have = Math.min(vault.count(entry.getKey()), needed);
                lore.raw("<gray>" + Texts.pretty(entry.getKey()) + " <white>" + have + "/" + needed);
                if (material == Material.CHEST) {
                    material = entry.getKey();
                    amount = Math.max(1, needed - have);
                }
            }
        }
        lore.add(met ? "era-requirement-met" : "era-requirement-unmet",
                "progress", requirement.progress(country));
        lore.addIf(deposit && !met, "era-deposit-hint");
        return Icons.of(material)
                .amount(amount)
                .name(Icons.mini(requirement.describe(services.eraMessages, country)))
                .lore(lore.build())
                .glow(met)
                .build();
    }

    private Material fallbackIcon(Requirement requirement) {
        return switch (requirement.type()) {
            case "statistic" -> Material.PAPER;
            case "time_in_era" -> Material.CLOCK;
            case "members" -> Material.PLAYER_HEAD;
            case "admin" -> Material.WRITTEN_BOOK;
            default -> Material.CHEST;
        };
    }

    private void ascend(Country country, Layout layout) {
        if (layout.flag("hide-ascend-on-auto", false) && services.eras.autoAdvance()) {
            return;
        }
        boolean ready = services.eras.isReady(country);
        set(layout.slot("ascend", 40), Icons.of(ready
                        ? layout.material("ascend", Material.LIME_DYE)
                        : layout.raw("items.ascend.locked-material", Material.GRAY_DYE))
                .name(lang().component(ready ? "era-ascend-ready" : "era-ascend-locked",
                        "era", Texts.nextEra(services, country),
                        "count", String.valueOf(services.eras.unmet(country).size())))
                .lore(lore().add("item-ascend-lore").build())
                .glow(ready)
                .build(), () -> act(() -> actions().advanceEra(viewer)));
    }

    /** Moves what the vault still needs out of the player's inventory. */
    private void deposit(ResourceRequirement requirement, Country country) {
        CountryVault vault = services.vaults.get(country);
        int moved = 0;
        for (Map.Entry<Material, Integer> entry : requirement.getItems().entrySet()) {
            Material material = entry.getKey();
            int missing = requirement.required(country, entry.getValue()) - vault.count(material);
            int available = Math.min(missing, count(material));
            if (available <= 0) {
                continue;
            }
            var leftInInventory = viewer.getInventory().removeItem(new ItemStack(material, available));
            int notRemoved = leftInInventory.values().stream().mapToInt(ItemStack::getAmount).sum();
            int taken = available - notRemoved;
            if (taken <= 0) {
                continue;
            }
            int leftover = vault.add(new ItemStack(material, taken));
            if (leftover > 0) {
                viewer.getInventory().addItem(new ItemStack(material, leftover));
                services.eraMessages.send(viewer, "vault-full", "amount", String.valueOf(leftover));
            }
            int stored = taken - leftover;
            if (stored > 0) {
                moved += stored;
                services.eraMessages.send(viewer, "vault-deposited",
                        "amount", String.valueOf(stored), "item", Texts.pretty(material));
            }
        }
        if (moved > 0) {
            services.vaults.save();
            services.eras.checkAuto(country);
            sound("success");
        } else {
            lang().send(viewer, "deposit-nothing");
            sound("error");
        }
    }

    private int count(Material material) {
        int total = 0;
        for (ItemStack stack : viewer.getInventory().all(material).values()) {
            total += stack.getAmount();
        }
        return total;
    }

    private Material eraMaterial(Era era, Layout layout, String key) {
        return Materials.icon(era.getIcon(), era.getId(),
                layout.material(key, gui().icon("era-icon", Material.AMETHYST_SHARD)));
    }
}
