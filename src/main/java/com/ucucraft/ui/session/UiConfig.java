package com.ucucraft.ui.session;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.ucucraft.ui.core.Theme;

/**
 * Every tunable of the framework. Built from ui.yml by the Paper side; tests build it with
 * {@link #defaults()} and change what they need.
 *
 * @param panelWidth      design width of the panel in panel pixels
 * @param panelHeight     design height of the panel in panel pixels
 * @param headerHeight    height of the title bar
 * @param footerHeight    height of the status bar
 * @param distance        preferred distance from the eye to the panel, in blocks
 * @param minDistance     closest the panel may come when a wall is in the way
 * @param minFov          smallest field of view the panel is sized to fit
 * @param minAspect       narrowest screen (width / height) the panel is sized to fit
 * @param safe            part of the screen the panel may cover, away from the hotbar, effects and boss bars
 * @param animationTicks  client-side tween length for moves and colour changes; 0 snaps
 * @param keyRepeatDelay  ticks a movement key is held before it repeats
 * @param keyRepeatEvery  ticks between repeats
 * @param clickCooldown   ticks a click blocks the next one, against double clicks
 * @param toastTicks      how long action results stay on screen
 * @param entityBudget    most drawables one panel may use
 * @param maskedEffects   potion effect keys hidden on the client while a menu is open
 * @param hideHands       hide the first-person hands, which otherwise cover the panel's corner
 * @param levelFov        hold the field of view steady against speed and slowness
 * @param deferChat       hold player chat until the menu closes
 * @param requireGround   only open while standing on something
 * @param combatTicks     refuse to open this long after taking damage
 * @param policies        what each interruption does
 * @param sounds          sound key per UI event (click, hover, error, open, close, back); empty is silent
 * @param calibration     how the client draws text and items, for resource packs that change them
 */
public record UiConfig(
        int panelWidth, int panelHeight, int headerHeight, int footerHeight,
        double distance, double minDistance, double minFov, double minAspect, Viewport.Ndc safe,
        int animationTicks, int keyRepeatDelay, int keyRepeatEvery, int clickCooldown, int toastTicks,
        int entityBudget, List<String> maskedEffects, boolean hideHands, boolean levelFov, boolean deferChat,
        boolean requireGround, int combatTicks, Map<Interrupt, Reaction> policies, Map<String, Sound> sounds,
        Calibration calibration, Theme theme) {

    public record Sound(String key, float volume, float pitch) {
    }

    /**
     * Constants of the vanilla client's text and item rendering.
     *
     * @param textPixel    blocks per font pixel of a text display at scale 1
     * @param spaceAdvance width of a space in the font, which sets a background-only rectangle's size
     * @param itemUnit     blocks an item covers at scale 1 in the GUI (inventory) transform, which
     *                     sizes flat items and blocks alike
     * @param itemFlip     leave items as the client's item display turns them (facing away), for
     *                     packs whose models face the other way; off undoes that turn
     * @param layerDepth   panel pixels between stacked layers
     * @param textShift    font pixels the client shifts text right of its anchor
     * @param itemDepth    depth kept for block items, as a share of their size, so they stay flat
     */
    public record Calibration(double textPixel, int spaceAdvance, double itemUnit, boolean itemFlip,
                              double layerDepth, double textShift, double itemDepth) {

        public static Calibration defaults() {
            return new Calibration(0.025, 4, 1.0, false, 0.06, 1.0, 0.08);
        }
    }

    public static Map<Interrupt, Reaction> defaultPolicies() {
        Map<Interrupt, Reaction> map = new EnumMap<>(Interrupt.class);
        map.put(Interrupt.INVENTORY_OPEN, Reaction.SUSPEND);
        map.put(Interrupt.INVENTORY_CLOSE, Reaction.RESUME);
        map.put(Interrupt.PROMPT_OPEN, Reaction.SUSPEND);
        map.put(Interrupt.PROMPT_CLOSE, Reaction.RESUME);
        map.put(Interrupt.DAMAGE, Reaction.CLOSE);
        map.put(Interrupt.TELEPORT, Reaction.CLOSE);
        map.put(Interrupt.WORLD_CHANGE, Reaction.CLOSE);
        map.put(Interrupt.DEATH, Reaction.CLOSE);
        map.put(Interrupt.QUIT, Reaction.CLOSE);
        map.put(Interrupt.GAMEMODE, Reaction.CLOSE);
        map.put(Interrupt.SEAT_LOST, Reaction.CLOSE);
        map.put(Interrupt.EFFECT_CHANGE, Reaction.REMASK);
        map.put(Interrupt.PLUGIN_DISABLE, Reaction.CLOSE);
        map.put(Interrupt.USER, Reaction.CLOSE);
        map.put(Interrupt.REPLACED, Reaction.CLOSE);
        return map;
    }

    public static Map<String, Sound> defaultSounds() {
        return Map.of(
                "click", new Sound("minecraft:ui.button.click", 0.35f, 1.3f),
                "hover", new Sound("minecraft:block.note_block.hat", 0.12f, 1.9f),
                "error", new Sound("minecraft:block.note_block.bass", 0.4f, 0.8f),
                "open", new Sound("minecraft:item.book.page_turn", 0.6f, 1.0f),
                "close", new Sound("minecraft:item.book.put", 0.5f, 1.1f),
                "back", new Sound("minecraft:item.book.page_turn", 0.4f, 1.4f));
    }

    public static UiConfig defaults() {
        return new UiConfig(400, 224, 18, 14,
                1.2, 0.45, 60, 1.6, new Viewport.Ndc(-0.62, 0.62, -0.5, 0.56),
                2, 6, 3, 3, 120,
                420, List.of("minecraft:nausea", "minecraft:blindness", "minecraft:darkness"), true, true, true,
                true, 100, defaultPolicies(), defaultSounds(), Calibration.defaults(), Theme.defaults());
    }

    public Reaction reaction(Interrupt interrupt) {
        return policies.getOrDefault(interrupt, defaultPolicies().get(interrupt));
    }

    public UiConfig withPolicy(Interrupt interrupt, Reaction reaction) {
        Map<Interrupt, Reaction> map = new EnumMap<>(policies);
        map.put(interrupt, reaction);
        return new UiConfig(panelWidth, panelHeight, headerHeight, footerHeight, distance, minDistance, minFov,
                minAspect, safe, animationTicks, keyRepeatDelay, keyRepeatEvery, clickCooldown, toastTicks,
                entityBudget, maskedEffects, hideHands, levelFov, deferChat, requireGround, combatTicks, map, sounds,
                calibration, theme);
    }

    public double panelAspect() {
        return panelWidth / (double) panelHeight;
    }

    /** Panel size and placement at the configured distance. */
    public Viewport.Fit fit() {
        return Viewport.fit(panelAspect(), distance, minFov, minAspect, safe);
    }
}
