package com.ucucraft.countries.menu.view;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

import com.ucucraft.ui.session.Kit;
import com.ucucraft.ui.session.UiSession;

import net.kyori.adventure.text.Component;

/** What every country screen shares: the viewer, data, actions, texts and widgets. */
public final class MenuContext {

    /** Texts from the language file. */
    public interface Lang {
        Component t(String key, String... placeholders);

        String raw(String key, String... placeholders);
    }

    /** Things only the game can do. */
    public interface Actions {
        /** Runs /country with these arguments as the viewer and returns what it would have said in chat. */
        List<Component> run(UUID viewer, String... args);

        /**
         * Takes a stack (or half of it) out of the vault, if the slot still holds what the
         * viewer saw (its icon key); returns what happened.
         */
        List<Component> take(UUID viewer, int slot, String expected, boolean half);

        /** Stores one slot of the viewer's inventory (the stack, or half of it) in the vault; returns what happened. */
        List<Component> store(UUID viewer, int inventorySlot, boolean half);
    }

    /** Builds the first screen, so screens can start over when the viewer's country changes. */
    public interface RootFactory {
        com.ucucraft.ui.session.Screen hall(MenuContext context);
    }

    public final UUID viewer;
    public final MenuData data;
    public final Actions actions;
    public final Lang lang;
    public final Kit kit;
    private final RootFactory root;

    public MenuContext(UUID viewer, MenuData data, Actions actions, Lang lang, Kit kit, RootFactory root) {
        this.viewer = viewer;
        this.data = data;
        this.actions = actions;
        this.lang = lang;
        this.kit = kit;
        this.root = root;
    }

    public Component t(String key, String... placeholders) {
        return lang.t(key, placeholders);
    }

    public String raw(String key, String... placeholders) {
        return lang.raw(key, placeholders);
    }

    public MenuData.Me me() {
        return data.me(viewer);
    }

    /**
     * Runs a command, shows what it said, and starts over from the hall when the viewer's
     * country changed (joined, left, disbanded), since the screens below may no longer apply.
     */
    public List<Component> act(UiSession ui, String... args) {
        UUID before = countryId();
        List<Component> result = actions.run(viewer, args);
        ui.toast(result);
        if (!Objects.equals(before, countryId())) {
            ui.reset(root.hall(this));
        }
        return result;
    }

    private UUID countryId() {
        MenuData.CountryCard own = me().country();
        return own == null ? null : own.id();
    }

    public com.ucucraft.ui.session.Screen hall() {
        return root.hall(this);
    }
}
