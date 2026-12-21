/*
 * SwarmForge - Eusocial Insect Simulation
 * Copyright (c) 2022-2026 Silvère Martin-Michiellot
 * AI Assistant: Gemini (Google DeepMind)
 * MIT License
 */
package org.swarmforge.client;

import javafx.application.Platform;
import javafx.scene.control.Alert;
import org.swarmforge.client.network.ClientServerConnectionHandler;
import org.swarmforge.client.ui.NestAlgorithm;
import org.swarmforge.client.ui.NestGeneratorPane;
import org.swarmforge.client.ui.NestPresetManager;
import org.swarmforge.client.ui.ScenarioSetupSnapshot;
import org.swarmforge.client.ui.SpeciesConfigSnapshot;
import org.swarmforge.client.ui.WeatherPresetManager;
import org.swarmforge.client.util.I18nManager;
import org.swarmforge.client.util.NotificationOverlay;
import org.swarmforge.client.util.ThemeManager;
import org.swarmforge.core.domain.Colony;
import org.swarmforge.core.domain.EntityRef;
import org.swarmforge.core.domain.Terrarium;
import org.swarmforge.core.event.EventBus;
import org.swarmforge.core.event.SimulationEvent;
import org.swarmforge.core.simulation.Simulation;
import org.swarmforge.core.simulation.SimulationCheckpoint;
import org.swarmforge.core.spatial.OptimalColonyPlacementCalculator;
import org.swarmforge.core.world.NestGenerator;
import org.swarmforge.core.world.TerrainGenerator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.stream.Collectors;

/**
 * Helper class managing scenario instantiation, colony spawning, nest generation,
 * checkpoint callbacks, server network discovery/connection, and the background
 * simulation tick loop for {@link SwarmForgeClient}.
 */
public final class ClientScenarioExecutionCoordinator {

    private static final Logger LOG = LoggerFactory.getLogger(ClientScenarioExecutionCoordinator.class);
    private final SwarmForgeClient client;
    private final I18nManager i18n = I18nManager.getInstance();

    public ClientScenarioExecutionCoordinator(SwarmForgeClient client) {
        this.client = client;
    }

