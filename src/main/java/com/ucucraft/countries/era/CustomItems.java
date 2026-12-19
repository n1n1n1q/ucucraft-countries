package com.ucucraft.countries.era;

import java.lang.reflect.Method;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

/**
 * Builds UCUCraft Items custom items for the menus through the {@code ItemsApi} service that
 * plugin registers, found by name so Countries keeps no compile-time dependency on it.
 */
public final class CustomItems {

    private static final String API = "net.ucucraft.items.api.ItemsApi";

    private CustomItems() {
    }

    /** A stack of the custom item, or null when UCUCraft Items is absent or has no such id. */
    public static ItemStack create(String id) {
        try {
            for (Class<?> service : Bukkit.getServicesManager().getKnownServices()) {
                if (!service.getName().equals(API)) continue;
                Object provider = Bukkit.getServicesManager().load(service);
                if (provider == null) return null;
                Method create = service.getMethod("create", String.class, int.class);
                return create.invoke(provider, id, 1) instanceof ItemStack stack ? stack : null;
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
        return null;
    }
}
