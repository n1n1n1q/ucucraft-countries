package com.ucucraft.countries.menu;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Tag;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import com.ucucraft.countries.Services;
import com.ucucraft.countries.api.ChunkPos;
import com.ucucraft.countries.era.Era;
import com.ucucraft.countries.manager.DiplomacyManager;
import com.ucucraft.countries.manager.InviteManager;
import com.ucucraft.countries.menu.view.MenuData;
import com.ucucraft.countries.model.Country;
import com.ucucraft.countries.path.Path;
import com.ucucraft.countries.path.buff.AbilityBuff;
import com.ucucraft.countries.rank.Rank;
import com.ucucraft.countries.rank.RankPermission;
import com.ucucraft.ui.core.IconRef;

import net.kyori.adventure.text.Component;

/** Reads the plugin's managers into the records the screens draw. Main thread only. */
final class LiveMenuData implements MenuData {

    private static final int UNLOCKS_SHOWN = 12;

    private final Services services;

    LiveMenuData(Services services) {
        this.services = services;
    }

    // ---- countries ----

    @Override
    public Me me(UUID viewer) {
        Player player = Bukkit.getPlayer(viewer);
        Country own = services.countries.getByPlayer(viewer);
        int invitations = own == null ? services.invites.pending(viewer).size() : 0;
        if (own == null) {
            return new Me(viewer, name(viewer), null, null, false, false, false, false, invitations, 0, false,
                    erasEnabled(), services.paths.enabled());
        }
        boolean holding = player != null && Tag.ITEMS_BANNERS.isTagged(player.getInventory().getItemInMainHand().getType());
        return new Me(viewer, name(viewer), card(own, own), services.ranks.of(own, viewer).display(),
                own.isLeader(viewer),
                services.ranks.can(own, viewer, RankPermission.INVITE),
                services.ranks.can(own, viewer, RankPermission.CLAIM),
                services.ranks.can(own, viewer, RankPermission.WITHDRAW),
                0, services.diplomacy.pending(own.getId()).size(), holding,
                erasEnabled(), services.paths.enabled());
    }

    @Override
    public List<CountryCard> countries(UUID viewer) {
        Country own = services.countries.getByPlayer(viewer);
        List<CountryCard> cards = new ArrayList<>();
        for (Country country : services.countries.allSorted()) {
            cards.add(card(country, own));
        }
        cards.sort(Comparator.comparing((CountryCard card) -> card.relation() != Relation.OWN)
                .thenComparing(Comparator.comparingInt(CountryCard::members).reversed())
                .thenComparing(card -> card.name().toLowerCase()));
        return cards;
    }

    @Override
    public CountryCard country(UUID viewer, UUID id) {
        Country country = services.countries.getById(id);
        return country == null ? null : card(country, services.countries.getByPlayer(viewer));
    }

    private CountryCard card(Country country, Country own) {
        int online = 0;
        for (UUID member : country.getMembers()) {
            if (Bukkit.getPlayer(member) != null) {
                online++;
            }
        }
        int limit = services.claims.limit(country);
        Era era = erasEnabled() ? services.eras.eraOf(country) : null;
        Path path = services.paths.enabled() ? services.paths.pathOf(country) : null;
        return new CountryCard(country.getId(), country.getName(), flag(country), relation(own, country),
                country.getMembers().size(), online, services.claims.count(country.getId()),
                limit == Integer.MAX_VALUE ? -1 : limit,
                name(country.getLeader()),
                era == null ? services.messages.component("ui-none") : services.messages.parse(era.getDisplay()),
                era == null ? null : material(era.getIcon()),
                path == null ? null : services.messages.parse(path.getDisplay()));
    }

    private static Relation relation(Country own, Country other) {
        if (own == null) {
            return Relation.NONE;
        }
        if (own.getId().equals(other.getId())) {
            return Relation.OWN;
        }
        if (own.isAllied(other.getId())) {
            return Relation.ALLY;
        }
        return own.isAtWar(other.getId()) ? Relation.WAR : Relation.NEUTRAL;
    }

    // ---- citizens ----

