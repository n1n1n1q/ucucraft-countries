package com.ucucraft.countries.era;

import com.ucucraft.countries.config.ConfigText;
import java.util.Set;
import java.util.HexFormat;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.io.IOException;
import java.nio.file.StandardCopyOption;
import java.nio.file.Files;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import com.ucucraft.countries.config.Sections;
import com.ucucraft.countries.era.requirement.Requirement;
import com.ucucraft.countries.era.requirement.RequirementFactory;
import com.ucucraft.countries.path.PathRegistry;
import com.ucucraft.countries.vault.VaultManager;

public final class EraRegistry {

    private final Plugin plugin;
    private final VaultManager vaults;
    private final PathRegistry paths;
    private final List<Era> eras = new ArrayList<>();
    private final Map<Material, Integer> gated = new HashMap<>();
    private FileConfiguration config;

    public EraRegistry(Plugin plugin, VaultManager vaults, PathRegistry paths) {
        this.plugin = plugin;
        this.vaults = vaults;
        this.paths = paths;
    }

    public void load() {
        eras.clear();
        gated.clear();

        File file = new File(plugin.getDataFolder(), "eras.yml");
        if (!file.exists()) {
            plugin.saveResource("eras.yml", false);
        }
        upgradeStockPreset(file);
        config = YamlConfiguration.loadConfiguration(file);

        RequirementFactory factory = new RequirementFactory(vaults, paths, plugin.getLogger());
        List<Map<?, ?>> raw = config.getMapList("eras");
        int index = 0;
        for (Map<?, ?> entry : raw) {
            ConfigurationSection section = Sections.of(entry);
            String id = section.getString("id");
            if (id == null) {
                plugin.getLogger().warning("Era at position " + index + " has no id, skipping");
                continue;
            }
            List<Requirement> requirements = new ArrayList<>();
            for (Map<?, ?> reqEntry : section.getMapList("requirements")) {
                Requirement requirement = factory.create(Sections.of(reqEntry));
                if (requirement != null) {
                    requirements.add(requirement);
                }
            }
            int baseLimit = section.getInt("base-chunk-limit", -1);
            int chunksPerPlayer = section.getInt("additional-chunks-per-player", 0);
            var caps = new HashMap<String, Integer>();
            var limits = section.getConfigurationSection("vault-caps");
            if (limits != null) {
                for (String key : limits.getKeys(false)) caps.put(key, limits.getInt(key));
            }
            Material icon = Material.matchMaterial(section.getString("icon", ""));
            if (icon == null || !icon.isItem()) icon = defaultIcon(id, section.getStringList("unlocks"));
            String sprite = section.getString("sprite", "block/" + icon.getKey().getKey());
            eras.add(new Era(id, index, ConfigText.display("era." + id, section.getString("display", id)), requirements, baseLimit, chunksPerPlayer, caps,
                    icon, sprite));
            for (String name : section.getStringList("unlocks")) {
                Material material = Material.matchMaterial(name);
                if (material == null) {
                    plugin.getLogger().warning("Unknown material '" + name + "' in eras.yml unlocks");
                    continue;
                }
                gated.merge(material, index, Math::min);
            }
            index++;
        }
        if (eras.isEmpty()) {
            plugin.getLogger().warning("No eras defined in eras.yml; era gating is disabled");
        }
    }

    /** Guesses an icon for eras.yml files written before eras had one. */
    private static Material defaultIcon(String id, List<String> unlocks) {
        String lower = id.toLowerCase();
        for (String word : List.of("netherite", "diamond", "gold", "iron", "copper", "emerald", "redstone")) {
            if (lower.contains(word)) return Material.valueOf(word.toUpperCase() + "_BLOCK");
        }
        if (lower.contains("stone")) return Material.COBBLESTONE;
        for (String name : unlocks) {
            Material material = Material.matchMaterial(name);
            if (material != null && material.isBlock() && material.isOccluding()) return material;
        }
        return Material.BOOKSHELF;
    }

    private void upgradeStockPreset(File file) {
        try {
            var path = file.toPath();
            var bytes = Files.readAllBytes(path);
            var hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
            // SHA-256 of the distributed six-era progression and original stock configurations.
            if (!Set.of("0d07b9c99806b0fbbad500f54a8c22ea13c82cd262869210d3bbe0d1b602d5c8",
                    "700548d515c20a84abc8f45a269ffce9396d2cd5851f1024f0f3efd00dada968",
                    "23e41002a9399baa700ca85778ef140672d1b619228f874119891b46e3121a13").contains(hash)) return;
            try (var preset = plugin.getResource("eras.yml")) {
                if (preset == null) return;
                var temp = Files.createTempFile(path.getParent(), "era-preset-", ".tmp");
                try {
                    Files.copy(preset, temp, StandardCopyOption.REPLACE_EXISTING);
                    Files.move(temp, path, StandardCopyOption.ATOMIC_MOVE,
                            StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    Files.deleteIfExists(temp);
                }
            }
        } catch (IOException | NoSuchAlgorithmException ex) {
            plugin.getLogger().warning("Could not upgrade the stock era preset: " + ex.getMessage());
        }
    }

    void saveVaults() {
        vaults.save();
    }

    public List<Era> all() {
        return eras;
    }

    public boolean isEmpty() {
        return eras.isEmpty();
    }

    public int size() {
        return eras.size();
    }

    public Era byIndex(int index) {
        if (eras.isEmpty()) {
            return null;
        }
        return eras.get(Math.max(0, Math.min(index, eras.size() - 1)));
    }

    public Era byId(String id) {
        for (Era era : eras) {
            if (era.getId().equalsIgnoreCase(id)) {
                return era;
            }
        }
        return null;
    }

    /** Minimum era index needed to craft/place/use the material; 0 when never gated. */
    public int requiredIndex(Material material) {
        return gated.getOrDefault(material, 0);
    }

    /** Materials the era at this index unlocks, by name. */
    public List<Material> unlocks(int index) {
        List<Material> result = new ArrayList<>();
        for (Map.Entry<Material, Integer> entry : gated.entrySet()) {
            if (entry.getValue() == index) result.add(entry.getKey());
        }
        result.sort(java.util.Comparator.comparing(Material::name));
        return result;
    }

    public FileConfiguration config() {
        return config;
    }
}
