package com.ucucraft.countries.rank;

/** What a rank allows besides being a member. The leader always has every permission. */
public enum RankPermission {
    INVITE,
    KICK,
    PROMOTE,
    CLAIM,
    WITHDRAW;

    public static RankPermission parse(String raw) {
        try {
            return valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
