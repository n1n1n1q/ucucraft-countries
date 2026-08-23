package com.ucucraft.countries.war;

import java.util.UUID;

import com.ucucraft.countries.manager.CountryManager;
import com.ucucraft.countries.model.Country;

/** Applies and tracks the win-buff / loss-debuff a war's outcome grants each side. */
public final class WarEffectManager {

    private final CountryManager countries;
    private final WarEffectRegistry registry;

    public WarEffectManager(CountryManager countries, WarEffectRegistry registry) {
        this.countries = countries;
        this.registry = registry;
    }

    public WarEffectRegistry registry() {
        return registry;
    }

    /** Grants the win buff to the winner and the loss debuff to the other side. */
    public void apply(Country a, Country b, UUID winnerId) {
        if (a == null || b == null || winnerId == null) {
            return;
        }
        Country winner = a.getId().equals(winnerId) ? a : b;
        Country loser = winner == a ? b : a;
        long now = System.currentTimeMillis();
        WarEffect win = registry.win();
        WarEffect loss = registry.loss();
        winner.setWarBuffExpiresAt(win.durationSeconds() > 0 ? now + win.durationSeconds() * 1000L : 0);
        loser.setWarDebuffExpiresAt(loss.durationSeconds() > 0 ? now + loss.durationSeconds() * 1000L : 0);
        countries.save();
    }

    public boolean hasActiveBuff(Country country) {
        return country.getWarBuffExpiresAt() > System.currentTimeMillis();
    }

    public boolean hasActiveDebuff(Country country) {
        return country.getWarDebuffExpiresAt() > System.currentTimeMillis();
    }

    public boolean pathBuffsSuppressed(Country country) {
        return hasActiveDebuff(country) && registry.loss().disablePathBuffs();
    }

    /** Signed adjustment to the country's claim allowance from any active buff/debuff. */
    public int claimLimitDelta(Country country) {
        int delta = 0;
        if (hasActiveBuff(country)) {
            delta += registry.win().claimLimitDelta();
        }
        if (hasActiveDebuff(country)) {
            delta += registry.loss().claimLimitDelta();
        }
        return delta;
    }
}
