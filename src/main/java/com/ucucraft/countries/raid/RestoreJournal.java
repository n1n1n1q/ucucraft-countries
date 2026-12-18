package com.ucucraft.countries.raid;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

/**
 * Blocks changed in raids, put back some time after each raid ends. Entries are undone newest
 * first, so a block placed and then broken comes back to what was there before both. A block
 * the owners changed since the raid is left alone. Only loaded chunks are touched.
 */
public final class RestoreJournal {

    /** One changed block. {@code restoreAt} is 0 while its raid is still going. */
    static final class Entry {
        final UUID country;
        final String world;
        final int x, y, z;
        final String before, after;
        final long time;
        long restoreAt;
        /** The block as it was, with sign text and such, until the next restart. */
        transient BlockState snapshot;

        Entry(UUID country, String world, int x, int y, int z, String before, String after, long time, long restoreAt) {
            this.country = country;
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.before = before;
            this.after = after;
            this.time = time;
            this.restoreAt = restoreAt;
        }
    }

    private final Plugin plugin;
    private final File file;
    private final List<Entry> entries = new ArrayList<>();
    private boolean dirty;

    public RestoreJournal(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "restore.yml");
    }

    /** Records a block about to change from {@code before} to {@code after}. */
    public void record(UUID country, Block block, BlockState snapshot, BlockData after) {
        Entry e = new Entry(country, block.getWorld().getName(), block.getX(), block.getY(), block.getZ(),
                snapshot.getBlockData().getAsString(), after.getAsString(), System.currentTimeMillis(), 0);
        e.snapshot = snapshot;
        entries.add(e);
        dirty = true;
    }

    /** The raid on this country ended: its pending blocks come back at {@code at}. */
    public void schedule(UUID country, long at) {
        for (Entry e : entries) {
            if (e.restoreAt == 0 && e.country.equals(country)) {
                e.restoreAt = at;
                dirty = true;
            }
        }
    }

    /** After a restart no raid is running: every pending block gets a time. */
    public void scheduleAll(long at) {
        for (Entry e : entries) {
            if (e.restoreAt == 0) {
                e.restoreAt = at;
                dirty = true;
            }
        }
    }

    public int pending(UUID country) {
        int n = 0;
        for (Entry e : entries) {
            if (e.country.equals(country)) {
                n++;
            }
        }
        return n;
    }

    public void forget(UUID country) {
        dirty |= entries.removeIf(e -> e.country.equals(country));
    }

    /** Restores up to {@code budget} due blocks, newest first. */
    public void tick(int budget) {
        if (entries.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        int done = 0;
        for (int i = entries.size() - 1; i >= 0 && done < budget; i--) {
            Entry e = entries.get(i);
            if (e.restoreAt == 0 || e.restoreAt > now) {
                continue;
            }
            World world = Bukkit.getWorld(e.world);
            if (world == null) {
                continue;
            }
            if (!world.isChunkLoaded(e.x >> 4, e.z >> 4)) {
                continue;
            }
            Block block = world.getBlockAt(e.x, e.y, e.z);
            if (block.getBlockData().getAsString().equals(e.after)) {
                apply(block, e);
            }
            entries.remove(i);
            dirty = true;
            done++;
        }
    }

    private void apply(Block block, Entry e) {
        try {
            if (e.snapshot != null && e.snapshot.getBlockData().getAsString().equals(e.before)) {
                e.snapshot.update(true, false);
            } else {
                block.setBlockData(Bukkit.createBlockData(e.before), false);
            }
        } catch (IllegalArgumentException ex) {
            plugin.getLogger().warning("Could not restore " + e.before + " at " + e.world + " " + e.x + "," + e.y + "," + e.z);
        }
    }

    public void load() {
        entries.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (Map<?, ?> m : yaml.getMapList("blocks")) {
            try {
                entries.add(new Entry(UUID.fromString(String.valueOf(m.get("country"))), String.valueOf(m.get("world")),
                        num(m.get("x")), num(m.get("y")), num(m.get("z")), String.valueOf(m.get("before")),
                        String.valueOf(m.get("after")), lng(m.get("time")), lng(m.get("restore-at"))));
            } catch (RuntimeException e) {
                plugin.getLogger().warning("restore.yml: skipping a malformed entry");
            }
        }
    }

    public void save() {
        if (!dirty) {
            return;
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Entry e : entries) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("country", e.country.toString());
            m.put("world", e.world);
            m.put("x", e.x);
            m.put("y", e.y);
            m.put("z", e.z);
            m.put("before", e.before);
            m.put("after", e.after);
            m.put("time", e.time);
            m.put("restore-at", e.restoreAt);
            out.add(m);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("blocks", out);
        try {
            plugin.getDataFolder().mkdirs();
            yaml.save(file);
            dirty = false;
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save restore.yml", e);
        }
    }

    private static int num(Object o) {
        return ((Number) o).intValue();
    }

    private static long lng(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }
}
