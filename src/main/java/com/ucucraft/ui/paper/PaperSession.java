package com.ucucraft.ui.paper;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.logging.Level;

import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Input;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.SoundCategory;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import com.ucucraft.ui.core.Patch;
import com.ucucraft.ui.core.Theme;
import com.ucucraft.ui.pack.OverlayShaders;
import com.ucucraft.ui.session.Host;
import com.ucucraft.ui.session.Interrupt;
import com.ucucraft.ui.session.Overlay;
import com.ucucraft.ui.session.PanelPose;
import com.ucucraft.ui.session.UiConfig;
import com.ucucraft.ui.session.UiSession;
import com.ucucraft.ui.session.Viewport;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;

/**
 * The game side of one player's menu. Seats the player so movement keys stop moving them, puts
 * a click box around their head so every click lands on the menu, hides what would warp or
 * cover the panel, and gives all of it back on close.
 */
final class PaperSession implements Host {

    /** The panel follows the view up and down only this far, so it stays readable. */
    private static final double MAX_PITCH = 35;
    private static final float CLICK_BOX = 1.6f;
    private static final int MAX_DEFERRED_CHAT = 100;
    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder()
            .uses(1).lifetime(Duration.ofMinutes(10)).build();

    final PaperUi ui;
    final Player player;
    final UiConfig config;
    final UiSession session;
    final EntitySurface surface;
    /** Drawn on the player's screen through the overlay pack rather than hanging in the world. */
    final boolean overlay;
    private final NamespacedKey fovKey;
    private final NamespacedKey cameraKey;
    private Overlay.Reference reference;
    private double overlayScale = 1;
    private boolean adjusting;
    final Queue<Component> deferredChat = new ConcurrentLinkedQueue<>();

    private ItemDisplay seat;
    private Interaction clickBox;
    private Location origin;
    private float savedFall;
    private boolean savedFlying;
    private boolean releasing;
    private boolean handsHidden;
    private int anchorIn = -1;
    private Input lastInput;
    private final int[] held = new int[4];
    private int lastSlot;
    private long tick;
    private long lastPrimaryTick = -10;

    PaperSession(PaperUi ui, Player player, UiConfig config, UiSession.Texts texts) {
        this.ui = ui;
        this.player = player;
        this.config = config;
        this.surface = new EntitySurface(ui, player, config);
        this.session = new UiSession(config, this, texts);
        this.fovKey = new NamespacedKey(ui.plugin(), "ui_fov_level");
        this.cameraKey = new NamespacedKey(ui.plugin(), "ui_camera_distance");
        this.overlay = ui.overlayReady(player);
    }

    // ---- Host ----

    @Override
    public boolean lock() {
        origin = player.getLocation();
        savedFall = player.getFallDistance();
        savedFlying = player.isFlying();
        if (savedFlying) {
            player.setFlying(false);
        }
        Location feet = origin.clone();
        feet.setPitch(0);
        seat = feet.getWorld().spawn(feet, ItemDisplay.class, e -> ui.tag(e, player, "seat"));
        if (!seat.addPassenger(player)) {
            seat.remove();
            seat = null;
            restoreFlight();
            return false;
        }
        lastSlot = player.getInventory().getHeldItemSlot();
        lastInput = player.getCurrentInput();
        maskEffects();
        levelFov();
        hideHands();
        if (overlay) {
            holdCamera();
        }
        anchorIn = 2;
        return true;
    }

    @Override
    public void unlock() {
        releasing = true;
        try {
            player.closeDialog();
            if (clickBox != null) {
                clickBox.remove();
                clickBox = null;
            }
            boolean seated = seat != null && player.getVehicle() == seat;
            if (seated) {
                seat.removePassenger(player);
            }
            if (seat != null) {
                seat.remove();
                seat = null;
            }
            Interrupt reason = session.closeReason();
            boolean stayedPut = reason != Interrupt.TELEPORT && reason != Interrupt.WORLD_CHANGE
                    && reason != Interrupt.DEATH && reason != Interrupt.QUIT && !player.isDead();
            if (stayedPut && player.isOnline() && origin != null && player.getWorld().equals(origin.getWorld())
                    && player.getLocation().distanceSquared(origin) < 4) {
                Location back = origin.clone();
                back.setYaw(player.getLocation().getYaw());
                back.setPitch(player.getLocation().getPitch());
                player.teleport(back);
                player.setFallDistance(savedFall);
            }
            restoreFlight();
            unmaskEffects();
            removeFovLevel();
            releaseCamera();
            if (handsHidden && player.isOnline()) {
                player.updateInventory();
            }
            handsHidden = false;
            flushChat();
        } finally {
            releasing = false;
        }
    }

