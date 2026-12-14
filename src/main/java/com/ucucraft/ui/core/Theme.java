package com.ucucraft.ui.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Named colours every screen draws with. Screens ask for a token such as {@code surface} or
 * {@code danger}, never for a literal colour, so a server can restyle every menu from config.
 */
public final class Theme {

    private static final Map<String, Integer> DEFAULTS = new LinkedHashMap<>();

    static {
        // Panel frame
        DEFAULTS.put("backdrop", 0x8C06090B);
        DEFAULTS.put("panel", 0xF01A2025);
        DEFAULTS.put("panel-edge", 0xFF3D4A52);
        DEFAULTS.put("header", 0xFF232C32);
        DEFAULTS.put("footer", 0xFF151A1E);
        DEFAULTS.put("overlay", 0xB0080B0D);
        // Interactive surfaces
        DEFAULTS.put("surface", 0xFF29333A);
        DEFAULTS.put("surface-hover", 0xFF3A4852);
        DEFAULTS.put("surface-active", 0xFF35574B);
        DEFAULTS.put("surface-disabled", 0xFF20272C);
        DEFAULTS.put("surface-sunken", 0xFF12171A);
        DEFAULTS.put("accent", 0xFFE9BE72);
        DEFAULTS.put("accent-hover", 0xFFF5D395);
        DEFAULTS.put("accent-text", 0xFF20180A);
        // Text
        DEFAULTS.put("text", 0xFFF2E4C6);
        DEFAULTS.put("text-muted", 0xFFB9C7BF);
        DEFAULTS.put("text-dim", 0xFF95A59D);
        DEFAULTS.put("title", 0xFFE9BE72);
        // Status
        DEFAULTS.put("success", 0xFF6FCF7F);
        DEFAULTS.put("warning", 0xFFE8B84A);
        DEFAULTS.put("danger", 0xFFE5655E);
        DEFAULTS.put("danger-surface", 0xFF5A2A28);
        DEFAULTS.put("danger-hover", 0xFF7A3633);
        DEFAULTS.put("info", 0xFF72C2E6);
        // Relations
        DEFAULTS.put("relation-own", 0xFF6FCF7F);
        DEFAULTS.put("relation-ally", 0xFF72C2E6);
        DEFAULTS.put("relation-war", 0xFFF0857E);
        DEFAULTS.put("relation-neutral", 0xFFE9BE72);
        // Progress bars
        DEFAULTS.put("bar-track", 0xFF101417);
        DEFAULTS.put("bar-fill", 0xFFE9BE72);
        DEFAULTS.put("bar-done", 0xFF6FCF7F);
        // Land map
        DEFAULTS.put("map-own", 0xFF4FB35F);
        DEFAULTS.put("map-claimable", 0xFF2C5A35);
        DEFAULTS.put("map-ally", 0xFF4F9FCC);
        DEFAULTS.put("map-enemy", 0xFFC9443E);
        DEFAULTS.put("map-foreign", 0xFFCC8A35);
        DEFAULTS.put("map-wild", 0xFF3B444B);
        DEFAULTS.put("map-closed", 0xFF16191C);
        DEFAULTS.put("map-far", 0xFF2A3136);
        DEFAULTS.put("map-you", 0xFFFFFFFF);
        DEFAULTS.put("map-cursor", 0xFFF5D395);
        DEFAULTS.put("map-unknown", 0xFF1E2327);
    }

    private final Map<String, Integer> colors;

    private Theme(Map<String, Integer> colors) {
        this.colors = colors;
    }

    public static Theme defaults() {
        return new Theme(new LinkedHashMap<>(DEFAULTS));
    }

    /** The defaults with these tokens replaced; unknown tokens are added, so screens can use custom ones. */
    public static Theme withOverrides(Map<String, Integer> overrides) {
        Map<String, Integer> colors = new LinkedHashMap<>(DEFAULTS);
        colors.putAll(overrides);
        return new Theme(colors);
    }

    /**
     * The colour of a token.
     *
     * @throws IllegalArgumentException for a token neither built in nor configured, so typos fail in tests
     */
    public int color(String token) {
        Integer value = colors.get(token);
        if (value == null) {
            throw new IllegalArgumentException("Unknown theme colour: " + token);
        }
        return value;
    }

    public Map<String, Integer> all() {
        return Collections.unmodifiableMap(colors);
    }

    public static Map<String, Integer> builtIn() {
        return Collections.unmodifiableMap(DEFAULTS);
    }
}
