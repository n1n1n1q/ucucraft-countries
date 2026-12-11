package com.ucucraft.countries.vault;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.model.Country;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class CountryDialogs {
    private CountryDialogs() {}

    public static boolean show(Player player, String screen) {
        Dialog dialog = RegistryAccess.registryAccess().getRegistry(RegistryKey.DIALOG)
                .get(new NamespacedKey("ucucraft", screen));
        if (dialog == null) return false;
        player.showDialog(dialog);
        return true;
    }

    public static void ledger(Services services, Player viewer, Country country, int page) {
        CountryVault vault = services.vaults.get(country);
        int perPage = services.vaults.slotsPerPage();
        List<ActionButton> buttons = new ArrayList<>();
        for (int i = (page - 1) * perPage; i < Math.min(page * perPage, vault.size()); i++) {
            if (vault.get(i) == null) continue;
            int slot = i;
            ItemStack shown = vault.get(i).clone();
            var action = country.canWithdraw(viewer.getUniqueId()) ? DialogAction.customClick((response, audience) -> {
                if (!(audience instanceof Player player) || !player.getUniqueId().equals(viewer.getUniqueId())
                        || services.countries.getByPlayer(player.getUniqueId()) != country
                        || !country.canWithdraw(player.getUniqueId())) return;
                if (shown.equals(vault.get(slot))) {
                    if (vault.transferTo(slot, shown.getAmount(), player.getInventory()) > 0) services.vaults.save();
                    else services.eraMessages.send(player, "vault-inventory-full");
                }
                ledger(services, player, country, page);
            }, ClickCallback.Options.builder().uses(1).build()) : null;
            buttons.add(ActionButton.create(Component.text(shown.getAmount() + " × ").append(shown.effectiveName()),
                    shown.displayName(), 145, action));
        }
        if (page > 1) buttons.add(pageButton("‹", page - 1));
        if (page < services.vaults.pages()) buttons.add(pageButton("›", page + 1));
        var back = ActionButton.create(Component.text("Treasury"), null, 145,
                DialogAction.staticAction(ClickEvent.runCommand("/country vault")));
        // Keep the empty, single-page ledger navigable even when the UI pack is absent.
        if (buttons.isEmpty()) buttons.add(ActionButton.create(Component.text("Empty"), null, 145, null));
        var title = Component.text(country.getName() + "  ·  " + page + "/" + services.vaults.pages(), NamedTextColor.GOLD);
        viewer.showDialog(Dialog.create(factory -> factory.empty().base(DialogBase.builder(title).pause(false).build())
                .type(DialogType.multiAction(buttons, back, 2))));
    }

    private static ActionButton pageButton(String arrow, int page) {
        return ActionButton.create(Component.text(arrow + "  " + page), null, 145,
                DialogAction.staticAction(ClickEvent.runCommand("/country vault " + page)));
    }
}