    private void restoreFlight() {
        if (savedFlying && player.getAllowFlight()) {
            player.setFlying(true);
        }
    }

    @Override
    public void apply(Patch patch) {
        surface.apply(patch);
    }

    @Override
    public void clear() {
        surface.clear();
    }

    @Override
    public int live() {
        return surface.live();
    }

    @Override
    public void remask() {
        ui.plugin().getServer().getScheduler().runTask(ui.plugin(), () -> {
            if (session.isOpen()) {
                maskEffects();
                levelFov();
            }
        });
    }

    @Override
    public void prompt(Prompt prompt, Consumer<String> submit, Runnable cancel) {
        boolean[] answered = {false};
        ActionButton ok = ActionButton.create(ui.texts().promptConfirm(), null, 120,
                DialogAction.customClick((response, audience) -> ui.onMain(() -> {
                    if (!answered[0]) {
                        answered[0] = true;
                        String value = response.getText("value");
                        submit.accept(value == null ? "" : value.trim().replaceAll("\\s+", " "));
                    }
                }), ONCE));
        ActionButton no = ActionButton.create(ui.texts().promptCancel(), null, 120,
                DialogAction.customClick((response, audience) -> ui.onMain(() -> {
                    if (!answered[0]) {
                        answered[0] = true;
                        cancel.run();
                    }
                }), ONCE));
        DialogBase base = DialogBase.builder(prompt.title())
                .canCloseWithEscape(false)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.CLOSE)
                .inputs(List.of(DialogInput.text("value", prompt.label()).width(250)
                        .maxLength(Math.max(1, prompt.maxLength())).initial(prompt.initial()).build()))
                .build();
        player.showDialog(Dialog.create(f -> f.empty().base(base).type(DialogType.confirmation(ok, no))));
    }

    @Override
    public void sound(String name) {
        UiConfig.Sound sound = config.sounds().get(name);
        if (sound == null || sound.key().isBlank()) {
            return;
        }
        player.playSound(player, sound.key(), SoundCategory.MASTER, sound.volume(), sound.pitch());
    }

    @Override
    public void closed(Interrupt reason) {
        ui.forget(this);
    }

    // ---- anchoring ----

    /** Hangs the panel once the seat has settled, then draws it. */
    private void anchor() {
        if (overlay) {
            anchorOverlay();
            return;
        }
        Location eye = player.getEyeLocation();
        Viewport.Fit fit = config.fit().scaled(ui.scaleOf(player));
        PanelPose pose = PanelPose.create(eye.getX(), eye.getY(), eye.getZ(), eye.getYaw(), eye.getPitch(), fit,
                config.panelWidth(), config.panelHeight(), MAX_PITCH);
        double room = room(eye, pose);
        if (room < fit.distance()) {
            fit = fit.at(Math.max(config.minDistance(), room));
            pose = PanelPose.create(eye.getX(), eye.getY(), eye.getZ(), eye.getYaw(), eye.getPitch(), fit,
                    config.panelWidth(), config.panelHeight(), MAX_PITCH);
        }
        surface.pose(player.getWorld(), pose);
        spawnClickBox(eye);
        session.anchored();
    }

    /**
     * Puts the panel on the screen: moves the seat so the camera carries the overlay flag (the
     * pack then hides the crosshair and hotbar), notes the view the cursor starts from, and
     * stands the panel's entities at the eye.
     */
    private void anchorOverlay() {
        if (ui.overlayPacks().settings().hideHud()) {
            flagCamera();
        }
        Location eye = player.getEyeLocation();
        reference = Overlay.reference(eye.getYaw(), eye.getPitch());
        overlayScale = ui.scaleOf(player);
        PanelPose flat = PanelPose.flat(config.panelWidth(), config.panelHeight(),
                Overlay.unit(config.panelHeight(), overlayScale));
        surface.overlay(eye, flat);
        Theme theme = config.theme();
        surface.decorate(reference, theme.color("backdrop"), theme.color("surface-sunken"), theme.color("text"));
        spawnClickBox(eye);
        session.anchored();
    }

    /** Moves the seat by under 1/32 of a block on each axis so the eye sits on the flagged fraction. */
    private void flagCamera() {
        Location eye = player.getEyeLocation();
        double dx = OverlayShaders.flagged(eye.getX()) - eye.getX();
        double dy = OverlayShaders.flagged(eye.getY()) - eye.getY();
        double dz = OverlayShaders.flagged(eye.getZ()) - eye.getZ();
        Location to = seat.getLocation().add(dx, dy, dz);
        adjusting = true;
        try {
            // Teleports keep passengers since 1.21.10; seat the player again should one not.
            seat.teleport(to);
            if (player.getVehicle() != seat) {
                seat.addPassenger(player);
            }
        } finally {
            adjusting = false;
        }
    }

    /** Third person would move the camera off the eye the overlay is placed for. */
    private void holdCamera() {
        AttributeInstance distance = player.getAttribute(Attribute.CAMERA_DISTANCE);
        if (distance == null) {
            return;
        }
        distance.removeModifier(cameraKey);
        distance.addTransientModifier(new AttributeModifier(cameraKey, -1, AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    private void releaseCamera() {
        AttributeInstance distance = player.getAttribute(Attribute.CAMERA_DISTANCE);
        if (distance != null) {
            distance.removeModifier(cameraKey);
        }
    }

    private void spawnClickBox(Location eye) {
        Location boxAt = eye.clone().subtract(0, CLICK_BOX / 2, 0);
        boxAt.setPitch(0);
        clickBox = player.getWorld().spawn(boxAt, Interaction.class, e -> {
            ui.tag(e, player, "click");
            e.setInteractionWidth(CLICK_BOX);
            e.setInteractionHeight(CLICK_BOX);
            e.setResponsive(false);
        });
        player.showEntity(ui.plugin(), clickBox);
    }

    /** Distance to the first block between the eye and the panel's centre or corners, minus a margin. */
    private double room(Location eye, PanelPose pose) {
        double best = Double.MAX_VALUE;
        float[][] points = {{pose.width() / 2f, pose.height() / 2f}, {0, 0}, {pose.width(), 0},
                {0, pose.height()}, {pose.width(), pose.height()}};
        for (float[] point : points) {
            double[] target = pose.world(point[0], point[1], 0);
            Vector dir = new Vector(target[0] - eye.getX(), target[1] - eye.getY(), target[2] - eye.getZ());
            double length = dir.length();
            RayTraceResult hit = eye.getWorld().rayTraceBlocks(eye, dir.normalize(), length + 0.15,
                    FluidCollisionMode.NEVER, true);
            if (hit != null) {
                double ratio = hit.getHitPosition().distance(eye.toVector()) / length;
                best = Math.min(best, (ratio * pose.distance()) - 0.1);
            }
        }
        return best;
    }

    // ---- per tick ----

    void tick() {
        tick++;
        if (!player.isOnline()) {
            session.interrupt(Interrupt.QUIT);
            return;
        }
        if (seat == null || !seat.isValid() || player.getVehicle() != seat
                || (clickBox != null && !clickBox.isValid())) {
            if (anchorIn < 0 || clickBox != null) {
                session.interrupt(Interrupt.SEAT_LOST);
                return;
            }
        }
        if (anchorIn > 0 && --anchorIn == 0) {
            anchorIn = -1;
            anchor();
        }
        if (!session.isOpen()) {
            return;
        }
        PanelPose pose = surface.pose();
        if (pose != null) {
            Location eye = player.getEyeLocation();
            float[] at = overlay
                    ? ui.overlayPacks().overlay().pointer(reference, eye.getYaw(), eye.getPitch(),
                    pose.width(), pose.height(), overlayScale)
                    : pose.pointer(eye.getX(), eye.getY(), eye.getZ(), eye.getYaw(), eye.getPitch());
            if (at == null || at[0] < -pose.width() * 0.25 || at[0] > pose.width() * 1.25
                    || at[1] < -pose.height() * 0.25 || at[1] > pose.height() * 1.25) {
                session.pointerLost();
            } else {
                session.pointer(at[0], at[1]);
            }
        }
        repeatKeys();
        session.tick();
    }

    // ---- input ----

    void input(Input input) {
        Input before = lastInput;
        lastInput = input;
        if (input.isSneak() && (before == null || !before.isSneak())) {
            session.back();
        }
        if (input.isJump() && (before == null || !before.isJump())) {
            session.jump();
        }
        boolean[] now = {input.isForward(), input.isBackward(), input.isLeft(), input.isRight()};
        for (int i = 0; i < 4; i++) {
            if (now[i] && held[i] == 0) {
                held[i] = 1;
                step(i);
            } else if (!now[i]) {
                held[i] = 0;
            }
        }
    }

    private void repeatKeys() {
        for (int i = 0; i < 4; i++) {
            if (held[i] > 0) {
                held[i]++;
                int past = held[i] - config.keyRepeatDelay();
                if (past > 0 && past % Math.max(1, config.keyRepeatEvery()) == 0) {
                    step(i);
                }
            }
        }
    }

    private void step(int key) {
        switch (key) {
            case 0 -> session.move(0, -1);
            case 1 -> session.move(0, 1);
            case 2 -> session.move(-1, 0);
            default -> session.move(1, 0);
        }
    }

    /** Hotbar change: the wheel turned. Returns the steps, positive meaning down. */
    int wheel(int newSlot) {
        int delta = Math.floorMod(newSlot - lastSlot, 9);
        if (delta > 4) {
            delta -= 9;
        }
        return Integer.signum(delta);
    }

    /** Both hands send a click for one press; only the first in a tick counts. */
    boolean firstClickThisTick() {
        if (lastPrimaryTick == tick) {
            return false;
        }
        lastPrimaryTick = tick;
        return true;
    }

    /** Leaving the seat or moving it on purpose: teleports and dismounts then are the session's own. */
    boolean releasing() {
        return releasing || adjusting;
    }

    boolean isSeat(org.bukkit.entity.Entity entity) {
        return entity != null && entity == seat;
    }

    boolean isClickBox(org.bukkit.entity.Entity entity) {
        return entity != null && entity == clickBox;
    }

    // ---- what the client sees ----

    private List<PotionEffectType> maskedTypes() {
        List<PotionEffectType> types = new ArrayList<>();
        for (String key : config.maskedEffects()) {
            PotionEffectType type = Registry.EFFECT.get(Key.key(key));
            if (type != null) {
                types.add(type);
            }
        }
        return types;
    }

    /** Tells only the viewer's client that view-warping effects are gone; the server keeps them. */
    private void maskEffects() {
        for (PotionEffectType type : maskedTypes()) {
            if (player.hasPotionEffect(type)) {
                player.sendPotionEffectChangeRemove(player, type);
            }
        }
    }

    private void unmaskEffects() {
        if (!player.isOnline()) {
            return;
        }
        for (PotionEffectType type : maskedTypes()) {
            PotionEffect effect = player.getPotionEffect(type);
            if (effect != null) {
                player.sendPotionEffectChange(player, effect);
            }
        }
    }

    /**
     * The client widens or narrows its view with movement speed (speed and slowness). While
     * seated, speed does nothing, so it is scaled back to walking speed and the panel keeps the
     * size it was fitted at.
     */
    private void levelFov() {
        if (!config.levelFov()) {
            return;
        }
        AttributeInstance speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        speed.removeModifier(fovKey);
        double current = speed.getValue();
        double walk = player.getWalkSpeed() / 2.0;
        if (current <= 0 || walk <= 0 || Math.abs(current - walk) < 1e-6) {
            return;
        }
        speed.addTransientModifier(new AttributeModifier(fovKey, walk / current - 1,
                AttributeModifier.Operation.MULTIPLY_SCALAR_1));
    }

    private void removeFovLevel() {
        AttributeInstance speed = player.getAttribute(Attribute.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(fovKey);
        }
    }

    /**
     * First-person hands draw over the panel's lower corners. The client is told it holds an
     * item with an empty model, which also hides the bare arm; the inventory is resent on close.
     * Creative players are skipped, since their client may write slots back to the server.
     */
    private void hideHands() {
        if (!config.hideHands() || player.getGameMode() == GameMode.CREATIVE) {
            return;
        }
        try {
            ItemStack empty = ItemStack.of(Material.PAPER);
            empty.setData(DataComponentTypes.ITEM_MODEL, Key.key("minecraft", "air"));
            player.sendEquipmentChange(player, EquipmentSlot.HAND, empty);
            if (!player.getInventory().getItemInOffHand().getType().isAir()) {
                player.sendEquipmentChange(player, EquipmentSlot.OFF_HAND, empty);
            }
            handsHidden = true;
        } catch (RuntimeException e) {
            ui.plugin().getLogger().log(Level.FINE, "Could not hide hands", e);
        }
    }

    private void flushChat() {
        if (!player.isOnline()) {
            deferredChat.clear();
            return;
        }
        Component line;
        while ((line = deferredChat.poll()) != null) {
            player.sendMessage(line);
        }
    }

    void defer(Component message) {
        if (deferredChat.size() < MAX_DEFERRED_CHAT) {
            deferredChat.add(message);
        }
    }
}
