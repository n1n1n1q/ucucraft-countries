package com.ucucraft.countries.era;

import java.util.Map;

import org.bukkit.Material;
import java.util.List;

import com.ucucraft.countries.era.requirement.Requirement;

public final class Era {

    private final String id;
    private final int index;
    private final Map<String, Integer> vaultCaps;
    private final String display;
    private final List<Requirement> requirements;
    private final int baseChunkLimit;
    private final int additionalChunksPerPlayer;
    private final Material icon;
    private final String sprite;

    public Era(String id, int index, String display, List<Requirement> requirements,
               int baseChunkLimit, int additionalChunksPerPlayer, Map<String, Integer> vaultCaps,
               Material icon, String sprite) {
        this.icon = icon;
        this.sprite = sprite;
        this.vaultCaps = Map.copyOf(vaultCaps);
        this.id = id;
        this.index = index;
        this.display = display;
        this.requirements = requirements;
        this.baseChunkLimit = baseChunkLimit;
        this.additionalChunksPerPlayer = additionalChunksPerPlayer;
    }

    public int vaultCap(String reserve) { return vaultCaps.getOrDefault(reserve, -1); }

    /** Item shown for the era in menus. */
    public Material getIcon() {
        return icon;
    }

    /** Block-atlas sprite drawn inline for the era in menus. */
    public String getSprite() {
        return sprite;
    }

    public String getId() {
        return id;
    }

    public int getIndex() {
        return index;
    }

    public String getDisplay() {
        return display;
    }

    public List<Requirement> getRequirements() {
        return requirements;
    }

    public int getBaseChunkLimit() {
        return baseChunkLimit;
    }

    public int getAdditionalChunksPerPlayer() {
        return additionalChunksPerPlayer;
    }
}
