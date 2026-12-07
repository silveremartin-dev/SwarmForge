/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

/**
 * Biological eusocial insect castes stored as compact byte ordinals in DOD SoA buffers.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public enum Caste {
    QUEEN,
    MALE,
    WORKER,
    SOLDIER,
    NURSE,
    FORAGER;

    private static final Caste[] VALUES = values();

    /** Resolves a byte ordinal back to a {@link Caste} in O(1) without allocation. */
    public static Caste fromOrdinal(int ordinal) {
        return (ordinal >= 0 && ordinal < VALUES.length) ? VALUES[ordinal] : WORKER;
    }

    /** Formats a caste name in French for legacy UI summaries. */
    public static String formatFr(Caste c) {
        if (c == null) return "Individu";
        return switch (c) {
            case QUEEN -> "Reine";
            case SOLDIER -> "Soldat";
            case MALE -> "Mâle";
            default -> "Ouvrière";
        };
    }
}
