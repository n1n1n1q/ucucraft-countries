package com.ucucraft.countries.menu.view;

import java.util.List;
import java.util.UUID;

import com.ucucraft.ui.core.IconRef;

import net.kyori.adventure.text.Component;

/**
 * Everything the country screens read, as plain records. The live implementation reads the
 * plugin's managers; tests use fixtures, which is how every screen is checked for visual bugs
 * without a server.
 */
public interface MenuData {

    enum Relation { OWN, ALLY, WAR, NEUTRAL, NONE }

    enum Tile { OWN, CLAIMABLE, ALLY, ENEMY, FOREIGN, WILD, CLOSED }

    /**
     * A country as a card.
     *
     * @param limit chunk allowance; -1 when unlimited
     * @param path  chosen path's display name, or null
     */
    record CountryCard(UUID id, String name, IconRef flag, Relation relation, int members, int online, int chunks,
                       int limit, String leader, Component era, IconRef eraIcon, Component path) {
    }

    /** The viewer and what they may do. country is null for a wanderer. */
    record Me(UUID id, String name, CountryCard country, String rank, boolean leader, boolean canInvite,
              boolean canClaim, boolean canWithdraw, int invitations, int offers, boolean holdingBanner,
              boolean erasEnabled, boolean pathsEnabled) {
    }

    record Member(UUID id, String name, IconRef head, String rank, int rankIndex, boolean online,
                  boolean withdraw, boolean trusted, boolean leader) {
    }

    /** What the viewer may do to a fellow citizen; null ranks mean not allowed. */
    record MemberActions(String promoteTo, String demoteTo, boolean canTrust, boolean canKick) {
    }

    /** Relations between the viewer's country and another, and who may change them. */
    record Foreign(boolean leader, boolean allied, boolean atWar, boolean allyOffered, boolean peaceOffered,
                   String inviter, List<String> allies, List<String> wars) {
    }

    record Offer(UUID from, String name, boolean alliance) {
    }

    record Invitation(UUID country, String countryName, String inviter) {
    }

    /**
     * The land around the viewer.
     *
     * @param limit allowance; -1 when unlimited
     * @param reach how many chunks from the player claims may be made
     */
    record Land(String world, int x, int z, float yaw, int used, int limit, int reach, boolean manager,
                boolean closedWorld, boolean hasCountry) {
    }

    record Chunk(int x, int z, Tile tile, String owner, UUID ownerId) {
    }

    record EraStep(Component name, IconRef icon, boolean reached, boolean current) {
    }

    record Requirement(Component text, double fraction, boolean met) {
    }

    /**
     * Era progress of the viewer's country.
     *
     * @param next null when the last era is reached
     */
    record EraView(List<EraStep> ladder, Component current, IconRef currentIcon, String since, Component next,
                   IconRef nextIcon, double readiness, List<Requirement> requirements, List<String> unlocks,
                   boolean leader, boolean ready) {
    }

    record PathCard(String id, Component name, List<Component> description, boolean mine) {
    }

    record PathTier(Component name, Component era, boolean unlocked, List<Component> lines) {
    }

    /** lockedKey names the lang key explaining why choosing is not possible; null when it is. */
    record PathDetail(PathCard card, List<PathTier> tiers, String lockedKey, boolean changeable) {
    }

    record Ability(String id, Component name, long cooldownSeconds) {
    }

    record Paths(PathCard own, Component nextTier, Component nextTierEra, List<PathCard> all, List<Ability> abilities) {
    }

    Me me(UUID viewer);

    /** Every country, the viewer's first, then by citizens. */
    List<CountryCard> countries(UUID viewer);

    /** One country as the viewer sees it, or null when it no longer exists. */
    CountryCard country(UUID viewer, UUID country);

    /** Citizens by rank, then online first, then name. */
    List<Member> members(UUID country);

    MemberActions memberActions(UUID viewer, UUID target);

    Foreign foreign(UUID viewer, UUID country);

    List<Offer> offers(UUID viewer);

    List<Invitation> invitations(UUID viewer);

    /** Online players without a country the viewer could invite. */
    List<String> invitable(UUID viewer);

    Land land(UUID viewer);

    Chunk chunk(UUID viewer, Land land, int x, int z);

    /** Null when the viewer has no country or eras are off. */
    EraView era(UUID viewer);

    /** Null when the viewer has no country or paths are off. */
    Paths paths(UUID viewer);

    PathDetail path(UUID viewer, String id);

    int nameMaxLength();

    /** How far the land map may be scrolled from the player, in chunks. */
    int mapPanRange();
}
