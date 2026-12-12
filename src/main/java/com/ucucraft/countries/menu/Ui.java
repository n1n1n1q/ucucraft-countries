package com.ucucraft.countries.menu;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.logging.Level;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.SkullMeta;

import com.destroystokyo.paper.profile.ProfileProperty;
import com.ucucraft.countries.Services;
import com.ucucraft.countries.model.Country;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.key.InvalidKeyException;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.object.ObjectContents;
import net.kyori.adventure.text.object.PlayerHeadObjectContents;

/** Building blocks shared by every menu screen: text, textures, buttons and dialogs. */
final class Ui {

    static final TextColor TITLE = TextColor.color(0xE9BE72);
    static final TextColor LABEL = TextColor.color(0xF2E4C6);
    static final TextColor TIP = TextColor.color(0xB6D7C9);
    static final TextColor BODY = TextColor.color(0xC3DBCF);
    static final TextColor MUTED = TextColor.color(0x6F7F78);

    static final int WIDE = 150;
    static final int TEXT_WIDTH = 300;

    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder()
            .uses(1).lifetime(Duration.ofMinutes(15)).build();

    private final Services services;

    Ui(Services services) {
        this.services = services;
    }

    // ---- text ----

    /** Menu text from the language file. */
    Component t(String key, String... placeholders) {
        return services.messages.component(key, placeholders);
    }

    String raw(String key, String... placeholders) {
        return services.messages.text(key, placeholders);
    }

    Component mm(String miniMessage) {
        return services.messages.parse(miniMessage);
    }

    static Component lines(List<? extends Component> lines) {
        return Component.join(JoinConfiguration.newlines(), lines);
    }

    /** A bar of thick dashes, filled in proportion to fraction. */
    static Component bar(double fraction, int length) {
        int filled = (int) Math.round(Math.max(0, Math.min(1, fraction)) * length);
        TextColor fill = fraction >= 1 ? NamedTextColor.GREEN : fraction >= 0.5 ? NamedTextColor.YELLOW : NamedTextColor.GOLD;
        return Component.text()
                .append(Component.text("━".repeat(filled), fill))
                .append(Component.text("━".repeat(length - filled), NamedTextColor.DARK_GRAY))
                .build();
    }

    static String percent(double fraction) {
        return Math.round(Math.max(0, Math.min(1, fraction)) * 100) + "%";
    }

    // ---- textures ----

    /** A configurable block-atlas texture drawn inline in text. */
    Component sprite(String name, String fallback) {
        return spritePath(services.config.menuSprite(name, fallback));
    }

    static Component spritePath(String path) {
        try {
            return Component.object(ObjectContents.sprite(Key.key(path))).color(NamedTextColor.WHITE);
        } catch (InvalidKeyException e) {
            return Component.text("■", NamedTextColor.GRAY);
        }
    }

    /** The member's face drawn inline; online players bring their skin so nothing is looked up. */
    static Component head(UUID id) {
        PlayerHeadObjectContents.Builder builder = ObjectContents.playerHead().id(id);
        String name = Bukkit.getOfflinePlayer(id).getName();
        if (name != null && PlayerHeadObjectContents.isValidName(name)) {
            builder.name(name);
        }
        Player online = Bukkit.getPlayer(id);
        if (online != null) {
            for (ProfileProperty property : online.getPlayerProfile().getProperties()) {
                if (property.getName().equals("textures")) {
                    builder.profileProperty(property.getSignature() == null
                            ? PlayerHeadObjectContents.property(property.getName(), property.getValue())
                            : PlayerHeadObjectContents.property(property.getName(), property.getValue(), property.getSignature()));
                }
            }
        }
        return Component.object(builder.build()).color(NamedTextColor.WHITE);
    }

    static String name(UUID id) {
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name != null ? name : id.toString().substring(0, 8);
    }

    /** Face and name, green while online. */
    static Component member(UUID id) {
        boolean online = Bukkit.getPlayer(id) != null;
        return Component.text()
                .append(head(id))
                .append(Component.text(" " + name(id), online ? NamedTextColor.GREEN : NamedTextColor.GRAY))
                .build();
    }

    // ---- items ----

    static ItemStack item(Material material, Component name, List<Component> lore) {
        return describe(ItemStack.of(material), name, lore);
    }

    /** A copy of the item with this name and upright lore, and no vanilla tooltip lines. */
    static ItemStack describe(ItemStack item, Component name, List<Component> lore) {
        ItemStack copy = item.clone();
        copy.editMeta(meta -> {
            // Heads and renamed banners ignore the item name, so the custom name carries it too.
            meta.itemName(name);
            meta.customName(name.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
            meta.lore(plain(lore));
            meta.addItemFlags(ItemFlag.values());
        });
        return copy;
    }

    static ItemStack filler(Material material) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(meta -> meta.setHideTooltip(true));
        return item;
    }