    void wireSimulationControlCallbacks() {
        client.simControlPanel.setOnApplyPresets(this::handleApplyPresets);

        client.simControlPanel.setOnCreateCheckpoint(name -> {
            if (client.localSimulation != null) {
                SimulationCheckpoint cp = client.localSimulation.createCheckpoint(name);
                client.simControlPanel.updateCheckpoints(client.localSimulation.getCheckpoints());
                Alert alert = ThemeManager.createAlert(Alert.AlertType.INFORMATION,
                        "Point de contrôle '" + cp.getName() + "' enregistré à l'itération #" + cp.getTick() +
                        " (avec " + cp.getInterventionsRecorded().size() + " interventions Mode Divin).");
                alert.show();
            } else {
                Alert alert = ThemeManager.createAlert(Alert.AlertType.WARNING,
                        "Veuillez d'abord appliquer un scénario avant de créer un point de contrôle.");
                alert.show();
            }
        });

        client.simControlPanel.setOnRestoreCheckpoint(cp -> {
            if (client.localSimulation != null && cp != null) {
                boolean ok = client.localSimulation.restoreCheckpoint(cp);
                if (ok) {
                    if (client.minimapOverlay != null) {
                        client.minimapOverlay.update(client.localSimulation);
                    }
                    Alert alert = ThemeManager.createAlert(Alert.AlertType.INFORMATION,
                            "Point de contrôle '" + cp.getName() + "' restauré avec succès à l'itération #" + cp.getTick() + " !");
                    alert.show();
                    if (client.simSubTabs != null && client.visualTab != null) {
                        client.simSubTabs.getSelectionModel().select(client.visualTab);
                    }
                }
            }
        });

        client.simControlPanel.setOnServerConnect(() -> {
            String host = client.simControlPanel.getServerHost();
            int port = client.simControlPanel.getServerPort();
            boolean isOpen = ClientServerConnectionHandler.isPortOpen(host, port);
            if (!isOpen) {
                String hLower = host != null ? host.toLowerCase().trim() : "";
                if (hLower.equals("localhost") || hLower.equals("127.0.0.1") || hLower.equals("0.0.0.0") || hLower.isEmpty()) {
                    client.promptAndStartLocalServer(host, port, null);
                    return;
                } else {
                    client.simControlPanel.setServerConnectionStatus(false, "Injoignable (" + host + ":" + port + ")");
                    ThemeManager.createAlert(
                        Alert.AlertType.WARNING,
                        "Impossible de joindre le serveur SwarmForge distant à " + host + ":" + port + ".\nVérifiez l'adresse IP et le port."
                    ).showAndWait();
                    return;
                }
            }

            try {
                client.networkClient.connect(host, port);
                client.networkClient.startStreaming();
                client.simControlPanel.setServerConnectionStatus(true, host + ":" + port);
                if (client.gameView != null) {
                    client.gameView.getGameApp().setNetworkClient(client.networkClient);
                }
            } catch (Exception ex) {
                client.simControlPanel.setServerConnectionStatus(false, "Erreur: " + ex.getMessage());
            }
        });

        client.simControlPanel.setOnServerStart(() ->
            client.promptAndStartLocalServer(client.simControlPanel.getServerHost(), client.simControlPanel.getServerPort(), null)
        );

        client.simControlPanel.setOnServerDisconnect(() -> {
            try {
                client.networkClient.disconnect();
                client.simControlPanel.setServerConnectionStatus(false, i18n.get("sim.server.sync.disconnected", "Déconnecté"));
            } catch (Exception ex) {
                client.simControlPanel.setServerConnectionStatus(false, i18n.get("sim.server.sync.disconnected", "Déconnecté"));
            }
        });

        client.simControlPanel.setOnServerDiscover(() -> {
            new Thread(() -> {
                Platform.runLater(() -> client.simControlPanel.setServerConnectionStatus(false, i18n.get("sim.server.status.detecting", "Détection en cours...")));
                try {
                    String host = client.simControlPanel.getServerHost();
                    int port = client.simControlPanel.getServerPort();
                    boolean open = ClientServerConnectionHandler.isPortOpen(host, port);
                    if (!open && (!"localhost".equalsIgnoreCase(host) && !"127.0.0.1".equals(host))) {
                        if (ClientServerConnectionHandler.isPortOpen("localhost", 50051)) {
                            host = "localhost";
                            port = 50051;
                            open = true;
                        }
                    }
                    if (open) {
                        final String finalHost = host;
                        final int finalPort = port;
                        client.networkClient.connect(finalHost, finalPort);
                        client.networkClient.startStreaming();
                        Platform.runLater(() -> {
                            client.simControlPanel.setServerHost(finalHost);
                            client.simControlPanel.setServerPort(finalPort);
                            client.simControlPanel.setServerConnectionStatus(true, finalHost + ":" + finalPort);
                            if (client.gameView != null) {
                                client.gameView.getGameApp().setNetworkClient(client.networkClient);
                            }
                        });
                    } else {
                        Platform.runLater(() ->
                            client.simControlPanel.setServerConnectionStatus(false, i18n.get("sim.server.status.none_detected", "Aucun serveur actif détecté"))
                        );
                    }
                } catch (Exception e) {
                    Platform.runLater(() ->
                        client.simControlPanel.setServerConnectionStatus(false, i18n.get("sim.server.status.none_detected", "Aucun serveur actif détecté"))
                    );
                }
            }).start();
        });
    }

