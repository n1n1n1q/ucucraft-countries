package com.ucucraft.ui.paper;

import org.bukkit.configuration.ConfigurationSection;

/**
 * The overlay section of ui.yml. Read once when the plugin starts: the pack's shaders are built
 * from these values and the server's pointer maths must match what players loaded, so a change
 * needs a restart.
 *
 * @param enabled  offer the overlay pack and draw menus on the screen for players who load it
 * @param url      where players download the pack from; blank serves it from this server
 * @param host     host name or address in the served pack's address; blank uses the one the player joined with
 * @param bind     address the pack server listens on; blank is every address
 * @param port     TCP port the pack server listens on, which must be open to players
 * @param reachDeg degrees the view turns to move the cursor from the panel's centre to its top edge
 * @param hideHud  hide the crosshair and hotbar while a menu is open (moves the seat by under 1/32 block)
 * @param prompt   text of the client's download prompt
 */
public record OverlaySettings(boolean enabled, String url, String host, String bind, int port, double reachDeg,
                              boolean hideHud, String prompt) {

    public static OverlaySettings defaults() {
        return new OverlaySettings(true, "", "", "", 8103, 14, true,
                "Countries menus: draws them on your screen instead of in the world.");
    }

    public OverlaySettings withEnabled(boolean on) {
        return new OverlaySettings(on, url, host, bind, port, reachDeg, hideHud, prompt);
    }

    public static OverlaySettings load(ConfigurationSection root) {
        OverlaySettings d = defaults();
        ConfigurationSection s = root == null ? null : root.getConfigurationSection("overlay");
        if (s == null) {
            return d;
        }
        ConfigurationSection pack = s.getConfigurationSection("pack");
        String url = pack == null ? d.url() : pack.getString("url", d.url());
        String host = pack == null ? d.host() : pack.getString("host", d.host());
        String bind = pack == null ? d.bind() : pack.getString("bind", d.bind());
        int port = pack == null ? d.port() : pack.getInt("port", d.port());
        String prompt = pack == null ? d.prompt() : pack.getString("prompt", d.prompt());
        return new OverlaySettings(
                s.getBoolean("enabled", d.enabled()),
                url == null ? "" : url.trim(), host == null ? "" : host.trim(), bind == null ? "" : bind.trim(),
                Math.max(0, Math.min(65535, port)),
                Math.max(5, Math.min(45, s.getDouble("pointer-reach", d.reachDeg()))),
                s.getBoolean("hide-hud", d.hideHud()),
                prompt == null ? "" : prompt);
    }
}