    /** Country's banner, or a plain white one before a flag is set. */
    static ItemStack flag(Country country) {
        ItemStack flag = country == null ? null : country.getFlag();
        return flag != null ? flag : ItemStack.of(Material.WHITE_BANNER);
    }

    static ItemStack headItem(UUID id) {
        ItemStack item = ItemStack.of(Material.PLAYER_HEAD);
        OfflinePlayer player = Bukkit.getOfflinePlayer(id);
        item.editMeta(SkullMeta.class, meta -> meta.setOwningPlayer(player));
        return item;
    }

    /** Lore lines start italic by default; menus want them upright. */
    private static List<Component> plain(List<Component> lore) {
        List<Component> result = new ArrayList<>();
        for (Component line : lore) {
            result.add(line.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        return result;
    }

    // ---- dialogs ----

    static DialogBody text(Component text) {
        return DialogBody.plainMessage(text, TEXT_WIDTH);
    }

    static DialogBody card(ItemStack item, Component description) {
        return DialogBody.item(item)
                .description(DialogBody.plainMessage(description, 250))
                .showDecorations(false)
                .showTooltip(true)
                .width(24)
                .height(24)
                .build();
    }

    /** Captured action results, shown above the rest of the screen. */
    static void feedback(List<DialogBody> body, List<Component> feedback) {
        if (feedback != null && !feedback.isEmpty()) {
            body.add(text(lines(feedback)));
        }
    }

    ActionButton button(Component label, Component tooltip, int width, Consumer<Player> onClick) {
        return button(label, tooltip, width, (player, response) -> onClick.accept(player));
    }

    /** A button that runs on the server; the screen stays up until the next one replaces it. */
    ActionButton button(Component label, Component tooltip, int width, BiConsumer<Player, DialogResponseView> onClick) {
        if (onClick == null) {
            return ActionButton.create(label.colorIfAbsent(MUTED), tooltip, width, null);
        }
        return ActionButton.create(label.colorIfAbsent(LABEL), tooltip == null ? null : tooltip.colorIfAbsent(TIP), width,
                DialogAction.customClick((response, audience) -> {
                    if (!(audience instanceof Player player) || !player.isOnline()) {
                        return;
                    }
                    try {
                        onClick.accept(player, response);
                    } catch (RuntimeException e) {
                        services.plugin.getLogger().log(Level.WARNING, "Menu action failed", e);
                        player.closeDialog();
                    }
                }, ONCE));
    }

    ActionButton close() {
        return button(t("menu-close"), null, WIDE, Player::closeDialog);
    }

    /** A button that does nothing, used for labels and locked options. */
    ActionButton inert(Component label, Component tooltip, int width) {
        return ActionButton.create(label.colorIfAbsent(MUTED), tooltip == null ? null : tooltip.colorIfAbsent(TIP), width, null);
    }

    /** Label with a texture in front of it. */
    Component iconLabel(String sprite, String fallback, Component label) {
        return Component.text().append(sprite(sprite, fallback)).append(Component.text("  ")).append(label).build();
    }

    void show(Player player, Component title, List<DialogBody> body, List<? extends DialogInput> inputs,
              List<ActionButton> buttons, ActionButton exit, int columns) {
        leaveChest(player);
        DialogBase base = DialogBase.builder(title.colorIfAbsent(TITLE))
                .canCloseWithEscape(true)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.NONE)
                .body(body)
                .inputs(inputs)
                .build();
        DialogType type = buttons.isEmpty()
                ? (exit != null ? DialogType.notice(exit) : DialogType.notice())
                : DialogType.multiAction(buttons, exit, Math.max(1, columns));
        player.showDialog(Dialog.create(factory -> factory.empty().base(base).type(type)));
    }

    /** Yes/no screen for actions that cannot be undone. */
    void confirm(Player player, Component title, Component message, Component yes, Consumer<Player> onYes,
                 Consumer<Player> onNo) {
        leaveChest(player);
        DialogBase base = DialogBase.builder(title.colorIfAbsent(TITLE))
                .canCloseWithEscape(true)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.NONE)
                .body(List.of(text(message.colorIfAbsent(BODY))))
                .build();
        DialogType type = DialogType.confirmation(
                button(yes.colorIfAbsent(NamedTextColor.RED), null, 140, onYes),
                button(t("menu-cancel"), null, 140, onNo));
        player.showDialog(Dialog.create(factory -> factory.empty().base(base).type(type)));
    }

    /** A dialog over an open chest menu would leave the server thinking the chest is still open. */
    private static void leaveChest(Player player) {
        if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof ChestMenu) {
            player.closeInventory();
        }
    }

    /** Text typed into a dialog input, trimmed; empty when blank or missing. */
    static String input(DialogResponseView response, String key) {
        String value = response == null ? null : response.getText(key);
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    static DialogInput textInput(String key, Component label, String initial, int maxLength) {
        return DialogInput.text(key, label.colorIfAbsent(BODY)).width(250).maxLength(maxLength)
                .initial(initial == null ? "" : initial).build();
    }
}
