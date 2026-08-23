package com.ucucraft.countries.era;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Material;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityBreedEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityTameEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Merchant;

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
        Era required = services.eras.registry()
                .byIndex(services.eras.registry().requiredIndex(material));
        notifyLocked(player, "era-locked", readable(material.name()), required);
        return true;
    }

    private void notifyLocked(Player player, String key, String subject, Era required) {
        long now = System.currentTimeMillis();
        Long last = lastMessage.get(player.getUniqueId());
        if (last != null && now - last < services.eras.gateCooldownMs()) {
            return;
        }
        lastMessage.put(player.getUniqueId(), now);
        services.eraMessages.send(player, key,
                "item", subject, "entity", subject,
                "era", required != null ? required.getDisplay() : "?");
    }

    private String readable(String name) {
        return name.toLowerCase(Locale.ROOT).replace('_', ' ');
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
        if (!services.eras.gateEnabled("use") || event.getItem() == null) {
            return;
        }
        if (blocked(event.getPlayer(), event.getItem().getType())) {
            event.setCancelled(true);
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

    @EventHandler(ignoreCancelled = true)
    public void onTame(EntityTameEvent event) {
        if (!services.eras.gateEnabled("tame") || !(event.getOwner() instanceof Player player)) {
            return;
        }
        EntityType type = event.getEntity().getType();
        if (services.eras.canTame(player, type)) {
            return;
        }
        event.setCancelled(true);
        notifyLocked(player, "era-locked-tame", readable(type.name()),
                services.eras.eraGating(services.eras.registry().tames(), type));
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreed(EntityBreedEvent event) {
        if (!services.eras.gateEnabled("breed") || !(event.getBreeder() instanceof Player player)) {
            return;
        }
        EntityType type = event.getEntity().getType();
        if (services.eras.canBreed(player, type)) {
            return;
        }
        event.setCancelled(true);
        notifyLocked(player, "era-locked-breed", readable(type.name()),
                services.eras.eraGating(services.eras.registry().breeds(), type));
    }

    /** Only merchants are gated, so a wildcard in unlocks-trade cannot block every entity. */
    @EventHandler(ignoreCancelled = true)
    public void onTrade(PlayerInteractEntityEvent event) {
        if (!services.eras.gateEnabled("trade")) {
            return;
        }
        Entity entity = event.getRightClicked();
        if (!(entity instanceof Merchant) || !(entity instanceof LivingEntity)) {
            return;
        }
        Player player = event.getPlayer();
        EntityType type = entity.getType();
        if (services.eras.canTrade(player, type)) {
            return;
        }
        event.setCancelled(true);
        notifyLocked(player, "era-locked-trade", readable(type.name()),
                services.eras.eraGating(services.eras.registry().trades(), type));
    }
}
