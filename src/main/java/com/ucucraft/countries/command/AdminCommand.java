package com.ucucraft.countries.command;

import java.util.ArrayList;
import java.util.List;

import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.jetbrains.annotations.NotNull;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.command.sub.Claims;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.era.requirement.AdminRequirement;
import com.ucucraft.countries.era.requirement.Requirement;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.path.Path;

public final class AdminCommand implements TabExecutor {

    private final Services services;

    public AdminCommand(Services services) {
        this.services = services;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            services.eraMessages.send(sender, "admin-usage");
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "complete" -> criteria(sender, args, true);
            case "revoke" -> criteria(sender, args, false);
            case "setera" -> setEra(sender, args);
            case "advance" -> advance(sender, args);
            case "erainfo" -> eraInfo(sender, args);
            case "setpath" -> setPath(sender, args);
            case "menu" -> menu(sender);
            case "reload" -> reload(sender);
            default -> services.eraMessages.send(sender, "admin-usage");
        }
        return true;
    }

    private boolean denied(CommandSender sender, String permission) {
        if (sender.hasPermission(permission)) {
            return false;
        }
        services.eraMessages.send(sender, "admin-no-permission");
        return true;
    }

    private Country country(CommandSender sender, String name) {
        Country country = services.countries.getByName(name);
        if (country == null) {
            services.eraMessages.send(sender, "admin-country-not-found", "country", name);
        }
        return country;
    }

    private void criteria(CommandSender sender, String[] args, boolean complete) {
        if (denied(sender, "countries.admin.criteria")) {
            return;
        }
        if (args.length < 3) {
            services.eraMessages.send(sender, "admin-usage");
            return;
        }
        Country target = country(sender, NameArgs.join(args, 1, args.length - 1));
        if (target == null) {
            return;
        }
        String id = args[args.length - 1];
        if (complete) {
            if (!hasCriteria(target, id)) {
                services.eraMessages.send(sender, "admin-criteria-not-found", "criteria", id);
                return;
            }
            if (!target.getCompletedCriteria().add(id)) {
                services.eraMessages.send(sender, "admin-criteria-already");
                return;
            }
            services.countries.save();
            services.eraMessages.send(sender, "admin-criteria-completed",
                    "criteria", id, "country", target.getName());
            services.eras.checkAuto(target);
        } else {
            if (!target.getCompletedCriteria().remove(id)) {
                services.eraMessages.send(sender, "admin-criteria-not-found", "criteria", id);
                return;
            }
            services.countries.save();
            services.eraMessages.send(sender, "admin-criteria-revoked",
                    "criteria", id, "country", target.getName());
        }
    }

    private boolean hasCriteria(Country country, String id) {
        Era next = services.eras.nextEra(country);
        if (next == null) {
            return false;
        }
        for (Requirement requirement : next.getRequirements()) {
            if (requirement instanceof AdminRequirement admin && admin.getId().equalsIgnoreCase(id)) {
                return true;
            }
        }
        return false;
    }

    private void setEra(CommandSender sender, String[] args) {
        if (denied(sender, "countries.admin.setera")) {
            return;
        }
        if (args.length < 3) {
            services.eraMessages.send(sender, "admin-usage");
            return;
        }
        Country target = country(sender, NameArgs.join(args, 1, args.length - 1));
        if (target == null) {
            return;
        }
        String token = args[args.length - 1];
        Era era = resolveEra(sender, token);
        if (era == null) {
            return;
        }
        target.setEraIndex(era.getIndex());
        target.setEraSince(System.currentTimeMillis());
        services.countries.save();
        services.eraMessages.send(sender, "admin-era-set", "country", target.getName(),
                "era", era.getDisplay(), "index", String.valueOf(era.getIndex()));
    }

    /** Accepts an era id from eras.yml or its 0-based index (the value stored in countries.yml). */
    private Era resolveEra(CommandSender sender, String token) {
        Era era = services.eras.registry().byId(token);
        if (era != null) {
            return era;
        }
        int size = services.eras.registry().size();
        try {
            int index = Integer.parseInt(token);
            // byIndex clamps, so range is checked here to reject a typo instead of silently
            // landing on the first or last era.
            if (index < 0 || index >= size) {
                services.eraMessages.send(sender, "admin-era-bad-index",
                        "index", token, "max", String.valueOf(size - 1));
                return null;
            }
            return services.eras.registry().byIndex(index);
        } catch (NumberFormatException ignored) {
            services.eraMessages.send(sender, "admin-era-not-found", "era", token);
            return null;
        }
    }

    private void advance(CommandSender sender, String[] args) {
        if (denied(sender, "countries.admin.advance")) {
            return;
        }
        if (args.length < 2) {
            services.eraMessages.send(sender, "admin-usage");
            return;
        }
        Country target = country(sender, NameArgs.join(args, 1, args.length));
        if (target == null) {
            return;
        }
        if (services.eras.nextEra(target) == null) {
            services.eraMessages.send(sender, "admin-advance-max", "country", target.getName());
            return;
        }
        if (!services.eras.tryAdvance(target)) {
            services.eraMessages.send(sender, "admin-advance-not-ready", "country", target.getName());
            for (Requirement requirement : services.eras.unmet(target)) {
                services.eraMessages.sendRaw(sender, "era-req-unmet",
                        "text", requirement.describe(services.eraMessages, target));
            }
            return;
        }
        services.eraMessages.send(sender, "admin-advanced", "country", target.getName(),
                "era", services.eras.eraOf(target).getDisplay());
    }

    private void eraInfo(CommandSender sender, String[] args) {
        if (denied(sender, "countries.admin.erainfo")) {
            return;
        }
        if (args.length < 2) {
            services.eraMessages.send(sender, "admin-usage");
            return;
        }
        Country target = country(sender, NameArgs.join(args, 1, args.length));
        if (target == null) {
            return;
        }
        Era era = services.eras.eraOf(target);
        services.eraMessages.sendRaw(sender, "admin-erainfo-header", "country", target.getName());
        services.eraMessages.sendRaw(sender, "admin-erainfo-era", "era", era.getDisplay(),
                "index", String.valueOf(era.getIndex()),
                "max", String.valueOf(services.eras.registry().size() - 1));
        services.eraMessages.sendRaw(sender, "admin-erainfo-claims",
                "claims", String.valueOf(services.claims.count(target.getId())),
                "limit", Claims.limitText(services, services.claims.limit(target)));
        services.eraMessages.sendRaw(sender, "admin-erainfo-classes",
                "cap", String.valueOf(services.eras.classLevelCap(target)),
                "classes", String.join(", ", services.eras.unlockedClasses(target)));
        Era next = services.eras.nextEra(target);
        if (next == null) {
            services.eraMessages.sendRaw(sender, "era-max");
            return;
        }
        services.eraMessages.sendRaw(sender, "era-next-header", "era", next.getDisplay());
        if (next.getRequirements().isEmpty()) {
            services.eraMessages.sendRaw(sender, "era-req-none");
            return;
        }
        for (Requirement requirement : next.getRequirements()) {
            services.eraMessages.sendRaw(sender,
                    requirement.isMet(target) ? "era-req-met" : "era-req-unmet",
                    "text", requirement.describe(services.eraMessages, target));
        }
    }

    private void setPath(CommandSender sender, String[] args) {
        if (denied(sender, "countries.admin.setpath")) {
            return;
        }
        if (args.length < 3) {
            services.eraMessages.send(sender, "admin-usage");
            return;
        }
        Country target = country(sender, NameArgs.join(args, 1, args.length - 1));
        if (target == null) {
            return;
        }
        String pathId = args[args.length - 1];
        if ("none".equalsIgnoreCase(pathId)) {
            services.paths.set(target, null);
            services.pathMessages.send(sender, "admin-path-cleared", "country", target.getName());
            return;
        }
        Path path = services.paths.registry().byId(pathId);
        if (path == null) {
            services.pathMessages.send(sender, "admin-path-not-found", "path", pathId);
            return;
        }
        services.paths.set(target, path.getId());
        services.pathMessages.send(sender, "admin-path-set",
                "country", target.getName(), "path", path.getDisplay());
    }

    private void menu(CommandSender sender) {
        if (denied(sender, "countries.gui.admin")) {
            return;
        }
        if (sender instanceof org.bukkit.entity.Player player) {
            services.gui().open(player, "admin", null);
        } else {
            services.messages.send(sender, "player-only");
        }
    }

    private void reload(CommandSender sender) {
        if (denied(sender, "countries.admin.reload")) {
            return;
        }
        services.plugin.reloadConfig();
        services.guiConfig.load();
        services.eras.registry().load();
        services.paths.registry().load(services.eras.registry());
        services.warEffects.registry().load();
        services.messages.load(services.config.language(), services.config.prefix());
        services.eraMessages.load(services.config.language(), services.config.eraPrefix());
        services.pathMessages.load(services.config.language(), services.config.pathPrefix());
        services.guiMessages.load(services.config.language(), services.config.guiPrefix());
        services.eraMessages.send(sender, "admin-reloaded");
    }

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                      @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            return List.of("complete", "revoke", "setera", "advance", "erainfo",
                    "setpath", "menu", "reload");
        }
        if (args.length < 2 || "reload".equalsIgnoreCase(args[0]) || "menu".equalsIgnoreCase(args[0])) {
            return List.of();
        }
        // The country name may span several arguments, so offer both the next word of a name
        // and the value list once the words before the last one already name a country.
        List<String> names = new ArrayList<>();
        for (Country country : services.countries.allSorted()) {
            names.add(country.getName());
        }
        List<String> suggestions = new ArrayList<>(NameArgs.completeName(names, args, 1));
        Country target = services.countries.getByName(NameArgs.join(args, 1, args.length - 1));
        if (target != null) {
            for (String value : values(args[0], target)) {
                if (value.toLowerCase().startsWith(args[args.length - 1].toLowerCase())) {
                    suggestions.add(value);
                }
            }
        }
        return suggestions;
    }

    private List<String> values(String action, Country target) {
        List<String> ids = new ArrayList<>();
        switch (action.toLowerCase()) {
            case "setera" -> {
                for (Era era : services.eras.registry().all()) {
                    ids.add(era.getId());
                    ids.add(String.valueOf(era.getIndex()));
                }
            }
            case "setpath" -> {
                ids.add("none");
                for (Path path : services.paths.registry().all()) {
                    ids.add(path.getId());
                }
            }
            case "complete" -> ids.addAll(criteriaIds(target));
            case "revoke" -> ids.addAll(target.getCompletedCriteria());
            default -> {
            }
        }
        return ids;
    }

    private List<String> criteriaIds(Country country) {
        List<String> ids = new ArrayList<>();
        Era next = services.eras.nextEra(country);
        if (next != null) {
            for (Requirement requirement : next.getRequirements()) {
                if (requirement instanceof AdminRequirement admin) {
                    ids.add(admin.getId());
                }
            }
        }
        return ids;
    }
}
