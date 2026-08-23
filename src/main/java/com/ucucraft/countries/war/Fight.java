package com.ucucraft.countries.war;

import java.util.UUID;

/** A timed skirmish window between two countries already at war. Runtime state only, not persisted. */
public record Fight(UUID initiator, UUID target, long startedAt, long endsAt) {
}
