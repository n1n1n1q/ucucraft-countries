package com.ucucraft.countries.era;

import java.util.List;

/**
 * Skill classes an era invents and how far it lets them be taken. A {@code maxLevel} of
 * -1 means the era sets no cap of its own and the previous one keeps standing.
 */
public record EraClasses(List<String> unlocks, int maxLevel) {

    public static final EraClasses NONE = new EraClasses(List.of(), -1);
}
