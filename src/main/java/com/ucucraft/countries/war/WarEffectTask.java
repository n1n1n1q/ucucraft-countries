package com.ucucraft.countries.war;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;

import com.ucucraft.countries.config.PluginConfig;
import com.ucucraft.countries.manager.CountryManager;
import com.ucucraft.countries.model.Country;

/** Keeps the war win/loss potion effects refreshed on online players of affected countries. */
public final class WarEffectTask implements Runnable {

    private final PluginConfig config;
    private final WarEffectManager effects;
    private final CountryManager countries;

    public WarEffectTask(PluginConfig config, WarEffectManager effects, CountryManager countries) {
        this.config = config;
        this.effects = effects;
        this.countries = countries;
    }

    @Override
    public void run() {
        int duration = (int) (config.warEffectIntervalSeconds() * 2 * 20) + 20;
        for (Player player : Bukkit.getOnlinePlayers()) {
            Country country = countries.getByPlayer(player.getUniqueId());
            if (country == null) {
                continue;
            }
            if (effects.hasActiveBuff(country)) {
                apply(player, effects.registry().win(), duration);
            }
            if (effects.hasActiveDebuff(country)) {
                apply(player, effects.registry().loss(), duration);
            }
        }
    }

    private void apply(Player player, WarEffect effect, int duration) {
        for (WarEffect.TimedPotion potion : effect.potionEffects()) {
            player.addPotionEffect(new PotionEffect(potion.type(), duration, potion.amplifier()));
        }
    }
}