    void handleApplyPresets(Long seedObj) {
        long seed = seedObj != null ? seedObj : 12345L;
        try {
            if (client.cancelAndResetVideoRecording != null) {
                client.cancelAndResetVideoRecording.run();
            }
            if (client.localSimulation != null) {
                client.localSimulation.stop();
                client.localSimulation.recordSnapshot();
            }
            String scName = (client.simControlPanel != null) ? client.simControlPanel.getSelectedScenarioName() : "Scenario";
            Platform.runLater(() -> {
                if (client.eventLogPane != null) {
                    client.eventLogPane.setScenarioName(scName);
                    client.eventLogPane.clearLog();
                }
                if (client.statisticsDashboard != null) {
                    client.statisticsDashboard.setScenarioName(scName);
                    client.statisticsDashboard.clear();
                }
                if (client.interventionPanel != null) {
                    client.interventionPanel.clearScheduledEvents();
                }
                if (client.simWorldViewer != null) {
                    client.simWorldViewer.resetIndividualTracking();
                }
            });
            EntityRef.resetEntityNumberGenerator();

            if (client.simControlPanel != null && client.simControlPanel.isServerExecutionMode()) {
                String host = client.simControlPanel.getServerHost();
                int port = client.simControlPanel.getServerPort();
                LOG.info("[SwarmForge Engine] Mode d'exécution Serveur SwarmForge ({}:{}) activé.", host, port);
                if (client.networkClient != null && !client.networkClient.isConnected()) {
                    boolean isOpen = ClientServerConnectionHandler.isPortOpen(host, port);
                    if (!isOpen) {
                        String hLower = host != null ? host.toLowerCase().trim() : "";
                        if (hLower.equals("localhost") || hLower.equals("127.0.0.1") || hLower.equals("0.0.0.0") || hLower.isEmpty()) {
                            LOG.info("Serveur local inactif, affichage du dialogue de configuration...");
                            client.promptAndStartLocalServer(host, port, null);
                        } else {
                            LOG.warn("Serveur distant non disponible à {}:{}, exécution en mode local fallback.", host, port);
                        }
                    } else {
                        try {
                            client.networkClient.connect(host, port);
                            client.networkClient.startStreaming();
                            if (client.simControlPanel != null) {
                                final String addr = host + ":" + port;
                                Platform.runLater(() -> client.simControlPanel.setServerConnectionStatus(true, addr));
                            }
                            if (client.gameView != null && client.gameView.getGameApp() != null) {
                                client.gameView.getGameApp().setNetworkClient(client.networkClient);
                            }
                        } catch (Exception ex) {
                            LOG.warn("Échec de connexion au serveur à {}:{} ({})", host, port, ex.getMessage());
                        }
                    }
                }
            } else {
                LOG.info("[SwarmForge Engine] Création du terrarium et de la simulation locale in-process...");
            }

            if (client.lastGeneratedTerrarium == null) {
                if (client.simWorldViewer != null) {
                    client.lastGeneratedTerrarium = client.simWorldViewer.exportToTerrarium();
                } else {
                    client.lastGeneratedTerrarium = new Terrarium(64, 64, 32);
                    TerrainGenerator gen = new TerrainGenerator(seed);
                    gen.generate(client.lastGeneratedTerrarium, 16, 6.0f, 0.08f);
                }
            }
            if (client.interventionPanel != null && client.lastGeneratedTerrarium != null) {
                final int tw = client.lastGeneratedTerrarium.getWidth();
                final int td = client.lastGeneratedTerrarium.getDepth();
                Platform.runLater(() -> client.interventionPanel.setTerrainDimensions(tw, td, 5.0, 25.0));
            }
            Simulation newSim = new Simulation(client.lastGeneratedTerrarium);
            newSim.reset(0);
            newSim.setMasterSeed(seed);
            if (client.simControlPanel != null) {
                newSim.setSimulationStepSeconds((float) client.simControlPanel.getSimulationStepSeconds());
                newSim.setSpeedMultiplier(client.simControlPanel.getSpeedMultiplier());
            }

            if (client.simControlPanel != null && client.simControlPanel.isRealWeatherMode() && client.simControlPanel.getRealWeatherData() != null) {
                if (newSim.getWeather() != null) {
                    newSim.getWeather().applyClimateProfile(client.simControlPanel.getRealWeatherData());
                }
            } else {
                String selWeatherName = (client.simControlPanel != null) ? client.simControlPanel.getSelectedWeather() : "Temperate";
                WeatherPresetManager wPresetMgr = new WeatherPresetManager();
                Map<String, Object> wProfile = wPresetMgr.get(selWeatherName);
                if (wProfile == null) wProfile = wPresetMgr.get("Temperate");
                if (wProfile != null && newSim.getWeather() != null) {
                    newSim.getWeather().applyClimateProfile(wProfile);
                }
            }

            if (client.eventLogPane != null && client.simControlPanel != null) {
                client.eventLogPane.setStartDateTime(client.simControlPanel.getStartDateTime());
                client.eventLogPane.setSimulationStepSeconds(client.simControlPanel.getSimulationStepSeconds());
            }

            ScenarioSetupSnapshot setupSnap = client.simControlPanel.getLastSetupSnapshot();
            List<SpeciesConfigSnapshot> speciesSnapshots = (setupSnap != null) ? setupSnap.speciesSnapshots() : List.of();
            int totalCols = speciesSnapshots.isEmpty() ? 1 : speciesSnapshots.size();

            LOG.info("Instanciation de " + totalCols + " colonie(s)...");
            List<Colony> supercolonyMembers = new java.util.ArrayList<>();

            for (int colIdx = 0; colIdx < totalCols; colIdx++) {
                SpeciesConfigSnapshot card = (!speciesSnapshots.isEmpty()) ? speciesSnapshots.get(colIdx) : null;

                String selSpecies = (card != null) ? card.speciesName() : (setupSnap != null ? setupSnap.selectedSpecies() : "Lasius niger");
                int queens = (card != null) ? card.queenCount() : (setupSnap != null ? setupSnap.queenCount() : 1);
                int workers = (card != null) ? card.workerCount() : (setupSnap != null ? setupSnap.workerCount() : 500);
                int soldiers = (card != null) ? card.soldierCount() : (setupSnap != null ? setupSnap.soldierCount() : 50);
                int brood = (card != null) ? card.broodCount() : (setupSnap != null ? setupSnap.broodCount() : 20000);
                int initialFood = (card != null) ? card.initialFood() : 500;
                String rawNestType = (card != null) ? card.nestType() : (setupSnap != null ? setupSnap.selectedNestType() : "BURROW_UNDERGROUND");

                String speciesKey = resolveSpeciesKey(selSpecies);
                String placementStrategy = (card != null && card.placementStrategy() != null) ? card.placementStrategy() : "Optimal Multi-Territory Cluster";
                double customX = (card != null) ? card.customX() : 0.0;
                double customZ = (card != null) ? card.customZ() : 0.0;

                OptimalColonyPlacementCalculator.PlacementResult pos;
                if (placementStrategy.contains("Manual") || placementStrategy.contains("Manuel")) {
                    int w = client.lastGeneratedTerrarium != null ? client.lastGeneratedTerrarium.getWidth() : 64;
                    int h = client.lastGeneratedTerrarium != null ? client.lastGeneratedTerrarium.getHeight() : 64;
                    float targetX = (float) Math.max(2, Math.min(w - 2, (w / 2.0) + customX));
                    float targetY = (float) Math.max(2, Math.min(h - 2, (h / 2.0) + customZ));
                    float surfZ = client.lastGeneratedTerrarium != null ? client.lastGeneratedTerrarium.getSurfaceElevation(targetX, targetY) : 0f;
                    pos = new OptimalColonyPlacementCalculator.PlacementResult(targetX, targetY, surfZ, "Manual Placement");
                } else {
                    pos = OptimalColonyPlacementCalculator.calculateOptimalPosition(
                            client.lastGeneratedTerrarium, speciesKey, colIdx, totalCols, placementStrategy
                    );
                }

                LOG.info("  -> Colonie #" + (colIdx + 1) + ": " + speciesKey +
                        " [X=" + String.format("%.1f", pos.x()) + ", Y=" + String.format("%.1f", pos.y()) + "] | Reines: " + queens +
                        ", Ouvrières: " + workers + ", Soldats: " + soldiers + ", Couvain: " + brood + ", Réserve Nourriture: " + initialFood);

                Colony colony = newSim.addColony(speciesKey, 0, 0, 0, pos.x(), pos.y());
                if (colony != null) {
                    if (card != null && card.supercolonyMember()) {
                        supercolonyMembers.add(colony);
                    }
                    colony.setMapBounds(client.lastGeneratedTerrarium.getWidth(), client.lastGeneratedTerrarium.getHeight());
                    float scaleFactor = resolveScaleFactor(rawNestType);

                    Map<String, Object> nestConfig = resolveNestConfig(rawNestType, scaleFactor);
                    NestGeneratorPane.GeneratedNest genNest = NestAlgorithm.generate(nestConfig, seed + colIdx);
                    NestAlgorithm.applyToTunnelNetwork(genNest, pos.x(), pos.y(), pos.z(), colony.getTunnelNetwork(), colony);

                    if (queens > 0) {
                        colony.createQueens(queens);
                    }
                    if (soldiers > 0) {
                        colony.createSoldiers(soldiers);
                    }

                    if (initialFood > 0) {
                        colony.setFoodStored(initialFood);
                    }
                    if (workers > 0) {
                        int createdWorkers = 0;
                        int batchSize = 50000;
                        while (createdWorkers < workers) {
                            if (client.simControlPanel != null && !client.simControlPanel.isCreatingScenario()) {
                                LOG.info("Instanciation interrompue par l'utilisateur.");
                                break;
                            }
                            int chunk = Math.min(batchSize, workers - createdWorkers);
                            colony.createWorkers(chunk);
                            createdWorkers += chunk;

                            double colProgress = (double) (colIdx * workers + createdWorkers) / (totalCols * Math.max(1, workers));
                            double progress = 0.85 + 0.14 * colProgress;
                            String status = String.format("Step 5/5 [%d%%]: Spawning %s (Colony #%d): %,d / %,d workers created...",
                                    (int) (progress * 100), speciesKey, colIdx + 1, createdWorkers, workers);
                            client.simControlPanel.updateScenarioCreationProgress(progress, status);

                            if (createdWorkers == chunk || createdWorkers >= workers || createdWorkers % 100000 == 0) {
                                EventBus.getInstance().publish(
                                    SimulationEvent.obtain(
                                        SimulationEvent.EventType.WORKER_BORN,
                                        SimulationEvent.Severity.INFO,
                                        0,
                                        status,
                                        null
                                    )
                                );
                            }
                        }
                    }
                    if (brood > 0) {
                        int createdBrood = 0;
                        int batchSize = 50000;
                        while (createdBrood < brood) {
                            if (client.simControlPanel != null && !client.simControlPanel.isCreatingScenario()) {
                                break;
                            }
                            int chunk = Math.min(batchSize, brood - createdBrood);
                            colony.createBrood(chunk);
                            createdBrood += chunk;
                        }
                    }
                }
            }

            if (supercolonyMembers.size() > 1) {
                for (int i = 0; i < supercolonyMembers.size(); i++) {
                    for (int j = i + 1; j < supercolonyMembers.size(); j++) {
                        Colony c1 = supercolonyMembers.get(i);
                        Colony c2 = supercolonyMembers.get(j);
                        if (c1.getDiplomacy() != null) c1.getDiplomacy().setStatus(c2.getId(), org.swarmforge.core.diplomacy.RelationshipStatus.ALLY);
                        if (c2.getDiplomacy() != null) c2.getDiplomacy().setStatus(c1.getId(), org.swarmforge.core.diplomacy.RelationshipStatus.ALLY);
                    }
                }
            }

            System.gc();
            newSim.recordInitialSnapshot();
            // Publish fully initialized Simulation only after all colonies, nests and brood are populated
            client.localSimulation = newSim;
            Platform.runLater(() -> {
                if (client.simWorldViewer != null) {
                    client.simWorldViewer.setSimulation(newSim);
                }
                client.simControlPanel.resetTimelineTicks();
            });

            Platform.runLater(() -> {
                try {
                    if (client.gameView != null && client.gameView.getGameApp() != null) {
                        client.gameView.getGameApp().setSimulation(client.localSimulation);
                        if (client.localSimulation != null && client.localSimulation.getTerrarium() != null) {
                            client.gameView.getGameApp().renderTerrarium(client.localSimulation.getTerrarium());
                        }
                    }

                    client.simControlPanel.updateCheckpoints(client.localSimulation.getCheckpoints());
                    if (client.interventionPanel != null && client.localSimulation != null) {
                        List<String> colonyNames = client.localSimulation.getColonies().stream()
                                .map(c -> (c.getSpeciesName() != null && !c.getSpeciesName().isEmpty()) ? c.getSpeciesName() : "Colonie #" + c.getId().toString().substring(0, 5))
                                .collect(Collectors.toList());
                        client.interventionPanel.updateAvailableColonies(colonyNames);
                    }

                    client.setSimTabsEnabled(true);
                    if (client.simSubTabs != null && client.visualTab != null) {
                        client.simSubTabs.getSelectionModel().select(client.visualTab);
                    }
                    if (client.mainTabs != null && client.simTab != null) {
                        client.mainTabs.getSelectionModel().select(client.simTab);
                    }
                } catch (Exception ex) {
                    LOG.error("Error activating simulation sub-tabs: {}", ex.getMessage(), ex);
                }
            });
        } catch (Exception e) {
            LOG.error("Error creating simulation: {}", e.getMessage(), e);
        }
    }

