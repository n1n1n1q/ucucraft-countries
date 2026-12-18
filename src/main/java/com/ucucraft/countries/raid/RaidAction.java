package com.ucucraft.countries.raid;

/** Something an outsider tries on a country's land. */
public enum RaidAction {
    BREAK, PLACE, CONTAINER, BREAK_CONTAINER, DOOR, BUCKET, FIRE, ENTITY, EXPLOSION;

    /** Actions that damage the land: they cost rating and make the visit a raid. */
    public boolean damaging() {
        return this != CONTAINER && this != DOOR;
    }
}
