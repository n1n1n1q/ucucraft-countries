package com.ucucraft.countries.era;

import java.util.List;

import com.ucucraft.countries.era.requirement.Requirement;

public final class Era {

    private final String id;
    private final int index;
    private final String display;
    private final String icon;
    private final List<Requirement> requirements;
    private final EraClaimLimit claimLimit;
    private final EraDebuffs debuffs;
    private final EraClasses classes;

    public Era(String id, int index, String display, String icon, List<Requirement> requirements,
               EraClaimLimit claimLimit, EraDebuffs debuffs, EraClasses classes) {
        this.id = id;
        this.index = index;
        this.display = display;
        this.icon = icon;
        this.requirements = requirements;
        this.claimLimit = claimLimit;
        this.debuffs = debuffs;
        this.classes = classes;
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

    /** Material name for the menu icon, or null to use the gui.yml default. */
    public String getIcon() {
        return icon;
    }

    public List<Requirement> getRequirements() {
        return requirements;
    }

    public EraClaimLimit getClaimLimit() {
        return claimLimit;
    }

    /** False for the nomadic eras, which own no land at all. */
    public boolean allowsClaiming() {
        return claimLimit.allowed();
    }

    public int getBaseChunkLimit() {
        return claimLimit.base();
    }

    public int getAdditionalChunksPerPlayer() {
        return claimLimit.perPlayer();
    }

    public EraDebuffs getDebuffs() {
        return debuffs;
    }

    public EraClasses getClasses() {
        return classes;
    }
}
