package com.ucucraft.countries.era;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.plugin.Plugin;

import com.ucucraft.countries.config.Sections;
import com.ucucraft.countries.era.requirement.Requirement;
import com.ucucraft.countries.era.requirement.RequirementFactory;
import com.ucucraft.countries.path.PathRegistry;
import com.ucucraft.countries.vault.VaultManager;

public final class EraRegistry {

    private static final String WILDCARD = "*";

    private final Plugin plugin;
    private final VaultManager vaults;
    private final PathRegistry paths;
    private final List<Era> eras = new ArrayList<>();
    private final EraGate<Material> materials = new EraGate<>();
    private final EraGate<EntityType> tames = new EraGate<>();
    private final EraGate<EntityType> breeds = new EraGate<>();
    private final EraGate<EntityType> trades = new EraGate<>();
    private FileConfiguration config;

    public EraRegistry(Plugin plugin, VaultManager vaults, PathRegistry paths) {
        this.plugin = plugin;
        this.vaults = vaults;
        this.paths = paths;
    }

    public void load() {
        eras.clear();
        materials.clear();
        tames.clear();
        breeds.clear();
        trades.clear();

        File file = new File(plugin.getDataFolder(), "eras.yml");
        if (!file.exists()) {
            plugin.saveResource("eras.yml", false);
        }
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
            eras.add(new Era(id, index, section.getString("display", id), section.getString("icon"),
                    requirements, claimLimit(section, id), debuffs(section, id), classes(section)));
            readMaterials(section, index);
            readEntities(section, "unlocks-tame", tames, index);
            readEntities(section, "unlocks-breed", breeds, index);
            readEntities(section, "unlocks-trade", trades, index);
            index++;
        }
        if (eras.isEmpty()) {
            plugin.getLogger().warning("No eras defined in eras.yml; era gating is disabled");
        }
    }

    private EraClaimLimit claimLimit(ConfigurationSection section, String id) {
        Object raw = section.get("base-chunk-limit");
        int perPlayer = section.getInt("additional-chunks-per-player", 0);
        if (raw instanceof Number number) {
            return new EraClaimLimit(true, number.intValue(), perPlayer);
        }
        if (raw == null) {
            return new EraClaimLimit(true, -1, perPlayer);
        }
        String text = raw.toString().trim().toLowerCase(Locale.ROOT);
        if (text.equals("none") || text.equals("false") || text.equals("forbidden")) {
            return EraClaimLimit.FORBIDDEN;
        }
        plugin.getLogger().warning("Era '" + id + "' has an unreadable base-chunk-limit '" + raw
                + "'; falling back to config.yml");
        return new EraClaimLimit(true, -1, perPlayer);
    }

    private EraDebuffs debuffs(ConfigurationSection section, String id) {
        ConfigurationSection values = section.getConfigurationSection("debuffs");
        if (values == null) {
            return EraDebuffs.NONE;
        }
        boolean clamp = config.getBoolean("settings.debuffs.clamp-to-vanilla", true);
        Map<String, Double> axes = new LinkedHashMap<>();
        for (String axis : values.getKeys(false)) {
            double value = values.getDouble(axis, 1.0);
            if (value < 0) {
                plugin.getLogger().warning("Era '" + id + "' has a negative " + axis + "; ignored");
                continue;
            }
            // A higher wear multiplier is worse, so it is the one axis clamped from below.
            boolean inverted = axis.endsWith("wear");
            if (clamp) {
                value = inverted ? Math.max(1.0, value) : Math.min(1.0, value);
            }
            axes.put(axis, value);
        }
        return axes.isEmpty() ? EraDebuffs.NONE : new EraDebuffs(Map.copyOf(axes));
    }

    private EraClasses classes(ConfigurationSection section) {
        ConfigurationSection classes = section.getConfigurationSection("classes");
        if (classes == null) {
            return EraClasses.NONE;
        }
        List<String> unlocks = new ArrayList<>();
        for (String name : classes.getStringList("unlocks")) {
            unlocks.add(name.toLowerCase(Locale.ROOT));
        }
        return new EraClasses(List.copyOf(unlocks), classes.getInt("max-level", -1));
    }

    private void readMaterials(ConfigurationSection section, int index) {
        for (String name : section.getStringList("unlocks")) {
            if (WILDCARD.equals(name.trim())) {
                materials.addWildcard(index);
                continue;
            }
            Material material = Material.matchMaterial(name);
            if (material == null) {
                plugin.getLogger().warning("Unknown material '" + name + "' in eras.yml unlocks");
                continue;
            }
            materials.add(material, index);
        }
    }

    private void readEntities(ConfigurationSection section, String key, EraGate<EntityType> gate, int index) {
        for (String name : section.getStringList(key)) {
            if (WILDCARD.equals(name.trim())) {
                gate.addWildcard(index);
                continue;
            }
            EntityType type = entityType(name);
            if (type == null) {
                plugin.getLogger().warning("Unknown entity type '" + name + "' in eras.yml " + key);
                continue;
            }
            gate.add(type, index);
        }
    }

    private EntityType entityType(String name) {
        try {
            return EntityType.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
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
        return materials.requiredIndex(material);
    }

    public EraGate<EntityType> tames() {
        return tames;
    }

    public EraGate<EntityType> breeds() {
        return breeds;
    }

    public EraGate<EntityType> trades() {
        return trades;
    }

    public FileConfiguration config() {
        return config;
    }
}
