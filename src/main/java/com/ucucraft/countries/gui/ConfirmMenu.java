package com.ucucraft.countries.gui;

import java.util.List;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;

import net.kyori.adventure.text.Component;

/** Generic yes/no screen used before anything irreversible. */
public final class ConfirmMenu extends Menu {

    private final ItemStack subject;
    private final String questionKey;
    private final String[] placeholders;
    private final Runnable onConfirm;

    public ConfirmMenu(Services services, Player viewer, Menu parent, ItemStack subject,
                       String questionKey, Runnable onConfirm, String... placeholders) {
        super(services, viewer, parent);
        this.subject = subject;
        this.questionKey = questionKey;
        this.onConfirm = onConfirm;
        this.placeholders = placeholders;
    }

    @Override
    protected String id() {
        return "confirm";
    }

    @Override
    protected int rows() {
        return layout().rows(3);
    }

    @Override
    protected void build() {
        Layout layout = layout();
        set(layout.slot("subject", 13), subjectItem());
        set(layout.slot("confirm", 11), Icons.of(layout.material("confirm", Material.LIME_CONCRETE))
                .name(lang().component("confirm-yes")).build(), () -> {
            sound("success");
            onConfirm.run();
            back();
        });
        set(layout.slot("cancel", 15), Icons.of(layout.material("cancel", Material.RED_CONCRETE))
                .name(lang().component("confirm-no")).build(), this::back);
    }

    private ItemStack subjectItem() {
        List<Component> lines = lore().add(questionKey, placeholders).build();
        if (subject == null) {
            return Icons.of(Material.PAPER).name(lang().component("menu-confirm-title")).lore(lines).build();
        }
        ItemStack copy = subject.clone();
        var meta = copy.getItemMeta();
        if (meta != null) {
            meta.lore(lines);
            copy.setItemMeta(meta);
        }
        return copy;
    }
}
