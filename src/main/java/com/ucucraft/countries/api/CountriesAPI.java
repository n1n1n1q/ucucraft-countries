package com.ucucraft.countries.api;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/**
 * Public entry point of the Countries plugin.
 *
 * <p>Obtain an instance through {@link CountriesProvider#get()} or the Bukkit
 * {@code ServicesManager}. Everything returned is read-only.
 */
public interface CountriesAPI {

    Optional<CountryView> getCountry(String name);

    Optional<CountryView> getCountry(UUID countryId);

    Optional<CountryView> getCountryOf(UUID playerId);

    default Optional<CountryView> getCountryOf(Player player) {
        return getCountryOf(player.getUniqueId());
    }

    Collection<CountryView> getCountries();

    /** Country owning the chunk, or empty for wilderness. */
    Optional<CountryView> getCountryAt(ChunkPos pos);

    default Optional<CountryView> getCountryAt(Chunk chunk) {
        return getCountryAt(ChunkPos.of(chunk));
    }

    default Optional<CountryView> getCountryAt(Location location) {
        return getCountryAt(ChunkPos.of(location));
    }

    default boolean isClaimed(ChunkPos pos) {
        return getCountryAt(pos).isPresent();
    }

    /** Total chunks claimed across all countries. */
    int getClaimCount();

    /** Position of an era id from eras.yml in the ladder, or -1 when no era has this id. */
    int eraIndexOf(String eraId);

    Relation getRelation(UUID countryA, UUID countryB);

    default Relation getRelation(CountryView a, CountryView b) {
        return getRelation(a.id(), b.id());
    }

    /** True when the chunk is wilderness or owned by the player's own country. */
    boolean canBuild(UUID playerId, ChunkPos pos);

    default boolean canBuild(Player player, Location location) {
        return canBuild(player.getUniqueId(), ChunkPos.of(location));
    }

    /** The player's social rating, from 0 to the configured maximum. */
    double getRating(UUID playerId);

    /** Id of the player's rating tier, such as {@code neutral} or {@code hostile}. */
    String getRatingTier(UUID playerId);

    /**
     * Colour of the player's rating tier, as written in config.yml: a colour name such as
     * {@code dark_red} or a {@code #hex} value. Null in builds before this method.
     */
    default String getRatingColor(UUID playerId) {
        return null;
    }

    /** The country's rating: the average of its members'. 0 for an unknown country. */
    double getCountryRating(UUID countryId);

    /** Raid state of the country's land: {@code open}, {@code closed}, {@code grace} or {@code shield}. */
    String getRaidState(UUID countryId);

    /** Whether Countries counts this player as away from the keyboard. */
    boolean isAfk(Player player);
}
