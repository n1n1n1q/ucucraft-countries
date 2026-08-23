package com.ucucraft.countries;

import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import com.ucucraft.countries.api.CountriesAPI;
import com.ucucraft.countries.api.impl.CountriesAPIImpl;
import com.ucucraft.countries.claim.ClaimManager;
import com.ucucraft.countries.claim.ClaimProtectionListener;
import com.ucucraft.countries.claim.ClaimStorage;
import com.ucucraft.countries.command.AcceptCommand;
import com.ucucraft.countries.command.AdminCommand;
import com.ucucraft.countries.command.CountryCommand;
import com.ucucraft.countries.command.PathCommand;
import com.ucucraft.countries.config.Messages;
import com.ucucraft.countries.config.PluginConfig;
import com.ucucraft.countries.era.EraGateListener;
import com.ucucraft.countries.era.debuff.EraDebuffListener;
import com.ucucraft.countries.era.debuff.EraDebuffNotifier;
import com.ucucraft.countries.era.debuff.EraDebuffTask;
import com.ucucraft.countries.hook.CountryPlaceholders;
import com.ucucraft.countries.hook.DynmapHook;
import com.ucucraft.countries.hook.TitlesHook;
import com.ucucraft.countries.era.EraManager;
import com.ucucraft.countries.era.EraRegistry;
import com.ucucraft.countries.gui.GuiConfig;
import com.ucucraft.countries.gui.MenuListener;
import com.ucucraft.countries.gui.MenuRegistry;
import com.ucucraft.countries.manager.CountryManager;
import com.ucucraft.countries.manager.DiplomacyManager;
import com.ucucraft.countries.manager.InviteManager;
import com.ucucraft.countries.path.PathBuffTask;
import com.ucucraft.countries.path.PathCombatListener;
import com.ucucraft.countries.path.PathDropListener;
import com.ucucraft.countries.path.PathManager;
import com.ucucraft.countries.path.PathRegistry;
import com.ucucraft.countries.storage.CountryStorage;
import com.ucucraft.countries.storage.WarStorage;
import com.ucucraft.countries.vault.VaultListener;
import com.ucucraft.countries.vault.VaultManager;
import com.ucucraft.countries.vault.VaultStorage;
import com.ucucraft.countries.war.FightManager;
import com.ucucraft.countries.war.WarEffectManager;
import com.ucucraft.countries.war.WarEffectRegistry;
import com.ucucraft.countries.war.WarEffectTask;
import com.ucucraft.countries.war.WarManager;
import com.ucucraft.countries.war.WarPermissionGate;

public final class CountriesPlugin extends JavaPlugin {

    private CountryManager countries;
    private InviteManager invites;
    private DiplomacyManager diplomacy;
    private VaultManager vaults;
    private ClaimManager claims;
    private WarManager wars;
    private CountryPlaceholders placeholders;
    private DynmapHook dynmap;
    private TitlesHook titles;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // Add keys introduced by newer versions to an existing config.yml. copyDefaults only
        // materialises them on save, so read the merged file back before anything uses it.
        getConfig().options().copyDefaults(true);
        saveConfig();
        reloadConfig();

        PluginConfig config = new PluginConfig(this);
        Messages messages = new Messages(this);
        messages.load(config.language(), config.prefix());
        Messages eraMessages = new Messages(this, "lang/eras");
        eraMessages.load(config.language(), config.eraPrefix());
        Messages pathMessages = new Messages(this, "lang/paths");
        pathMessages.load(config.language(), config.pathPrefix());
        Messages guiMessages = new Messages(this, "lang/gui");
        guiMessages.load(config.language(), config.guiPrefix());

        GuiConfig guiConfig = new GuiConfig(this);
        guiConfig.load();

        countries = new CountryManager(config, new CountryStorage(this));
        countries.load();
        invites = new InviteManager(config);
        diplomacy = new DiplomacyManager(config);

        vaults = new VaultManager(config, new VaultStorage(this));
        vaults.load();

        WarEffectRegistry warEffectRegistry = new WarEffectRegistry(this);
        warEffectRegistry.load();
        WarEffectManager warEffects = new WarEffectManager(countries, warEffectRegistry);
        wars = new WarManager(config, countries, new WarStorage(this), warEffects, messages);
        wars.load();
        FightManager fights = new FightManager(config, wars);
        WarPermissionGate warGate = new WarPermissionGate(config, wars, fights);

        PathRegistry pathRegistry = new PathRegistry(this);
        EraRegistry registry = new EraRegistry(this, vaults, pathRegistry);
        registry.load();
        pathRegistry.load(registry);

        claims = new ClaimManager(config, new ClaimStorage(this), registry, pathRegistry, warEffects);
        claims.load();

