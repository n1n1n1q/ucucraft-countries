package com.ucucraft.countries.gui;

import java.util.ArrayList;
import java.util.List;

import com.ucucraft.countries.config.Messages;

import net.kyori.adventure.text.Component;

/** Builds item lore from language keys; keys holding several lines are split on newlines. */
public final class Lore {

    private final Messages lang;
    private final List<Component> lines = new ArrayList<>();

    public Lore(Messages lang) {
        this.lang = lang;
    }

    public Lore add(String key, String... placeholders) {
        if (!lang.has(key)) {
            return this;
        }
        for (String line : lang.text(key, placeholders).split("\n")) {
            lines.add(Icons.mini(line));
        }
        return this;
    }

    public Lore addIf(boolean condition, String key, String... placeholders) {
        return condition ? add(key, placeholders) : this;
    }

    public Lore raw(String miniMessage) {
        lines.add(Icons.mini(miniMessage));
        return this;
    }

    public Lore blank() {
        lines.add(Component.empty());
        return this;
    }

    public List<Component> build() {
        return lines;
    }
}
