package com.ucucraft.countries.menu.screen;

import java.util.List;

import com.ucucraft.countries.menu.view.MenuContext;
import com.ucucraft.countries.menu.view.MenuData.EraDetail;
import com.ucucraft.countries.menu.view.MenuData.EraUnlock;
import com.ucucraft.countries.menu.view.MenuData.Recipe;
import com.ucucraft.ui.core.Box;
import com.ucucraft.ui.core.FontMetrics;
import com.ucucraft.ui.core.Icon;
import com.ucucraft.ui.core.Label;
import com.ucucraft.ui.core.Node;
import com.ucucraft.ui.session.Kit;
import com.ucucraft.ui.session.Screen;
import com.ucucraft.ui.session.UiSession;

import net.kyori.adventure.text.Component;

/**
 * How to craft one of the items an era unlocks: the crafting grid (or the smithing table's three
 * slots) and what it makes. The arrows step through every craft of that era.
 */
public final class RecipeScreen extends Screen {

    static final float CELL = 22;

    private final MenuContext c;
    private final int era;
    private int index;

    public RecipeScreen(MenuContext context, int era, int index) {
        this.c = context;
        this.era = era;
        this.index = index;
    }

    /** The era's items that have a recipe, in the order the era page shows them. */
    public static List<EraUnlock> crafts(EraDetail era) {
        return era == null ? List.of() : era.items().stream().filter(u -> u.recipe() != null).toList();
    }

    private List<EraUnlock> crafts() {
        return crafts(c.data.eraDetail(c.viewer, era));
    }

    @Override
    public Component title() {
        List<EraUnlock> all = crafts();
        return all.isEmpty() ? c.t("ui-recipe-title") : all.get(Math.min(index, all.size() - 1)).name();
    }

    @Override
    public Node<?> render(UiSession ui, float width, float height) {
        Kit kit = c.kit;
        EraDetail detail = c.data.eraDetail(c.viewer, era);
        List<EraUnlock> all = crafts(detail);
        if (all.isEmpty()) {
            return Box.column(kit.muted(c.t("ui-recipe-none"))).center().id("none");
        }
        index = Math.max(0, Math.min(index, all.size() - 1));
        EraUnlock item = all.get(index);
        return Box.column(header(detail, item, all.size()), body(item)).gap(5).id("recipe");
    }

    private Box header(EraDetail detail, EraUnlock item, int count) {
        Kit kit = c.kit;
        return Box.row(
                        kit.button("previous", Component.text("<"), c.t("ui-recipe-previous-tip"),
                                index > 0 ? () -> index-- : null).width(18),
                        Icon.of(item.icon(), 20),
                        Box.column(Label.of(item.name()).color(kit.c("title")).scale(1.25f).minScale(0.7f).id("name"),
                                        kit.dim(c.raw("ui-recipe-position", "n", String.valueOf(index + 1),
                                                "count", String.valueOf(count), "era", FontMetrics.plain(detail.name())))
                                                .id("position"))
                                .gap(2).grow(1).shrink(true),
                        kit.button("next", Component.text(">"), c.t("ui-recipe-next-tip"),
                                index < count - 1 ? () -> index++ : null).width(18))
                .gap(6).cross(Box.Align.CENTER).height(26).padding(0, 4).background(kit.c("surface")).id("header");
    }

    private Box body(EraUnlock item) {
        Kit kit = c.kit;
        Recipe recipe = item.recipe();
        Box input;
        if (recipe.kind() == Recipe.Kind.SMITHING) {
            input = Box.row().gap(4).cross(Box.Align.CENTER).id("slots");
            for (int i = 0; i < recipe.slots().size(); i++) {
                if (i > 0) {
                    input.add(Label.of(Component.text("+")).color(kit.c("text-muted")));
                }
                input.add(cell(recipe.slots().get(i), "s" + i));
            }
        } else {
            input = Box.grid(3, CELL, CELL).gap(2).id("slots");
            for (int i = 0; i < 9; i++) {
                input.add(cell(i < recipe.slots().size() ? recipe.slots().get(i) : null, "s" + i));
            }
        }
        Box result = Box.row(cell(item, "result").border(kit.c("accent"), 1))
                .gap(4).cross(Box.Align.CENTER).id("output");
        if (recipe.count() > 1) {
            result.add(Label.of(Component.text("× " + recipe.count())).color(kit.c("text")).id("count"));
        }
        String station = recipe.kind() == Recipe.Kind.SMITHING ? "ui-recipe-smithing" : "ui-recipe-crafting";
        return Box.column(
                        Box.row(input, Label.of(Component.text("→")).color(kit.c("text-muted")).scale(1.5f), result)
                                .gap(10).cross(Box.Align.CENTER).id("craft"),
                        kit.muted(c.t(station)).id("station"))
                .gap(8).center().grow(1).padding(4).background(kit.c("surface-sunken")).id("body");
    }

    private Box cell(EraUnlock slot, String id) {
        Kit kit = c.kit;
        Box box = Box.stack().center().size(CELL, CELL).background(kit.c("surface")).id(id);
        if (slot != null) {
            box.add(Icon.of(slot.icon(), 16));
            box.tooltip(slot.name());
        }
        return box;
    }

    @Override
    public void onMove(UiSession ui, int dx, int dy) {
        if (dx != 0) {
            index = Math.max(0, Math.min(crafts().size() - 1, index + dx));
        }
    }

    @Override
    public Component hints() {
        return c.t("ui-recipe-hints");
    }
}
