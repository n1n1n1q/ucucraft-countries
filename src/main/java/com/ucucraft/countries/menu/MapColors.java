package com.ucucraft.countries.menu;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.HeightMap;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * What the land map shows of the ground: for every chunk, four colours, one per 8×8 quarter,
 * each the average of the map colours of its top blocks, shaded by slope the way a vanilla map
 * is. Worked out on the main thread a few chunks per tick, only for chunks a map is looking at,
 * and kept for a while. Chunks that are not loaded are read in the background if the world has
 * them; land never generated stays unknown.
 */
final class MapColors {

    /** Chunks read per tick. Each costs 64 top-block lookups. */
    static final int PER_TICK = 10;
    /** Chunks being loaded from disk at once. */
    static final int LOADING = 4;
    static final int CACHED = 60_000;
    static final long FRESH_MS = 10 * 60_000L;
    /** A chunk the world has not generated: nothing to show, asked about again later. */
    private static final int[] NONE = new int[0];

    private record Key(UUID world, int x, int z) {
    }

    private record Entry(int[] colors, long at) {
    }

    private final Map<Key, Entry> cache = new LinkedHashMap<>(4096, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Entry> eldest) {
            return size() > CACHED;
        }
    };
    private final ArrayDeque<Key> queue = new ArrayDeque<>();
    private final Set<Key> queued = new HashSet<>();
    private int loading;
    private BukkitTask task;

    void start(Plugin plugin) {
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    void stop() {
        if (task != null) {
            task.cancel();
            task = null;
        }
    }

    /**
     * The four quarter colours of a chunk (north-west, north-east, south-west, south-east), or
     * null while unknown; asking queues it to be read.
     */
    int[] get(String worldName, int x, int z) {
        World world = Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        Key key = new Key(world.getUID(), x, z);
        Entry entry = cache.get(key);
        if ((entry == null || System.currentTimeMillis() - entry.at() > FRESH_MS) && queued.add(key)) {
            queue.add(key);
            // A map is a few hundred chunks; drop the oldest requests when someone scrolls far.
            while (queue.size() > 2048) {
                queued.remove(queue.poll());
            }
        }
        return entry == null || entry.colors().length == 0 ? null : entry.colors();
    }

    private void tick() {
        int done = 0;
        while (done < PER_TICK && !queue.isEmpty()) {
            Key key = queue.poll();
            World world = Bukkit.getWorld(key.world());
            if (world == null) {
                queued.remove(key);
                continue;
            }
            if (world.isChunkLoaded(key.x(), key.z())) {
                queued.remove(key);
                cache.put(key, new Entry(read(world, key.x(), key.z()), System.currentTimeMillis()));
                done++;
            } else if (!world.isChunkGenerated(key.x(), key.z())) {
                queued.remove(key);
                cache.put(key, new Entry(NONE, System.currentTimeMillis()));
            } else if (loading < LOADING) {
                loading++;
                world.getChunkAtAsync(key.x(), key.z(), false).whenComplete((chunk, error) -> {
                    loading--;
                    queued.remove(key);
                    if (chunk != null && error == null) {
                        cache.put(key, new Entry(read(world, key.x(), key.z()), System.currentTimeMillis()));
                    }
                });
                done++;
            } else {
                queue.addFirst(key);
                break;
            }
        }
    }

    /** Samples 4×4 top blocks per quarter, every other block, and averages their shaded colours. */
    private static int[] read(World world, int chunkX, int chunkZ) {
        int[] out = new int[4];
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        for (int q = 0; q < 4; q++) {
            int qx = baseX + (q % 2) * 8;
            int qz = baseZ + (q / 2) * 8;
            long r = 0;
            long g = 0;
            long b = 0;
            int n = 0;
            for (int dz = 1; dz < 8; dz += 2) {
                for (int dx = 1; dx < 8; dx += 2) {
                    Block top = world.getHighestBlockAt(qx + dx, qz + dz, HeightMap.WORLD_SURFACE);
                    org.bukkit.Color color = top.getBlockData().getMapColor();
                    int rgb = color == null ? 0 : color.asRGB();
                    if (rgb == 0) {
                        continue;
                    }
                    // Slope against the sample two blocks north, inside this chunk so nothing else loads.
                    int northZ = qz + dz - 2;
                    double shade = 0.88;
                    if (northZ >= baseZ) {
                        int north = world.getHighestBlockYAt(qx + dx, northZ, HeightMap.WORLD_SURFACE);
                        shade = top.getY() > north ? 1.0 : top.getY() < north ? 0.75 : 0.88;
                    }
                    r += Math.round(((rgb >> 16) & 0xFF) * shade);
                    g += Math.round(((rgb >> 8) & 0xFF) * shade);
                    b += Math.round((rgb & 0xFF) * shade);
                    n++;
                }
            }
            out[q] = n == 0 ? 0xFF1E2124 : 0xFF000000 | (int) (r / n) << 16 | (int) (g / n) << 8 | (int) (b / n);
        }
        return out;
    }
}
