package com.ucucraft.ui.paper;

import java.util.Iterator;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDismountEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerInputEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.EquipmentSlot;

import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.session.Interrupt;

import io.papermc.paper.event.player.AsyncChatEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import net.kyori.adventure.audience.Audience;

/**
 * Turns game events into menu input and interruptions. Input events of a player with an open
 * menu are cancelled so nothing leaks into the world: no item swaps, drops, hits or block use.
 */
final class UiListener implements Listener {

    private final PaperUi ui;

    UiListener(PaperUi ui) {
        this.ui = ui;
    }

    private PaperSession of(Player player) {
        return ui.paperSession(player);
    }

    private void interrupt(Player player, Interrupt cause) {
        PaperSession session = of(player);
        if (session != null) {
            session.session.interrupt(cause);
        }
    }

    // ---- input ----

    @EventHandler
    public void onInput(PlayerInputEvent event) {
        PaperSession session = of(event.getPlayer());
        if (session != null) {
            session.input(event.getInput());
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onWheel(PlayerItemHeldEvent event) {
        PaperSession session = of(event.getPlayer());
        if (session != null) {
            event.setCancelled(true);
            session.session.scroll(session.wheel(event.getNewSlot()));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onLeftClick(PrePlayerAttackEntityEvent event) {
        PaperSession session = of(event.getPlayer());
        if (session != null) {
            event.setCancelled(true);
            if (session.isClickBox(event.getAttacked()) && session.firstClickThisTick()) {
                session.session.click(Node.Click.PRIMARY);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRightClick(PlayerInteractEntityEvent event) {
        PaperSession session = of(event.getPlayer());
        if (session != null) {
            event.setCancelled(true);
            if (event.getHand() == EquipmentSlot.HAND && session.isClickBox(event.getRightClicked())
                    && session.firstClickThisTick()) {
                session.session.click(Node.Click.SECONDARY);
            }
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onRightClickAt(PlayerInteractAtEntityEvent event) {
        if (of(event.getPlayer()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onUse(PlayerInteractEvent event) {
        if (of(event.getPlayer()) != null) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent event) {
        if (of(event.getPlayer()) != null) {
            event.setCancelled(true);
        }
    }

    /** The swap-hands key closes the menu outright. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent event) {
        PaperSession session = of(event.getPlayer());
        if (session != null) {
            event.setCancelled(true);
            session.session.close(Interrupt.USER);
        }
    }

    /**
     * Sneaking would stand the player up; the sneak is the back key instead. Any other dismount
     * (a teleport, another plugin) goes through, and the tick notices the seat is empty.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDismount(EntityDismountEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }
        PaperSession session = of(player);
        if (session != null && session.isSeat(event.getDismounted()) && !session.releasing()
                && player.getCurrentInput().isSneak()) {
            event.setCancelled(true);
        }
    }

    // ---- interruptions ----

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInventoryOpen(InventoryOpenEvent event) {
        if (event.getPlayer() instanceof Player player) {
            interrupt(player, Interrupt.INVENTORY_OPEN);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getPlayer() instanceof Player player) {
            interrupt(player, Interrupt.INVENTORY_CLOSE);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getFinalDamage() > 0) {
            ui.hurt(player);
            interrupt(player, Interrupt.DAMAGE);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent event) {
        PaperSession session = of(event.getPlayer());
        if (session != null && !session.releasing()) {
            session.session.interrupt(Interrupt.TELEPORT);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorld(PlayerChangedWorldEvent event) {
        interrupt(event.getPlayer(), Interrupt.WORLD_CHANGE);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        interrupt(event.getEntity(), Interrupt.DEATH);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        interrupt(event.getPlayer(), Interrupt.QUIT);
        ui.left(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(PlayerGameModeChangeEvent event) {
        interrupt(event.getPlayer(), Interrupt.GAMEMODE);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEffect(EntityPotionEffectEvent event) {
        if (event.getEntity() instanceof Player player) {
            interrupt(player, Interrupt.EFFECT_CHANGE);
        }
    }

    /** Chat lines would scroll over the panel's lower left; players in a menu get them on close. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onChat(AsyncChatEvent event) {
        if (!ui.config().deferChat()) {
            return;
        }
        for (Iterator<Audience> it = event.viewers().iterator(); it.hasNext(); ) {
            if (it.next() instanceof Player viewer && viewer != event.getPlayer()) {
                PaperSession session = of(viewer);
                if (session != null) {
                    session.defer(event.renderer().render(event.getPlayer(), event.getPlayer().displayName(),
                            event.message(), viewer));
                    it.remove();
                }
            }
        }
    }
}
