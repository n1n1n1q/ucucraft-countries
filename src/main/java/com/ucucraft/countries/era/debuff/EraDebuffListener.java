package com.ucucraft.countries.era.debuff;

import java.util.EnumSet;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import com.ucucraft.countries.era.EraDebuffs;
import com.ucucraft.countries.era.EraManager;

/**
 * The quality gradient. Vanilla has no "work worse" attribute, so every axis except mining
 * speed is a separate event handler; nothing is written onto the item, everything is
 * decided from the era of the player holding it.
 */
public final class EraDebuffListener implements Listener {

    private static final Set<Material> TILLABLE = EnumSet.of(Material.DIRT, Material.GRASS_BLOCK,
            Material.COARSE_DIRT, Material.ROOTED_DIRT, Material.DIRT_PATH);

    private final EraManager eras;
    private final EraDebuffNotifier notifier;

    public EraDebuffListener(EraManager eras, EraDebuffNotifier notifier) {
        this.eras = eras;
        this.notifier = notifier;
    }

    @EventHandler(ignoreCancelled = true)
    public void onMine(BlockBreakEvent event) {
        // The multiplier itself rides on an attribute; this only reports it on first swing.
        notifier.notify(event.getPlayer(), EraDebuffs.MINING_SPEED,
                eras.debuff(event.getPlayer(), EraDebuffs.MINING_SPEED));
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onMelee(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) {
            return;
        }
        double multiplier = eras.debuff(player, EraDebuffs.WEAPON_POWER);
        if (multiplier == 1.0) {
            return;
        }
        event.setDamage(event.getDamage() * multiplier);
        notifier.notify(player, EraDebuffs.WEAPON_POWER, multiplier);
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        double power = eras.debuff(player, EraDebuffs.BOW_POWER);
        if (power != 1.0) {
            Vector velocity = event.getProjectile().getVelocity();
            event.getProjectile().setVelocity(velocity.multiply(power));
            notifier.notify(player, EraDebuffs.BOW_POWER, power);
        }
        double speed = eras.debuff(player, EraDebuffs.BOW_SPEED);
        if (speed < 1.0 && speed > 0) {
            ItemStack bow = event.getBow();
            if (bow != null) {
                player.setCooldown(bow, cooldown(eras.bowCooldownTicks(), speed));
            }
            notifier.notify(player, EraDebuffs.BOW_SPEED, speed);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFish(PlayerFishEvent event) {
        Player player = event.getPlayer();
        switch (event.getState()) {
            case FISHING -> {
                double speed = eras.debuff(player, EraDebuffs.FISHING_SPEED);
                if (speed < 1.0 && speed > 0) {
                    FishHook hook = event.getHook();
                    hook.setWaitTime((int) (hook.getMinWaitTime() / speed), (int) (hook.getMaxWaitTime() / speed));
                    notifier.notify(player, EraDebuffs.FISHING_SPEED, speed);
                }
            }
            case CAUGHT_FISH -> {
                double yield = eras.debuff(player, EraDebuffs.FISHING_YIELD);
                if (yield < 1.0 && ThreadLocalRandom.current().nextDouble() >= yield) {
                    event.setExpToDrop(0);
                    event.setCancelled(true);
                }
                notifier.notify(player, EraDebuffs.FISHING_YIELD, yield);
            }
            default -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTill(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || block == null || event.getItem() == null) {
            return;
        }
        if (!event.getItem().getType().name().endsWith("_HOE") || !TILLABLE.contains(block.getType())) {
            return;
        }
        Player player = event.getPlayer();
        double speed = eras.debuff(player, EraDebuffs.HOE_SPEED);
        if (speed < 1.0 && speed > 0) {
            player.setCooldown(event.getItem(), cooldown(eras.hoeCooldownTicks(), speed));
            notifier.notify(player, EraDebuffs.HOE_SPEED, speed);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onWear(PlayerItemDamageEvent event) {
        Player player = event.getPlayer();
        double wear = eras.debuff(player, EraDebuffs.TOOL_WEAR);
        if (wear == 1.0) {
            return;
        }
        double damage = event.getDamage() * wear;
        int whole = (int) damage;
        // Keep the fraction honest: 1.1x on a single point of damage has to bite sometimes.
        if (ThreadLocalRandom.current().nextDouble() < damage - whole) {
            whole++;
        }
        event.setDamage(Math.max(1, whole));
        notifier.notify(player, EraDebuffs.TOOL_WEAR, wear);
    }

    /** Ticks of cooldown for a multiplier; the configured base is what 0.50 costs. */
    private int cooldown(int base, double multiplier) {
        return Math.max(1, (int) Math.round(base * (1.0 / multiplier - 1.0)));
    }
}
