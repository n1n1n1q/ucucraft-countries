package com.ucucraft.countries.config;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Names and descriptions written in eras.yml, paths.yml and config.yml are English. A language
 * file may translate them by id, for example {@code era.iron-age} in lang/eras/uk.yml,
 * {@code path.war.display} in lang/paths/uk.yml or {@code rank.leader} in lang/uk.yml. Anything
 * without a translation keeps its config text.
 */
public final class ConfigText {
    private static final List<Messages> SOURCES = new CopyOnWriteArrayList<>();

    private ConfigText() {
    }

    static void register(Messages messages) {
        if (!SOURCES.contains(messages)) {
            SOURCES.add(messages);
        }
    }

    public static String display(String key, String fallback) {
        for (Messages messages : SOURCES) {
            String value = messages.override(key);
            if (value != null) {
                return value;
            }
        }
        return fallback;
    }

    public static List<String> lines(String key, List<String> fallback) {
        for (Messages messages : SOURCES) {
            List<String> value = messages.overrideLines(key);
            if (value != null) {
                return value;
            }
        }
        return fallback;
    }
}
