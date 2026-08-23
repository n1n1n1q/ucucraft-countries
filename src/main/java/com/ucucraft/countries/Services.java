package com.ucucraft.countries;

import org.bukkit.plugin.Plugin;

import com.ucucraft.countries.claim.ClaimManager;
import com.ucucraft.countries.config.Messages;
import com.ucucraft.countries.config.PluginConfig;
import com.ucucraft.countries.era.EraManager;
import com.ucucraft.countries.gui.GuiConfig;
import com.ucucraft.countries.gui.MenuRegistry;
import com.ucucraft.countries.manager.CountryManager;
import com.ucucraft.countries.manager.DiplomacyManager;
import com.ucucraft.countries.manager.InviteManager;
import com.ucucraft.countries.path.PathManager;
import com.ucucraft.countries.vault.VaultManager;
import com.ucucraft.countries.war.FightManager;
import com.ucucraft.countries.war.WarEffectManager;
import com.ucucraft.countries.war.WarManager;
import com.ucucraft.countries.war.WarPermissionGate;

public final class Services {

    public final Plugin plugin;
    public final PluginConfig config;
    public final Messages messages;
    public final Messages eraMessages;
    public final Messages pathMessages;
    public final Messages guiMessages;
    public final CountryManager countries;
    public final InviteManager invites;
    public final DiplomacyManager diplomacy;
    public final EraManager eras;
    public final PathManager paths;
    public final VaultManager vaults;
    public final ClaimManager claims;
    public final GuiConfig guiConfig;
    public final WarManager wars;
    public final FightManager fights;
    public final WarEffectManager warEffects;
    public final WarPermissionGate warGate;
    private MenuRegistry gui;

    public Services(Plugin plugin, PluginConfig config, Messages messages, Messages eraMessages,
                    Messages pathMessages, Messages guiMessages, CountryManager countries,
                    InviteManager invites, DiplomacyManager diplomacy, EraManager eras,
                    PathManager paths, VaultManager vaults, ClaimManager claims, GuiConfig guiConfig,
                    WarManager wars, FightManager fights, WarEffectManager warEffects, WarPermissionGate warGate) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
        this.eraMessages = eraMessages;
        this.pathMessages = pathMessages;
        this.countries = countries;
        this.invites = invites;
        this.diplomacy = diplomacy;
        this.eras = eras;
        this.paths = paths;
        this.vaults = vaults;
        this.claims = claims;
        this.guiConfig = guiConfig;
        this.guiMessages = guiMessages;
        this.wars = wars;
        this.fights = fights;
        this.warEffects = warEffects;
        this.warGate = warGate;
    }

    /** Set once at startup; the registry needs the services it opens menus with. */
    public void setGui(MenuRegistry gui) {
        this.gui = gui;
    }

    public MenuRegistry gui() {
        return gui;
    }
}
