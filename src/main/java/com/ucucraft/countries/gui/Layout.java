package com.ucucraft.countries.gui;

import java.util.List;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

/** One menus.&lt;id&gt; section of gui.yml. A missing section simply yields the coded defaults. */
public final class Layout {

    private final ConfigurationSection section;

    Layout(ConfigurationSection section) {
        this.section = section;
    }

    public int rows(int fallback) {
        return section == null ? fallback : Math.max(1, Math.min(6, section.getInt("rows", fallback)));
    }

    public String title(String fallback) {
        return section == null ? fallback : section.getString("title", fallback);
    }

    public boolean flag(String path, boolean fallback) {
        return section == null ? fallback : section.getBoolean(path, fallback);
    }

    public int number(String path, int fallback) {
        return section == null ? fallback : section.getInt(path, fallback);
    }

    public List<Integer> slots(String path, List<Integer> fallback) {
        if (section == null || !section.isList(path)) {
            return fallback;
        }
        List<Integer> list = section.getIntegerList(path);
        return list.isEmpty() ? fallback : list;
    }

    public Material raw(String path, Material fallback) {
        return section == null ? fallback : Materials.of(section.getString(path), fallback);
    }

    public int slot(String key, int fallback) {
        return number("items." + key + ".slot", fallback);
    }

    public Material material(String key, Material fallback) {
        return raw("items." + key + ".material", fallback);
    }
}
