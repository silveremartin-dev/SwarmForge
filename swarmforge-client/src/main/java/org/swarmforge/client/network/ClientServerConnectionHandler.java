/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client.network;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ServiceLoader;
import java.util.logging.Logger;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import org.swarmforge.client.ui.SimulationControlPanel;
import org.swarmforge.client.util.ThemeManager;
import org.swarmforge.client.view.GameViewPane;

/**
 * Handles remote gRPC server connection auto-discovery, TCP port probing, and SPI-based
 * delegation for optional embedded local server hosting without depending on {@code swarmforge-server}.
 *
 * @author Silvère Martin-Michiellot
 * @author Gemini AI Assistant
 */
public class ClientServerConnectionHandler {

    private static final Logger LOG = Logger.getLogger(ClientServerConnectionHandler.class.getName());

    /**
     * Checks whether a TCP port is accepting connections on the target host.
     *
     * @param host target hostname or IP
     * @param port target TCP port
     * @return {@code true} if the port is reachable within 350 ms
     */
    public static boolean isPortOpen(String host, int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), 350);
            return true;
        } catch (Throwable ignored) {
            org.slf4j.LoggerFactory.getLogger(ClientServerConnectionHandler.class)
                    .debug("Port probe {}:{} closed: {}", host, port, ignored.getMessage());
            return false;
        }
    }

    public static void autoConnectStandalone(SimulationClient networkClient, SimulationControlPanel simControlPanel, GameViewPane gameView) {
        Thread.ofVirtual().start(() -> {
            if (isPortOpen("localhost", 50051)) {
                try {
                    networkClient.connect("localhost", 50051);
                    networkClient.startStreaming();
                    LOG.info("Auto-connected to SwarmForge server at localhost:50051");
                    Platform.runLater(() -> {
                        if (gameView != null && gameView.getGameApp() != null) {
                            gameView.getGameApp().setNetworkClient(networkClient);
                        }
                        if (simControlPanel != null) {
                            simControlPanel.setServerConnectionStatus(true, "localhost:50051");
                        }
                    });
                } catch (Throwable ex) {
                    Platform.runLater(() -> {
                        if (simControlPanel != null) {
                            simControlPanel.setServerConnectionStatus(false, "Offline");
                        }
                    });
                }
            } else {
                LOG.info("Standalone mode active (no SwarmForge server detected on localhost:50051)");
                Platform.runLater(() -> {
                    if (simControlPanel != null) {
                        simControlPanel.setServerConnectionStatus(false, "Offline");
                    }
                });
            }
        });
    }

    public static void promptAndStartLocalServer(
            String targetHost,
            int targetPort,
            SimulationClient networkClient,
            SimulationControlPanel simControlPanel,
            GameViewPane gameView,
            Runnable onServerReady) {

        if (!Platform.isFxApplicationThread()) {
            Platform.runLater(() -> promptAndStartLocalServer(
                    targetHost, targetPort, networkClient, simControlPanel, gameView, onServerReady));
            return;
        }

        var provider = ServiceLoader.load(LocalServerHostProvider.class).findFirst();
        if (provider.isPresent()) {
            provider.get().promptAndStartLocalServer(
                    targetHost, targetPort, networkClient, simControlPanel, gameView, onServerReady);
        } else {
            ThemeManager.createAlert(
                    Alert.AlertType.INFORMATION,
                    "Embedded local server hosting is provided by SwarmForge Editor Studio. "
                            + "Please connect to an external SwarmForge Server or launch SwarmForge Editor."
            ).showAndWait();
        }
    }
}
