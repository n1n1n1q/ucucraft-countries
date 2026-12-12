package com.ucucraft.countries.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.CountryCommand;
import com.ucucraft.countries.config.Feedback;
import com.ucucraft.countries.manager.InviteManager.Invite;
import com.ucucraft.countries.model.Country;

import com.ucucraft.countries.menu.Ui.Button;
import com.ucucraft.countries.menu.Ui.Block;
import net.kyori.adventure.text.Component;

/**
 * The Charter Hall: every country screen starts here. Actions run the same subcommands as
 * chat, and whatever they would print is shown on the next screen instead.
 */
public final class Menus implements Listener {

    /** Per-player view state that survives moving between screens. */
    static final class Session {
        int mapSize;
        int registryPage;
        int treasuryPage = 1;
        String registryQuery = "";
        RegistryMenu.Sort registrySort = RegistryMenu.Sort.CITIZENS;
    }

    final Services services;
    final Ui ui;
    private final CountryCommand commands;
    private final Map<UUID, Session> sessions = new HashMap<>();

    final CountryMenu country;
    final RegistryMenu registry;
    final LandMenu land;
    final TreasuryMenu treasury;
    final EmbassyMenu embassy;
    final ProgressMenu progress;

    public Menus(Services services, CountryCommand commands) {
        this.services = services;
        this.commands = commands;
        this.ui = new Ui(services);
        this.country = new CountryMenu(this);
        this.registry = new RegistryMenu(this);
        this.land = new LandMenu(this);
        this.treasury = new TreasuryMenu(this);
        this.embassy = new EmbassyMenu(this);
        this.progress = new ProgressMenu(this);
        services.plugin.getServer().getPluginManager().registerEvents(this, services.plugin);
        services.plugin.getServer().getPluginManager().registerEvents(new ChestMenu.Clicks(services.plugin), services.plugin);
        if (services.plugin.getServer().getPluginManager().isPluginEnabled("MCGUI")) {
            ui.pages(McGuiPages.attach(services, ui));
        }
        ChestMenu.beforeOpen = ui::closePage;
    }

    // ---- entry points used by commands ----

    public void hub(Player player) {
        hub(player, List.of());
    }

    public void registry(Player player) {
        registry.open(player);
    }

    public void land(Player player) {
        land.open(player, List.of());
    }

    public void treasury(Player player) {
        treasury.open(player, 1, List.of());
    }

    public void ledger(Player player, int page) {
        treasury.open(player, page, List.of());
    }

    // ---- shared plumbing ----

    /** Runs /country with these arguments and returns what it would have said in chat. */
    List<Component> run(Player player, String... args) {
        return Feedback.capture(player, () -> commands.dispatch(player, args));
    }

    Session session(Player player) {
        return sessions.computeIfAbsent(player.getUniqueId(), id -> {
            Session session = new Session();
            session.mapSize = services.config.menuMapSize();
            return session;
        });
    }

