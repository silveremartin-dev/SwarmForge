/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

/**
 * Age-polyethism task roles assigned to eusocial colony members in DOD SoA buffers.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public enum Job {
    NONE,
    NURSE,
    BUILDER,
    FORAGER,
    GUARD,
    UNDERTAKER,
    DANCING,
    IDLE;

    private static final Job[] VALUES = values();

    /** Resolves a byte ordinal back to a {@link Job} in O(1) without allocation. */
    public static Job fromOrdinal(int ordinal) {
        return (ordinal >= 0 && ordinal < VALUES.length) ? VALUES[ordinal] : IDLE;
    }
}
