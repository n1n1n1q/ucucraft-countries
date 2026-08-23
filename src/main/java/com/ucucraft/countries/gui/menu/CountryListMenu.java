package com.ucucraft.countries.gui.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.gui.Icons;
import com.ucucraft.countries.gui.ListMenu;
import com.ucucraft.countries.gui.Menu;
import com.ucucraft.countries.model.Country;

/** Browsable country list; the caller decides where a click leads. */
public final class CountryListMenu extends ListMenu<Country> {

    private enum Filter { ALL, ALLIES, WARS, NEUTRAL }

    private final String titleKey;
    private final Supplier<List<Country>> source;
    private final Consumer<Country> click;
    private final boolean filterable;
    private Filter filter = Filter.ALL;
    private String search = "";

    public CountryListMenu(Services services, Player viewer, Menu parent, String titleKey,
                           Supplier<List<Country>> source, Consumer<Country> click, boolean filterable) {
        super(services, viewer, parent);
        this.titleKey = titleKey;
        this.source = source;
        this.click = click;
        this.filterable = filterable;
    }

    public static CountryListMenu all(Services services, Player viewer, Menu parent) {
        CountryListMenu[] holder = new CountryListMenu[1];
        holder[0] = new CountryListMenu(services, viewer, parent, "menu-country-list-title",
                services.countries::allSorted,
                country -> new InfoMenu(services, viewer, holder[0], country).openLater(), true);
        return holder[0];
    }

    @Override
    protected String id() {
        return "country-list";
    }

    @Override
    protected String titleKey() {
        return layout().title(titleKey);
    }

    @Override
    protected List<Country> values() {
        Country own = country();
        List<Country> result = new ArrayList<>();
        for (Country other : source.get()) {
            if (!search.isEmpty() && !other.getName().toLowerCase().contains(search.toLowerCase())) {
                continue;
            }
            if (own != null && filter != Filter.ALL && !matches(own, other)) {
                continue;
            }
            result.add(other);
        }
        return result;
    }

    private boolean matches(Country own, Country other) {
        return switch (filter) {
            case ALLIES -> own.isAllied(other.getId());
            case WARS -> own.isAtWar(other.getId());
            case NEUTRAL -> !own.isAllied(other.getId()) && !own.isAtWar(other.getId())
                    && !own.getId().equals(other.getId());
            case ALL -> true;
        };
    }

    @Override
    protected ItemStack icon(Country other) {
        Country own = country();
        return Icons.of(layout().material("country", gui().icon("country-icon", Material.WHITE_BANNER)))
                .name(Icons.mini(other.getName()))
                .lore(lore()
                        .add("item-info-lore",
                                "country", other.getName(),
                                "leader", other.getLeaderName(),
                                "era", Texts.era(services, other),
                                "path", Texts.path(services, other),
                                "members", String.valueOf(other.getMembers().size()),
                                "chunks", Texts.chunks(services, other),
                                "limit", Texts.limit(services, other))
                        .add(Texts.relationKey(own, other))
                        .build())
                .glow(own != null && own.getId().equals(other.getId()))
                .build();
    }

    @Override
    protected void click(Country other, ClickType type) {
        click.accept(other);
    }

    @Override
    protected void decorate() {
        if (!filterable) {
            return;
        }
        int navRow = rows() * 9 - 9;
        set(layout().slot("filter", navRow + 1), Icons.of(layout().material("filter", Material.HOPPER))
                .name(lang().component("item-filter-name",
                        "filter", lang().text("filter-" + filter.name().toLowerCase())))
                .lore(lore().add("item-filter-lore").build())
                .build(), () -> act(this::cycle));
        set(layout().slot("search", navRow + 7), Icons.of(layout().material("search", Material.NAME_TAG))
                .name(lang().component("item-search-name", "search",
                        search.isEmpty() ? lang().text("search-none") : search))
                .lore(lore().add("item-search-lore").build())
                .build(), type -> {
            if (type.isRightClick()) {
                act(() -> search = "");
                return;
            }
            menus().input().request(viewer, "input-search", this, text -> search = text);
        });
    }

    private void cycle() {
        Filter[] values = Filter.values();
        filter = values[(filter.ordinal() + 1) % values.length];
    }
}
