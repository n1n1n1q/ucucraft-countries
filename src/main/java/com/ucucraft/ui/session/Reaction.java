package com.ucucraft.ui.session;

/** What a session does about an {@link Interrupt}. */
public enum Reaction {
    /** End the session and give the player back full control. */
    CLOSE,
    /** Keep everything but stop reacting to input until resumed. */
    SUSPEND,
    /** Pick up again after a matching suspension. */
    RESUME,
    /** Hide view-warping potion effects again and re-level the field of view. */
    REMASK,
    IGNORE
}