    @Override
    public List<Member> members(UUID id) {
        Country country = services.countries.getById(id);
        if (country == null) {
            return List.of();
        }
        List<Member> members = new ArrayList<>();
        for (UUID member : country.getMembers()) {
            Rank rank = services.ranks.of(country, member);
            String name = name(member);
            members.add(new Member(member, name, head(member), rank.display(), country.isLeader(member) ? -1 : rank.index(),
                    Bukkit.getPlayer(member) != null,
                    services.ranks.can(country, member, RankPermission.WITHDRAW),
                    country.getTrusted().contains(member), country.isLeader(member)));
        }
        members.sort(Comparator.comparingInt(Member::rankIndex)
                .thenComparing(member -> !member.online())
                .thenComparing(member -> member.name().toLowerCase()));
        return members;
    }

    @Override
    public MemberActions memberActions(UUID viewer, UUID target) {
        Country country = services.countries.getByPlayer(viewer);
        if (country == null || !country.isMember(target) || viewer.equals(target)) {
            return new MemberActions(null, null, false, false);
        }
        Rank up = services.ranks.promotionFor(country, viewer, target);
        Rank down = services.ranks.demotionFor(country, viewer, target);
        return new MemberActions(up == null ? null : up.display(), down == null ? null : down.display(),
                country.isLeader(viewer) && !country.isLeader(target),
                services.ranks.can(country, viewer, RankPermission.KICK) && services.ranks.outranks(country, viewer, target));
    }

