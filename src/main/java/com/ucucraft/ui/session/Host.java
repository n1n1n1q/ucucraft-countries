package com.ucucraft.ui.session;

import java.util.function.Consumer;

import com.ucucraft.ui.core.Patch;

import net.kyori.adventure.text.Component;

/**
 * Everything a session needs from the game, so the session itself can be tested without a
 * server. The Paper implementation drives entities and the player; tests record calls.
 */
public interface Host {

    /** Takes over the viewer: seat, click box, hidden effects. False when that is not possible now. */
    boolean lock();

    /** Gives everything back exactly as it was. Must be safe to call more than once. */
    void unlock();

    /** Brings the client in line with the next frame. */
    void apply(Patch patch);

    /** Removes every drawable. Must be safe to call more than once. */
    void clear();

    /** Number of drawables currently alive on the client. */
    int live();

    /** Hides view-warping effects again after one was added, and re-levels the field of view. */
    void remask();

    /** Asks for a line of text. Exactly one of the callbacks runs, unless the session closes first. */
    void prompt(Prompt prompt, Consumer<String> submit, Runnable cancel);

    /** Plays a sound from the configured set (click, hover, error, open, close, back). */
    void sound(String name);

    /** Told once when the session has ended, after everything was given back. */
    void closed(Interrupt reason);

    record Prompt(Component title, Component label, String initial, int maxLength) {
    }
}
