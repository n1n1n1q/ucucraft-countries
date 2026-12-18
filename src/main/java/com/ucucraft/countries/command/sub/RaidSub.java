package com.ucucraft.countries.command.sub;

import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.SubCommand;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.raid.Durations;
import com.ucucraft.countries.raid.RaidState;

/** /country raid: whether your land can be raided right now, and why. */
public final class RaidSub implements SubCommand {

    private final Services services;

    public RaidSub(Services services) {
        this.services = services;
    }

    @Override
    public String name() {
        return "raid";
    }

    @Override
    public void execute(Player player, String[] args) {
        Country country = services.countries.getByPlayer(player.getUniqueId());
        if (country == null) {
            services.messages.send(player, "not-in-country");
            return;
        }
        var raids = services.raids;
        RaidState state = raids.state(country);
        long now = System.currentTimeMillis();
        services.messages.sendRaw(player, "raid-status-header", "country", country.getName());
        services.messages.sendRaw(player, "raid-status-state", "state", services.messages.text("raid-state-" + state.id()));
        switch (state) {
            case GRACE -> services.messages.sendRaw(player, "raid-status-grace",
                    "time", Durations.format(raids.graceUntil(country) - now));
            case SHIELD -> services.messages.sendRaw(player, "raid-status-shield",
                    "time", Durations.format(country.getShieldUntil() - now));
            default -> { }
        }
        services.messages.sendRaw(player, "raid-status-defenders",
                "count", String.valueOf(raids.defenders(country)),
                "min", String.valueOf(raids.settings().defendersMin()),
                "radius", String.valueOf(raids.settings().radiusChunks()));
        services.messages.sendRaw(player, "raid-status-intruders", "count", String.valueOf(raids.intruders(country)));
        if (raids.settings().restoreEnabled()) {
            services.messages.sendRaw(player, "raid-status-restore",
                    "count", String.valueOf(raids.journal().pending(country.getId())));
        }
        if (services.ratings.enabled()) {
            services.messages.sendRaw(player, "raid-status-rating",
                    "rating", String.valueOf(Math.round(services.ratings.country(country))),
                    "tier", services.ratings.countryTier(country).display());
        }
    }
}
