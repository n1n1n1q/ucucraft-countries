package com.ucucraft.countries.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.config.Feedback;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.rank.RankPermission;
import com.ucucraft.countries.vault.CountryVault;

import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import net.kyori.adventure.text.Component;

/** The shared vault: deposits, withdrawals, the stack ledger and who may withdraw. */
final class TreasuryMenu {

    private static final int SUMMARY_LINES = 6;

    private final Menus menus;
    private final Services services;
    private final Ui ui;

    TreasuryMenu(Menus menus) {
        this.menus = menus;
        this.services = menus.services;
        this.ui = menus.ui;
    }

    void open(Player player, List<Component> feedback) {
        Country country = menus.countryOf(player);
        if (country == null) {
            menus.hub(player, feedback.isEmpty() ? menus.run(player, "vault") : feedback);
            return;
        }
        CountryVault vault = services.vaults.get(country);
        UUID viewer = player.getUniqueId();
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.card(ItemStack.of(Material.VAULT), ui.t("menu-treasury-card", "country", country.getName(),
                "used", String.valueOf(used(vault)), "size", String.valueOf(vault.size()))));
        body.add(Ui.text(summary(vault, services.eras.eraOf(country))));

        List<ActionButton> buttons = new ArrayList<>();
        buttons.add(ui.button(ui.iconLabel("ledger", "block/chiseled_bookshelf_occupied", ui.t("menu-treasury-ledger")),
                ui.t("menu-treasury-ledger-tip"), Ui.WIDE, p -> ledger(p, 1, List.of())));
        ItemStack hand = player.getInventory().getItemInMainHand();
        buttons.add(ui.button(ui.iconLabel("deposit", "block/hopper_outside", ui.t("menu-treasury-deposit")),
                hand.getType().isAir() ? ui.t("menu-treasury-deposit-empty")
                        : ui.t("menu-treasury-deposit-tip", "amount", String.valueOf(hand.getAmount()))
                        .append(hand.effectiveName()),
                Ui.WIDE, p -> open(p, menus.run(p, "vault", "deposit", "all"))));
        if (services.ranks.can(country, viewer, RankPermission.WITHDRAW)) {
            buttons.add(ui.button(ui.iconLabel("withdraw", "block/dropper_front", ui.t("menu-treasury-withdraw")),
                    ui.t("menu-treasury-withdraw-tip"), Ui.WIDE, p -> withdraw(p, List.of())));
        } else {
            buttons.add(ui.inert(ui.iconLabel("withdraw", "block/dropper_front", ui.t("menu-treasury-withdraw")),
                    ui.t("menu-treasury-withdraw-denied"), Ui.WIDE));
        }
        if (country.isLeader(viewer)) {
            buttons.add(ui.button(ui.iconLabel("stewards", "block/tripwire_hook", ui.t("menu-treasury-stewards")),
                    ui.t("menu-treasury-stewards-tip"), Ui.WIDE, p -> stewards(p, List.of())));
        }
        ui.show(player, ui.t("menu-treasury-title"), body, List.of(), buttons, menus.backToHall(), 2);
    }

    private static int used(CountryVault vault) {
        int used = 0;
        for (int i = 0; i < vault.size(); i++) {
            if (vault.get(i) != null) {
                used++;
            }
        }
        return used;
    }

    private Component summary(CountryVault vault, Era era) {
        List<Component> lines = new ArrayList<>();
        List<Map.Entry<Material, Integer>> entries = new ArrayList<>(vault.summary().entrySet());
        entries.sort((a, b) -> b.getValue() - a.getValue());
        if (entries.isEmpty()) {
            lines.add(ui.t("menu-treasury-empty"));
        }
        for (Map.Entry<Material, Integer> entry : entries.subList(0, Math.min(SUMMARY_LINES, entries.size()))) {
            lines.add(ui.t("menu-treasury-line", "item", pretty(entry.getKey()), "amount", String.valueOf(entry.getValue())));
        }
        if (entries.size() > SUMMARY_LINES) {
            lines.add(ui.t("menu-treasury-more", "count", String.valueOf(entries.size() - SUMMARY_LINES)));
        }
        if (era != null) {
            List<String> caps = new ArrayList<>();
            for (String family : List.of("copper", "iron", "gold", "diamond")) {
                int cap = era.vaultCap(family);
                if (cap >= 0) caps.add(family + " " + cap);
            }
            if (!caps.isEmpty()) {
                lines.add(ui.t("menu-treasury-caps", "caps", String.join(" · ", caps)));
            }
        }
        return Ui.lines(lines);
    }

    void ledger(Player player, int page, List<Component> feedback) {
        Country country = menus.countryOf(player);
        if (country == null) {
            menus.hub(player, feedback);
            return;
        }
        int pages = services.vaults.pages();
        int current = Math.max(1, Math.min(pages, page));
        CountryVault vault = services.vaults.get(country);
        int perPage = services.vaults.slotsPerPage();
        boolean withdraw = services.ranks.can(country, player.getUniqueId(), RankPermission.WITHDRAW);
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.text(ui.t(withdraw ? "menu-ledger-body" : "menu-ledger-body-readonly")));
        List<ActionButton> buttons = new ArrayList<>();
        for (int i = (current - 1) * perPage; i < Math.min(current * perPage, vault.size()); i++) {
            ItemStack stack = vault.get(i);
            if (stack == null) {
                continue;
            }
            int slot = i;
            ItemStack shown = stack.clone();
            Component label = Component.text(shown.getAmount() + " × ").append(shown.effectiveName());
            buttons.add(withdraw
                    ? ui.button(label, shown.displayName(), Ui.WIDE, p -> ledger(p, current, take(p, slot, shown)))
                    : ui.inert(label, shown.displayName(), Ui.WIDE));
        }
        if (buttons.isEmpty()) {
            body.add(Ui.text(ui.t("menu-ledger-empty")));
        }
        if (current > 1) {
            buttons.add(ui.button(ui.t("menu-page-previous"), null, Ui.WIDE, p -> ledger(p, current - 1, List.of())));
        }
        if (current < pages) {
            buttons.add(ui.button(ui.t("menu-page-next"), null, Ui.WIDE, p -> ledger(p, current + 1, List.of())));
        }
        ui.show(player, ui.t("menu-ledger-title", "country", country.getName(), "page", String.valueOf(current),
                "pages", String.valueOf(pages)), body, List.of(), buttons,
                menus.back(ui.t("menu-back-treasury"), p -> open(p, List.of())), 2);
    }

    /** Moves exactly the stack the player clicked, if it is still in that slot. */
    private List<Component> take(Player player, int slot, ItemStack shown) {
        return Feedback.capture(player, () -> {
            Country country = menus.countryOf(player);
            if (country == null || !services.ranks.can(country, player.getUniqueId(), RankPermission.WITHDRAW)) {
                services.eraMessages.send(player, "vault-no-withdraw");
                return;
            }
            CountryVault vault = services.vaults.get(country);
            if (!shown.equals(vault.get(slot))) {
                services.messages.send(player, "menu-ledger-moved");
                return;
            }
            int moved = vault.transferTo(slot, shown.getAmount(), player.getInventory());
            if (moved > 0) {
                services.vaults.save();
                services.eraMessages.send(player, "vault-withdrawn", "amount", String.valueOf(moved),
                        "item", pretty(shown.getType()));
            }
            if (moved < shown.getAmount()) {
                services.eraMessages.send(player, "vault-inventory-full");
            }
        });
    }

    void withdraw(Player player, List<Component> feedback) {
        Country country = menus.countryOf(player);
        if (country == null) {
            menus.hub(player, feedback);
            return;
        }
        Map<Material, Integer> stock = services.vaults.get(country).summary();
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        if (stock.isEmpty()) {
            body.add(Ui.text(ui.t("menu-treasury-empty")));
            ui.show(player, ui.t("menu-withdraw-title"), body, List.of(), List.of(),
                    menus.back(ui.t("menu-back-treasury"), p -> open(p, List.of())), 1);
            return;
        }
        body.add(Ui.text(ui.t("menu-withdraw-body")));
        List<SingleOptionDialogInput.OptionEntry> options = new ArrayList<>();
        List<Map.Entry<Material, Integer>> entries = new ArrayList<>(stock.entrySet());
        entries.sort((a, b) -> b.getValue() - a.getValue());
        for (Map.Entry<Material, Integer> entry : entries) {
            options.add(SingleOptionDialogInput.OptionEntry.create(entry.getKey().getKey().getKey(),
                    ui.t("menu-treasury-line", "item", pretty(entry.getKey()), "amount", String.valueOf(entry.getValue())),
                    options.isEmpty()));
        }
        List<DialogInput> inputs = List.of(
                DialogInput.singleOption("material", ui.t("menu-withdraw-material"), options).width(250).build(),
                Ui.textInput("amount", ui.t("menu-withdraw-amount"), "64", 5));
        List<ActionButton> buttons = List.of(ui.button(ui.t("menu-withdraw-confirm"), null, Ui.WIDE, (p, response) -> {
            String material = Ui.input(response, "material");
            String amount = Ui.input(response, "amount");
            withdraw(p, menus.run(p, "vault", "withdraw", material, amount.isEmpty() ? "64" : amount));
        }));
        ui.show(player, ui.t("menu-withdraw-title"), body, inputs, buttons,
                menus.back(ui.t("menu-back-treasury"), p -> open(p, List.of())), 1);
    }

    void stewards(Player player, List<Component> feedback) {
        Country country = menus.countryOf(player);
        if (country == null) {
            menus.hub(player, feedback);
            return;
        }
        List<DialogBody> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        body.add(Ui.text(ui.t("menu-stewards-body")));
        List<ActionButton> buttons = new ArrayList<>();
        for (UUID member : country.getMembers()) {
            if (country.isLeader(member)) {
                continue;
            }
            String name = Ui.name(member);
            boolean trusted = country.getTrusted().contains(member);
            boolean byRank = services.ranks.of(country, member).has(RankPermission.WITHDRAW);
            Component label = Ui.member(member).append(ui.t(trusted || byRank ? "menu-stewards-yes" : "menu-stewards-no"));
            if (byRank) {
                buttons.add(ui.inert(label, ui.t("menu-stewards-by-rank"), Ui.WIDE));
            } else {
                buttons.add(ui.button(label, ui.t(trusted ? "menu-stewards-revoke" : "menu-stewards-grant"), Ui.WIDE,
                        p -> stewards(p, menus.run(p, "vault", trusted ? "untrust" : "trust", name))));
            }
        }
        if (buttons.isEmpty()) {
            body.add(Ui.text(ui.t("menu-stewards-nobody")));
        }
        ui.show(player, ui.t("menu-stewards-title"), body, List.of(), buttons,
                menus.back(ui.t("menu-back-treasury"), p -> open(p, List.of())), 2);
    }

    private static String pretty(Material material) {
        return material.name().toLowerCase().replace('_', ' ');
    }
}
