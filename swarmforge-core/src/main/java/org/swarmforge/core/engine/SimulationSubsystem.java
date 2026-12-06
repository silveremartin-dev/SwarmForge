/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.engine;

/**
 * Common lifecycle and update interface for standalone domain simulation subsystems
 * and biophysical engines that operate alongside the DOD SoA simulation pipeline.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public interface SimulationSubsystem {

    /**
     * Advances the subsystem state by {@code deltaTimeSeconds}.
     *
     * @param deltaTimeSeconds Elapsed simulation time in seconds for this step.
     */
    default void stepSubsystem(float deltaTimeSeconds) {}

    /**
     * Resets the subsystem state to its initial configuration.
     */
    default void reset() {}
}