    Country countryOf(Player player) {
        return services.countries.getByPlayer(player.getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    // ---- the hall ----

    void hub(Player player, List<Component> feedback) {
        Country own = countryOf(player);
        List<Block> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        List<Button> buttons = new ArrayList<>();
        buttons.add(ui.button(ui.iconLabel("registry", "block/bookshelf", ui.t("menu-hub-registry")),
                ui.t("menu-hub-registry-tip"), Ui.WIDE, this::registry));
        if (own == null) {
            body.addFirst(Ui.card(Ui.flag(null), ui.t("menu-hub-stateless")));
            buttons.add(ui.button(ui.iconLabel("found", "block/smithing_table_front", ui.t("menu-hub-found")),
                    ui.t("menu-hub-found-tip"), Ui.WIDE, p -> found(p, "", List.of())));
            List<Invite> invites = services.invites.pending(player.getUniqueId());
            if (!invites.isEmpty()) {
                buttons.add(ui.button(ui.iconLabel("invitations", "block/note_block",
                                ui.t("menu-hub-invitations", "count", String.valueOf(invites.size()))),
                        ui.t("menu-hub-invitations-tip"), Ui.WIDE, p -> invitations(p, List.of())));
            }
        } else {
            body.addFirst(Ui.card(Ui.flag(own), ui.t("menu-hub-citizen",
                    "country", own.getName(),
                    "rank", services.ranks.of(own, player.getUniqueId()).display(),
                    "era", eraName(own),
                    "members", String.valueOf(own.getMembers().size()),
                    "chunks", String.valueOf(services.claims.count(own.getId())),
                    "limit", limitText(own))));
            buttons.add(ui.button(ui.iconLabel("my-country", "block/lodestone_top", ui.t("menu-hub-country")),
                    ui.t("menu-hub-country-tip"), Ui.WIDE, p -> country.overview(p, List.of())));
            buttons.add(ui.button(ui.iconLabel("land", "block/cartography_table_top", ui.t("menu-hub-land")),
                    ui.t("menu-hub-land-tip"), Ui.WIDE, this::land));
            buttons.add(ui.button(ui.iconLabel("treasury", "block/barrel_top", ui.t("menu-hub-treasury")),
                    ui.t("menu-hub-treasury-tip"), Ui.WIDE, this::treasury));
            int offers = services.diplomacy.pending(own.getId()).size();
            buttons.add(ui.button(ui.iconLabel("embassy", "block/lectern_top", offers > 0
                            ? ui.t("menu-hub-embassy-offers", "count", String.valueOf(offers))
                            : ui.t("menu-hub-embassy")),
                    ui.t("menu-hub-embassy-tip"), Ui.WIDE, p -> embassy.open(p, List.of())));
            buttons.add(ui.button(ui.iconLabel("progress", "block/enchanting_table_top", ui.t("menu-hub-progress")),
                    ui.t("menu-hub-progress-tip"), Ui.WIDE, p -> progress.era(p, List.of(), q -> hub(q, List.of()))));
        }
        ui.show(player, ui.t("menu-hub-title"), body, List.of(), buttons, ui.close(), 2);
    }

    /** Back button that returns to the hall. */
    Button backToHall() {
        return ui.button(ui.t("menu-back-hall"), null, Ui.WIDE, p -> hub(p, List.of()));
    }

    Button back(Component label, Consumer<Player> target) {
        return ui.button(label, null, Ui.WIDE, target);
    }

    void found(Player player, String typed, List<Component> feedback) {
        List<Block> body = new ArrayList<>();
        body.add(Ui.card(Ui.flag(null), ui.t("menu-found-body",
                "min", String.valueOf(services.config.nameMinLength()),
                "max", String.valueOf(services.config.nameMaxLength()))));
        Ui.feedback(body, feedback);
        List<Button> buttons = List.of(ui.button(ui.t("menu-found-confirm"), ui.t("menu-found-confirm-tip"), Ui.WIDE,
                (p, response) -> {
                    String name = Ui.input(response, "name");
                    List<Component> result = name.isEmpty() ? List.of(ui.t("menu-name-empty")) : run(p, "create", name);
                    if (countryOf(p) != null) {
                        country.overview(p, result);
                    } else {
                        found(p, name, result);
                    }
                }));
        ui.show(player, ui.t("menu-found-title"), body,
                List.of(Ui.textInput("name", ui.t("menu-found-input"), typed, services.config.nameMaxLength())),
                buttons, backToHall(), 1);
    }

    void invitations(Player player, List<Component> feedback) {
        List<Block> body = new ArrayList<>();
        body.add(Ui.text(ui.t("menu-invitations-body")));
        Ui.feedback(body, feedback);
        List<Button> buttons = new ArrayList<>();
        for (Invite invite : services.invites.pending(player.getUniqueId())) {
            Country inviting = services.countries.getByName(invite.getCountryName());
            if (inviting == null) {
                continue;
            }
            buttons.add(ui.button(
                    ui.t("menu-invitation-join", "country", inviting.getName()),
                    ui.t("menu-invitation-join-tip", "player", invite.getInviterName()), Ui.WIDE,
                    p -> {
                        List<Component> result = run(p, "accept", invite.getInviterName());
                        if (countryOf(p) != null) {
                            country.overview(p, result);
                        } else {
                            invitations(p, result);
                        }
                    }));
            buttons.add(ui.button(ui.t("menu-invitation-view"), null, Ui.WIDE,
                    p -> country.overview(p, inviting, List.of(), q -> invitations(q, List.of()))));
        }
        if (buttons.isEmpty()) {
            body.add(Ui.text(ui.t("menu-invitations-none")));
        }
        ui.show(player, ui.t("menu-invitations-title"), body, List.of(), buttons, backToHall(), 2);
    }

    /** Result screen with a single way back, for actions started from a chest menu. */
    void notice(Player player, Component title, List<Component> feedback, Consumer<Player> back) {
        List<Block> body = new ArrayList<>();
        Ui.feedback(body, feedback);
        ui.show(player, title, body, List.of(), List.of(), ui.button(ui.t("menu-back"), null, Ui.WIDE, back), 1);
    }

    // ---- formatting shared by screens ----

    String eraName(Country country) {
        var era = services.eras.eraOf(country);
        return era == null ? services.messages.text("none") : era.getDisplay();
    }

    String limitText(Country country) {
        int limit = services.claims.limit(country);
        return limit == Integer.MAX_VALUE ? services.messages.text("claim-unlimited") : String.valueOf(limit);
    }

    /** Era icon and name, for inline use. */
    Component eraBadge(Country country) {
        var era = services.eras.eraOf(country);
        if (era == null) {
            return ui.t("none");
        }
        return Component.text().append(Ui.spritePath(era.getSprite())).append(Component.text(" "))
                .append(ui.mm(era.getDisplay())).build();
    }
}
