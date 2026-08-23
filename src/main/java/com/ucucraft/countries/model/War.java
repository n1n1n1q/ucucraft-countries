package com.ucucraft.countries.model;

import java.util.UUID;

public final class War {

    private final UUID id;
    private final UUID countryA;
    private final UUID countryB;
    private final UUID declaredBy;
    private final long startedAt;
    private WarStatus status;
    private Long endedAt;
    private UUID winner;

    public War(UUID id, UUID countryA, UUID countryB, UUID declaredBy, long startedAt,
              WarStatus status, Long endedAt, UUID winner) {
        this.id = id;
        this.countryA = countryA;
        this.countryB = countryB;
        this.declaredBy = declaredBy;
        this.startedAt = startedAt;
        this.status = status;
        this.endedAt = endedAt;
        this.winner = winner;
    }

    public UUID getId() {
        return id;
    }

    public UUID getCountryA() {
        return countryA;
    }

    public UUID getCountryB() {
        return countryB;
    }

    public UUID getDeclaredBy() {
        return declaredBy;
    }

    public long getStartedAt() {
        return startedAt;
    }

    public WarStatus getStatus() {
        return status;
    }

    public Long getEndedAt() {
        return endedAt;
    }

    public UUID getWinner() {
        return winner;
    }

    public boolean isActive() {
        return status == WarStatus.ACTIVE;
    }

    public boolean involves(UUID countryId) {
        return countryA.equals(countryId) || countryB.equals(countryId);
    }

    /** The other side of the war from the given country's perspective. */
    public UUID other(UUID countryId) {
        return countryA.equals(countryId) ? countryB : countryA;
    }

    public void end(WarStatus status, long endedAt, UUID winner) {
        this.status = status;
        this.endedAt = endedAt;
        this.winner = winner;
    }
}
