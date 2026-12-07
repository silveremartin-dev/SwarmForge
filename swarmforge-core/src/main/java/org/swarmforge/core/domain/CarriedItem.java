/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

/**
 * Physical cargo item categories carried in an insect's mandibles, stored as byte ordinals in DOD SoA buffers.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public enum CarriedItem {
    NONE,
    FOOD,
    WATER,
    EARTH,
    BROOD,
    DEAD_ANT;

    private static final CarriedItem[] VALUES = values();

    /** Resolves a byte ordinal back to a {@link CarriedItem} in O(1) without allocation. */
    public static CarriedItem fromOrdinal(int ordinal) {
        return (ordinal >= 0 && ordinal < VALUES.length) ? VALUES[ordinal] : NONE;
    }
}