    private String resolveSpeciesKey(String selSpecies) {
        if (selSpecies == null) return "LasiusNiger";
        if (selSpecies.contains("Atta") || selSpecies.contains("Coupeuse")) return "AttaCephalotes";
        if (selSpecies.contains("Solenopsis") || selSpecies.contains("Feu")) return "SolenopsisInvicta";
        if (selSpecies.contains("Formica") || selSpecies.contains("Rousse")) return "FormicaRufa";
        if (selSpecies.contains("Camponotus")) return "Camponotus";
        if (selSpecies.contains("Apis") || selSpecies.contains("Abeille")) return "ApisMellifera";
        if (selSpecies.contains("Termite") || selSpecies.contains("Macrotermes")) return "Macrotermes";
        return "LasiusNiger";
    }

    private float resolveScaleFactor(String rawNestType) {
        return ClientNestGenerationHelper.resolveScaleFactor(rawNestType);
    }

    private Map<String, Object> resolveNestConfig(String rawNestType, float scaleFactor) {
        return ClientNestGenerationHelper.resolveNestConfig(rawNestType, scaleFactor);
    }

    void generateNest(Map<String, Object> config) {
        ClientNestGenerationHelper.generateNest(client, config);
    }

    void startLocalSimulationLoop() {
        ClientSimulationLoopRunner.startLocalSimulationLoop(client);
    }
}
