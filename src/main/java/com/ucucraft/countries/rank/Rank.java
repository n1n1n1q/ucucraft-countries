package com.ucucraft.countries.rank;

import java.util.Set;

/** One step of a country's hierarchy. Index 0 is the leader's rank. */
public record Rank(String id, int index, String display, Set<RankPermission> permissions) {

    public boolean has(RankPermission permission) {
        return permissions.contains(permission);
    }
}
