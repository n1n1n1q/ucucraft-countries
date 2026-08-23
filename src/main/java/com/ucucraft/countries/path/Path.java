package com.ucucraft.countries.path;

import java.util.List;

public final class Path {

    private final String id;
    private final String display;
    private final String icon;
    private final List<String> description;
    private final List<PathTier> tiers;

    public Path(String id, String display, String icon, List<String> description, List<PathTier> tiers) {
        this.id = id;
        this.display = display;
        this.icon = icon;
        this.description = description;
        this.tiers = tiers;
    }

    public String getId() {
        return id;
    }

    public String getDisplay() {
        return display;
    }

    /** Material name for the menu icon, or null to use the gui.yml default. */
    public String getIcon() {
        return icon;
    }

    public List<String> getDescription() {
        return description;
    }

    /** Tiers ordered by the era that unlocks them. */
    public List<PathTier> getTiers() {
        return tiers;
    }
}
