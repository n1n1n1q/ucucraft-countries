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

/**
 * Building blocks shared by every menu screen: text, textures, buttons, and the screens they make.
 * A screen is drawn as an MC GUI page when that plugin is in use, else as a dialog.
 */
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

    // ---- screens ----

    /** Something shown in a screen's body. */
    sealed interface Block permits Text, Card, Note {
    }

    /** A paragraph of formatted text. */
    record Text(Component text) implements Block {
    }

    /** An item beside its description; with an action the whole card is clickable. */
    record Card(ItemStack item, Component text, Button action) implements Block {
    }

    /** What the last action said, shown above the rest. */
    record Note(Component text) implements Block {
    }

    /** A text field; its value reaches the buttons that read input. */
    record Input(String key, Component label, String initial, int maxLength) {
    }

    /** What the player typed, by input key. */
    interface Response {
        String text(String key);
    }

    /**
     * A button. Without an action it is a label or a locked option. Buttons that read input are the
     * ones a page offers when the player goes to type.
     */
    record Button(Component label, Component tooltip, int width, BiConsumer<Player, Response> action, boolean readsInput) {
        boolean enabled() {
            return action != null;
        }
    }

    /** One screen, drawn as a dialog or as a page. */
    record Screen(Component title, List<Block> body, List<Input> inputs, List<Button> buttons, Button exit,
                  int columns, boolean confirm) {
    }

    /** Draws screens somewhere other than a dialog. */
    interface Pages {
        /** Draws the screen for the player; false when a dialog has to do instead. */
        boolean show(Player player, Screen screen);

        /** Takes the player's page down, if they have one open; true if one was. */
        boolean close(Player player);
    }

    private Pages pages;

    void pages(Pages pages) {
        this.pages = pages;
    }

    static Block text(Component text) {
        return new Text(text);
    }

    static Block card(ItemStack item, Component description) {
        return new Card(item, description, null);
    }

    static Block card(ItemStack item, Component description, Button action) {
        return new Card(item, description, action);
    }

    /** Captured action results, shown above the rest of the screen. */
    static void feedback(List<Block> body, List<Component> feedback) {
        if (feedback != null && !feedback.isEmpty()) {
            body.add(new Note(lines(feedback)));
        }
    }

    Button button(Component label, Component tooltip, int width, Consumer<Player> onClick) {
        return new Button(label.colorIfAbsent(LABEL), tooltip == null ? null : tooltip.colorIfAbsent(TIP), width,
                onClick == null ? null : (player, response) -> onClick.accept(player), false);
    }

    /** A button that reads what the player typed. */
    Button button(Component label, Component tooltip, int width, BiConsumer<Player, Response> onClick) {
        return new Button(label.colorIfAbsent(LABEL), tooltip == null ? null : tooltip.colorIfAbsent(TIP), width,
                onClick, onClick != null);
    }

    Button close() {
        return button(t("menu-close"), null, WIDE, this::closeAll);
    }

    /** A button that does nothing, used for labels and locked options. */
    Button inert(Component label, Component tooltip, int width) {
        return new Button(label.colorIfAbsent(MUTED), tooltip == null ? null : tooltip.colorIfAbsent(TIP), width, null, false);
    }

    /** Label with a texture in front of it. */
    Component iconLabel(String sprite, String fallback, Component label) {
        return Component.text().append(sprite(sprite, fallback)).append(Component.text("  ")).append(label).build();
    }

    void show(Player player, Component title, List<Block> body, List<Input> inputs,
              List<Button> buttons, Button exit, int columns) {
        show(player, new Screen(title.colorIfAbsent(TITLE), body, inputs, buttons, exit, Math.max(1, columns), false));
    }

    /** Yes/no screen for actions that cannot be undone. */
    void confirm(Player player, Component title, Component message, Component yes, Consumer<Player> onYes,
                 Consumer<Player> onNo) {
        List<Button> buttons = List.of(
                button(yes.colorIfAbsent(NamedTextColor.RED), null, 140, onYes),
                button(t("menu-cancel"), null, 140, onNo));
        show(player, new Screen(title.colorIfAbsent(TITLE), List.of(text(message.colorIfAbsent(BODY))), List.of(),
                buttons, null, 2, true));
    }

    void show(Player player, Screen screen) {
        leaveChest(player);
        if (pages != null) {
            try {
                if (pages.show(player, screen)) {
                    return;
                }
            } catch (RuntimeException e) {
                services.plugin.getLogger().log(Level.WARNING, "Could not draw a menu page; showing a dialog", e);
            }
        }
        dialog(player, screen);
    }

    /**
     * The screen as a dialog. Pages cannot take typing, so they come here for that, with only the
     * inputs and the buttons that read them; back draws the whole screen again.
     */
    void typing(Player player, Screen screen) {
        List<Button> readers = new ArrayList<>();
        for (Button button : screen.buttons()) {
            if (button.readsInput()) {
                readers.add(button);
            }
        }
        List<Block> body = new ArrayList<>();
        for (Block block : screen.body()) {
            if (block instanceof Note) {
                body.add(block);
            }
        }
        Button back = button(t("menu-back"), null, WIDE, p -> show(p, screen));
        closePage(player);
        dialog(player, new Screen(screen.title(), body, screen.inputs(), readers, back, 1, false));
    }

    void dialog(Player player, Screen screen) {
        List<DialogBody> body = new ArrayList<>();
        List<ActionButton> buttons = new ArrayList<>();
        for (Block block : screen.body()) {
            switch (block) {
                case Text text -> body.add(DialogBody.plainMessage(text.text(), TEXT_WIDTH));
                case Note note -> body.add(DialogBody.plainMessage(note.text(), TEXT_WIDTH));
                case Card card -> {
                    body.add(DialogBody.item(card.item())
                            .description(DialogBody.plainMessage(card.text(), 250))
                            .showDecorations(false)
                            .showTooltip(true)
                            .width(24)
                            .height(24)
                            .build());
                    if (card.action() != null) {
                        buttons.add(actionButton(card.action()));
                    }
                }
            }
        }
        List<DialogInput> inputs = new ArrayList<>();
        for (Input input : screen.inputs()) {
            inputs.add(DialogInput.text(input.key(), input.label().colorIfAbsent(BODY)).width(250)
                    .maxLength(input.maxLength()).initial(input.initial() == null ? "" : input.initial()).build());
        }
        for (Button button : screen.buttons()) {
            buttons.add(actionButton(button));
        }
        DialogBase base = DialogBase.builder(screen.title())
                .canCloseWithEscape(true)
                .pause(false)
                .afterAction(DialogBase.DialogAfterAction.NONE)
                .body(body)
                .inputs(inputs)
                .build();
        ActionButton exit = screen.exit() == null ? null : actionButton(screen.exit());
        DialogType type;
        if (screen.confirm() && buttons.size() == 2) {
            type = DialogType.confirmation(buttons.get(0), buttons.get(1));
        } else if (buttons.isEmpty()) {
            type = exit != null ? DialogType.notice(exit) : DialogType.notice();
        } else {
            type = DialogType.multiAction(buttons, exit, screen.columns());
        }
        player.showDialog(Dialog.create(factory -> factory.empty().base(base).type(type)));
    }

    private ActionButton actionButton(Button button) {
        if (!button.enabled()) {
            return ActionButton.create(button.label(), button.tooltip(), button.width(), null);
        }
        return ActionButton.create(button.label(), button.tooltip(), button.width(),
                DialogAction.customClick((response, audience) -> {
                    if (audience instanceof Player player) {
                        run(player, button, response::getText);
                    }
                }, ONCE));
    }

    /** Runs a button for the player, whichever screen it was on. */
    void run(Player player, Button button, Response response) {
        if (!player.isOnline() || !button.enabled()) {
            return;
        }
        try {
            button.action().accept(player, response);
        } catch (RuntimeException e) {
            services.plugin.getLogger().log(Level.WARNING, "Menu action failed", e);
            closeAll(player);
        }
    }

    /** Takes down whatever menu the player has open. */
    void closeAll(Player player) {
        player.closeDialog();
        closePage(player);
    }

    /** Takes down the player's page; true if one was open. */
    boolean closePage(Player player) {
        return pages != null && pages.close(player);
    }

    /** A dialog over an open chest menu would leave the server thinking the chest is still open. */
    private static void leaveChest(Player player) {
        if (player.getOpenInventory().getTopInventory().getHolder(false) instanceof ChestMenu) {
            player.closeInventory();
        }
    }

    /** Text typed into an input, trimmed; empty when blank or missing. */
    static String input(Response response, String key) {
        String value = response == null ? null : response.text(key);
        return value == null ? "" : value.trim().replaceAll("\\s+", " ");
    }

    static Input textInput(String key, Component label, String initial, int maxLength) {
        return new Input(key, label, initial == null ? "" : initial, maxLength);
    }
}
