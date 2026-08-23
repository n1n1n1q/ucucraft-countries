package com.ucucraft.countries.era.debuff;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.attribute.AttributeModifier.Operation;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import com.ucucraft.countries.era.EraDebuffs;
import com.ucucraft.countries.era.EraManager;

/**
 * Mining speed is the one axis vanilla exposes as an attribute, so it is held on the player
 * as a transient modifier of our own rather than written onto any item.
 */
public final class EraDebuffTask implements Runnable {

    private final EraManager eras;
    private final NamespacedKey key;

    public EraDebuffTask(Plugin plugin, EraManager eras) {
        this.eras = eras;
        this.key = new NamespacedKey(plugin, "era.mining-speed");
    }

    @Override
    public void run() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            apply(player);
        }
    }

    private void apply(Player player) {
        AttributeInstance instance = player.getAttribute(Attribute.BLOCK_BREAK_SPEED);
        if (instance == null) {
            return;
        }
        double multiplier = eras.debuff(player, EraDebuffs.MINING_SPEED);
        double amount = multiplier - 1.0;
        AttributeModifier existing = instance.getModifier(key);
        if (amount == 0) {
            if (existing != null) {
                instance.removeModifier(existing);
            }
            return;
        }
        if (existing != null) {
            if (existing.getAmount() == amount) {
                return;
            }
            instance.removeModifier(existing);
        }
        instance.addTransientModifier(new AttributeModifier(key, amount, Operation.MULTIPLY_SCALAR_1));
    }
}
