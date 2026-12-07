/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.network;

import org.swarmforge.client.ui.SimulationControlPanel;
import org.swarmforge.client.view.GameViewPane;

/**
 * Service Provider Interface (SPI) allowing optional local server hosting modules
 * (such as {@code swarmforge-editor}) to provide an interactive embedded server launcher
 * without coupling {@code swarmforge-client} to {@code swarmforge-server}.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public interface LocalServerHostProvider {

    /**
     * Displays the local server configuration dialog and starts an embedded SwarmForge server instance.
     *
     * @param targetHost      default host address
     * @param targetPort      default gRPC port
     * @param networkClient   gRPC client to connect once the server starts
     * @param simControlPanel control panel for connection status feedback
     * @param gameView        3D viewport to attach the network client
     * @param onServerReady   optional callback executed after connection succeeds
     */
    void promptAndStartLocalServer(
            String targetHost,
            int targetPort,
            SimulationClient networkClient,
            SimulationControlPanel simControlPanel,
            GameViewPane gameView,
            Runnable onServerReady);
}
