package com.ucucraft.countries.hook;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.title.CountryAreaProvider;
import com.ucucraft.titles.TitlesProvider;
import com.ucucraft.titles.location.LocationTitleService;

/** Registers claimed-land names with the Titles plugin, if present. */
public final class TitlesHook {

    private final Services services;
    private LocationTitleService locations;

    public TitlesHook(Services services) {
        this.services = services;
    }

    /** Attaches to the running Titles plugin. Returns false if Titles is absent. */
    public boolean enable(JavaPlugin plugin) {
        if (!Bukkit.getPluginManager().isPluginEnabled("Titles")) {
            return false;
        }
        locations = TitlesProvider.locations();
        if (locations == null) {
            return false;
        }
        locations.register(plugin, new CountryAreaProvider(services));
        return true;
    }

    /** Removes this plugin's area provider from Titles. */
    public void disable(JavaPlugin plugin) {
        if (locations != null) {
            locations.unregister(plugin);
            locations = null;
        }
    }
}
