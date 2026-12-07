/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

/**
 * High-level behavioral finite state machine states stored as byte ordinals in DOD SoA buffers.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public enum AiState {
    IDLE,
    WANDER,
    FORAGE,
    RETURN_HOME,
    FLEE,
    FLEEING,
    ATTACKING,
    RESTING,
    TEND_BROOD,
    PATROL,
    DIG,
    EVACUATE_FLOOD,
    RESCUE_DIGGING;

    private static final AiState[] VALUES = values();

    /** Resolves a byte ordinal back to an {@link AiState} in O(1) without allocation. */
    public static AiState fromOrdinal(int ordinal) {
        return (ordinal >= 0 && ordinal < VALUES.length) ? VALUES[ordinal] : IDLE;
    }
}
