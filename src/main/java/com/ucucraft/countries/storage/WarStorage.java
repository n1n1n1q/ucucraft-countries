package com.ucucraft.countries.storage;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import com.ucucraft.countries.model.War;
import com.ucucraft.countries.model.WarStatus;

public final class WarStorage {

    private final Plugin plugin;
    private final File file;

    public WarStorage(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "wars.yml");
    }

    public List<War> loadAll() {
        List<War> result = new ArrayList<>();
        if (!file.exists()) {
            return result;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("wars");
        if (root == null) {
            return result;
        }
        for (String key : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(key);
            if (section == null) {
                continue;
            }
            String countryARaw = section.getString("country-a");
            String countryBRaw = section.getString("country-b");
            String declaredByRaw = section.getString("declared-by");
            if (countryARaw == null || countryBRaw == null || declaredByRaw == null) {
                continue;
            }
            String winnerRaw = section.getString("winner");
            Long endedAt = section.contains("ended-at") ? section.getLong("ended-at") : null;
            result.add(new War(UUID.fromString(key), UUID.fromString(countryARaw), UUID.fromString(countryBRaw),
                    UUID.fromString(declaredByRaw), section.getLong("started-at"),
                    WarStatus.valueOf(section.getString("status", "ACTIVE")), endedAt,
                    winnerRaw != null ? UUID.fromString(winnerRaw) : null));
        }
        return result;
    }

    public void saveAll(Collection<War> wars) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (War war : wars) {
            String path = "wars." + war.getId();
            yaml.set(path + ".country-a", war.getCountryA().toString());
            yaml.set(path + ".country-b", war.getCountryB().toString());
            yaml.set(path + ".declared-by", war.getDeclaredBy().toString());
            yaml.set(path + ".started-at", war.getStartedAt());
            yaml.set(path + ".status", war.getStatus().name());
            if (war.getEndedAt() != null) {
                yaml.set(path + ".ended-at", war.getEndedAt());
            }
            if (war.getWinner() != null) {
                yaml.set(path + ".winner", war.getWinner().toString());
            }
        }
        try {
            if (!plugin.getDataFolder().exists()) {
                plugin.getDataFolder().mkdirs();
            }
            yaml.save(file);
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save wars.yml", e);
        }
    }
}
