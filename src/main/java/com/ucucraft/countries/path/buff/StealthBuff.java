package com.ucucraft.countries.path.buff;

/** Delays the intrusion alert a player sets off on foreign land. Delays add up across tiers. */
public record StealthBuff(int delaySeconds, BuffScope scope) implements PathBuff {
}
