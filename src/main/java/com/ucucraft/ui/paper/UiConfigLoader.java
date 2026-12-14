package com.ucucraft.ui.paper;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

import org.bukkit.configuration.ConfigurationSection;

import com.ucucraft.ui.core.Argb;
import com.ucucraft.ui.core.Theme;
import com.ucucraft.ui.session.Interrupt;
import com.ucucraft.ui.session.Reaction;
import com.ucucraft.ui.session.UiConfig;
import com.ucucraft.ui.session.Viewport;

/** Reads ui.yml. Missing values keep their defaults; bad ones are logged and skipped. */
public final class UiConfigLoader {

    private UiConfigLoader() {
    }

    public static UiConfig load(ConfigurationSection root, Logger logger) {
        UiConfig d = UiConfig.defaults();
        if (root == null) {
            return d;
        }
        ConfigurationSection panel = section(root, "panel");
        ConfigurationSection view = section(root, "view");
        ConfigurationSection input = section(root, "input");
        ConfigurationSection world = section(root, "world");
        ConfigurationSection safe = section(view, "safe-area");

        Viewport.Ndc safeArea = new Viewport.Ndc(
                safe.getDouble("left", d.safe().left()), safe.getDouble("right", d.safe().right()),
                safe.getDouble("bottom", d.safe().bottom()), safe.getDouble("top", d.safe().top()));

        Map<Interrupt, Reaction> policies = new EnumMap<>(d.policies());
        ConfigurationSection policy = root.getConfigurationSection("interruptions");
        if (policy != null) {
            for (String key : policy.getKeys(false)) {
                try {
                    Interrupt interrupt = Interrupt.valueOf(key.toUpperCase(Locale.ROOT).replace('-', '_'));
                    Reaction reaction = Reaction.valueOf(String.valueOf(policy.get(key)).toUpperCase(Locale.ROOT));
                    policies.put(interrupt, reaction);
                } catch (IllegalArgumentException e) {
                    logger.warning("ui.yml: unknown interruption or reaction '" + key + ": " + policy.get(key) + "'");
                }
            }
        }

        Map<String, UiConfig.Sound> sounds = new HashMap<>(d.sounds());
        ConfigurationSection soundSection = root.getConfigurationSection("sounds");
        if (soundSection != null) {
            for (String key : soundSection.getKeys(false)) {
                ConfigurationSection s = soundSection.getConfigurationSection(key);
                if (s == null) {
                    String plain = soundSection.getString(key, "");
                    sounds.put(key, new UiConfig.Sound(plain, 0.4f, 1f));
                } else {
                    sounds.put(key, new UiConfig.Sound(s.getString("sound", ""),
                            (float) s.getDouble("volume", 0.4), (float) s.getDouble("pitch", 1)));
                }
            }
        }

        Map<String, Integer> colors = new LinkedHashMap<>();
        ConfigurationSection theme = root.getConfigurationSection("theme");
        if (theme != null) {
            for (String key : theme.getKeys(false)) {
                try {
                    colors.put(key, Argb.parse(theme.getString(key, "")));
                } catch (IllegalArgumentException e) {
                    logger.warning("ui.yml: theme." + key + " is not a colour (#RRGGBB or #AARRGGBB)");
                }
            }
        }

        ConfigurationSection cal = section(root, "calibration");
        UiConfig.Calibration c = d.calibration();
        UiConfig.Calibration calibration = new UiConfig.Calibration(
                cal.getDouble("text-pixel", c.textPixel()), cal.getInt("space-advance", c.spaceAdvance()),
                cal.getDouble("gui-item-unit", c.itemUnit()), cal.getBoolean("item-flip", c.itemFlip()),
                cal.getDouble("layer-depth", c.layerDepth()), cal.getDouble("text-shift", c.textShift()),
                cal.getDouble("item-depth", c.itemDepth()));

        List<String> masked = view.isList("mask-effects") ? view.getStringList("mask-effects") : d.maskedEffects();
        return new UiConfig(
                Math.max(160, panel.getInt("width", d.panelWidth())),
                Math.max(100, panel.getInt("height", d.panelHeight())),
                d.headerHeight(), d.footerHeight(),
                Math.max(0.3, view.getDouble("distance", d.distance())),
                Math.max(0.2, view.getDouble("min-distance", d.minDistance())),
                Math.max(30, Math.min(110, view.getDouble("min-fov", d.minFov()))),
                Math.max(1.0, view.getDouble("min-aspect", d.minAspect())),
                safeArea,
                Math.max(0, panel.getInt("animation-ticks", d.animationTicks())),
                Math.max(1, input.getInt("key-repeat-delay", d.keyRepeatDelay())),
                Math.max(1, input.getInt("key-repeat-every", d.keyRepeatEvery())),
                Math.max(0, input.getInt("click-cooldown", d.clickCooldown())),
                Math.max(20, panel.getInt("result-ticks", d.toastTicks())),
                Math.max(50, panel.getInt("entity-budget", d.entityBudget())),
                masked,
                view.getBoolean("hide-hands", d.hideHands()),
                view.getBoolean("level-fov", d.levelFov()),
                world.getBoolean("defer-chat", d.deferChat()),
                world.getBoolean("require-ground", d.requireGround()),
                Math.max(0, world.getInt("combat-seconds", d.combatTicks() / 20)) * 20,
                policies, sounds, calibration, Theme.withOverrides(colors));
    }

    private static ConfigurationSection section(ConfigurationSection parent, String key) {
        ConfigurationSection section = parent.getConfigurationSection(key);
        return section != null ? section : parent.createSection(key);
    }
}
