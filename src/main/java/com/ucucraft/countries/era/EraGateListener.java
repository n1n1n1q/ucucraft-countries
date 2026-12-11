package com.ucucraft.countries.era;

import org.bukkit.inventory.EquipmentSlot;
import io.papermc.paper.event.entity.EntityEquipmentChangedEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.Action;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;

public final class EraGateListener implements Listener {

    private final Services services;
    private final Map<UUID, Long> lastMessage = new HashMap<>();

    public EraGateListener(Services services) {
        this.services = services;
    }

    /** True when the player may not use the material; also sends the rate-limited notice. */
    private boolean blocked(Player player, Material material) {
        if (material == null || material.isAir()) {
            return false;
        }
        if (services.eras.isAllowed(player, material)) {
            return false;
        }
        notifyLocked(player, material);
        return true;
    }

    private void notifyLocked(Player player, Material material) {
        long now = System.currentTimeMillis();
        Long last = lastMessage.get(player.getUniqueId());
        if (last != null && now - last < services.eras.gateCooldownMs()) {
            return;
        }
        lastMessage.put(player.getUniqueId(), now);
        Era required = services.eras.registry()
                .byIndex(services.eras.registry().requiredIndex(material));
        services.eraMessages.send(player, "era-locked",
                "item", material.name().toLowerCase().replace('_', ' '),
                "era", required != null ? required.getDisplay() : "?");
    }

    @EventHandler(ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (!services.eras.gateEnabled("craft") || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        ItemStack result = event.getRecipe().getResult();
        if (blocked(player, result.getType())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!services.eras.gateEnabled("place")) {
            return;
        }
        if (blocked(event.getPlayer(), event.getBlockPlaced().getType())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (!services.eras.gateEnabled("use")) return;
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null
                && event.getClickedBlock().getType() == Material.ENCHANTING_TABLE && blocked(event.getPlayer(), Material.ENCHANTING_TABLE)) {
            event.setCancelled(true);
            return;
        }
        if (event.getItem() == null) {
            return;
        }
        if (blocked(event.getPlayer(), event.getItem().getType())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMine(BlockBreakEvent event) {
        Player player = event.getPlayer();
        if (services.eras.gateEnabled("use") && blocked(player, player.getInventory().getItemInMainHand().getType()))
            event.setCancelled(true);
    }

    @EventHandler
    public void onEquip(EntityEquipmentChangedEvent event) {
        if (!(event.getEntity() instanceof Player player) || !services.eras.gateEnabled("use")) return;
        for (var slot : event.getEquipmentChanges().keySet()) {
            if (slot == EquipmentSlot.HEAD || slot == EquipmentSlot.CHEST
                    || slot == EquipmentSlot.LEGS || slot == EquipmentSlot.FEET) {
                var inv = player.getInventory();
                var worn = inv.getItem(slot);
                if (worn != null && blocked(player, worn.getType())) {
                    var returned = worn.clone();
                    inv.setItem(slot, null);
                    for (var excess : inv.addItem(returned).values()) player.getWorld().dropItemNaturally(player.getLocation(), excess);
                }
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (!services.eras.gateEnabled("use") || !(event.getDamager() instanceof Player player)) {
            return;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (blocked(player, hand.getType())) {
            event.setCancelled(true);
        }
    }
}
