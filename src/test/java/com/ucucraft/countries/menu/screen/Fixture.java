package com.ucucraft.countries.menu.screen;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.ucucraft.countries.menu.view.MenuData;
import com.ucucraft.ui.core.IconRef;

import net.kyori.adventure.text.Component;

/**
 * Made-up worlds for the screens to draw: a wanderer, a leader, a plain citizen and a stress
 * case with the longest names and the most of everything the plugin allows.
 */
final class Fixture implements MenuData {

    enum Kind { WANDERER, LEADER, CITIZEN, STRESS }

    static final UUID VIEWER = uuid(1);

    final Kind kind;
    final boolean stress;
    final List<CountryCard> cards = new ArrayList<>();
    final int panRange = 12;

    Fixture(Kind kind) {
        this.kind = kind;
        this.stress = kind == Kind.STRESS;
        String[] names = stress
                ? new String[]{"WWWWWWWWWWWWWWWWWWWWWWWW", "Mmmmmmmmmmmmmmmmmmmmmmmm", "The Grand Duchy of Long",
                "Republic of Everywhere", "@@@@@@@@@@@@@@@@@@@@@@@@", "Iiiiiiiiiiiiiiiiiiiiiiii", "Avalon", "Nordmark",
                "Sunreach", "Kestrel Isles", "Duskwater", "Emberfall"}
                : new String[]{"Avalon", "Nordmark", "Sunreach", "Kestrel Isles", "Duskwater", "Emberfall"};
        Relation[] relations = {Relation.OWN, Relation.ALLY, Relation.WAR, Relation.NEUTRAL, Relation.NEUTRAL, Relation.ALLY};
        for (int i = 0; i < names.length; i++) {
            Relation relation = kind == Kind.WANDERER ? Relation.NONE : relations[i % relations.length];
            if (i > 0 && relation == Relation.OWN) {
                relation = Relation.NEUTRAL;
            }
            int members = stress ? 99 - i : 12 - i;
            cards.add(new CountryCard(uuid(100 + i), names[i], IconRef.of(i % 2 == 0 ? "minecraft:red_banner" : "minecraft:blue_banner"),
                    relation, members, members / 3, stress ? 1234 : 40 - i * 3, i == 3 ? -1 : (stress ? 9999 : 60),
                    stress ? "WWWWWWWWWWWWWWWW" : "Leader" + i,
                    Component.text(stress ? "The Age of Very Long Era Names" : "Iron Age"),
                    IconRef.of("minecraft:iron_pickaxe"),
                    i == 2 ? null : Component.text(stress ? "Path of the Endless Horizon" : "Merchant")));
        }
    }

    static UUID uuid(int n) {
        return new UUID(0, n);
    }

    private boolean member() {
        return kind != Kind.WANDERER;
    }

    private boolean leader() {
        return kind == Kind.LEADER || kind == Kind.STRESS;
    }

    @Override
    public Me me(UUID viewer) {
        if (!member()) {
            return new Me(viewer, "Wanderer", null, null, false, false, false, false, stress ? 9 : 2, 0, false, true, true);
        }
        return new Me(viewer, stress ? "WWWWWWWWWWWWWWWW" : "Steve", cards.getFirst(), leader() ? "Leader" : "Citizen",
                leader(), leader(), leader(), leader(), 0, stress ? 12 : 2, leader(), true, true);
    }

    @Override
    public List<CountryCard> countries(UUID viewer) {
        return cards;
    }

    @Override
    public CountryCard country(UUID viewer, UUID country) {
        return cards.stream().filter(c -> c.id().equals(country)).findFirst().orElse(null);
    }

    @Override
    public List<Member> members(UUID country) {
        List<Member> members = new ArrayList<>();
        int count = stress ? 99 : 12;
        String[] ranks = {"Leader", "Minister", "Citizen", "Citizen", "Recruit"};
        for (int i = 0; i < count; i++) {
            String name = i == 0 && member() ? (stress ? "WWWWWWWWWWWWWWWW" : "Steve") : (stress ? String.format("MMMMMMMMMMMMMM%02d", i) : "Player" + i);
            UUID id = i == 0 ? VIEWER : uuid(1000 + i);
            members.add(new Member(id, name, IconRef.of("head:" + name), ranks[Math.min(i, ranks.length - 1)],
                    Math.min(i, 4), i % 3 == 0, i < 2, i == 3, i == 0));
        }
        return members;
    }

    @Override
    public MemberActions memberActions(UUID viewer, UUID target) {
        if (!leader() || viewer.equals(target)) {
            return new MemberActions(null, null, false, false);
        }
        return new MemberActions("Minister", "Recruit", true, true);
    }

    @Override
    public Foreign foreign(UUID viewer, UUID country) {
        List<String> allies = stress ? cards.stream().map(CountryCard::name).toList() : List.of("Nordmark");
        List<String> wars = stress ? allies : List.of("Sunreach");
        CountryCard card = country(viewer, country);
        boolean allied = card != null && card.relation() == Relation.ALLY;
        boolean war = card != null && card.relation() == Relation.WAR;
        return new Foreign(leader(), allied, war, !allied && !war, war,
                member() ? null : "Leader1", allies, wars);
    }

    @Override
    public List<Offer> offers(UUID viewer) {
        if (!member()) {
            return List.of();
        }
        List<Offer> offers = new ArrayList<>();
        for (int i = 1; i < (stress ? cards.size() : 3); i++) {
            offers.add(new Offer(cards.get(i).id(), cards.get(i).name(), i % 2 == 1));
        }
        return offers;
    }