    @Override
    public List<String> invitable(UUID viewer) {
        Player player = Bukkit.getPlayer(viewer);
        List<String> names = new ArrayList<>();
        for (Player online : Bukkit.getOnlinePlayers()) {
            if (online.getUniqueId().equals(viewer) || services.countries.hasCountry(online.getUniqueId())
                    || (player != null && !player.canSee(online))) {
                continue;
            }
            names.add(online.getName());
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    // ---- diplomacy ----

    @Override
    public Foreign foreign(UUID viewer, UUID id) {
        Country other = services.countries.getById(id);
        if (other == null) {
            return new Foreign(false, false, false, false, false, null, List.of(), List.of());
        }
        Country own = services.countries.getByPlayer(viewer);
        String inviter = null;
        if (own == null) {
            for (InviteManager.Invite invite : services.invites.pending(viewer)) {
                if (invite.getCountryKey().equals(other.key())) {
                    inviter = invite.getInviterName();
                    break;
                }
            }
        }
        boolean leader = own != null && own.isLeader(viewer);
        return new Foreign(leader,
                own != null && own.isAllied(id),
                own != null && own.isAtWar(id),
                own != null && services.diplomacy.has(own.getId(), DiplomacyManager.Kind.ALLY, id),
                own != null && services.diplomacy.has(own.getId(), DiplomacyManager.Kind.PEACE, id),
                inviter, names(other.getAllies()), names(other.getWars()));
    }

    @Override
    public List<Offer> offers(UUID viewer) {
        Country own = services.countries.getByPlayer(viewer);
        if (own == null) {
            return List.of();
        }
        List<Offer> offers = new ArrayList<>();
        for (DiplomacyManager.Offer offer : services.diplomacy.pending(own.getId())) {
            Country from = services.countries.getById(offer.getFrom());
            if (from != null) {
                offers.add(new Offer(from.getId(), from.getName(), offer.getKind() == DiplomacyManager.Kind.ALLY));
            }
        }
        return offers;
    }

    @Override
    public List<Invitation> invitations(UUID viewer) {
        List<Invitation> invitations = new ArrayList<>();
        for (InviteManager.Invite invite : services.invites.pending(viewer)) {
            Country country = services.countries.getByName(invite.getCountryName());
            if (country != null) {
                invitations.add(new Invitation(country.getId(), country.getName(), invite.getInviterName()));
            }
        }
        return invitations;
    }

    private List<String> names(Set<UUID> ids) {
        List<String> names = new ArrayList<>();
        for (UUID id : ids) {
            Country country = services.countries.getById(id);
            if (country != null) {
                names.add(country.getName());
            }
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    // ---- land ----

    @Override
    public Land land(UUID viewer) {
        Player player = Bukkit.getPlayer(viewer);
        if (player == null) {
            return new Land("world", 0, 0, 0, 0, 0, 0, false, true, false);
        }
        ChunkPos here = ChunkPos.of(player.getLocation());
        Country own = services.countries.getByPlayer(viewer);
        int limit = own == null ? 0 : services.claims.limit(own);
        return new Land(here.world(), here.x(), here.z(), player.getLocation().getYaw(),
                own == null ? 0 : services.claims.count(own.getId()),
                limit == Integer.MAX_VALUE ? -1 : limit,
                services.config.claimRemoteRadius(),
                own != null && services.ranks.can(own, viewer, RankPermission.CLAIM),
                services.config.claimDisabledWorlds().contains(here.world()),
                own != null);
    }

    @Override
    public Chunk chunk(UUID viewer, Land land, int x, int z) {
        if (land.closedWorld()) {
            return new Chunk(x, z, Tile.CLOSED, null, null);
        }
        ChunkPos pos = new ChunkPos(land.world(), x, z);
        UUID ownerId = services.claims.ownerOf(pos);
        Country owner = ownerId == null ? null : services.countries.getById(ownerId);
        Country own = services.countries.getByPlayer(viewer);
        if (owner != null) {
            Tile tile = own == null ? Tile.FOREIGN
                    : own.getId().equals(owner.getId()) ? Tile.OWN
                    : own.isAllied(owner.getId()) ? Tile.ALLY
                    : own.isAtWar(owner.getId()) ? Tile.ENEMY : Tile.FOREIGN;
            return new Chunk(x, z, tile, owner.getName(), owner.getId());
        }
        boolean inReach = Math.abs(x - land.x()) <= land.reach() && Math.abs(z - land.z()) <= land.reach();
        boolean room = land.limit() < 0 || land.used() < land.limit();
        boolean claimable = own != null && land.manager() && inReach && room
                && (!services.config.claimRequireAdjacent() || land.used() == 0 || touches(pos, own.getId()));
        return new Chunk(x, z, claimable ? Tile.CLAIMABLE : Tile.WILD, null, null);
    }

    private boolean touches(ChunkPos pos, UUID country) {
        for (ChunkPos neighbour : pos.neighbours()) {
            if (country.equals(services.claims.ownerOf(neighbour))) {
                return true;
            }
        }
        return false;
    }

    // ---- eras ----

    @Override
    public EraView era(UUID viewer) {
        Country country = services.countries.getByPlayer(viewer);
        if (country == null || !erasEnabled()) {
            return null;
        }
        Era current = services.eras.eraOf(country);
        Era next = services.eras.nextEra(country);
        List<EraStep> ladder = new ArrayList<>();
        for (Era era : services.eras.registry().all()) {
            ladder.add(new EraStep(services.messages.parse(era.getDisplay()), material(era.getIcon()),
                    era.getIndex() <= country.getEraIndex(), era.getIndex() == country.getEraIndex()));
        }
        List<Requirement> requirements = new ArrayList<>();
        double readiness = 1;
        List<String> unlocks = new ArrayList<>();
        if (next != null) {
            double sum = 0;
            for (com.ucucraft.countries.era.requirement.Requirement requirement : next.getRequirements()) {
                double fraction = requirement.fraction(country);
                sum += fraction;
                requirements.add(new Requirement(
                        services.messages.parse(requirement.describe(services.eraMessages, country)),
                        fraction, requirement.isMet(country)));
            }
            readiness = next.getRequirements().isEmpty() ? 1 : sum / next.getRequirements().size();
            List<Material> materials = services.eras.registry().unlocks(next.getIndex());
            for (Material material : materials.subList(0, Math.min(UNLOCKS_SHOWN, materials.size()))) {
                unlocks.add(id(material).replace('_', ' '));
            }
            if (materials.size() > UNLOCKS_SHOWN) {
                unlocks.add(services.messages.text("ui-progress-more", "count", String.valueOf(materials.size() - UNLOCKS_SHOWN)));
            }
        }
        return new EraView(ladder,
                current == null ? services.messages.component("ui-none") : services.messages.parse(current.getDisplay()),
                current == null ? null : material(current.getIcon()),
                duration(System.currentTimeMillis() - country.getEraSince()),
                next == null ? null : services.messages.parse(next.getDisplay()),
                next == null ? null : material(next.getIcon()),
                readiness, requirements, unlocks, country.isLeader(viewer), services.eras.isReady(country));
    }

    private boolean erasEnabled() {
        return !services.eras.registry().isEmpty();
    }

    static String duration(long millis) {
        long minutes = Math.max(0, millis / 60000);
        long days = minutes / 1440;
        long hours = minutes / 60 % 24;
        if (days > 0) {
            return days + "d " + hours + "h";
        }
        return hours > 0 ? hours + "h " + minutes % 60 + "m" : minutes % 60 + "m";
    }

    // ---- paths ----

    @Override
    public Paths paths(UUID viewer) {
        Country country = services.countries.getByPlayer(viewer);
        if (country == null || !services.paths.enabled()) {
            return null;
        }
        Path own = services.paths.pathOf(country);
        List<PathCard> all = new ArrayList<>();
        for (Path path : services.paths.registry().all()) {
            all.add(pathCard(path, own));
        }
        Component nextTier = null;
        Component nextTierEra = null;
        var next = services.paths.registry().next(country);
        if (next != null) {
            Era era = services.eras.registry().byId(next.getEraId());
            nextTier = services.messages.parse(next.getDisplay());
            nextTierEra = era != null ? services.messages.parse(era.getDisplay()) : Component.text(next.getEraId());
        }
        List<Ability> abilities = new ArrayList<>();
        for (AbilityBuff ability : services.paths.abilities(country)) {
            abilities.add(new Ability(ability.id(), services.messages.parse(ability.display()),
                    Math.max(0, services.paths.cooldownLeft(country, ability))));
        }
        return new Paths(own == null ? null : pathCard(own, own), nextTier, nextTierEra, all, abilities);
    }

    @Override
    public PathDetail path(UUID viewer, String id) {
        Country country = services.countries.getByPlayer(viewer);
        Path path = services.paths.registry().byId(id);
        if (country == null || path == null || !services.paths.enabled()) {
            return null;
        }
        Path own = services.paths.pathOf(country);
        List<PathTier> tiers = new ArrayList<>();
        for (com.ucucraft.countries.path.PathTier tier : path.getTiers()) {
            Era era = services.eras.registry().byId(tier.getEraId());
            List<Component> lines = new ArrayList<>();
            for (String line : tier.getDescription()) {
                lines.add(services.messages.parse(line));
            }
            tiers.add(new PathTier(services.messages.parse(tier.getDisplay()),
                    era != null ? services.messages.parse(era.getDisplay()) : Component.text(tier.getEraId()),
                    tier.getEraIndex() <= country.getEraIndex(), lines));
        }
        boolean changeable = services.paths.registry().allowChange();
        String locked = null;
        if (services.paths.registry().leaderOnly() && !country.isLeader(viewer)) {
            locked = "ui-leader-only";
        } else if (own != null && !changeable) {
            locked = "ui-path-change-locked";
        }
        return new PathDetail(pathCard(path, own), tiers, locked, changeable);
    }

    private PathCard pathCard(Path path, Path own) {
        List<Component> description = new ArrayList<>();
        for (String line : path.getDescription()) {
            description.add(services.messages.parse(line));
        }
        return new PathCard(path.getId(), services.messages.parse(path.getDisplay()), description,
                own != null && own.getId().equalsIgnoreCase(path.getId()));
    }

    // ---- misc ----

    @Override
    public int nameMaxLength() {
        return services.config.nameMaxLength();
    }

    @Override
    public int mapPanRange() {
        return services.config.menuMapPanRange();
    }

    static String name(UUID id) {
        Player online = Bukkit.getPlayer(id);
        if (online != null) {
            return online.getName();
        }
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name != null ? name : id.toString().substring(0, 8);
    }

    private static IconRef head(UUID id) {
        return IconRef.of("head:" + id);
    }

    private static IconRef material(Material material) {
        return IconRef.of("minecraft:" + id(material));
    }

    /** The item id without namespace; enum names match the ids. */
    private static String id(Material material) {
        return material.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** The banner as an icon; the key changes whenever the pattern does, so the entity is re-sent then. */
    private static IconRef flag(Country country) {
        ItemStack flag = country.getFlag();
        if (flag == null) {
            return IconRef.of("minecraft:white_banner");
        }
        return new IconRef("flag:" + country.getId() + ":" + Integer.toHexString(flag.hashCode()), flag.clone());
    }
}
