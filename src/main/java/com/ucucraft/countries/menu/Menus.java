package com.ucucraft.countries.menu;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.CountryCommand;
import com.ucucraft.countries.config.Feedback;
import com.ucucraft.countries.menu.screen.CountriesScreen;
import com.ucucraft.countries.menu.screen.HallScreen;
import com.ucucraft.countries.menu.screen.LandScreen;
import com.ucucraft.countries.menu.view.MenuContext;
import com.ucucraft.countries.menu.view.MenuData;
import com.ucucraft.countries.model.Country;
import com.ucucraft.ui.paper.MenuHost;
import com.ucucraft.ui.paper.OverlaySettings;
import com.ucucraft.ui.paper.PaperUi;
import com.ucucraft.ui.paper.UiConfigLoader;
import com.ucucraft.ui.session.Kit;
import com.ucucraft.ui.session.Screen;
import com.ucucraft.ui.session.UiConfig;
import com.ucucraft.ui.session.UiSession;

import net.kyori.adventure.text.Component;

/**
 * The Charter Hall: every country screen starts here. Menus float in front of the player (see
 * com.ucucraft.ui); actions run the same subcommands as chat, and whatever they would print
 * shows up as a toast on the panel. The treasury stays a chest, since it holds real items.
 */
public final class Menus implements Listener, MenuHost {

    /** Per-player state of the chest screens. */
    static final class Session {
        int treasuryPage = 1;
    }

    final Services services;
    final Ui ui;
    private final CountryCommand commands;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private final MenuData data;
    private final MenuContext.Lang lang;
    private final MenuContext.Actions actions;
    private final PaperUi paper;

    final TreasuryMenu treasury;

    public Menus(Services services, CountryCommand commands) {
        this.services = services;
        this.commands = commands;
        this.ui = new Ui(services);
        this.data = new LiveMenuData(services);
        this.lang = new MenuContext.Lang() {
            @Override
            public Component t(String key, String... placeholders) {
                return services.messages.component(key, placeholders);
            }

            @Override
            public String raw(String key, String... placeholders) {
                return services.messages.text(key, placeholders);
            }
        };
        this.actions = new MenuContext.Actions() {
            @Override
            public List<Component> run(UUID viewer, String... args) {
                Player player = Bukkit.getPlayer(viewer);
                return player == null ? List.of() : Menus.this.run(player, args);
            }

            @Override
            public void openTreasury(UUID viewer) {
                Player player = Bukkit.getPlayer(viewer);
                if (player != null) {
                    treasury.open(player, session(player).treasuryPage, List.of());
                }
            }
        };
        this.treasury = new TreasuryMenu(this);
        UiConfig config = loadConfig();
        this.paper = new PaperUi(services.plugin, config, OverlaySettings.load(
                YamlConfiguration.loadConfiguration(new File(services.plugin.getDataFolder(), "ui.yml"))));
        applyTexts();
        services.plugin.getServer().getPluginManager().registerEvents(this, services.plugin);
        services.plugin.getServer().getPluginManager().registerEvents(new ChestMenu.Clicks(services.plugin), services.plugin);
    }

    // ---- entry points used by commands ----

    public void hub(Player player) {
        open(player, null);
    }

    public void registry(Player player) {
        open(player, CountriesScreen::new);
    }

    public void land(Player player) {
        open(player, LandScreen::new);
    }

    public void treasury(Player player) {
        treasury.open(player, 1, List.of());
    }

    public void ledger(Player player, int page) {
        treasury.open(player, page, List.of());
    }

    /** The menu framework, for the self test and admin tools. */
    public PaperUi paper() {
        return paper;
    }

    public MenuData data() {
        return data;
    }

    /** A context for this viewer, as the screens get it. */
    public MenuContext context(UUID viewer) {
        return new MenuContext(viewer, data, actions, lang, new Kit(paper.config().theme()), HallScreen::new);
    }

    /** Runs the menu self test; live also puts the sender's own menu through its paces. */
    public void selfTest(org.bukkit.command.CommandSender sender, boolean live) {
        new MenuSelfTest(this, sender).run(live);
    }

    /** Rereads ui.yml; menus opened from now on use it. */
    public void reload() {
        paper.reload(loadConfig());
        applyTexts();
    }

    public void shutdown() {
        paper.shutdown();
    }

    /** Opens the hall, then the given screen on top of it so going back leads to the hall. */
    private void open(Player player, Function<MenuContext, Screen> then) {
        MenuContext context = context(player.getUniqueId());
        UiSession session = openMenu(player, new HallScreen(context));
        if (session != null && then != null) session.push(then.apply(context));
    }

    @Override
    public boolean canOpen(Player player) {
        return paper.canOpen(player);
    }

    @Override
    public UiSession openMenu(Player player, Screen root) {
        PaperUi.OpenResult result = paper.open(player, root, texts());
        if (!result.opened()) {
            services.messages.send(player, "ui-open-" + result.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-'));
            return null;
        }
        return paper.session(player);
    }

    @Override
    public UiSession currentMenu(Player player) {
        return paper.session(player);
    }

    // ---- shared plumbing ----

    /** Runs /country with these arguments and returns what it would have said in chat. */
    List<Component> run(Player player, String... args) {
        return Feedback.capture(player, () -> commands.dispatch(player, args));
    }

    Session session(Player player) {
        return sessions.computeIfAbsent(player.getUniqueId(), id -> new Session());
    }

    Country countryOf(Player player) {
        return services.countries.getByPlayer(player.getUniqueId());
    }

    /**
     * Leaves a chest screen for the hall. When the floating menu waits behind the chest, closing
     * the chest brings it back; otherwise the hall opens.
     */
    void hub(Player player, List<Component> feedback) {
        UiSession open = paper.session(player);
        if (open != null && open.isOpen()) {
            player.closeInventory();
        } else {
            open(player, null);
            open = paper.session(player);
        }
        if (open != null && !feedback.isEmpty()) {
            open.toast(feedback);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        sessions.remove(event.getPlayer().getUniqueId());
    }

    private UiConfig loadConfig() {
        File file = new File(services.plugin.getDataFolder(), "ui.yml");
        if (!file.exists()) {
            services.plugin.saveResource("ui.yml", false);
        }
        return UiConfigLoader.load(YamlConfiguration.loadConfiguration(file), services.plugin.getLogger());
    }

    private void applyTexts() {
        paper.texts(new PaperUi.PromptTexts(lang.t("ui-prompt-confirm"), lang.t("ui-prompt-cancel")));
    }

    private UiSession.Texts texts() {
        return new UiSession.Texts(lang.t("ui-chrome-back"), lang.t("ui-chrome-close"), lang.t("ui-chrome-cancel"),
                lang.t("ui-chrome-hints"), lang.t("ui-chrome-suspended"), lang.t("ui-chrome-modal"),
                lang.t("ui-chrome-separator"));
    }
}
