package com.ucucraft.ui.session;

/** Something outside the menu that happened to its viewer; each maps to a {@link Reaction}. */
public enum Interrupt {
    /** A container screen opened over the panel, such as a chest or another plugin's menu. */
    INVENTORY_OPEN,
    /** That container screen closed again. */
    INVENTORY_CLOSE,
    /** A text prompt opened as a dialog. */
    PROMPT_OPEN,
    /** The prompt was answered or cancelled. */
    PROMPT_CLOSE,
    DAMAGE,
    TELEPORT,
    WORLD_CHANGE,
    DEATH,
    QUIT,
    GAMEMODE,
    /** The seat or the click box disappeared, or the player is no longer sitting. */
    SEAT_LOST,
    /** A potion effect was added, changed or removed. */
    EFFECT_CHANGE,
    PLUGIN_DISABLE,
    /** The viewer closed the menu. */
    USER,
    /** Another menu took this one's place. */
    REPLACED
}
