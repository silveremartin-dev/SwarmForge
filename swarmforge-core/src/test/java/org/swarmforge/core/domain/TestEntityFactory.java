/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

import org.swarmforge.core.species.DefaultSpecies;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure test-scope factory for spawning detached {@link EntityRef} handles backed by
 * real Data-Oriented Design ({@link Colony} SoA) buffers during isolated unit tests.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public final class TestEntityFactory {

    private static final Map<UUID, Colony> DETACHED_COLONIES = new ConcurrentHashMap<>();

    private TestEntityFactory() {
    }

    /** Spawns an {@link EntityRef} in a detached DOD {@link Colony} keyed by {@code colonyId}. */
    public static EntityRef create(UUID colonyId, Caste caste, float x, float y, float z) {
        UUID key = colonyId != null ? colonyId : new UUID(0L, 1L);
        Colony col = DETACHED_COLONIES.computeIfAbsent(key, id -> new Colony(id, new DefaultSpecies(), x, y, z));
        return col.spawnEntity(null, 0, caste, null, x, y, z);
    }
}
