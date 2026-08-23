package com.ucucraft.countries.era;

import java.util.HashMap;
import java.util.Map;

/**
 * Minimum era index required per key. A key listed in several eras keeps the earliest one;
 * a wildcard covers every key no era mentions explicitly.
 */
public final class EraGate<T> {

    private static final int UNSET = -1;

    private final Map<T, Integer> byKey = new HashMap<>();
    private int wildcard = UNSET;

    public void add(T key, int index) {
        byKey.merge(key, index, Math::min);
    }

    public void addWildcard(int index) {
        wildcard = wildcard == UNSET ? index : Math.min(wildcard, index);
    }

    public void clear() {
        byKey.clear();
        wildcard = UNSET;
    }

    public int requiredIndex(T key) {
        Integer explicit = byKey.get(key);
        if (explicit != null) {
            return explicit;
        }
        return wildcard == UNSET ? 0 : wildcard;
    }

    public boolean isEmpty() {
        return byKey.isEmpty() && wildcard == UNSET;
    }
}
