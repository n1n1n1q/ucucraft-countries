package com.ucucraft.countries.raid;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;
import java.util.logging.Logger;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;

import io.papermc.paper.event.player.AsyncChatEvent;

/**
 * Tells whether a player is away from the keyboard. Paper's own idle timer resets on movement,
 * which AFK pools and water streams fake, so a player also counts as AFK when their view hasn't
 * turned and they did nothing deliberate for the configured time. AntiAFKPlus and EssentialsX,
 * when installed, can mark a player AFK as well.
 */
public final class AfkTracker implements Listener {

    private final Map<UUID, Long> lastActive = new ConcurrentHashMap<>();
    private final Logger logger;
    private final LongSupplier clock;
    private long afkMillis;
    private boolean hooks;
    private Hook antiAfk;
    private Hook essentials;
    private boolean hooksResolved;

    public AfkTracker(Logger logger, long afkMillis, boolean hooks) {
        this(logger, afkMillis, hooks, System::currentTimeMillis);
    }

    AfkTracker(Logger logger, long afkMillis, boolean hooks, LongSupplier clock) {
        this.logger = logger;
        this.clock = clock;
        configure(afkMillis, hooks);
    }

    public void configure(long afkMillis, boolean hooks) {
        this.afkMillis = afkMillis;
        this.hooks = hooks;
        this.hooksResolved = false;
    }

    public boolean enabled() {
        return afkMillis > 0;
    }

    public void touch(UUID player) {
        lastActive.put(player, clock.getAsLong());
    }

    /** Milliseconds since the player last turned their view or did something on purpose. */
    long idleMillis(UUID player) {
        Long last = lastActive.get(player);
        return last == null ? 0 : Math.max(0, clock.getAsLong() - last);
    }

    public boolean isAfk(Player player) {
        if (!enabled()) {
            return false;
        }
        if (idleMillis(player.getUniqueId()) >= afkMillis || player.getIdleDuration().toMillis() >= afkMillis) {
            return true;
        }
        if (!hooks) {
            return false;
        }
        resolveHooks();
        return (antiAfk != null && antiAfk.afk(player)) || (essentials != null && essentials.afk(player));
    }

    private void resolveHooks() {
        if (hooksResolved) {
            return;
        }
        hooksResolved = true;
        antiAfk = Hook.find("AntiAFKPlus", "getAPI", "isAFK", logger);
        essentials = Hook.find("Essentials", "getUser", "isAfk", logger);
    }

    /** A soft link to another plugin's AFK flag, by reflection so neither plugin is required. */
    private record Hook(Object target, Method check, boolean perPlayerTarget, Logger logger) {

        static Hook find(String plugin, String accessor, String flag, Logger logger) {
            Plugin p = Bukkit.getPluginManager().getPlugin(plugin);
            if (p == null || !p.isEnabled()) {
                return null;
            }
            try {
                if ("getUser".equals(accessor)) {
                    // EssentialsX: getUser(Player) returns a User with isAfk().
                    Method getUser = p.getClass().getMethod(accessor, Player.class);
                    logger.info("Using " + plugin + " AFK status for raid defenders.");
                    return new Hook(p, getUser, true, logger);
                }
                // AntiAFKPlus: getAPI() returns an API with isAFK(Player).
                Object api = p.getClass().getMethod(accessor).invoke(p);
                Method check = api.getClass().getMethod(flag, Player.class);
                logger.info("Using " + plugin + " AFK status for raid defenders.");
                return new Hook(api, check, false, logger);
            } catch (ReflectiveOperationException | RuntimeException e) {
                logger.warning(plugin + " is installed but its AFK status could not be read: " + e);
                return null;
            }
        }

        boolean afk(Player player) {
            try {
                if (perPlayerTarget) {
                    Object user = check.invoke(target, player);
                    return user != null && Boolean.TRUE.equals(user.getClass().getMethod("isAfk").invoke(user));
                }
                return Boolean.TRUE.equals(check.invoke(target, player));
            } catch (ReflectiveOperationException | RuntimeException e) {
                return false;
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        touch(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        lastActive.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        // Only turning counts: being pushed by water or pistons moves without turning.
        if (event.getFrom().getYaw() != event.getTo().getYaw() || event.getFrom().getPitch() != event.getTo().getPitch()) {
            touch(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onChat(AsyncChatEvent event) {
        touch(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        touch(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onBreak(BlockBreakEvent event) {
        touch(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlace(BlockPlaceEvent event) {
        touch(event.getPlayer().getUniqueId());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInteract(PlayerInteractEvent event) {
        // Stepping on a plate happens to pushed players too.
        if (event.getAction() != org.bukkit.event.block.Action.PHYSICAL) {
            touch(event.getPlayer().getUniqueId());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onAttack(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player player) {
            touch(player.getUniqueId());
        }
    }
}
