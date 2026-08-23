package com.ucucraft.countries.war;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.potion.PotionEffectType;

import com.ucucraft.countries.config.Sections;

/** war.yml: the buff granted for winning a war and the debuff granted for losing one. */
public final class WarEffectRegistry {

    private final Plugin plugin;
    private WarEffect win = WarEffect.NONE;
    private WarEffect loss = WarEffect.NONE;

    public WarEffectRegistry(Plugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "war.yml");
        if (!file.exists()) {
            plugin.saveResource("war.yml", false);
        }
        FileConfiguration config = YamlConfiguration.loadConfiguration(file);
        win = parse(config.getConfigurationSection("win"));
        loss = parse(config.getConfigurationSection("loss"));
    }

    private WarEffect parse(ConfigurationSection section) {
        if (section == null) {
            return WarEffect.NONE;
        }
        List<WarEffect.TimedPotion> potions = new ArrayList<>();
        for (Map<?, ?> raw : section.getMapList("player-effects")) {
            ConfigurationSection potion = Sections.of(raw);
            PotionEffectType type = potionType(potion.getString("type", ""));
            if (type == null) {
                plugin.getLogger().warning("Unknown potion type in war.yml player-effects");
                continue;
            }
            potions.add(new WarEffect.TimedPotion(type, potion.getInt("amplifier", 0)));
        }
        return new WarEffect(section.getLong("duration-seconds", 0),
                section.getBoolean("disable-path-buffs", false),
                section.getInt("claim-limit-delta", 0), potions);
    }

    private PotionEffectType potionType(String name) {
        try {
            NamespacedKey key = NamespacedKey.minecraft(name.trim().toLowerCase());
            return Registry.POTION_EFFECT_TYPE.get(key);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public WarEffect win() {
        return win;
    }

    public WarEffect loss() {
        return loss;
    }
}
