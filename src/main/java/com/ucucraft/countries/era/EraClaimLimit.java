package com.ucucraft.countries.era;

/**
 * Chunk allowance of an era. {@code base} of 0 means unlimited and -1 falls back to
 * config.yml, so an era that forbids claiming outright needs its own flag.
 */
public record EraClaimLimit(boolean allowed, int base, int perPlayer) {

    public static final EraClaimLimit FORBIDDEN = new EraClaimLimit(false, 0, 0);
}
