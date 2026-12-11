package com.ucucraft.countries.command.sub;

import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.NameArgs;
import com.ucucraft.countries.manager.CountryManager.NameStatus;
import com.ucucraft.countries.model.Country;

final class Names {

    private Names() {
    }

    /** Joins args[from..) into a single whitespace-normalized name. */
    static String join(String[] args, int from) {
        return NameArgs.join(args, from);
    }

    /** Member of the country with that name, ignoring case; null when there is none. */
    static UUID member(Country country, String name) {
        for (UUID uuid : country.getMembers()) {
            if (name.equalsIgnoreCase(Bukkit.getOfflinePlayer(uuid).getName())) {
                return uuid;
            }
        }
        return null;
    }

    /** Sends the matching error message and returns false when the name is not usable. */
    static boolean report(Services services, Player player, NameStatus status, String name) {
        switch (status) {
            case OK:
                return true;
            case TOO_SHORT:
                services.messages.send(player, "name-too-short",
                        "min", String.valueOf(services.config.nameMinLength()));
                return false;
            case TOO_LONG:
                services.messages.send(player, "name-too-long",
                        "max", String.valueOf(services.config.nameMaxLength()));
                return false;
            case INVALID:
                services.messages.send(player, "name-invalid");
                return false;
            case TAKEN:
                services.messages.send(player, "name-taken", "country", name);
                return false;
            default:
                return false;
        }
    }
}
