/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.core.domain;

/**
 * Listener for colony lifecycle birth and death events using zero-state DOD {@link EntityRef} handles.
 */
public interface ColonyListener {
    void onBirth(Colony colony, EntityRef entity);

    void onDeath(Colony colony, EntityRef entity);
}
