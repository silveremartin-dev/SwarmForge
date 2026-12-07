/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.network;

import java.util.Optional;
import javafx.scene.control.Alert;
import org.swarmforge.client.ui.ServerLauncherDialog;
import org.swarmforge.client.ui.SimulationControlPanel;
import org.swarmforge.client.util.ThemeManager;
import org.swarmforge.client.view.GameViewPane;
import org.swarmforge.server.ServerConfig;

/**
 * {@link LocalServerHostProvider} SPI implementation supplied by {@code swarmforge-editor},
 * wiring {@link ServerLauncherDialog} and {@link LocalServerManager} when running the Studio Editor.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class EditorLocalServerHostProvider implements LocalServerHostProvider {

    @Override
    public void promptAndStartLocalServer(
            String targetHost,
            int targetPort,
            SimulationClient networkClient,
            SimulationControlPanel simControlPanel,
            GameViewPane gameView,
            Runnable onServerReady) {

        ServerLauncherDialog dialog = new ServerLauncherDialog(
                targetHost != null ? targetHost : "localhost",
                targetPort > 0 ? targetPort : 50051
        );
        Optional<ServerConfig> optConfig = dialog.showAndWait();
        optConfig.ifPresent(config -> {
            if (simControlPanel != null) {
                simControlPanel.setServerConnectionStatus(false, "Starting local server...");
            }
            LocalServerManager.getInstance().startServer(
                    config,
                    () -> {
                        if (simControlPanel != null) {
                            simControlPanel.setServerHost("localhost");
                            simControlPanel.setServerPort(config.grpcPort());
                        }
                        try {
                            networkClient.connect("localhost", config.grpcPort());
                            networkClient.startStreaming();
                            if (simControlPanel != null) {
                                simControlPanel.setServerConnectionStatus(true, "localhost:" + config.grpcPort() + " (Local Server)");
                            }
                            if (gameView != null && gameView.getGameApp() != null) {
                                gameView.getGameApp().setNetworkClient(networkClient);
                            }
                            if (onServerReady != null) {
                                onServerReady.run();
                            }
                        } catch (Exception ex) {
                            if (simControlPanel != null) {
                                simControlPanel.setServerConnectionStatus(false, "Connection error: " + ex.getMessage());
                            }
                        }
                    },
                    err -> {
                        if (simControlPanel != null) {
                            simControlPanel.setServerConnectionStatus(false, "Startup error: " + err.getMessage());
                        }
                        ThemeManager.createAlert(
                                Alert.AlertType.ERROR,
                                "Could not start local SwarmForge server:\n" + err
                        ).showAndWait();
                    }
            );
        });
    }
}
