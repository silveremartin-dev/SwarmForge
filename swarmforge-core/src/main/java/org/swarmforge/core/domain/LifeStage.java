/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

/**
 * Holometabolous insect developmental life stages stored as byte ordinals in DOD SoA buffers.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public enum LifeStage {
    EGG,
    LARVA,
    PUPA,
    ADULT;

    private static final LifeStage[] VALUES = values();

    /** Resolves a byte ordinal back to a {@link LifeStage} in O(1) without allocation. */
    public static LifeStage fromOrdinal(int ordinal) {
        return (ordinal >= 0 && ordinal < VALUES.length) ? VALUES[ordinal] : ADULT;
    }
}