        EraManager eras = new EraManager(registry, countries, eraMessages);
        PathManager paths = new PathManager(pathRegistry, countries, claims, config, warEffects, warGate, pathMessages);
        eras.setPaths(paths);

        Services services = new Services(this, config, messages, eraMessages, pathMessages, guiMessages,
                countries, invites, diplomacy, eras, paths, vaults, claims, guiConfig, wars, fights, warEffects, warGate);

        getServer().getServicesManager().register(CountriesAPI.class,
                new CountriesAPIImpl(services), this, ServicePriority.Normal);

        if (config.placeholdersEnabled() && getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            placeholders = new CountryPlaceholders(services);
            placeholders.register();
        }

        VaultListener vaultListener = new VaultListener(services);
        getServer().getPluginManager().registerEvents(vaultListener, this);

        MenuRegistry menus = new MenuRegistry(services, vaultListener);
        services.setGui(menus);
        getServer().getPluginManager().registerEvents(new MenuListener(menus), this);
        getServer().getPluginManager().registerEvents(menus.input(), this);
        long refresh = guiConfig.refreshIntervalTicks();
        if (guiConfig.enabled() && refresh > 0) {
            getServer().getScheduler().runTaskTimer(this, menus::tick, refresh, refresh);
        }
        getServer().getPluginManager().registerEvents(new EraGateListener(services), this);
        getServer().getPluginManager().registerEvents(new ClaimProtectionListener(services), this);

        if (eras.debuffsEnabled()) {
            EraDebuffNotifier notifier = new EraDebuffNotifier(eras, eraMessages);
            getServer().getPluginManager().registerEvents(notifier, this);
            getServer().getPluginManager().registerEvents(new EraDebuffListener(eras, notifier), this);
            long debuffInterval = eras.debuffRefreshTicks();
            getServer().getScheduler().runTaskTimer(this, new EraDebuffTask(this, eras),
                    debuffInterval, debuffInterval);
        }

        if (paths.enabled()) {
            getServer().getPluginManager().registerEvents(new PathCombatListener(paths, countries), this);
            getServer().getPluginManager().registerEvents(new PathDropListener(paths, countries), this);
            long buffInterval = pathRegistry.effectIntervalTicks();
            getServer().getScheduler().runTaskTimer(this,
                    new PathBuffTask(this, paths, countries), buffInterval, buffInterval);
        }

        titles = new TitlesHook(services);
        if (!titles.enable(this)) {
            titles = null;
            getLogger().info("Titles plugin not found; location titles are disabled.");
        }

        bind("country", new CountryCommand(services, vaultListener));
        bind("accept", new AcceptCommand(services));
        bind("path", new PathCommand(services));
        bind("countryadmin", new AdminCommand(services));

        long sweep = Math.max(1L, config.inviteSweepSeconds()) * 20L;
        getServer().getScheduler().runTaskTimer(this, () -> {
            invites.sweep();
            diplomacy.sweep();
        }, sweep, sweep);

        getServer().getScheduler().runTaskTimer(this, () -> {
            wars.checkExpirations();
            fights.tick();
        }, 20L, 20L);
        long effectInterval = config.warEffectIntervalSeconds() * 20L;
        getServer().getScheduler().runTaskTimer(this,
                new WarEffectTask(config, warEffects, countries), effectInterval, effectInterval);

        if (config.dynmapEnabled()) {
            DynmapHook hook = new DynmapHook(services);
            if (hook.enable()) {
                dynmap = hook;
                long dynmapInterval = Math.max(5L, config.dynmapUpdateIntervalSeconds()) * 20L;
                getServer().getScheduler().runTaskTimer(this, hook::update, 20L, dynmapInterval);
            } else {
                getLogger().info("Dynmap not found; skipping map integration.");
            }
        }
    }

    @Override
    public void onDisable() {
        if (placeholders != null) {
            placeholders.unregister();
        }
        if (dynmap != null) {
            dynmap.disable();
        }
        if (titles != null) {
            titles.disable(this);
        }
        getServer().getServicesManager().unregisterAll(this);
        if (countries != null) {
            countries.save();
        }
        if (vaults != null) {
            vaults.save();
        }
        if (claims != null) {
            claims.save();
        }
        if (wars != null) {
            wars.save();
        }
        if (invites != null) {
            invites.clear();
        }
        if (diplomacy != null) {
            diplomacy.clear();
        }
    }

    private void bind(String name, TabExecutor executor) {
        PluginCommand command = getCommand(name);
        if (command != null) {
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        } else {
            getLogger().warning("Command '" + name + "' is missing from plugin.yml");
        }
    }
}
