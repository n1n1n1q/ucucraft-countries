package com.ucucraft.countries.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.sub.VaultSub;
import com.ucucraft.countries.config.Feedback;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.rank.RankPermission;
import com.ucucraft.countries.vault.CountryVault;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;

/**
 * The shared vault as an ordinary chest: stored stacks sit in the slots, the bottom row holds
 * the controls. Click a stack to take it, shift-click your own items to store them.
 */
final class TreasuryMenu {

    private final Menus menus;
    private final Services services;
    private final Ui ui;

    TreasuryMenu(Menus menus) {
        this.menus = menus;
        this.services = menus.services;
        this.ui = menus.ui;
    }

    void open(Player player, int page, List<Component> feedback) {
        Country country = menus.countryOf(player);
        if (country == null) {
            menus.hub(player, feedback.isEmpty() ? menus.run(player, "vault") : feedback);
            return;
        }
        int pages = services.vaults.pages();
        int current = Math.max(1, Math.min(pages, page));
        menus.session(player).treasuryPage = current;

        int perPage = services.vaults.slotsPerPage();
        int rows = perPage / 9;
        int bar = rows * 9;
        String kind = kind(country);
        ChestMenu menu = ChestMenu.reuse(player, kind, rows + 1, ui.t("menu-treasury-title", "country", country.getName()));
        menu.redraw(p -> open(p, menus.session(p).treasuryPage, List.of()));

        CountryVault vault = services.vaults.get(country);
        boolean canWithdraw = services.ranks.can(country, player.getUniqueId(), RankPermission.WITHDRAW);
        int from = (current - 1) * perPage;
        for (int i = 0; i < perPage && from + i < vault.size(); i++) {
            ItemStack stack = vault.get(from + i);
            if (stack == null) {
                continue;
            }
            int index = from + i;
            ItemStack shown = stack.clone();
            if (canWithdraw) {
                menu.onClick(i, shown.clone(), (p, click) -> changed(p, take(p, index, shown, click)));
            } else {
                menu.label(i, shown.clone());
            }
        }
        menu.onOwnShiftClick((p, slot) -> changed(p, Feedback.capture(p, () -> {
            Country own = menus.countryOf(p);
            if (own != null) {
                VaultSub.store(services, p, own, slot, Integer.MAX_VALUE);
            }
        })));

        menu.set(bar, Ui.item(Material.DARK_OAK_DOOR, ui.t("menu-back-hall"), List.of()), p -> menus.hub(p, List.of()));
        if (current > 1) {
            menu.set(bar + 1, Ui.item(Material.ARROW, ui.t("menu-page-previous"), List.of()),
                    p -> open(p, current - 1, List.of()));
        }
        menu.label(bar + 2, Ui.item(Material.VAULT, ui.t("menu-treasury-info", "country", country.getName()),
                info(vault, services.eras.eraOf(country), canWithdraw)));
        ItemStack hand = player.getInventory().getItemInMainHand();
        menu.set(bar + 3, Ui.item(Material.HOPPER, ui.t("menu-treasury-deposit"), List.of(
                hand.getType().isAir() ? ui.t("menu-treasury-deposit-empty")
                        : ui.t("menu-treasury-deposit-held", "amount", String.valueOf(hand.getAmount()))
                        .append(hand.effectiveName().colorIfAbsent(NamedTextColor.WHITE)),
                ui.t("menu-treasury-deposit-shift"))),
                p -> changed(p, menus.run(p, "vault", "deposit", "all")));
        ItemStack pageItem = Ui.item(Material.PAPER, ui.t("menu-treasury-page", "page", String.valueOf(current),
                "pages", String.valueOf(pages)), List.of());
        pageItem.setAmount(current);
        menu.label(bar + 4, pageItem);
        if (!feedback.isEmpty()) {
            menu.label(bar + 5, Ui.item(Material.WRITABLE_BOOK, ui.t("menu-treasury-feedback"), feedback));
        }
        if (country.isLeader(player.getUniqueId())) {
            menu.set(bar + 6, Ui.item(Material.TRIPWIRE_HOOK, ui.t("menu-treasury-stewards"),
                    List.of(ui.t("menu-treasury-stewards-tip"))), p -> stewards(p, List.of()));
        }
        if (current < pages) {
            menu.set(bar + 7, Ui.item(Material.ARROW, ui.t("menu-page-next"), List.of()),
                    p -> open(p, current + 1, List.of()));
        }
        menu.set(bar + 8, Ui.item(Material.BARRIER, ui.t("menu-close"), List.of()), Player::closeInventory);
        ItemStack frame = Ui.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int slot = bar; slot < bar + 9; slot++) {
            if (menu.getInventory().getItem(slot) == null) {
                menu.label(slot, frame);
            }
        }
        menu.open(player);
    }

    private static String kind(Country country) {
        return "treasury:" + country.getId();
    }

    /** Shows the result to the actor and refreshes everyone else looking at the same vault. */
    private void changed(Player player, List<Component> feedback) {
        open(player, menus.session(player).treasuryPage, feedback);
        Country country = menus.countryOf(player);
        if (country != null) {
            ChestMenu.redrawOthers(kind(country), player);
        }
    }

    private List<Component> info(CountryVault vault, Era era, boolean canWithdraw) {
        List<Component> lore = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < vault.size(); i++) {
            if (vault.get(i) != null) {
                used++;
            }
        }
        lore.add(ui.t("menu-treasury-used", "used", String.valueOf(used), "size", String.valueOf(vault.size())));
        if (era != null) {
            List<String> caps = new ArrayList<>();
            for (String family : List.of("copper", "iron", "gold", "diamond")) {
                int cap = era.vaultCap(family);
                if (cap >= 0) caps.add(family + " " + cap);
            }
            if (!caps.isEmpty()) {
                lore.add(ui.t("menu-treasury-caps", "caps", String.join(" · ", caps)));
            }
        }
        lore.add(Component.empty());
        if (canWithdraw) {
            lore.add(ui.t("menu-treasury-hint-left"));
            lore.add(ui.t("menu-treasury-hint-right"));
            lore.add(ui.t("menu-treasury-hint-shift"));
        } else {
            lore.add(ui.t("menu-treasury-withdraw-denied"));
        }
        lore.add(ui.t("menu-treasury-deposit-shift"));
        return lore;
    }

    /** Left takes the stack, right takes half, shift takes every item of that kind. */
    private List<Component> take(Player player, int slot, ItemStack shown, ClickType click) {
        if (click.isShiftClick()) {
            Country country = menus.countryOf(player);
            int all = country == null ? 0 : services.vaults.get(country).count(shown.getType());
            return menus.run(player, "vault", "withdraw", shown.getType().getKey().getKey(), String.valueOf(Math.max(1, all)));
        }
        int amount = click == ClickType.RIGHT ? (shown.getAmount() + 1) / 2 : shown.getAmount();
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
            int moved = vault.transferTo(slot, amount, player.getInventory());
            if (moved > 0) {
                services.vaults.save();
                services.eraMessages.send(player, "vault-withdrawn", "amount", String.valueOf(moved),
                        "item", pretty(shown.getType()));
            }
            if (moved < amount) {
                services.eraMessages.send(player, "vault-inventory-full");
            }
        });
    }

    /** Heads of every citizen; the ruler clicks one to grant or revoke withdrawals. */
    void stewards(Player player, List<Component> feedback) {
        Country country = menus.countryOf(player);
        if (country == null) {
            menus.hub(player, feedback);
            return;
        }
        List<UUID> members = new ArrayList<>();
        for (UUID member : country.getMembers()) {
            if (!country.isLeader(member)) {
                members.add(member);
            }
        }
        int rows = Math.max(1, Math.min(5, (members.size() + 8) / 9));
        int bar = rows * 9;
        ChestMenu menu = ChestMenu.reuse(player, "stewards:" + country.getId(), rows + 1,
                ui.t("menu-stewards-title", "country", country.getName()));
        boolean leader = country.isLeader(player.getUniqueId());
        for (int i = 0; i < Math.min(bar, members.size()); i++) {
            UUID member = members.get(i);
            String name = Ui.name(member);
            boolean trusted = country.getTrusted().contains(member);
            boolean byRank = services.ranks.of(country, member).has(RankPermission.WITHDRAW);
            List<Component> lore = new ArrayList<>();
            lore.add(ui.t("menu-stewards-rank", "rank", services.ranks.of(country, member).display()));
            lore.add(ui.t(trusted || byRank ? "menu-stewards-yes" : "menu-stewards-no"));
            lore.add(Component.empty());
            lore.add(ui.t(byRank ? "menu-stewards-by-rank" : trusted ? "menu-stewards-revoke" : "menu-stewards-grant"));
            ItemStack head = Ui.describe(Ui.headItem(member), Component.text(name,
                    Bukkit.getPlayer(member) != null ? NamedTextColor.GREEN : NamedTextColor.GRAY), lore);
            if (byRank || !leader) {
                menu.label(i, head);
            } else {
                menu.set(i, head, p -> stewards(p, menus.run(p, "vault", trusted ? "untrust" : "trust", name)));
            }
        }
        if (members.isEmpty()) {
            menu.label(4, Ui.item(Material.PAPER, ui.t("menu-stewards-nobody"), List.of()));
        }
        menu.set(bar, Ui.item(Material.ARROW, ui.t("menu-back-treasury"), List.of()),
                p -> open(p, menus.session(p).treasuryPage, List.of()));
        if (!feedback.isEmpty()) {
            menu.label(bar + 4, Ui.item(Material.WRITABLE_BOOK, ui.t("menu-treasury-feedback"), feedback));
        }
        menu.set(bar + 8, Ui.item(Material.BARRIER, ui.t("menu-close"), List.of()), Player::closeInventory);
        ItemStack frame = Ui.filler(Material.BLACK_STAINED_GLASS_PANE);
        for (int slot = bar; slot < bar + 9; slot++) {
            if (menu.getInventory().getItem(slot) == null) {
                menu.label(slot, frame);
            }
        }
        menu.open(player);
    }

    private static String pretty(Material material) {
        return material.name().toLowerCase().replace('_', ' ');
    }
}