    @Override
    public List<Invitation> invitations(UUID viewer) {
        if (member()) {
            return List.of();
        }
        List<Invitation> out = new ArrayList<>();
        for (int i = 0; i < (stress ? 9 : 2); i++) {
            CountryCard card = cards.get(i % cards.size());
            out.add(new Invitation(card.id(), card.name(), stress ? "WWWWWWWWWWWWWWWW" : "Leader" + i));
        }
        return out;
    }

    @Override
    public List<String> invitable(UUID viewer) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < (stress ? 40 : 5); i++) {
            names.add(stress ? String.format("WWWWWWWWWWWWWW%02d", i) : "Newcomer" + i);
        }
        return names;
    }

    @Override
    public Land land(UUID viewer) {
        return new Land("world", 3, -2, 45f, stress ? 9998 : 25, stress ? 9999 : 40, 7, leader(), false, member());
    }

    @Override
    public Chunk chunk(UUID viewer, Land land, int x, int z) {
        int dx = x - land.x();
        int dz = z - land.z();
        if (member() && Math.abs(dx) <= 2 && Math.abs(dz) <= 2) {
            return new Chunk(x, z, Tile.OWN, cards.getFirst().name(), cards.getFirst().id());
        }
        if (dx >= 5 && dx <= 7 && dz >= -4 && dz <= -2) {
            return new Chunk(x, z, member() ? Tile.ALLY : Tile.FOREIGN, cards.get(1).name(), cards.get(1).id());
        }
        if (dx >= -8 && dx <= -6 && dz >= 2 && dz <= 4) {
            return new Chunk(x, z, member() ? Tile.ENEMY : Tile.FOREIGN, cards.get(2).name(), cards.get(2).id());
        }
        if (dx >= 3 && dx <= 4 && dz >= 4) {
            return new Chunk(x, z, Tile.FOREIGN, cards.get(3).name(), cards.get(3).id());
        }
        boolean claimable = leader() && Math.abs(dx) == 3 && Math.abs(dz) <= 3;
        return new Chunk(x, z, claimable ? Tile.CLAIMABLE : Tile.WILD, null, null);
    }

    @Override
    public EraView era(UUID viewer) {
        if (!member()) {
            return null;
        }
        String[] eras = {"Stone", "Bronze", "Iron", "Medieval", "Renaissance", "Industrial", "Modern", "Space"};
        String[] icons = {"minecraft:cobblestone", "minecraft:copper_ingot", "minecraft:iron_ingot", "minecraft:shield",
                "minecraft:book", "minecraft:piston", "minecraft:redstone", "minecraft:elytra"};
        List<EraStep> ladder = new ArrayList<>();
        for (int i = 0; i < eras.length; i++) {
            ladder.add(new EraStep(Component.text(stress ? eras[i] + " of Extremely Long Names" : eras[i]),
                    IconRef.of(icons[i]), i <= 2, i == 2));
        }
        List<Requirement> requirements = new ArrayList<>();
        for (int i = 0; i < (stress ? 14 : 6); i++) {
            String text = stress ? "Deliver 99999 blocks of the most expensive item in the game " + i
                    : "Store " + (i + 1) * 64 + " iron ingots";
            requirements.add(new Requirement(Component.text(text), Math.min(1, i / 5.0), i >= 5));
        }
        List<String> unlocks = stress
                ? List.of("netherite upgrade smithing template", "a very long item name", "another", "+40 more")
                : List.of("crossbow", "shield", "iron door");
        return new EraView(ladder, ladder.get(2).name(), ladder.get(2).icon(), stress ? "999d 23h" : "3d 4h",
                ladder.get(3).name(), ladder.get(3).icon(), 0.62, requirements, unlocks, leader(), false);
    }

    @Override
    public Paths paths(UUID viewer) {
        if (!member()) {
            return null;
        }
        List<PathCard> all = new ArrayList<>();
        String[] names = {"Merchant", "Warlord", "Scholar"};
        for (int i = 0; i < 3; i++) {
            all.add(new PathCard(names[i].toLowerCase(), Component.text(stress ? "Path of the Endless Horizon " + i : names[i]),
                    List.of(Component.text(stress ? "A description that goes on and on about bonuses and more bonuses for everyone"
                            : "Trade and prosper.")), i == 0));
        }
        List<Ability> abilities = List.of(new Ability("rally", Component.text(stress ? "Rally of the Hundred Banners" : "Rally"), 0),
                new Ability("feast", Component.text("Feast"), 754));
        return new Paths(all.getFirst(), Component.text("Guild Hall"), Component.text("Medieval"), all, abilities);
    }

    @Override
    public PathDetail path(UUID viewer, String id) {
        Paths paths = paths(viewer);
        if (paths == null) {
            return null;
        }
        PathCard card = paths.all().stream().filter(p -> p.id().equals(id)).findFirst().orElse(null);
        if (card == null) {
            return null;
        }
        List<PathTier> tiers = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            List<Component> lines = new ArrayList<>();
            for (int j = 0; j < (stress ? 8 : 2); j++) {
                lines.add(Component.text(stress ? "+25% something rather wordy for tier " + i : "+10% trade " + j));
            }
            tiers.add(new PathTier(Component.text("Tier " + (i + 1)), Component.text(i == 0 ? "Bronze" : "Medieval"), i == 0, lines));
        }
        return new PathDetail(card, tiers, leader() ? null : "ui-leader-only", true);
    }

    @Override
    public int nameMaxLength() {
        return 24;
    }

    @Override
    public int mapPanRange() {
        return panRange;
    }
}
