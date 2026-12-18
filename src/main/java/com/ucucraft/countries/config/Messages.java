package com.ucucraft.countries.config;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;

public final class Messages {

    private final Plugin plugin;
    private final String folder;
    private final MiniMessage mini = MiniMessage.miniMessage();
    private YamlConfiguration lang;
    private YamlConfiguration defaults;
    private String prefix;

    public Messages(Plugin plugin) {
        this(plugin, "lang");
    }

    public Messages(Plugin plugin, String folder) {
        this.plugin = plugin;
        this.folder = folder;
    }

    /**
     * Loads {@code <folder>/<language>.yml}. Keys missing from the server copy come from the bundled
     * file of that language, then English, and are written into the server copy. The chat prefix is
     * the file's {@code prefix} key.
     */
    public void load(String language) {
        File dir = new File(plugin.getDataFolder(), folder);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        String fallback = folder + "/en.yml";
        String resource = folder + "/" + language + ".yml";
        if (plugin.getResource(resource) == null) {
            resource = fallback;
        }
        File file = new File(plugin.getDataFolder(), resource);
        if (!file.exists()) {
            plugin.saveResource(resource, false);
        }
        this.lang = YamlConfiguration.loadConfiguration(file);
        YamlConfiguration bundled = loadBundled(resource);
        this.defaults = loadBundled(fallback);
        lang.setDefaults(bundled);
        lang.options().copyDefaults(true);
        try {
            lang.save(file);
        } catch (java.io.IOException e) {
            plugin.getLogger().warning("Could not update " + file + ": " + e.getMessage());
        }
        this.prefix = raw("prefix");
        ConfigText.register(this);
    }

    /** A translation the language file gives for config text (era, path, rank names), or null. */
    String override(String key) {
        return lang != null && lang.isString(key) ? lang.getString(key) : null;
    }

    java.util.List<String> overrideLines(String key) {
        return lang != null && lang.isList(key) ? lang.getStringList(key) : null;
    }

    private YamlConfiguration loadBundled(String resource) {
        InputStream in = plugin.getResource(resource);
        if (in == null) {
            return new YamlConfiguration();
        }
        return YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    private String raw(String key) {
        String value = lang.getString(key);
        if (value == null && defaults != null) {
            value = defaults.getString(key);
        }
        return value != null ? value : key;
    }

    private String apply(String text, String... placeholders) {
        return fill(text, placeholders);
    }

    /**
     * Fills {name} placeholders in a MiniMessage template in one pass. A value that lands in a
     * quoted tag argument, as in hover:show_text:'Join {country}', has that quote and backslashes
     * escaped, so an apostrophe in a country name cannot end the argument early. Values are not
     * scanned for further placeholders.
     */
    static String fill(String template, String... placeholders) {
        if (placeholders.length < 2) {
            return template;
        }
        StringBuilder out = new StringBuilder(template.length() + 32);
        boolean inTag = false;
        char quote = 0;
        for (int i = 0; i < template.length(); i++) {
            char ch = template.charAt(i);
            if (ch == '{') {
                int end = template.indexOf('}', i + 1);
                String value = end < 0 ? null : value(template.substring(i + 1, end), placeholders);
                if (value != null) {
                    out.append(quote == 0 ? value : escape(value, quote));
                    i = end;
                    continue;
                }
            }
            if (ch == '\\' && i + 1 < template.length()) {
                out.append(ch).append(template.charAt(++i));
                continue;
            }
            if (quote != 0) {
                if (ch == quote) {
                    quote = 0;
                }
            } else if (inTag) {
                if ((ch == '\'' || ch == '"') && template.charAt(i - 1) == ':') {
                    quote = ch;
                } else if (ch == '>') {
                    inTag = false;
                }
            } else if (ch == '<') {
                inTag = true;
            }
            out.append(ch);
        }
        return out.toString();
    }

    private static String value(String name, String[] placeholders) {
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            if (placeholders[i].equals(name)) {
                return placeholders[i + 1];
            }
        }
        return null;
    }

    private static String escape(String value, char quote) {
        return value.replace("\\", "\\\\").replace(String.valueOf(quote), "\\" + quote);
    }

    public Component component(String key, String... placeholders) {
        return mini.deserialize(apply(raw(key), placeholders));
    }

    public void send(CommandSender sender, String key, String... placeholders) {
        if (!Feedback.offer(sender, component(key, placeholders))) {
            sender.sendMessage(mini.deserialize(prefix + apply(raw(key), placeholders)));
        }
    }

    public void sendRaw(CommandSender sender, String key, String... placeholders) {
        Component message = component(key, placeholders);
        if (!Feedback.offer(sender, message)) {
            sender.sendMessage(message);
        }
    }

    public void broadcast(String key, String... placeholders) {
        Feedback.echo(component(key, placeholders));
        org.bukkit.Bukkit.broadcast(mini.deserialize(prefix + apply(raw(key), placeholders)));
    }

    /** Parses ad-hoc MiniMessage, such as era and path display names. */
    public Component parse(String miniMessage) {
        return mini.deserialize(miniMessage);
    }

    public boolean has(String key) {
        return lang.getString(key) != null || (defaults != null && defaults.getString(key) != null);
    }

    public String text(String key, String... placeholders) {
        return apply(raw(key), placeholders);
    }
}
