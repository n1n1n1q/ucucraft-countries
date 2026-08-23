package com.ucucraft.countries.gui;

import java.io.File;

import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

/** gui.yml: layouts, icons, slots and sounds. Every key is optional; code carries defaults. */
public final class GuiConfig {

    private final Plugin plugin;
    private FileConfiguration config = new YamlConfiguration();

    public GuiConfig(Plugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        File file = new File(plugin.getDataFolder(), "gui.yml");
        if (!file.exists()) {
            plugin.saveResource("gui.yml", false);
        }
        config = YamlConfiguration.loadConfiguration(file);
        Icons.setHideAttributes(hideItemAttributes());
    }

    /** Menu icons are decoration, so vanilla's "When in Main Hand" block is noise by default. */
    public boolean hideItemAttributes() {
        return config.getBoolean("settings.hide-item-attributes", true);
    }

    public boolean enabled() {
        return config.getBoolean("settings.enabled", true);
    }

    public boolean openOnBareCommand() {
        return config.getBoolean("settings.open-on-bare-command", true);
    }

    public long inputTimeoutSeconds() {
        return Math.max(5, config.getLong("settings.input-timeout-seconds", 30));
    }

    public long refreshIntervalTicks() {
        return config.getLong("settings.refresh-interval-ticks", 20);
    }

    public boolean backButton() {
        return config.getBoolean("settings.back-button", true);
    }

    public String sound(String key) {
        return config.getString("settings.sounds." + key, "");
    }

    public float soundVolume() {
        return (float) config.getDouble("settings.sounds.volume", 1.0);
    }

    public float soundPitch() {
        return (float) config.getDouble("settings.sounds.pitch", 1.0);
    }

    public boolean fillerEnabled() {
        return config.getBoolean("settings.filler.enabled", true);
    }

    public Material filler() {
        return material("settings.filler.material", Material.GRAY_STAINED_GLASS_PANE);
    }

    public Material icon(String key, Material fallback) {
        return material("defaults." + key, fallback);
    }

    /** Column of a navigation button on the bottom row, so it fits menus of any height. */
    public int navColumn(String key, int fallback) {
        return Math.max(0, Math.min(8, config.getInt("defaults.nav." + key + ".column", fallback)));
    }

    public Material navMaterial(String key, Material fallback) {
        return material("defaults.nav." + key + ".material", fallback);
    }

    public Layout layout(String id) {
        return new Layout(config.getConfigurationSection("menus." + id));
    }

    private Material material(String path, Material fallback) {
        String name = config.getString(path);
        Material material = Materials.of(name, fallback);
        if (name != null && !name.isBlank() && material == fallback && Material.matchMaterial(name) == null) {
            plugin.getLogger().warning("Unknown material '" + name + "' at " + path + " in gui.yml");
        }
        return material;
    }
}
